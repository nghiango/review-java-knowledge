package lab.aiapps.llmintegration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import lab.aiapps.llmintegration.adapters.mock.MockLlmAdapter;
import lab.aiapps.llmintegration.port.LlmRequest;
import org.junit.jupiter.api.Test;

class MockLlmAdapterTest {

    @Test
    void canned_reply_is_returned_for_matching_message() {
        var adapter = new MockLlmAdapter(Map.of("hello", "world"));

        var response = adapter.chat(LlmRequest.of("hello"));

        assertThat(response.content()).isEqualTo("world");
        assertThat(response.model()).isEqualTo("mock-model");
    }

    @Test
    void scripted_replies_are_served_in_order() {
        var adapter = MockLlmAdapter.scripted("first", "second");

        assertThat(adapter.chat(LlmRequest.of("a")).content()).isEqualTo("first");
        assertThat(adapter.chat(LlmRequest.of("b")).content()).isEqualTo("second");
        assertThat(adapter.chat(LlmRequest.of("c")).content()).isEqualTo("mock: c");
    }

    @Test
    void every_request_is_recorded_for_assertions() {
        var adapter = new MockLlmAdapter(Map.of());

        adapter.chat(new LlmRequest("sys", "q1", null));
        adapter.chat(LlmRequest.of("q2"));

        assertThat(adapter.calls()).hasSize(2);
        assertThat(adapter.calls().get(0).systemPrompt()).isEqualTo("sys");
        assertThat(adapter.calls().get(0).userMessage()).isEqualTo("q1");
    }
}
