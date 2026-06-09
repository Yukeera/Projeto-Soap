package com.planningpoker;

import jakarta.xml.ws.Endpoint;

public class Publisher {

    private static final String URL = "http://localhost:8080/planningpoker";

    public static void main(String[] args) {
        System.out.println("=====================================================");
        System.out.println("  Planning Poker SOAP Service");
        System.out.println("=====================================================");
        Endpoint.publish(URL, new PlanningPokerServiceImpl());
        System.out.println("  Endpoint publicado em: " + URL);
        System.out.println("  WSDL disponivel em:    " + URL + "?wsdl");
        System.out.println("=====================================================");
        System.out.println("  Pressione Ctrl+C para encerrar.");
    }
}
