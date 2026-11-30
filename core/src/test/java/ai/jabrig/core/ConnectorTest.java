package ai.jabrig.core;

import ai.jabrig.core.connector.ConnectorResult;
import ai.jabrig.core.connector.EmailConnector;
import ai.jabrig.core.connector.TelegramConnector;
import ai.jabrig.core.connector.WhatsAppConnector;
import ai.jabrig.core.platform.NoopPlatformAdapter;
import ai.jabrig.core.service.MessageReadingService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConnectorTest {

    @Test
    void unconfiguredConnectorsReportExplicitly() {
        ConnectorResult telegram = new TelegramConnector("", "https://api.telegram.org")
                .send("1", "halo", List.of());
        assertFalse(telegram.ok());
        assertTrue(telegram.message().contains("belum dikonfigurasi"), telegram.message());

        EmailConnector email = EmailConnector.fromEnvironment();
        assertFalse(email.isConfigured());
        assertTrue(email.receive().message().contains("belum dikonfigurasi"));

        WhatsAppConnector whatsapp = WhatsAppConnector.fromEnvironment();
        assertFalse(whatsapp.isConfigured());
        assertTrue(whatsapp.send("62812", "halo", List.of()).message()
                .contains("belum dikonfigurasi"));
    }

    @Test
    void telegramSendAndReceiveAgainstLocalServer() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/botTEST/sendMessage", exchange -> respond(exchange, "{\"ok\":true,\"result\":{}}"));
        server.createContext("/botTEST/getUpdates", exchange -> respond(exchange, "{\"ok\":true,\"result\":[]}"));
        server.start();
        try {
            TelegramConnector connector = new TelegramConnector("TEST",
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/botTEST");
            assertTrue(connector.isConfigured());

            ConnectorResult sent = connector.send("7690370088", "halo", List.of());
            ConnectorResult received = connector.receive();

            assertTrue(sent.ok(), sent.message());
            assertTrue(received.ok(), received.message());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void noopAdapterIsSafe() {
        NoopPlatformAdapter adapter = new NoopPlatformAdapter();
        adapter.speak("halo");
        adapter.setVolume(0.5);
        adapter.adjustVolume(0.1);
        adapter.mute();
        adapter.unmute();
        assertEquals("", adapter.listen());
        assertEquals("", adapter.readLatestMessage());
        assertEquals("", adapter.pickPhoto());
        assertEquals("", adapter.captionPhoto("x.jpg", "halo"));
    }

    @Test
    void messageReadingServiceSkipsUnconfiguredConnectors() {
        MessageReadingService service = new MessageReadingService(
                new NoopPlatformAdapter(),
                List.of(new TelegramConnector("", "https://api.telegram.org")));

        String summary = service.readAndSpeak();

        assertTrue(summary.contains("belum dikonfigurasi"), summary);
    }

    @Test
    void voiceControllerIgnoresSilence() {
        JabrigEngine engine = new JabrigEngine((system, user) -> "balasan",
                new ai.jabrig.core.soul.SoulConfiguration(),
                new ai.jabrig.core.feedback.FeedbackSystem(),
                new ai.jabrig.core.memory.MemoryCache(10, Duration.ofMinutes(5)));
        assertEquals("Tidak ada suara yang terdeteksi.",
                new ai.jabrig.core.service.VoiceController(new NoopPlatformAdapter(), engine)
                        .voiceRoundTrip());
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, String body) throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
