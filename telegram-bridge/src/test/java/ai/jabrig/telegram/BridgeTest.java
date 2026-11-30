package ai.jabrig.telegram;

import ai.jabrig.core.JabrigEngine;
import ai.jabrig.core.feedback.FeedbackSystem;
import ai.jabrig.core.memory.MemoryCache;
import ai.jabrig.core.platform.NoopPlatformAdapter;
import ai.jabrig.core.persona.PersonaProfile;
import ai.jabrig.core.soul.SoulConfiguration;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class BridgeTest {

    private static final long ALLOWED = 7690370088L;

    private static JabrigEngine engine() {
        return new JabrigEngine((system, user) -> "OK", new SoulConfiguration(),
                new FeedbackSystem(), new MemoryCache(10, Duration.ofMinutes(5)));
    }

    @Test
    void disallowedChatGetsNoReply() throws Exception {
        AtomicInteger sends = new AtomicInteger();
        HttpServer server = server(sends);
        server.start();
        try {
            TelegramApi api = api(server);
            BridgeCommandHandler handler = new BridgeCommandHandler(
                    engine(), new NoopPlatformAdapter(), List.of(),
                    Set.of(ALLOWED), api);

            String reply = handler.handle(new Update(1L, 123L, "/status", ""));

            assertEquals("", reply);
            assertEquals(0, sends.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void allowedChatStatusCommandReplies() throws Exception {
        HttpServer server = server(new AtomicInteger());
        server.start();
        try {
            BridgeCommandHandler handler = new BridgeCommandHandler(
                    engine(), new NoopPlatformAdapter(), List.of(),
                    Set.of(ALLOWED), api(server));
            String reply = handler.handle(new Update(2L, ALLOWED, "/status", ""));
            assertTrue(reply.contains("Jabrig AI"), reply);
            assertTrue(reply.contains("mode"), reply);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void personaCommandSwitchesPreset() throws Exception {
        HttpServer server = server(new AtomicInteger());
        server.start();
        try {
            JabrigEngine engine = engine();
            BridgeCommandHandler handler = new BridgeCommandHandler(
                    engine, new NoopPlatformAdapter(), List.of(), Set.of(ALLOWED), api(server));
            String reply = handler.handle(new Update(3L, ALLOWED, "/persona ultron", ""));
            assertEquals(PersonaProfile.ULTRON, engine.persona());
            assertTrue(reply.contains("ULTRON"), reply);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void plainTextGoesThroughEngine() throws Exception {
        HttpServer server = server(new AtomicInteger());
        server.start();
        try {
            BridgeCommandHandler handler = new BridgeCommandHandler(
                    engine(), new NoopPlatformAdapter(), List.of(), Set.of(ALLOWED), api(server));
            assertTrue(handler.handle(new Update(4L, ALLOWED, "halo", "")).contains("OK"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void telegramApiParsesUpdates() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/botTOKEN/getUpdates", exchange -> respond(exchange,
                "{\"ok\":true,\"result\":[{\"update_id\":77,\"message\":{\"chat\":{\"id\":"
                        + ALLOWED + "},\"text\":\"halo\"}}]}"));
        server.start();
        try {
            TelegramApi api = api(server);
            List<Update> updates = api.getUpdates(0);
            assertEquals(1, updates.size());
            assertEquals(77L, updates.get(0).updateId());
            assertEquals(ALLOWED, updates.get(0).chatId());
            assertEquals("halo", updates.get(0).text());
        } finally {
            server.stop(0);
        }
    }

    private static TelegramApi api(HttpServer server) {
        return new TelegramApi("http://127.0.0.1:" + server.getAddress().getPort() + "/botTOKEN",
                "TOKEN");
    }

    private static HttpServer server(AtomicInteger sends) throws java.io.IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/botTOKEN/sendMessage", exchange -> {
            sends.incrementAndGet();
            respond(exchange, "{\"ok\":true,\"result\":{}}");
        });
        server.createContext("/botTOKEN/getUpdates", exchange -> respond(exchange,
                "{\"ok\":true,\"result\":[]}"));
        return server;
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, String body)
            throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
