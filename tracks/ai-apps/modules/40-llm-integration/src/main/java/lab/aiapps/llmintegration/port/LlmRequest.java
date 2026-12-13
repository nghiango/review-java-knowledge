package lab.aiapps.llmintegration.port;

import java.util.Objects;

/** What the domain asks the model to do — provider-agnostic. */
public record LlmRequest(String systemPrompt, String userMessage, LlmOptions options) {
    public LlmRequest {
        Objects.requireNonNull(userMessage, "userMessage is required");
        if (options == null) options = LlmOptions.defaults();
    }

    public static LlmRequest of(String userMessage) {
        return new LlmRequest(null, userMessage, LlmOptions.defaults());
    }
}
