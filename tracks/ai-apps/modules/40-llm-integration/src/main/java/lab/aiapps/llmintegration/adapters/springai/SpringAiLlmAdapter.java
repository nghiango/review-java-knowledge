package lab.aiapps.llmintegration.adapters.springai;

import java.util.Objects;
import lab.aiapps.llmintegration.port.LlmPort;
import lab.aiapps.llmintegration.port.LlmRequest;
import lab.aiapps.llmintegration.port.LlmResponse;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;

/** Spring AI adapter: wraps {@link ChatClient} and normalizes the reply into the domain model. */
public final class SpringAiLlmAdapter implements LlmPort {
    private final ChatClient chatClient;

    public SpringAiLlmAdapter(ChatClient chatClient) {
        this.chatClient = Objects.requireNonNull(chatClient);
    }

    @Override
    public LlmResponse chat(LlmRequest request) {
        var spec = chatClient.prompt();
        if (request.systemPrompt() != null) {
            spec = spec.system(request.systemPrompt());
        }
        var builder = OpenAiChatOptions.builder();
        if (request.options().maxTokens() != null) builder.maxTokens(request.options().maxTokens());
        if (request.options().temperature() != null)
            builder.temperature(request.options().temperature());
        spec = spec.options(builder.build());

        var response = spec.user(request.userMessage()).call().chatResponse();
        var usage = response.getMetadata().getUsage();
        return new LlmResponse(
                response.getResult().getOutput().getText(),
                response.getMetadata().getModel(),
                usage != null ? usage.getPromptTokens() : null,
                usage != null ? usage.getCompletionTokens() : null);
    }
}
