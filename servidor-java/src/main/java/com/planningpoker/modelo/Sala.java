package com.planningpoker.modelo;

import java.util.LinkedHashMap;
import java.util.Map;

public class Sala {
    private final String id;
    private final String idModerador;
    private final Map<String, Jogador> jogadores = new LinkedHashMap<>();
    private Rodada rodadaAtual;

    public Sala(String id, String idModerador) {
        this.id = id;
        this.idModerador = idModerador;
    }

    public String getId() { return id; }
    public String getIdModerador() { return idModerador; }
    public Map<String, Jogador> getJogadores() { return jogadores; }

    public Rodada getRodadaAtual() { return rodadaAtual; }
    public void setRodadaAtual(Rodada rodadaAtual) { this.rodadaAtual = rodadaAtual; }

    public void adicionarJogador(Jogador j) {
        jogadores.put(j.getId(), j);
    }

    public boolean contemJogador(String idJogador) {
        return jogadores.containsKey(idJogador);
    }

    public int totalJogadores() {
        return jogadores.size();
    }
}
