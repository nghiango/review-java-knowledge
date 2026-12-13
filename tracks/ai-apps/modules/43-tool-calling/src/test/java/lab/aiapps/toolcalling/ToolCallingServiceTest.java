package lab.aiapps.toolcalling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import lab.aiapps.llmintegration.adapters.mock.MockLlmAdapter;
import lab.aiapps.toolcalling.app.Tool;
import lab.aiapps.toolcalling.app.ToolCallingService;
import org.junit.jupiter.api.Test;

class ToolCallingServiceTest {

    private final AtomicReference<String> seenCity = new AtomicReference<>();
    private final Tool weather =
            new Tool(
                    "get_weather",
                    "Get current weather for a city. Args: {city: string}",
                    args -> {
                        seenCity.set(args.get("city").asText());
                        return "sunny, 22C";
                    });

    @Test
    void run_executes_tool_then_returns_final_answer() {
        var llm =
                MockLlmAdapter.scripted(
                        "{\"tool\": \"get_weather\", \"args\": {\"city\": \"SF\"}}",
                        "It's sunny and 22C in SF.");
        var service = new ToolCallingService(llm, List.of(weather), 4);
        var trace = new StringBuilder();

        String answer = service.run("What's the weather in SF?", trace);

        assertThat(seenCity.get()).isEqualTo("SF");
        assertThat(answer).isEqualTo("It's sunny and 22C in SF.");
        assertThat(trace.toString()).contains("get_weather").contains("sunny, 22C");
        // The tool result was fed back into the next request.
        assertThat(llm.calls().get(1).userMessage()).contains("sunny, 22C");
        // The system prompt advertised the tool catalog.
        assertThat(llm.calls().get(0).systemPrompt()).contains("get_weather");
    }

    @Test
    void run_unknown_tool_feeds_error_back_not_crash() {
        var llm =
                MockLlmAdapter.scripted(
                        "{\"tool\": \"delete_prod\", \"args\": {}}", "I can't do that.");
        var service = new ToolCallingService(llm, List.of(weather), 4);

        String answer = service.run("wipe everything", new StringBuilder());

        assertThat(answer).isEqualTo("I can't do that.");
        assertThat(llm.calls().get(1).userMessage()).contains("error: unknown tool delete_prod");
    }

    @Test
    void run_plain_text_reply_returns_immediately_without_tools() {
        var llm = MockLlmAdapter.scripted("Just a normal answer.");
        var service = new ToolCallingService(llm, List.of(weather), 4);

        assertThat(service.run("hello", null)).isEqualTo("Just a normal answer.");
        assertThat(seenCity.get()).isNull();
        assertThat(llm.calls()).hasSize(1);
    }

    @Test
    void run_unbounded_tool_loop_is_cut_off() {
        // The model requests a tool forever — the loop must terminate.
        var infinite =
                MockLlmAdapter.scripted(
                        "{\"tool\": \"get_weather\", \"args\": {\"city\": \"X\"}}",
                        "{\"tool\": \"get_weather\", \"args\": {\"city\": \"X\"}}",
                        "{\"tool\": \"get_weather\", \"args\": {\"city\": \"X\"}}");
        var service = new ToolCallingService(infinite, List.of(weather), 3);

        assertThatThrownBy(() -> service.run("loop", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("3 rounds");
        assertThat(infinite.calls()).hasSize(3);
    }
}
