package com.planningpoker;

import com.planningpoker.excecao.PlanningPokerFault;
import com.planningpoker.modelo.CartaPoker;
import com.planningpoker.modelo.Jogador;
import com.planningpoker.modelo.Rodada;
import com.planningpoker.modelo.Sala;
import com.planningpoker.modelo.Voto;
import jakarta.jws.WebService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@WebService(
        serviceName = "PlanningPokerService",
        portName = "PlanningPokerPort",
        targetNamespace = "http://planningpoker.com/",
        endpointInterface = "com.planningpoker.PlanningPokerService"
)
public class PlanningPokerServiceImpl implements PlanningPokerService {

    private final Map<String, Sala> salas = new ConcurrentHashMap<>();
    private final Map<String, Rodada> rodadas = new ConcurrentHashMap<>();

    @Override
    public RespostaCriarSala criarSala(String nomeModerador) throws PlanningPokerFault {
        if (nomeModerador == null || nomeModerador.isBlank()) {
            throw new PlanningPokerFault("NOME_INVALIDO",
                    "O nome do moderador nao pode ser vazio.");
        }

        String idSala = gerarIdCurto();
        String idModerador = UUID.randomUUID().toString();
        Sala sala = new Sala(idSala, idModerador);
        sala.adicionarJogador(new Jogador(idModerador, nomeModerador, true));
        salas.put(idSala, sala);

        System.out.printf("[criarSala] Sala %s criada por %s (idMod=%s)%n",
                idSala, nomeModerador, idModerador);
        return new RespostaCriarSala(idSala, idModerador);
    }

    @Override
    public String entrarSala(String idSala, String nomeJogador) throws PlanningPokerFault {
        if (nomeJogador == null || nomeJogador.isBlank()) {
            throw new PlanningPokerFault("NOME_INVALIDO",
                    "O nome do jogador nao pode ser vazio.");
        }
        Sala sala = salas.get(idSala);
        if (sala == null) {
            throw new PlanningPokerFault("SALA_NAO_ENCONTRADA",
                    "Sala '" + idSala + "' nao existe.");
        }
        String idJogador = UUID.randomUUID().toString();
        sala.adicionarJogador(new Jogador(idJogador, nomeJogador, false));

        System.out.printf("[entrarSala] %s entrou na sala %s (idJog=%s)%n",
                nomeJogador, idSala, idJogador);
        return idJogador;
    }

    @Override
    public String iniciarRodada(String idSala, String idModerador, String descricaoTarefa)
            throws PlanningPokerFault {
        Sala sala = salas.get(idSala);
        if (sala == null) {
            throw new PlanningPokerFault("SALA_NAO_ENCONTRADA",
                    "Sala '" + idSala + "' nao existe.");
        }
        if (!sala.getIdModerador().equals(idModerador)) {
            throw new PlanningPokerFault("NAO_EH_MODERADOR",
                    "Apenas o moderador pode iniciar rodadas.");
        }
        if (descricaoTarefa == null || descricaoTarefa.isBlank()) {
            throw new PlanningPokerFault("TAREFA_INVALIDA",
                    "A descricao da tarefa nao pode ser vazia.");
        }

        String idRodada = UUID.randomUUID().toString();
        Rodada rodada = new Rodada(idRodada, idSala, descricaoTarefa);
        rodadas.put(idRodada, rodada);
        sala.setRodadaAtual(rodada);

        System.out.printf("[iniciarRodada] Rodada %s iniciada na sala %s: \"%s\"%n",
                idRodada, idSala, descricaoTarefa);
        return idRodada;
    }

    @Override
    public String votar(String idRodada, String idJogador, String carta)
            throws PlanningPokerFault {
        Rodada rodada = rodadas.get(idRodada);
        if (rodada == null) {
            throw new PlanningPokerFault("RODADA_NAO_ENCONTRADA",
                    "Rodada '" + idRodada + "' nao existe.");
        }
        if (rodada.isRevelada()) {
            throw new PlanningPokerFault("RODADA_JA_REVELADA",
                    "Nao e possivel votar em uma rodada ja revelada.");
        }
        Sala sala = salas.get(rodada.getIdSala());
        if (sala == null || !sala.contemJogador(idJogador)) {
            throw new PlanningPokerFault("JOGADOR_INVALIDO",
                    "Jogador nao pertence a sala desta rodada.");
        }
        if (!CartaPoker.ehValida(carta)) {
            throw new PlanningPokerFault("CARTA_INVALIDA",
                    "Carta '" + carta + "' nao e valida. Use: " + CartaPoker.CARTAS_VALIDAS);
        }

        rodada.registrarVoto(idJogador, carta);
        String nome = sala.getJogadores().get(idJogador).getNome();
        System.out.printf("[votar] %s votou (rodada=%s)%n", nome, idRodada);
        return "Voto registrado com sucesso para " + nome;
    }

    @Override
    public List<Voto> revelarRodada(String idRodada, String idModerador)
            throws PlanningPokerFault {
        Rodada rodada = rodadas.get(idRodada);
        if (rodada == null) {
            throw new PlanningPokerFault("RODADA_NAO_ENCONTRADA",
                    "Rodada '" + idRodada + "' nao existe.");
        }
        Sala sala = salas.get(rodada.getIdSala());
        if (sala == null || !sala.getIdModerador().equals(idModerador)) {
            throw new PlanningPokerFault("NAO_EH_MODERADOR",
                    "Apenas o moderador pode revelar a rodada.");
        }
        if (rodada.isRevelada()) {
            throw new PlanningPokerFault("RODADA_JA_REVELADA",
                    "Esta rodada ja foi revelada.");
        }
        if (rodada.getVotos().isEmpty()) {
            throw new PlanningPokerFault("VOTACAO_INCOMPLETA",
                    "Nenhum voto foi registrado ainda.");
        }

        rodada.revelar();
        List<Voto> resultado = new ArrayList<>();
        for (Map.Entry<String, String> e : rodada.getVotos().entrySet()) {
            String nome = sala.getJogadores().get(e.getKey()).getNome();
            resultado.add(new Voto(nome, e.getValue()));
        }

        System.out.printf("[revelarRodada] Rodada %s revelada (%d votos)%n",
                idRodada, resultado.size());
        return resultado;
    }

    @Override
    public EstadoRodada consultarEstadoRodada(String idRodada) throws PlanningPokerFault {
        Rodada rodada = rodadas.get(idRodada);
        if (rodada == null) {
            throw new PlanningPokerFault("RODADA_NAO_ENCONTRADA",
                    "Rodada '" + idRodada + "' nao existe.");
        }
        Sala sala = salas.get(rodada.getIdSala());
        int totalJogadores = sala != null ? sala.totalJogadores() : 0;
        return new EstadoRodada(
                rodada.getId(),
                rodada.getDescricaoTarefa(),
                totalJogadores,
                rodada.getVotos().size(),
                rodada.isRevelada()
        );
    }

    private String gerarIdCurto() {
        return UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    // -------------------------------------------------------------------
    // Acessos auxiliares utilizados pela camada WebSocket (nao expostos
    // via SOAP, pois nao constam na SEI PlanningPokerService).
    // -------------------------------------------------------------------

    public Sala obterSala(String idSala) {
        return salas.get(idSala);
    }

    public Rodada obterRodada(String idRodada) {
        return rodadas.get(idRodada);
    }

    /**
     * Remove um jogador de uma sala (usado quando uma conexao WebSocket cai).
     * Se a sala ficar vazia, ela e descartada inteira.
     */
    public void removerJogador(String idSala, String idJogador) {
        Sala sala = salas.get(idSala);
        if (sala == null) return;
        sala.getJogadores().remove(idJogador);
        if (sala.totalJogadores() == 0) {
            salas.remove(idSala);
            System.out.printf("[sala] Sala %s descartada (vazia)%n", idSala);
        }
    }
}
