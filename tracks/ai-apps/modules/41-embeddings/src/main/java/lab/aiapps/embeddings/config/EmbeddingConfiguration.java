package lab.aiapps.embeddings.config;

import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import java.util.Objects;
import lab.aiapps.embeddings.adapters.langchain.LangChain4jEmbeddingAdapter;
import lab.aiapps.embeddings.adapters.mock.MockEmbeddingAdapter;
import lab.aiapps.embeddings.adapters.springai.SpringAiEmbeddingAdapter;
import lab.aiapps.embeddings.app.SemanticSearch;
import lab.aiapps.embeddings.port.EmbeddingPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Adapter selection, same property as the LLM module: lab.ai.provider = mock | spring-ai |
 * langchain4j. Mock is the default so tests and local runs need no credentials.
 */
@Configuration
public class EmbeddingConfiguration {

    @Bean
    EmbeddingPort embeddingPort(org.springframework.core.env.Environment env) {
        String provider = env.getProperty("lab.ai.provider", "mock");
        String apiKey = Objects.requireNonNullElse(env.getProperty("lab.ai.api-key"), "unset");
        return switch (provider) {
            case "spring-ai" ->
                    new SpringAiEmbeddingAdapter(
                            new org.springframework.ai.openai.OpenAiEmbeddingModel(
                                    org.springframework.ai.openai.api.OpenAiApi.builder()
                                            .apiKey(apiKey)
                                            .build()));
            case "langchain4j" ->
                    new LangChain4jEmbeddingAdapter(
                            OpenAiEmbeddingModel.builder().apiKey(apiKey).build());
            case "mock" -> new MockEmbeddingAdapter();
            default -> throw new IllegalArgumentException("Unknown lab.ai.provider: " + provider);
        };
    }

    @Bean
    SemanticSearch semanticSearch(EmbeddingPort embeddingPort) {
        return new SemanticSearch(embeddingPort);
    }
}
