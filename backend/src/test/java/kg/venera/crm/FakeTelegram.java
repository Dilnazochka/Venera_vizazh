package kg.venera.crm;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Поддельный Telegram Bot API: копит отправленные сообщения и отдаёт заготовленные входящие. */
class FakeTelegram {
    final List<String> sent = Collections.synchronizedList(new ArrayList<>());
    private final LinkedBlockingQueue<String> incoming = new LinkedBlockingQueue<>();
    private final HttpServer server;
    private int nextId = 1;

    FakeTelegram() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", x -> {
            var body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            var path = x.getRequestURI().getPath();
            String result = "{}";
            if (path.endsWith("/getMe")) result = "{\"username\":\"venera_test_bot\"}";
            if (path.endsWith("/sendMessage")) sent.add(body);
            if (path.endsWith("/getUpdates")) {
                try {
                    var u = incoming.poll(300, TimeUnit.MILLISECONDS);
                    result = u == null ? "[]" : "[" + u + "]";
                } catch (InterruptedException e) {
                    result = "[]";
                }
            }
            var out = ("{\"ok\":true,\"result\":" + result + "}").getBytes(StandardCharsets.UTF_8);
            x.getResponseHeaders().add("Content-Type", "application/json");
            x.sendResponseHeaders(200, out.length);
            x.getResponseBody().write(out);
            x.close();
        });
        server.start();
    }

    String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    synchronized void message(long chatId, String text) {
        incoming.add("{\"update_id\":" + nextId++ + ",\"message\":{\"chat\":{\"id\":" + chatId + "},\"text\":\"" + text + "\"}}");
    }

    boolean sentTo(long chatId, String fragment) {
        synchronized (sent) {
            return sent.stream().anyMatch(s -> s.contains("\"chat_id\":" + chatId + ",") && s.contains(fragment)
                    || s.contains("\"chat_id\":" + chatId + "}") && s.contains(fragment));
        }
    }
}
