package lab.aiapps.llmintegration.adapters.langchain;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import java.util.ArrayList;
import java.util.Objects;
import lab.aiapps.llmintegration.port.LlmPort;
import lab.aiapps.llmintegration.port.LlmRequest;
import lab.aiapps.llmintegration.port.LlmResponse;

/** LangChain4j adapter: wraps {@link ChatModel} and normalizes the reply into the domain model. */
public final class LangChain4jLlmAdapter implements LlmPort {
    private final ChatModel chatModel;

    public LangChain4jLlmAdapter(ChatModel chatModel) {
        this.chatModel = Objects.requireNonNull(chatModel);
    }

    @Override
    public LlmResponse chat(LlmRequest request) {
        var messages = new ArrayList<dev.langchain4j.data.message.ChatMessage>(2);
        if (request.systemPrompt() != null) {
            messages.add(SystemMessage.from(request.systemPrompt()));
        }
        messages.add(UserMessage.from(request.userMessage()));

        var response = chatModel.chat(ChatRequest.builder().messages(messages).build());
        var usage = response.tokenUsage();
        return new LlmResponse(
                response.aiMessage().text(),
                response.modelName(),
                usage != null ? usage.inputTokenCount() : null,
                usage != null ? usage.outputTokenCount() : null);
    }
}
