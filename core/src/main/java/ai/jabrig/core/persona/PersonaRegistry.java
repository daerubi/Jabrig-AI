package ai.jabrig.core.persona;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class PersonaRegistry {

    private PersonaRegistry() {
    }

    public static List<PersonaProfile> all() {
        return Arrays.asList(PersonaProfile.values());
    }

    public static PersonaProfile byName(String name) {
        if (name == null || name.isBlank()) {
            return PersonaProfile.WARM;
        }
        String key = name.toLowerCase(Locale.ROOT).replaceAll("[\\s_\\-]", "");
        return switch (key) {
            case "warm", "hangat", "hangatramah" -> PersonaProfile.WARM;
            case "professional", "profesional" -> PersonaProfile.PROFESSIONAL;
            case "creative", "kreatif" -> PersonaProfile.CREATIVE;
            case "calm", "tenang" -> PersonaProfile.CALM;
            case "smart", "cerdas" -> PersonaProfile.SMART;
            case "marklvi", "lvi" -> PersonaProfile.MARK_LVI;
            case "ultron" -> PersonaProfile.ULTRON;
            case "ev" -> PersonaProfile.EV;
            default -> PersonaProfile.WARM;
        };
    }
}
