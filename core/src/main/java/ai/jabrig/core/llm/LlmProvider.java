package ai.jabrig.core.llm;

@FunctionalInterface
public interface LlmProvider {
    String complete(String systemPrompt, String userMessage) throws LlmException;
}
