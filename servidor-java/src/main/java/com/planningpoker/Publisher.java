package com.planningpoker;

import com.planningpoker.ws.PlanningPokerEndpoint;
import com.planningpoker.ws.StaticFileServer;
import jakarta.xml.ws.Endpoint;
import org.glassfish.tyrus.server.Server;

import java.util.concurrent.CountDownLatch;

/**
 * Bootstrap da aplicacao. Sobe tres servicos no mesmo processo:
 *
 *   8080  -> SOAP (JAX-WS / Endpoint.publish)
 *   8081  -> WebSocket (Tyrus / Grizzly)
 *   8082  -> HTTP estatico servindo a pasta frontend/
 *
 * Todos compartilham a MESMA instancia de PlanningPokerServiceImpl (via
 * PlanningPokerCore), entao as duas camadas operam sobre o mesmo estado.
 */
public class Publisher {

    private static final String SOAP_URL  = "http://localhost:8080/planningpoker";
    private static final int    WS_PORTA  = 8081;
    private static final int    WEB_PORTA = 8082;

    public static void main(String[] args) throws Exception {
        System.out.println("=========================================================");
        System.out.println("  Planning Poker  -  SOAP + WebSocket + Frontend");
        System.out.println("=========================================================");

        // SOAP
        Endpoint.publish(SOAP_URL, PlanningPokerCore.get());
        System.out.println("  [SOAP] endpoint:  " + SOAP_URL);
        System.out.println("  [SOAP] WSDL:      " + SOAP_URL + "?wsdl");

        // WebSocket (Tyrus)
        Server tyrus = new Server("0.0.0.0", WS_PORTA, "/", null, PlanningPokerEndpoint.class);
        tyrus.start();
        System.out.println("  [WS  ] endpoint:  ws://localhost:" + WS_PORTA + "/planningpoker");

        // HTTP estatico
        StaticFileServer estatico = new StaticFileServer(WEB_PORTA);
        estatico.iniciar();
        System.out.println("  [HTTP] frontend:  http://localhost:" + WEB_PORTA + "/");
        System.out.println("  [HTTP] servindo:  " + estatico.getRaiz());

        System.out.println("=========================================================");
        System.out.println("  Pressione Ctrl+C para encerrar.");

        // Garante que o processo nao termine
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n[shutdown] encerrando servicos...");
            tyrus.stop();
            estatico.parar();
        }));

        new CountDownLatch(1).await();
    }
}
