package lab.aiapps.llmintegration.port;

/** What the domain receives back — normalized across providers. */
public record LlmResponse(
        String content, String model, Integer promptTokens, Integer completionTokens) {}
