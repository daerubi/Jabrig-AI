package ai.jabrig.core.service;

import ai.jabrig.core.JabrigEngine;
import ai.jabrig.core.platform.PlatformAdapter;

public final class PhotoCaptionService {

    private final PlatformAdapter adapter;
    private final JabrigEngine engine;

    public PhotoCaptionService(PlatformAdapter adapter, JabrigEngine engine) {
        this.adapter = adapter;
        this.engine = engine;
    }

    public String caption(String path, String prompt) {
        if (path == null || path.isBlank()) {
            return "Belum ada foto yang dipilih.";
        }
        String result = engine.respond((prompt == null || prompt.isBlank() ? "Jelaskan foto ini" : prompt)
                + " (foto: " + path + ")");
        return adapter.captionPhoto(path, result);
    }
}
