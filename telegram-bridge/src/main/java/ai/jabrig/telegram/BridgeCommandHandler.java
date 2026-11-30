package ai.jabrig.telegram;

import ai.jabrig.core.JabrigEngine;
import ai.jabrig.core.connector.Connector;
import ai.jabrig.core.feedback.FeedbackKind;
import ai.jabrig.core.identity.IdentityMode;
import ai.jabrig.core.llm.LlmProvider;
import ai.jabrig.core.llm.NineRouterProvider;
import ai.jabrig.core.platform.PlatformAdapter;
import ai.jabrig.core.persona.PersonaProfile;
import ai.jabrig.core.persona.PersonaRegistry;

import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class BridgeCommandHandler {

    private static final String HELP = "Jabrig AI — perintah:\n"
            + "/start — sapaan ini\n"
            + "/mode <nama> — SAHABAT | MENTOR | TUTOR | DEBAT | FIKSI\n"
            + "/persona <nama> — warm | professional | creative | calm | smart | mark_lvi | ultron | ev\n"
            + "/feedback <kind> — up | down | neutral | energy | flow | laugh | business\n"
            + "/status — kondisi mode, persona, dan LLM\n"
            + "/reset — hapus memori percakapan\n"
            + "/volume <naik|turun|mute|unmute|0-100>\n"
            + "/email <target> <teks> — kirim email\n"
            + "/wa <target> <teks> — kirim WhatsApp\n"
            + "Selain itu, kirim teks biasa atau foto untuk dibalas Jabrig AI.";

    private final JabrigEngine engine;
    private final PlatformAdapter platform;
    private final List<Connector> connectors;
    private final Set<Long> allowedChats;
    private final TelegramApi api;

    public BridgeCommandHandler(JabrigEngine engine, PlatformAdapter platform,
                                List<Connector> connectors, Set<Long> allowedChats,
                                TelegramApi api) {
        this.engine = engine;
        this.platform = platform == null
                ? new ai.jabrig.core.platform.NoopPlatformAdapter() : platform;
        this.connectors = connectors == null ? List.of() : connectors;
        this.allowedChats = allowedChats == null ? Set.of() : allowedChats;
        this.api = api;
    }

    public String handle(Update update) {
        if (update == null || !allowedChats.contains(update.chatId())) {
            return "";
        }
        boolean hasPhoto = update.photoPath() != null && !update.photoPath().isBlank();
        String raw = update.text() == null ? "" : update.text().trim();
        if (raw.isEmpty() && !hasPhoto) {
            return "";
        }

        if (hasPhoto) {
            String prompt = raw.isEmpty() ? "Jelaskan foto ini" : raw;
            String caption = engine.respond(prompt + " (foto: " + update.photoPath() + ")");
            if (api != null) {
                api.sendPhoto(update.chatId(), update.photoPath(), caption);
            }
            return caption;
        }

        if (!raw.startsWith("/")) {
            return engine.respond(raw);
        }

        String[] parts = raw.split("\\s+", 3);
        String command = parts[0].toLowerCase(Locale.ROOT);
        String argument = parts.length > 1 ? parts[1] : "";
        String remainder = parts.length > 2 ? parts[2] : "";

        return switch (command) {
            case "/start" -> HELP;
            case "/status" -> status();
            case "/mode" -> mode(argument);
            case "/persona" -> persona(argument);
            case "/feedback" -> feedback(argument);
            case "/reset" -> {
                engine.memory().clear();
                yield "Memori percakapan sudah dihapus.";
            }
            case "/volume" -> volume(argument);
            case "/email" -> sendConnector("email", argument, remainder);
            case "/wa" -> sendConnector("whatsapp", argument, remainder);
            default -> "Perintah tidak dikenali: " + parts[0] + "\n" + HELP;
        };
    }

    private String status() {
        String llm = "template fallback";
        LlmProvider provider = engine.provider();
        if (provider instanceof NineRouterProvider nineRouter) {
            llm = nineRouter.name();
        } else if (provider != null) {
            llm = provider.getClass().getSimpleName();
        }
        return "Jabrig AI — mode: " + engineModeName() + " — persona: " + engine.persona().name()
                + " — LLM: " + llm;
    }

    private String engineModeName() {
        return engine.lastMode() == null ? "SAHABAT" : engine.lastMode().name();
    }

    private String mode(String name) {
        IdentityMode mode;
        try {
            mode = IdentityMode.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            mode = IdentityMode.SAHABAT;
        }
        engine.setMode(mode);
        return "Mode diubah ke " + mode.name() + ".";
    }

    private String persona(String name) {
        PersonaProfile persona = PersonaRegistry.byName(name);
        engine.setPersona(persona);
        return "Persona diubah ke " + persona.label + " (" + persona.name() + ").";
    }

    private String feedback(String name) {
        FeedbackKind kind;
        try {
            kind = FeedbackKind.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            return "Jenis feedback tidak dikenali: " + name
                    + ". Pilih: up | down | neutral | energy | flow | laugh | business.";
        }
        engine.feedback().record(kind);
        return "Feedback " + kind.emoji + " tercatat.";
    }

    private String volume(String action) {
        if (action == null || action.isBlank()) {
            return "Perintah volume tidak dikenali: (kosong)";
        }
        String key = action.trim().toLowerCase(Locale.ROOT);
        switch (key) {
            case "naik" -> platform.adjustVolume(0.1);
            case "turun" -> platform.adjustVolume(-0.1);
            case "mute" -> platform.mute();
            case "unmute" -> platform.unmute();
            default -> {
                try {
                    int percent = Integer.parseInt(key);
                    if (percent < 0 || percent > 100) {
                        return "Perintah volume tidak dikenali: " + action;
                    }
                    platform.setVolume(percent / 100.0);
                } catch (NumberFormatException e) {
                    return "Perintah volume tidak dikenali: " + action;
                }
            }
        }
        return "Volume: " + key + ".";
    }

    private String sendConnector(String id, String target, String text) {
        if (target.isBlank() || text.isBlank()) {
            return "Format: /" + (id.equals("email") ? "email" : "wa")
                    + " <target> <teks>";
        }
        for (Connector connector : connectors) {
            if (connector.id().equalsIgnoreCase(id)) {
                return connector.send(target, text, List.of()).message();
            }
        }
        return "Konektor tidak ditemukan: " + id;
    }
}
