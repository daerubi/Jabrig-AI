package ai.jabrig.core.memory;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class MemoryCache {

    private final int maxEntries;
    private final Duration ttl;
    private final Map<String, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);

    public MemoryCache(int maxEntries, Duration ttl) {
        this.maxEntries = Math.max(1, maxEntries);
        this.ttl = ttl == null ? Duration.ZERO : ttl;
    }

    public synchronized void put(String key, String value) {
        if (key == null || value == null) {
            return;
        }
        prune();
        entries.put(key, new Entry(value, Instant.now()));
        while (entries.size() > maxEntries) {
            String eldest = entries.keySet().iterator().next();
            entries.remove(eldest);
        }
    }

    public synchronized Optional<String> get(String key) {
        if (key == null) {
            return Optional.empty();
        }
        Entry entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (Instant.now().isAfter(entry.createdAt.plus(ttl))) {
            entries.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry.value);
    }

    public synchronized int size() {
        prune();
        return entries.size();
    }

    public synchronized void clear() {
        entries.clear();
    }

    private void prune() {
        Instant now = Instant.now();
        entries.entrySet().removeIf(e -> now.isAfter(e.getValue().createdAt.plus(ttl)));
    }

    private record Entry(String value, Instant createdAt) {
    }
}
