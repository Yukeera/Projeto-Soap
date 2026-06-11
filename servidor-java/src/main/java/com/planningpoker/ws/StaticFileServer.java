package com.planningpoker.ws;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Servidor HTTP minimalista que serve a pasta `frontend/` na porta indicada.
 * Usa apenas APIs do JDK (com.sun.net.httpserver).
 *
 * Resolve a pasta `frontend` procurando:
 *   1. ./frontend (relativo ao diretorio onde a JVM foi iniciada)
 *   2. ../frontend (caso o jar esteja em servidor-java/target/)
 *   3. propriedade do sistema "frontend.dir"
 */
public final class StaticFileServer {

    private static final Map<String, String> MIME = Map.of(
            ".html", "text/html; charset=utf-8",
            ".css",  "text/css; charset=utf-8",
            ".js",   "application/javascript; charset=utf-8",
            ".json", "application/json; charset=utf-8",
            ".svg",  "image/svg+xml",
            ".png",  "image/png",
            ".ico",  "image/x-icon"
    );

    private final int porta;
    private final Path raiz;
    private HttpServer servidor;

    public StaticFileServer(int porta) {
        this.porta = porta;
        this.raiz  = resolverPastaFrontend();
    }

    public Path getRaiz() {
        return raiz;
    }

    public void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(porta), 0);
        servidor.createContext("/", new StaticHandler(raiz));
        servidor.setExecutor(null);
        servidor.start();
    }

    public void parar() {
        if (servidor != null) servidor.stop(0);
    }

    private static Path resolverPastaFrontend() {
        String prop = System.getProperty("frontend.dir");
        if (prop != null) return Paths.get(prop).toAbsolutePath().normalize();

        Path direto = Paths.get("frontend").toAbsolutePath().normalize();
        if (Files.isDirectory(direto)) return direto;

        Path acima = Paths.get("..", "frontend").toAbsolutePath().normalize();
        if (Files.isDirectory(acima)) return acima;

        return direto; // mesmo que nao exista, sera reportado nos logs
    }

    private static class StaticHandler implements HttpHandler {
        private final Path raiz;
        StaticHandler(Path raiz) { this.raiz = raiz; }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String caminho = exchange.getRequestURI().getPath();
            if (caminho.equals("/") || caminho.isEmpty()) caminho = "/index.html";

            // Bloqueia path traversal
            Path arquivo = raiz.resolve(caminho.substring(1)).normalize();
            if (!arquivo.startsWith(raiz)) {
                responder(exchange, 403, "Forbidden", "text/plain");
                return;
            }
            if (!Files.isRegularFile(arquivo)) {
                responder(exchange, 404, "Not Found: " + caminho, "text/plain");
                return;
            }

            byte[] bytes = Files.readAllBytes(arquivo);
            String mime = mimeDe(arquivo.getFileName().toString());
            exchange.getResponseHeaders().add("Content-Type", mime);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }

        private static String mimeDe(String nome) {
            int i = nome.lastIndexOf('.');
            if (i < 0) return "application/octet-stream";
            String ext = nome.substring(i).toLowerCase();
            return MIME.getOrDefault(ext, "application/octet-stream");
        }

        private static void responder(HttpExchange ex, int status, String body, String mime) throws IOException {
            byte[] b = body.getBytes();
            ex.getResponseHeaders().add("Content-Type", mime);
            ex.sendResponseHeaders(status, b.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(b); }
        }
    }
}
