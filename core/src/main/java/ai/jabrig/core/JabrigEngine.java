package ai.jabrig.core;

import ai.jabrig.core.feedback.FeedbackSystem;
import ai.jabrig.core.identity.IdentityDetector;
import ai.jabrig.core.identity.IdentityMode;
import ai.jabrig.core.llm.LlmException;
import ai.jabrig.core.llm.LlmProvider;
import ai.jabrig.core.llm.TemplateFallbackProvider;
import ai.jabrig.core.memory.MemoryCache;
import ai.jabrig.core.persona.PersonaProfile;
import ai.jabrig.core.soul.SoulConfiguration;

public final class JabrigEngine {

    private final LlmProvider provider;
    private final SoulConfiguration soul;
    private final FeedbackSystem feedback;
    private final MemoryCache memory;
    private PersonaProfile persona = PersonaProfile.WARM;
    private IdentityMode mode = IdentityMode.SAHABAT;

    public JabrigEngine(LlmProvider provider, SoulConfiguration soul,
                        FeedbackSystem feedback, MemoryCache memory) {
        this.provider = provider;
        this.soul = soul == null ? new SoulConfiguration() : soul;
        this.feedback = feedback == null ? new FeedbackSystem() : feedback;
        this.memory = memory == null ? new MemoryCache(500, java.time.Duration.ofHours(1)) : memory;
    }

    public String respond(String userMessage) {
        return respond(userMessage, IdentityDetector.detect(userMessage), persona);
    }

    public void setMode(IdentityMode mode) {
        this.mode = mode == null ? IdentityMode.SAHABAT : mode;
    }

    public IdentityMode lastMode() {
        return mode;
    }

    public String respond(String userMessage, IdentityMode mode, PersonaProfile personaOverride) {
        if (userMessage == null || userMessage.isBlank()) {
            return "Ada yang bisa saya bantu hari ini?";
        }
        PersonaProfile active = personaOverride == null ? persona : personaOverride;
        this.persona = active;
        IdentityMode activeMode = mode == null ? IdentityMode.SAHABAT : mode;
        this.mode = activeMode;
        String systemPrompt = buildSystemPrompt(activeMode, active);

        String coreText;
        try {
            coreText = provider.complete(systemPrompt, userMessage);
        } catch (LlmException | RuntimeException e) {
            coreText = new TemplateFallbackProvider().complete(systemPrompt, userMessage);
        }
        if (coreText == null || coreText.isBlank()) {
            coreText = new TemplateFallbackProvider().complete(systemPrompt, userMessage);
        }

        String emoji = soul.isUseEmoji() ? active.emoji + " " : "";
        String hint = feedback.hint();
        String result = soul.getPrefix() + emoji + coreText
                + (hint.isEmpty() ? "" : " " + hint) + soul.getSuffix();
        memory.put(userMessage, result);
        return result;
    }

    public void setPersona(PersonaProfile persona) {
        this.persona = persona == null ? PersonaProfile.WARM : persona;
    }

    public PersonaProfile persona() {
        return persona;
    }

    public SoulConfiguration soul() {
        return soul;
    }

    public FeedbackSystem feedback() {
        return feedback;
    }

    public MemoryCache memory() {
        return memory;
    }

    public LlmProvider provider() {
        return provider;
    }

    private String buildSystemPrompt(IdentityMode mode, PersonaProfile active) {
        return String.join("\n",
                "Kamu adalah Jabrig AI, asisten berbahasa Indonesia.",
                mode.instruction,
                active.styleInstruction(),
                "Humor: " + soul.getHumor() + "/3",
                "Tone: " + soul.getTone(),
                "Gaya pesan: " + soul.getMessageStyle().name(),
                "Bahasa: " + soul.getLanguage(),
                "Emoji: " + soul.isUseEmoji(),
                "Empati: " + soul.isEmpathy(),
                "Gunakan kata aku-kamu: " + soul.isInformalPronouns(),
                "Tone formal: " + soul.isFormalTone());
    }
}
