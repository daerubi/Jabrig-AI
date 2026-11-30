package ai.jabrig.core;

import ai.jabrig.core.feedback.FeedbackKind;
import ai.jabrig.core.feedback.FeedbackMode;
import ai.jabrig.core.feedback.FeedbackSystem;
import ai.jabrig.core.identity.IdentityDetector;
import ai.jabrig.core.identity.IdentityMode;
import ai.jabrig.core.llm.LlmProvider;
import ai.jabrig.core.memory.MemoryCache;
import ai.jabrig.core.persona.PersonaProfile;
import ai.jabrig.core.persona.PersonaRegistry;
import ai.jabrig.core.soul.SoulConfiguration;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CoreBehaviourTest {

    @Test
    void emptyMessageDoesNotCallProvider() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        LlmProvider provider = (system, user) -> {
            calls.incrementAndGet();
            throw new AssertionError("provider must not be called for blank input");
        };
        JabrigEngine engine = new JabrigEngine(provider, new SoulConfiguration(),
                new FeedbackSystem(), new MemoryCache(10, Duration.ofMinutes(5)));

        String reply = engine.respond("   ");

        assertNotNull(reply);
        assertTrue(reply.contains("Ada yang bisa saya bantu"), reply);
        assertEquals(0, calls.get());
    }

    @Test
    void detectsMentorForWorkContext() {
        assertEquals(IdentityMode.MENTOR, IdentityDetector.detect("target karier dan bisnis saya"));
        assertEquals(IdentityMode.SAHABAT, IdentityDetector.detect("lagi sedih"));
    }

    @Test
    void personaRegistryResolvesNewPresets() {
        assertEquals(PersonaProfile.MARK_LVI, PersonaRegistry.byName("MARK_LVI"));
        assertEquals(PersonaProfile.ULTRON, PersonaRegistry.byName("ultron"));
        assertEquals(PersonaProfile.EV, PersonaRegistry.byName("EV"));
        assertEquals(PersonaProfile.WARM, PersonaRegistry.byName("tidak-ada"));
        assertEquals(8, PersonaRegistry.all().size());
    }

    @Test
    void soulDefaultsArePinned() {
        SoulConfiguration soul = new SoulConfiguration();
        assertEquals("Berikut analisis saya: ", soul.getPrefix());
        assertEquals(" — Semangat!", soul.getSuffix());
        assertEquals(0.9, soul.getTone(), 0.0001);
        assertEquals(2, soul.getHumor());
        assertEquals("id", soul.getLanguage());
        assertThrows(IllegalArgumentException.class, () -> soul.setHumor(9));
    }

    @Test
    void feedbackAdjustmentStaysBounded() {
        FeedbackSystem feedback = new FeedbackSystem();
        for (int i = 0; i < 100; i++) {
            feedback.record(FeedbackKind.THUMBS_UP);
        }
        assertTrue(feedback.adjustment() <= 0.2, "adjustment=" + feedback.adjustment());
        for (String emoji : List.of("👍", "👎", "😐", "⚡", "🌸", "😂", "💼")) {
            assertTrue(feedback.hint().contains(emoji), "missing " + emoji);
        }
        assertEquals(FeedbackMode.IMMEDIATE, feedback.mode());
    }

    @Test
    void memoryCacheIsLruAndExpires() throws Exception {
        MemoryCache cache = new MemoryCache(2, Duration.ofMillis(50));
        cache.put("a", "1");
        cache.put("b", "2");
        assertEquals(Optional.of("1"), cache.get("a"));
        cache.put("c", "3");
        assertTrue(cache.get("b").isEmpty());
        Thread.sleep(80);
        assertTrue(cache.get("a").isEmpty());
        assertTrue(cache.get("c").isEmpty());
    }

    @Test
    void enginesWrapsPrefixSuffixAndPersona() throws Exception {
        LlmProvider provider = (system, user) -> "INTI";
        SoulConfiguration soul = new SoulConfiguration();
        FeedbackSystem feedback = new FeedbackSystem();
        feedback.setMode(FeedbackMode.DISABLED);
        JabrigEngine engine = new JabrigEngine(provider, soul, feedback,
                new MemoryCache(10, Duration.ofMinutes(5)));

        String reply = engine.respond("halo", IdentityMode.SAHABAT, PersonaProfile.WARM);

        assertTrue(reply.startsWith("Berikut analisis saya: "), reply);
        assertTrue(reply.contains("INTI"), reply);
        assertTrue(reply.endsWith(" — Semangat!"), reply);
        assertTrue(reply.contains(PersonaProfile.WARM.emoji), reply);
    }
}
