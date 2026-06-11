package com.planningpoker.ws;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.planningpoker.EstadoRodada;
import com.planningpoker.PlanningPokerCore;
import com.planningpoker.PlanningPokerServiceImpl;
import com.planningpoker.RespostaCriarSala;
import com.planningpoker.excecao.PlanningPokerFault;
import com.planningpoker.modelo.Jogador;
import com.planningpoker.modelo.Rodada;
import com.planningpoker.modelo.Sala;
import com.planningpoker.modelo.Voto;
import jakarta.websocket.CloseReason;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

import java.util.List;

/**
 * Endpoint Jakarta WebSocket do Planning Poker.
 *
 * Recebe mensagens JSON do cliente com formato:
 *   { "tipo": "<comando>", "payload": { ... } }
 *
 * Comandos suportados (cliente -> servidor):
 *   - entrar          payload: { nome, idSala? }   (idSala null = cria sala)
 *   - iniciarRodada   payload: { descricao }
 *   - votar           payload: { carta }
 *   - revelar
 *   - novaRodada      payload: { descricao }
 *
 * Eventos emitidos (servidor -> cliente):
 *   - voceEntrou      somente para quem entrou
 *   - jogadorEntrou   broadcast aos demais da sala
 *   - jogadorSaiu     broadcast quando uma conexao cai
 *   - rodadaIniciada  broadcast com idRodada + descricao
 *   - votoRegistrado  broadcast com nome + contador (sem revelar a carta)
 *   - rodadaRevelada  broadcast com lista completa de votos
 *   - erro            somente para quem disparou a operacao que falhou
 *
 * Decisoes:
 *   - Identificacao do cliente: session.getId() (interno) + idJogador UUID
 *     atribuido no "entrar" e armazenado em session.getUserProperties().
 *   - Armazenamento das conexoes: SessionRegistry (ConcurrentHashMap idSala
 *     -> CopyOnWriteArraySet<Session>).
 *   - Desconexao: @OnClose remove a sessao do registry e remove o jogador
 *     da Sala via PlanningPokerCore.
 *   - Formato: JSON (Jackson).
 */
@ServerEndpoint("/planningpoker")
public class PlanningPokerEndpoint {

    private static final ObjectMapper M = new ObjectMapper();

    private final PlanningPokerServiceImpl core = PlanningPokerCore.get();
    private final SessionRegistry registry = SessionRegistry.get();

    @OnOpen
    public void onOpen(Session session) {
        System.out.printf("[WS][OPEN ] sessao=%s clientesAtivos=%d%n",
                session.getId(), registry.totalClientesConectados() + 1);
    }

    @OnMessage
    public void onMessage(String mensagem, Session session) {
        System.out.printf("[WS][RECV ] sessao=%s payload=%s%n", session.getId(), mensagem);
        try {
            JsonNode raiz = M.readTree(mensagem);
            String tipo = raiz.path("tipo").asText();
            JsonNode payload = raiz.path("payload");
            switch (tipo) {
                case "entrar"        -> tratarEntrar(session, payload);
                case "iniciarRodada" -> tratarIniciarRodada(session, payload);
                case "votar"         -> tratarVotar(session, payload);
                case "revelar"       -> tratarRevelar(session);
                case "novaRodada"    -> tratarNovaRodada(session, payload);
                default              -> enviarErro(session, "TIPO_DESCONHECIDO",
                        "Tipo de mensagem desconhecido: " + tipo);
            }
        } catch (PlanningPokerFault f) {
            enviarErro(session, f.getFaultInfo().getCodigo(), f.getFaultInfo().getMensagem());
        } catch (Exception e) {
            enviarErro(session, "ERRO_INTERNO", e.getMessage());
        }
    }

    @OnClose
    public void onClose(Session session, CloseReason reason) {
        String idSala     = (String) session.getUserProperties().get(SessionRegistry.CHAVE_ID_SALA);
        String idJogador  = (String) session.getUserProperties().get(SessionRegistry.CHAVE_ID_JOGADOR);
        String nome       = (String) session.getUserProperties().get(SessionRegistry.CHAVE_NOME);

        System.out.printf("[WS][CLOSE] sessao=%s motivo=%s nome=%s sala=%s%n",
                session.getId(), reason.getReasonPhrase(), nome, idSala);

        registry.remover(session);
        if (idSala != null && idJogador != null) {
            core.removerJogador(idSala, idJogador);
            ObjectNode evento = M.createObjectNode();
            evento.put("tipo", "jogadorSaiu");
            ObjectNode pl = evento.putObject("payload");
            pl.put("nome", nome != null ? nome : "desconhecido");
            pl.set("jogadores", serializarJogadores(idSala));
            registry.broadcast(idSala, evento.toString());
        }
    }

    @OnError
    public void onError(Session session, Throwable t) {
        System.err.printf("[WS][ERROR] sessao=%s erro=%s%n", session.getId(), t.getMessage());
    }

    // ===================================================================
    // Handlers de comandos
    // ===================================================================

    private void tratarEntrar(Session session, JsonNode payload) throws PlanningPokerFault {
        String nome   = payload.path("nome").asText();
        String idSala = payload.has("idSala") && !payload.get("idSala").isNull()
                ? payload.get("idSala").asText().trim().toUpperCase()
                : null;

        String idJogador;
        boolean moderador;

        if (idSala == null || idSala.isBlank()) {
            // criar uma nova sala
            RespostaCriarSala r = core.criarSala(nome);
            idSala    = r.getIdSala();
            idJogador = r.getIdModerador();
            moderador = true;
        } else {
            // entrar em sala existente
            idJogador = core.entrarSala(idSala, nome);
            moderador = false;
        }

        // Armazenar metadados na sessao + registrar
        session.getUserProperties().put(SessionRegistry.CHAVE_ID_SALA, idSala);
        session.getUserProperties().put(SessionRegistry.CHAVE_ID_JOGADOR, idJogador);
        session.getUserProperties().put(SessionRegistry.CHAVE_NOME, nome);
        session.getUserProperties().put(SessionRegistry.CHAVE_MODERADOR, moderador);
        registry.registrar(idSala, session);

        // Enviar confirmacao para o proprio cliente
        ObjectNode confirma = M.createObjectNode();
        confirma.put("tipo", "voceEntrou");
        ObjectNode pl = confirma.putObject("payload");
        pl.put("idSala", idSala);
        pl.put("idJogador", idJogador);
        pl.put("nome", nome);
        pl.put("souModerador", moderador);
        pl.set("jogadores", serializarJogadores(idSala));
        // Inclui rodada atual se existir
        Sala sala = core.obterSala(idSala);
        if (sala != null && sala.getRodadaAtual() != null) {
            Rodada r = sala.getRodadaAtual();
            ObjectNode rodada = pl.putObject("rodadaAtual");
            rodada.put("idRodada", r.getId());
            rodada.put("descricao", r.getDescricaoTarefa());
            rodada.put("revelada", r.isRevelada());
            rodada.put("totalVotos", r.getVotos().size());
        }
        registry.enviarPara(session, confirma.toString());

        // Avisar os demais
        if (!moderador) {
            ObjectNode evento = M.createObjectNode();
            evento.put("tipo", "jogadorEntrou");
            ObjectNode plEvt = evento.putObject("payload");
            plEvt.put("nome", nome);
            plEvt.set("jogadores", serializarJogadores(idSala));
            broadcastExceto(idSala, session, evento.toString());
        }
    }

    private void tratarIniciarRodada(Session session, JsonNode payload) throws PlanningPokerFault {
        String idSala      = (String) session.getUserProperties().get(SessionRegistry.CHAVE_ID_SALA);
        String idJogador   = (String) session.getUserProperties().get(SessionRegistry.CHAVE_ID_JOGADOR);
        String descricao   = payload.path("descricao").asText();

        String idRodada = core.iniciarRodada(idSala, idJogador, descricao);

        ObjectNode evento = M.createObjectNode();
        evento.put("tipo", "rodadaIniciada");
        ObjectNode pl = evento.putObject("payload");
        pl.put("idRodada", idRodada);
        pl.put("descricao", descricao);
        registry.broadcast(idSala, evento.toString());
    }

    private void tratarVotar(Session session, JsonNode payload) throws PlanningPokerFault {
        String idSala    = (String) session.getUserProperties().get(SessionRegistry.CHAVE_ID_SALA);
        String idJogador = (String) session.getUserProperties().get(SessionRegistry.CHAVE_ID_JOGADOR);
        String carta     = payload.path("carta").asText();

        Sala sala = core.obterSala(idSala);
        if (sala == null || sala.getRodadaAtual() == null) {
            throw new PlanningPokerFault("RODADA_NAO_ENCONTRADA",
                    "Nao ha rodada ativa nesta sala.");
        }
        String idRodada = sala.getRodadaAtual().getId();
        core.votar(idRodada, idJogador, carta);

        Rodada rodada = core.obterRodada(idRodada);
        String nomeJogador = sala.getJogadores().get(idJogador).getNome();

        ObjectNode evento = M.createObjectNode();
        evento.put("tipo", "votoRegistrado");
        ObjectNode pl = evento.putObject("payload");
        pl.put("nomeJogador", nomeJogador);
        pl.put("totalVotos", rodada.getVotos().size());
        pl.put("totalJogadores", sala.totalJogadores());
        registry.broadcast(idSala, evento.toString());
    }

    private void tratarRevelar(Session session) throws PlanningPokerFault {
        String idSala    = (String) session.getUserProperties().get(SessionRegistry.CHAVE_ID_SALA);
        String idJogador = (String) session.getUserProperties().get(SessionRegistry.CHAVE_ID_JOGADOR);

        Sala sala = core.obterSala(idSala);
        if (sala == null || sala.getRodadaAtual() == null) {
            throw new PlanningPokerFault("RODADA_NAO_ENCONTRADA",
                    "Nao ha rodada ativa nesta sala.");
        }
        String idRodada = sala.getRodadaAtual().getId();
        List<Voto> votos = core.revelarRodada(idRodada, idJogador);
        Rodada rodada = core.obterRodada(idRodada);

        ObjectNode evento = M.createObjectNode();
        evento.put("tipo", "rodadaRevelada");
        ObjectNode pl = evento.putObject("payload");
        pl.put("descricao", rodada.getDescricaoTarefa());
        ArrayNode arr = pl.putArray("votos");
        for (Voto v : votos) {
            ObjectNode no = arr.addObject();
            no.put("nomeJogador", v.getNomeJogador());
            no.put("carta", v.getCarta());
        }
        registry.broadcast(idSala, evento.toString());
    }

    private void tratarNovaRodada(Session session, JsonNode payload) throws PlanningPokerFault {
        tratarIniciarRodada(session, payload);
    }

    // ===================================================================
    // Utilidades
    // ===================================================================

    private ArrayNode serializarJogadores(String idSala) {
        ArrayNode arr = M.createArrayNode();
        Sala sala = core.obterSala(idSala);
        if (sala == null) return arr;
        for (Jogador j : sala.getJogadores().values()) {
            ObjectNode no = arr.addObject();
            no.put("nome", j.getNome());
            no.put("moderador", j.ehModerador());
            Rodada r = sala.getRodadaAtual();
            boolean votou = r != null && r.jogadorJaVotou(j.getId());
            no.put("votou", votou);
        }
        return arr;
    }

    private void broadcastExceto(String idSala, Session excluida, String mensagemJson) {
        for (Session s : registry.sessoesDa(idSala)) {
            if (s.getId().equals(excluida.getId())) continue;
            registry.enviarPara(s, mensagemJson);
        }
    }

    private void enviarErro(Session session, String codigo, String mensagem) {
        ObjectNode erro = M.createObjectNode();
        erro.put("tipo", "erro");
        ObjectNode pl = erro.putObject("payload");
        pl.put("codigo", codigo);
        pl.put("mensagem", mensagem);
        registry.enviarPara(session, erro.toString());
    }
}
