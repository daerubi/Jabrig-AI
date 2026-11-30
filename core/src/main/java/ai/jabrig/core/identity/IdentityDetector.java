package ai.jabrig.core.identity;

import java.util.List;
import java.util.Locale;

public final class IdentityDetector {

    private static final List<ModeKeywords> RULES = List.of(
            new ModeKeywords(IdentityMode.SAHABAT,
                    List.of("curhat", "sedih", "masalah pribadi", "galau", "kesedihan")),
            new ModeKeywords(IdentityMode.MENTOR,
                    List.of("pekerjaan", "target", "bisnis", "karier", "kerja", "deadline")),
            new ModeKeywords(IdentityMode.TUTOR,
                    List.of("belajar", "latihan", "pelajaran", "bahasa")),
            new ModeKeywords(IdentityMode.DEBAT,
                    List.of("opini", "debat", "argumen", "analisis", "ide")),
            new ModeKeywords(IdentityMode.FIKSI,
                    List.of("cerita", "imajinasi", "roleplay", "fiksi")));

    private IdentityDetector() {
    }

    public static IdentityMode detect(String message) {
        if (message == null || message.isBlank()) {
            return IdentityMode.SAHABAT;
        }
        String lower = message.toLowerCase(Locale.ROOT);
        for (ModeKeywords rule : RULES) {
            for (String keyword : rule.keywords) {
                if (lower.contains(keyword)) {
                    return rule.mode;
                }
            }
        }
        return IdentityMode.SAHABAT;
    }

    private record ModeKeywords(IdentityMode mode, List<String> keywords) {
    }
}
