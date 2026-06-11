package com.planningpoker;

/**
 * Singleton que mantém a mesma instância de PlanningPokerServiceImpl
 * compartilhada entre o endpoint SOAP (JAX-WS) e o endpoint WebSocket (Tyrus).
 *
 * Como as duas camadas mutam o mesmo estado em memória, é essencial que
 * usem o MESMO objeto. ConcurrentHashMap dentro do impl cuida da segurança
 * de thread.
 */
public final class PlanningPokerCore {

    private static final PlanningPokerServiceImpl INSTANCIA = new PlanningPokerServiceImpl();

    private PlanningPokerCore() {}

    public static PlanningPokerServiceImpl get() {
        return INSTANCIA;
    }
}
