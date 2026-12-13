package lab.aiapps.llmintegration.config;

import dev.langchain4j.model.openai.OpenAiChatModel;
import java.util.Objects;
import lab.aiapps.llmintegration.adapters.langchain.LangChain4jLlmAdapter;
import lab.aiapps.llmintegration.adapters.mock.MockLlmAdapter;
import lab.aiapps.llmintegration.adapters.springai.SpringAiLlmAdapter;
import lab.aiapps.llmintegration.app.AssistantService;
import lab.aiapps.llmintegration.port.LlmPort;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Adapter selection. The domain depends on {@link LlmPort}; which SDK satisfies it is a property
 * decision, not a code decision: lab.ai.provider = mock | spring-ai | langchain4j.
 */
@Configuration
public class LlmConfiguration {

    @Bean
    LlmPort llmPort(org.springframework.core.env.Environment env) {
        String provider = env.getProperty("lab.ai.provider", "mock");
        String apiKey = Objects.requireNonNullElse(env.getProperty("lab.ai.api-key"), "unset");
        return switch (provider) {
            case "spring-ai" ->
                    new SpringAiLlmAdapter(
                            ChatClient.create(
                                    org.springframework.ai.openai.OpenAiChatModel.builder()
                                            .openAiApi(
                                                    org.springframework.ai.openai.api.OpenAiApi
                                                            .builder()
                                                            .apiKey(apiKey)
                                                            .build())
                                            .build()));
            case "langchain4j" ->
                    new LangChain4jLlmAdapter(OpenAiChatModel.builder().apiKey(apiKey).build());
            case "mock" -> new MockLlmAdapter(java.util.Map.of());
            default -> throw new IllegalArgumentException("Unknown lab.ai.provider: " + provider);
        };
    }

    @Bean
    AssistantService assistantService(LlmPort llmPort) {
        return new AssistantService(llmPort);
    }
}
