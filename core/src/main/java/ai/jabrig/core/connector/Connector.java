package ai.jabrig.core.connector;

import java.util.List;

public interface Connector {
    String id();

    boolean isConfigured();

    ConnectorResult send(String target, String text, List<String> photoPaths);

    ConnectorResult receive();
}
