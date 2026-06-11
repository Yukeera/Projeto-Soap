package com.planningpoker.ws;

import jakarta.websocket.Session;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Registro de sessões WebSocket ativas, organizado por sala.
 *
 * Decisões técnicas:
 * - ConcurrentHashMap garante leitura/escrita thread-safe sem locks externos;
 * - CopyOnWriteArraySet é eficiente para o padrão de uso "muitas leituras
 *   (broadcast) e poucas escritas (entrar/sair)";
 * - Cada Session WebSocket carrega metadados (idSala, idJogador, nome) via
 *   getUserProperties() — evita um segundo mapa reverso.
 */
public final class SessionRegistry {

    public static final String CHAVE_ID_SALA     = "idSala";
    public static final String CHAVE_ID_JOGADOR  = "idJogador";
    public static final String CHAVE_NOME        = "nome";
    public static final String CHAVE_MODERADOR   = "moderador";

    private static final SessionRegistry INSTANCIA = new SessionRegistry();

    private final Map<String, Set<Session>> sessoesPorSala = new ConcurrentHashMap<>();

    private SessionRegistry() {}

    public static SessionRegistry get() {
        return INSTANCIA;
    }

    public void registrar(String idSala, Session sessao) {
        sessoesPorSala
                .computeIfAbsent(idSala, k -> new CopyOnWriteArraySet<>())
                .add(sessao);
    }

    public void remover(Session sessao) {
        String idSala = (String) sessao.getUserProperties().get(CHAVE_ID_SALA);
        if (idSala == null) return;
        Set<Session> sessoes = sessoesPorSala.get(idSala);
        if (sessoes != null) {
            sessoes.remove(sessao);
            if (sessoes.isEmpty()) {
                sessoesPorSala.remove(idSala);
            }
        }
    }

    public Set<Session> sessoesDa(String idSala) {
        return sessoesPorSala.getOrDefault(idSala, Collections.emptySet());
    }

    public int totalSalasAtivas() {
        return sessoesPorSala.size();
    }

    public int totalClientesConectados() {
        return sessoesPorSala.values().stream().mapToInt(Set::size).sum();
    }

    /**
     * Envia a mesma mensagem JSON a todos os clientes conectados na sala.
     */
    public void broadcast(String idSala, String mensagemJson) {
        for (Session s : sessoesDa(idSala)) {
            if (!s.isOpen()) continue;
            try {
                s.getBasicRemote().sendText(mensagemJson);
            } catch (IOException e) {
                System.err.println("[WS] Falha ao enviar para " + s.getId() + ": " + e.getMessage());
            }
        }
    }

    /**
     * Envia uma mensagem somente para um cliente específico.
     */
    public void enviarPara(Session sessao, String mensagemJson) {
        if (!sessao.isOpen()) return;
        try {
            sessao.getBasicRemote().sendText(mensagemJson);
        } catch (IOException e) {
            System.err.println("[WS] Falha ao enviar para " + sessao.getId() + ": " + e.getMessage());
        }
    }
}
