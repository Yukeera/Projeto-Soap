package com.planningpoker.modelo;

import java.util.LinkedHashMap;
import java.util.Map;

public class Rodada {
    private final String id;
    private final String idSala;
    private final String descricaoTarefa;
    private final Map<String, String> votos = new LinkedHashMap<>();
    private boolean revelada = false;

    public Rodada(String id, String idSala, String descricaoTarefa) {
        this.id = id;
        this.idSala = idSala;
        this.descricaoTarefa = descricaoTarefa;
    }

    public String getId() { return id; }
    public String getIdSala() { return idSala; }
    public String getDescricaoTarefa() { return descricaoTarefa; }
    public Map<String, String> getVotos() { return votos; }
    public boolean isRevelada() { return revelada; }
    public void revelar() { this.revelada = true; }

    public void registrarVoto(String idJogador, String carta) {
        votos.put(idJogador, carta);
    }

    public boolean jogadorJaVotou(String idJogador) {
        return votos.containsKey(idJogador);
    }
}
