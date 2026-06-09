package com.planningpoker;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;

@XmlAccessorType(XmlAccessType.FIELD)
public class EstadoRodada {
    private String idRodada;
    private String descricaoTarefa;
    private int totalJogadores;
    private int totalVotos;
    private boolean revelada;

    public EstadoRodada() {}

    public EstadoRodada(String idRodada, String descricaoTarefa,
                        int totalJogadores, int totalVotos, boolean revelada) {
        this.idRodada = idRodada;
        this.descricaoTarefa = descricaoTarefa;
        this.totalJogadores = totalJogadores;
        this.totalVotos = totalVotos;
        this.revelada = revelada;
    }

    public String getIdRodada() { return idRodada; }
    public void setIdRodada(String idRodada) { this.idRodada = idRodada; }

    public String getDescricaoTarefa() { return descricaoTarefa; }
    public void setDescricaoTarefa(String descricaoTarefa) { this.descricaoTarefa = descricaoTarefa; }

    public int getTotalJogadores() { return totalJogadores; }
    public void setTotalJogadores(int totalJogadores) { this.totalJogadores = totalJogadores; }

    public int getTotalVotos() { return totalVotos; }
    public void setTotalVotos(int totalVotos) { this.totalVotos = totalVotos; }

    public boolean isRevelada() { return revelada; }
    public void setRevelada(boolean revelada) { this.revelada = revelada; }
}
