package com.planningpoker.excecao;

import jakarta.xml.ws.WebFault;

@WebFault(name = "PlanningPokerFault")
public class PlanningPokerFault extends Exception {

    private final FaultInfo faultInfo;

    public PlanningPokerFault(String codigo, String mensagem) {
        super(mensagem);
        this.faultInfo = new FaultInfo(codigo, mensagem);
    }

    public FaultInfo getFaultInfo() {
        return faultInfo;
    }
}
