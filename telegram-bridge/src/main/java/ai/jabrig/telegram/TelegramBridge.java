package ai.jabrig.telegram;

import ai.jabrig.core.JabrigEngine;
import ai.jabrig.core.connector.Connector;
import ai.jabrig.core.connector.EmailConnector;
import ai.jabrig.core.connector.TelegramConnector;
import ai.jabrig.core.connector.WhatsAppConnector;
import ai.jabrig.core.feedback.FeedbackSystem;
import ai.jabrig.core.llm.NineRouterProvider;
import ai.jabrig.core.memory.MemoryCache;
import ai.jabrig.core.platform.PlatformAdapter;
import ai.jabrig.core.soul.SoulConfiguration;
import ai.jabrig.platform.JvmPlatformAdapter;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class TelegramBridge {

    private TelegramBridge() {
    }

    public static void main(String[] args) {
        String token = System.getenv("JABRIG_TELEGRAM_TOKEN");
        if (token == null || token.isBlank()) {
            System.err.println("JABRIG_TELEGRAM_TOKEN belum diset. Set token bot Telegram terlebih dahulu.");
            System.exit(1);
            return;
        }
        String cleanToken = token.trim();

        String rawChats = System.getenv("JABRIG_ALLOWED_CHATS");
        if (rawChats == null || rawChats.isBlank()) {
            rawChats = "7690370088";
        }
        Set<Long> allowedChats = parseChats(rawChats);
        if (allowedChats.isEmpty()) {
            System.err.println("JABRIG_ALLOWED_CHATS tidak berisi ID chat yang valid.");
            System.exit(1);
            return;
        }

        JabrigEngine engine = new JabrigEngine(
                NineRouterProvider.fromEnvironment(),
                new SoulConfiguration(), new FeedbackSystem(),
                new MemoryCache(500, Duration.ofHours(1)));
        PlatformAdapter platform = new JvmPlatformAdapter();
        List<Connector> connectors = List.of(
                new TelegramConnector(cleanToken, null),
                EmailConnector.fromEnvironment(),
                WhatsAppConnector.fromEnvironment());
        TelegramApi api = new TelegramApi(null, cleanToken);
        BridgeCommandHandler handler = new BridgeCommandHandler(
                engine, platform, connectors, allowedChats, api);

        System.out.println("Jabrig AI Telegram bridge aktif. chat diizinkan: " + allowedChats.size());
        long offset = 0L;
        while (!Thread.currentThread().isInterrupted()) {
            try {
                List<Update> updates = api.getUpdates(offset);
                if (updates.isEmpty()) {
                    sleep();
                    continue;
                }
                for (Update update : updates) {
                    offset = Math.max(offset, update.updateId() + 1);
                    String reply = handler.handle(update);
                    if (reply.isEmpty()) {
                        continue;
                    }
                    api.sendMessage(update.chatId(), reply);
                    System.out.println("[" + Instant.now() + "] balasan ke " + update.chatId()
                            + " (" + reply.length() + " karakter)");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException e) {
                System.err.println("Bridge error: " + e.getMessage());
                try {
                    sleep();
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    static Set<Long> parseChats(String raw) {
        Set<Long> chats = new HashSet<>();
        if (raw == null) {
            return chats;
        }
        for (String part : raw.split(",")) {
            try {
                chats.add(Long.parseLong(part.trim()));
            } catch (NumberFormatException ignored) {
                // skip malformed entries instead of failing the whole bridge
            }
        }
        return Set.copyOf(chats);
    }

    private static void sleep() throws InterruptedException {
        Thread.sleep(500);
    }
}
