package com.planningpoker;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;

@XmlAccessorType(XmlAccessType.FIELD)
public class RespostaCriarSala {
    private String idSala;
    private String idModerador;

    public RespostaCriarSala() {}

    public RespostaCriarSala(String idSala, String idModerador) {
        this.idSala = idSala;
        this.idModerador = idModerador;
    }

    public String getIdSala() { return idSala; }
    public void setIdSala(String idSala) { this.idSala = idSala; }

    public String getIdModerador() { return idModerador; }
    public void setIdModerador(String idModerador) { this.idModerador = idModerador; }
}
