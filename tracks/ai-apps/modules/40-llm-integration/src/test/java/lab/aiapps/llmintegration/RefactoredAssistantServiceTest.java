package lab.aiapps.llmintegration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import lab.aiapps.llmintegration.adapters.mock.MockLlmAdapter;
import lab.aiapps.llmintegration.naive.RefactoredAssistantService;
import lab.aiapps.llmintegration.port.LlmOptions;
import org.junit.jupiter.api.Test;

/** The correct counterpart to the naive-chat-client broken example. */
class RefactoredAssistantServiceTest {

    @Test
    void answer_uses_shared_system_prompt_and_port() {
        var llm = new MockLlmAdapter(Map.of());
        var service = new RefactoredAssistantService(llm);

        service.answer("what's a record?", LlmOptions.defaults());

        assertThat(llm.calls().get(0).systemPrompt())
                .isEqualTo(
                        "You are a support assistant. Respond concisely and use plain language.");
    }

    @Test
    void chat_retries_once_then_succeeds() {
        // First call fails; the service retries once — bounded, not while(true).
        var llm = new MockLlmAdapter(Map.of());
        var flaky =
                new lab.aiapps.llmintegration.port.LlmPort() {
                    private boolean failed = false;

                    @Override
                    public lab.aiapps.llmintegration.port.LlmResponse chat(
                            lab.aiapps.llmintegration.port.LlmRequest request) {
                        if (!failed) {
                            failed = true;
                            throw new RuntimeException("429");
                        }
                        return llm.chat(request);
                    }
                };
        var service = new RefactoredAssistantService(flaky);

        String out = service.answer("hi", LlmOptions.defaults());

        assertThat(out).startsWith("mock:");
        assertThat(llm.calls()).hasSize(1); // only the successful retry reached the mock
    }
}
