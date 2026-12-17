package kg.venera.crm;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Поддельный AI-сервис: отвечает заготовленными сообщениями, чтобы тесты не зависели от интернета. */
class FakeLlm {
    final List<String> requests = Collections.synchronizedList(new ArrayList<>());
    private final Deque<String> answers = new ArrayDeque<>();
    private final HttpServer server;

    FakeLlm() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/chat/completions", x -> {
            requests.add(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            boolean noLength = x.getRequestHeaders().getFirst("Content-Length") == null;
            var answer = noLength ? null : answers.poll();
            var body = (answer == null ? "{\"error\":\"overloaded\"}" : "{\"choices\":[{\"message\":" + answer + "}]}").getBytes(StandardCharsets.UTF_8);
            x.getResponseHeaders().add("Content-Type", "application/json");
            x.sendResponseHeaders(answer == null ? 503 : 200, body.length);
            x.getResponseBody().write(body);
            x.close();
        });
        server.start();
    }

    String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    void script(String... messages) {
        requests.clear();
        answers.clear();
        answers.addAll(List.of(messages));
    }

    static String text(String text) {
        return "{\"role\":\"assistant\",\"content\":\"" + text + "\"}";
    }

    /** args: JSON с экранированными кавычками. */
    static String toolCall(String name, String args) {
        return "{\"role\":\"assistant\",\"content\":null,\"tool_calls\":[{\"id\":\"call-1\",\"type\":\"function\","
                + "\"extra_content\":{\"google\":{\"thought_signature\":\"signature-123\"}},"
                + "\"function\":{\"name\":\"" + name + "\",\"arguments\":\"" + args + "\"}}]}";
    }
}
