package ai.jabrig.core.service;

import ai.jabrig.core.JabrigEngine;
import ai.jabrig.core.platform.PlatformAdapter;

public final class VoiceController {

    private final PlatformAdapter adapter;
    private final JabrigEngine engine;

    public VoiceController(PlatformAdapter adapter, JabrigEngine engine) {
        this.adapter = adapter;
        this.engine = engine;
    }

    public String voiceRoundTrip() {
        String heard = adapter.listen();
        if (heard == null || heard.isBlank()) {
            return "Tidak ada suara yang terdeteksi.";
        }
        String response = engine.respond(heard);
        adapter.speak(response);
        return response;
    }
}
