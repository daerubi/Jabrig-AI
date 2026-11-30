package ai.jabrig.core.service;

import ai.jabrig.core.connector.Connector;
import ai.jabrig.core.platform.PlatformAdapter;

import java.util.ArrayList;
import java.util.List;

public final class MessageReadingService {

    private final PlatformAdapter adapter;
    private final List<Connector> connectors;

    public MessageReadingService(PlatformAdapter adapter, List<Connector> connectors) {
        this.adapter = adapter;
        this.connectors = connectors == null ? List.of() : connectors;
    }

    public String readAndSpeak() {
        List<String> parts = new ArrayList<>();
        for (Connector connector : connectors) {
            parts.add(connector.receive().message());
        }
        if (parts.isEmpty()) {
            parts.add("Tidak ada konektor pesan yang dikonfigurasi.");
        }
        String summary = String.join(" | ", parts);
        adapter.speak(summary);
        return summary;
    }
}
