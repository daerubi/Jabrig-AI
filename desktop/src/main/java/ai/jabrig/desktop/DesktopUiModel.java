package ai.jabrig.desktop;

import ai.jabrig.core.JabrigEngine;
import ai.jabrig.core.connector.Connector;
import ai.jabrig.core.feedback.FeedbackKind;
import ai.jabrig.core.identity.IdentityMode;
import ai.jabrig.core.persona.PersonaRegistry;
import ai.jabrig.core.platform.PlatformAdapter;
import ai.jabrig.core.service.MessageReadingService;
import ai.jabrig.core.service.PhotoCaptionService;
import ai.jabrig.core.service.VoiceController;

import java.util.List;
import java.util.Locale;

public final class DesktopUiModel {

    private final JabrigEngine engine;
    private final PlatformAdapter adapter;
    private final List<Connector> connectors;
    private String lastResponse = "";

    public DesktopUiModel(JabrigEngine engine, PlatformAdapter adapter, List<Connector> connectors) {
        this.engine = engine;
        this.adapter = adapter;
        this.connectors = connectors == null ? List.of() : connectors;
    }

    public String submit(String text) {
        lastResponse = engine.respond(text);
        return lastResponse;
    }

    public String setModeAndSubmit(String text, String modeName) {
        IdentityMode mode;
        try {
            mode = IdentityMode.valueOf(modeName.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            mode = IdentityMode.SAHABAT;
        }
        lastResponse = engine.respond(text, mode, engine.persona());
        return lastResponse;
    }

    public String setPersonaAndSubmit(String text, String personaName) {
        engine.setPersona(PersonaRegistry.byName(personaName));
        return submit(text);
    }

    public void speakLast() {
        adapter.speak(lastResponse);
    }

    public String listenAndSubmit() {
        lastResponse = new VoiceController(adapter, engine).voiceRoundTrip();
        return lastResponse;
    }

    public String readMessages() {
        return new MessageReadingService(adapter, connectors).readAndSpeak();
    }

    public String volume(String action) {
        if (action == null || action.isBlank()) {
            return "Perintah volume tidak dikenali: (kosong)";
        }
        String key = action.trim().toLowerCase(Locale.ROOT);
        switch (key) {
            case "naik" -> {
                adapter.adjustVolume(0.1);
                return "volume dinaikkan 10%";
            }
            case "turun" -> {
                adapter.adjustVolume(-0.1);
                return "volume diturunkan 10%";
            }
            case "mute" -> {
                adapter.mute();
                return "volume dimatikan";
            }
            case "unmute" -> {
                adapter.unmute();
                return "volume dipulihkan";
            }
            default -> {
                try {
                    int percent = Integer.parseInt(key);
                    if (percent < 0 || percent > 100) {
                        return "Perintah volume tidak dikenali: " + action;
                    }
                    adapter.setVolume(percent / 100.0);
                    return "volume diatur ke " + percent + "%";
                } catch (NumberFormatException e) {
                    return "Perintah volume tidak dikenali: " + action;
                }
            }
        }
    }

    public String photo(String path, String caption) {
        return new PhotoCaptionService(adapter, engine).caption(path, caption);
    }

    public String connector(String id, String target, String text) {
        for (Connector connector : connectors) {
            if (connector.id().equalsIgnoreCase(id)) {
                return connector.send(target, text, List.of()).message();
            }
        }
        return "Konektor tidak ditemukan: " + id;
    }

    public void feedback(FeedbackKind kind) {
        engine.feedback().record(kind);
    }

    public String lastResponse() {
        return lastResponse;
    }
}
