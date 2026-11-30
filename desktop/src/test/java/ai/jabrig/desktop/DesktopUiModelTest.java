package ai.jabrig.desktop;

import ai.jabrig.core.JabrigEngine;
import ai.jabrig.core.feedback.FeedbackSystem;
import ai.jabrig.core.memory.MemoryCache;
import ai.jabrig.core.persona.PersonaProfile;
import ai.jabrig.core.platform.NoopPlatformAdapter;
import ai.jabrig.core.soul.SoulConfiguration;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DesktopUiModelTest {

    private static JabrigEngine engine() {
        return new JabrigEngine((system, user) -> "OK", new SoulConfiguration(),
                new FeedbackSystem(), new MemoryCache(10, Duration.ofMinutes(5)));
    }

    @Test
    void submitUsesEngine() {
        DesktopUiModel model = new DesktopUiModel(engine(), new NoopPlatformAdapter(), List.of());
        assertTrue(model.submit("halo").contains("OK"));
        assertTrue(model.lastResponse().contains("OK"));
    }

    @Test
    void setPersonaAndSubmitResolvesUltron() {
        JabrigEngine engine = engine();
        DesktopUiModel model = new DesktopUiModel(engine, new NoopPlatformAdapter(), List.of());
        model.setPersonaAndSubmit("halo", "ultron");
        assertEquals(PersonaProfile.ULTRON, engine.persona());
    }

    @Test
    void setModeAndSubmitUnknownModeFallsBackToSahabat() {
        DesktopUiModel model = new DesktopUiModel(engine(), new NoopPlatformAdapter(), List.of());
        String reply = model.setModeAndSubmit("halo", "nonsense");
        assertNotNull(reply);
        assertFalse(reply.isBlank());
    }

    @Test
    void volumeActionsAreReadable() {
        DesktopUiModel model = new DesktopUiModel(engine(), new NoopPlatformAdapter(), List.of());
        assertTrue(model.volume("naik").contains("volume"));
        assertTrue(model.volume("mute").contains("volume"));
        assertTrue(model.volume("bogus").contains("tidak dikenali"));
    }
}
