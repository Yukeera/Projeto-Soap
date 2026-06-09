package com.planningpoker.modelo;

public class Jogador {
    private final String id;
    private final String nome;
    private final boolean moderador;

    public Jogador(String id, String nome, boolean moderador) {
        this.id = id;
        this.nome = nome;
        this.moderador = moderador;
    }

    public String getId() { return id; }
    public String getNome() { return nome; }
    public boolean ehModerador() { return moderador; }
}
