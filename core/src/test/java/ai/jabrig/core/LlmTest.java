package ai.jabrig.core;

import ai.jabrig.core.feedback.FeedbackSystem;
import ai.jabrig.core.llm.LlmException;
import ai.jabrig.core.llm.LlmProvider;
import ai.jabrig.core.llm.NineRouterProvider;
import ai.jabrig.core.llm.TemplateFallbackProvider;
import ai.jabrig.core.memory.MemoryCache;
import ai.jabrig.core.soul.SoulConfiguration;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class LlmTest {

    @Test
    void nineRouterParsesChatCompletion() throws Exception {
        AtomicBoolean authOk = new AtomicBoolean(false);
        AtomicBoolean bodyOk = new AtomicBoolean(false);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            authOk.set("Bearer test-key".equals(exchange.getRequestHeaders().getFirst("Authorization")));
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            bodyOk.set("my9model-free".equals(json.get("model").getAsString())
                    && json.getAsJsonArray("messages").size() == 2
                    && "system".equals(json.getAsJsonArray("messages").get(0).getAsJsonObject()
                            .get("role").getAsString())
                    && "user".equals(json.getAsJsonArray("messages").get(1).getAsJsonObject()
                            .get("role").getAsString()));
            byte[] response = ("{\"choices\":[{\"message\":{\"content\":\"balasan dari server\"}}]}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            NineRouterProvider provider = new NineRouterProvider(
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                    "test-key", "my9model-free", Duration.ofSeconds(3));

            String reply = provider.complete("sistem", "halo");

            assertEquals("balasan dari server", reply);
            assertTrue(authOk.get(), "Authorization header wrong");
            assertTrue(bodyOk.get(), "request body wrong");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void throwingProviderFallsBackToTemplate() throws Exception {
        LlmProvider provider = (system, user) -> {
            throw new LlmException("down", null);
        };
        JabrigEngine engine = new JabrigEngine(provider, new SoulConfiguration(),
                new FeedbackSystem(), new MemoryCache(10, Duration.ofMinutes(5)));

        String reply = engine.respond("halo");

        assertNotNull(reply);
        assertFalse(reply.isBlank());
        assertTrue(reply.contains("halo") || reply.contains("bantu"), reply);
    }

    @Test
    void fallbackIsDeterministic() throws Exception {
        TemplateFallbackProvider provider = new TemplateFallbackProvider();
        assertEquals(provider.complete("sistem", "halo"), provider.complete("sistem", "halo"));
    }

    @Test
    void gatewayFailureReturnsLlmException() {
        NineRouterProvider provider = new NineRouterProvider(
                "http://127.0.0.1:1/v1", "test-key", "my9model-free", Duration.ofMillis(200));
        assertThrows(LlmException.class, () -> provider.complete("sistem", "halo"));
    }
}
