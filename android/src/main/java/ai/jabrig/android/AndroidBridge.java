package ai.jabrig.android;

import ai.jabrig.core.JabrigEngine;
import ai.jabrig.core.connector.Connector;
import ai.jabrig.core.feedback.FeedbackKind;
import ai.jabrig.core.identity.IdentityMode;
import ai.jabrig.core.persona.PersonaRegistry;
import ai.jabrig.core.service.MessageReadingService;
import ai.jabrig.core.service.PhotoCaptionService;
import ai.jabrig.core.service.VoiceController;

import java.util.List;
import java.util.Locale;

final class AndroidBridge {

    private final JabrigEngine engine;
    private final AndroidPlatformAdapter adapter;
    private final List<Connector> connectors;

    AndroidBridge(JabrigEngine engine, AndroidPlatformAdapter adapter, List<Connector> connectors) {
        this.engine = engine;
        this.adapter = adapter;
        this.connectors = connectors;
    }

    String submit(String text) {
        return engine.respond(text);
    }

    String submitWith(String text, String modeName, String personaName) {
        engine.setPersona(PersonaRegistry.byName(personaName));
        IdentityMode mode;
        try {
            mode = IdentityMode.valueOf(modeName.toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            mode = IdentityMode.SAHABAT;
        }
        return engine.respond(text, mode, engine.persona());
    }

    String listenAndSubmit() {
        return new VoiceController(adapter, engine).voiceRoundTrip();
    }

    String readMessages() {
        return new MessageReadingService(adapter, connectors).readAndSpeak();
    }

    String volume(String action) {
        if (action == null) {
            return "Perintah volume tidak dikenali";
        }
        switch (action.toLowerCase(Locale.ROOT)) {
            case "naik" -> adapter.adjustVolume(0.1);
            case "turun" -> adapter.adjustVolume(-0.1);
            case "mute" -> adapter.mute();
            case "unmute" -> adapter.unmute();
            default -> {
                return "Perintah volume tidak dikenali: " + action;
            }
        }
        return "volume " + action;
    }

    void feedback(FeedbackKind kind) {
        engine.feedback().record(kind);
    }

    String photo(String caption) {
        return new PhotoCaptionService(adapter, engine).caption(adapter.pickPhoto(), caption);
    }

    String connectorText(String id, String target, String text) {
        for (Connector connector : connectors) {
            if (connector.id().equalsIgnoreCase(id)) {
                return connector.send(target, text, List.of()).message();
            }
        }
        return "Konektor tidak ditemukan: " + id;
    }
}
