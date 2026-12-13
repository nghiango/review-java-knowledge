package lab.aiapps.embeddings.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import lab.aiapps.embeddings.adapters.langchain.LangChain4jEmbeddingAdapter;
import lab.aiapps.embeddings.adapters.mock.MockEmbeddingAdapter;
import lab.aiapps.embeddings.adapters.springai.SpringAiEmbeddingAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.mock.env.MockEnvironment;

class EmbeddingConfigurationTest {

    private Environment env(String provider) {
        var env = new MockEnvironment();
        if (provider != null) env.setProperty("lab.ai.provider", provider);
        env.setProperty("lab.ai.api-key", "test-key");
        return env;
    }

    @Test
    void default_provider_is_mock() {
        assertThat(new EmbeddingConfiguration().embeddingPort(env(null)))
                .isInstanceOf(MockEmbeddingAdapter.class);
    }

    @Test
    void spring_ai_adapter_is_selected_by_property() {
        assertThat(new EmbeddingConfiguration().embeddingPort(env("spring-ai")))
                .isInstanceOf(SpringAiEmbeddingAdapter.class);
    }

    @Test
    void langchain4j_adapter_is_selected_by_property() {
        assertThat(new EmbeddingConfiguration().embeddingPort(env("langchain4j")))
                .isInstanceOf(LangChain4jEmbeddingAdapter.class);
    }

    @Test
    void unknown_provider_fails_fast() {
        assertThatThrownBy(() -> new EmbeddingConfiguration().embeddingPort(env("bogus")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bogus");
    }
}
