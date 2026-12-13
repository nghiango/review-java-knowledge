package lab.aiapps.llmintegration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import lab.aiapps.llmintegration.adapters.mock.MockLlmAdapter;
import lab.aiapps.llmintegration.app.AssistantService;
import org.junit.jupiter.api.Test;

class AssistantServiceTest {

    @Test
    void answer_returns_adapter_content() {
        var llm = new MockLlmAdapter(Map.of("What is DI?", "Injection of collaborators."));
        var service = new AssistantService(llm);

        assertThat(service.answer("What is DI?")).isEqualTo("Injection of collaborators.");
    }

    @Test
    void service_passes_its_system_prompt_to_the_port() {
        var llm = new MockLlmAdapter(Map.of());
        var service = new AssistantService(llm);

        service.answer("anything");

        assertThat(llm.calls()).hasSize(1);
        assertThat(llm.calls().get(0).systemPrompt()).contains("backend-engineering assistant");
    }
}
