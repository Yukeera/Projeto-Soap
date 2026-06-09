package com.planningpoker.modelo;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;

@XmlAccessorType(XmlAccessType.FIELD)
public class Voto {
    private String nomeJogador;
    private String carta;

    public Voto() {}

    public Voto(String nomeJogador, String carta) {
        this.nomeJogador = nomeJogador;
        this.carta = carta;
    }

    public String getNomeJogador() { return nomeJogador; }
    public void setNomeJogador(String nomeJogador) { this.nomeJogador = nomeJogador; }

    public String getCarta() { return carta; }
    public void setCarta(String carta) { this.carta = carta; }
}
