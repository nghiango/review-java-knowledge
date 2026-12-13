package lab.aiapps.llmintegration.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import lab.aiapps.llmintegration.adapters.langchain.LangChain4jLlmAdapter;
import lab.aiapps.llmintegration.adapters.mock.MockLlmAdapter;
import lab.aiapps.llmintegration.adapters.springai.SpringAiLlmAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;

class LlmConfigurationTest {

    private static Environment env(String provider) {
        var env = mock(Environment.class);
        when(env.getProperty("lab.ai.provider", "mock")).thenReturn(provider);
        when(env.getProperty("lab.ai.api-key")).thenReturn("sk-test-dummy");
        return env;
    }

    @Test
    void mock_is_the_default_provider() {
        var env = mock(Environment.class);
        when(env.getProperty("lab.ai.provider", "mock")).thenReturn("mock");

        assertThat(new LlmConfiguration().llmPort(env)).isInstanceOf(MockLlmAdapter.class);
    }

    @Test
    void spring_ai_adapter_is_selected_by_property() {
        // Construction only — the adapter wraps a real ChatClient but no call is made.
        assertThat(new LlmConfiguration().llmPort(env("spring-ai")))
                .isInstanceOf(SpringAiLlmAdapter.class);
    }

    @Test
    void langchain4j_adapter_is_selected_by_property() {
        assertThat(new LlmConfiguration().llmPort(env("langchain4j")))
                .isInstanceOf(LangChain4jLlmAdapter.class);
    }

    @Test
    void unknown_provider_fails_fast() {
        assertThatThrownBy(() -> new LlmConfiguration().llmPort(env("wat")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lab.ai.provider");
    }
}
