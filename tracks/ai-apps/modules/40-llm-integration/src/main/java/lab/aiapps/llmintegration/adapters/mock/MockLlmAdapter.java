package lab.aiapps.llmintegration.adapters.mock;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedDeque;
import lab.aiapps.llmintegration.port.LlmPort;
import lab.aiapps.llmintegration.port.LlmRequest;
import lab.aiapps.llmintegration.port.LlmResponse;

/**
 * Test adapter: no network, no credentials. Serves scripted answers in order and records every
 * request so tests assert on the conversation, not on a real model.
 */
public final class MockLlmAdapter implements LlmPort {
    private final Map<String, String> canned;
    private final Deque<LlmRequest> calls = new ConcurrentLinkedDeque<>();
    private final Deque<String> remainingScript = new ArrayDeque<>();

    /** Exact-match canned replies by user message; unmatched messages get a default echo. */
    public MockLlmAdapter(Map<String, String> canned) {
        this.canned = Map.copyOf(canned);
    }

    /** Ordered scripted replies: the Nth chat() returns script[n-1]. */
    public static MockLlmAdapter scripted(String... replies) {
        var adapter = new MockLlmAdapter(Map.of());
        adapter.remainingScript.addAll(List.of(replies));
        return adapter;
    }

    @Override
    public LlmResponse chat(LlmRequest request) {
        calls.addLast(Objects.requireNonNull(request));
        String content =
                remainingScript.isEmpty()
                        ? canned.getOrDefault(
                                request.userMessage(), "mock: " + request.userMessage())
                        : remainingScript.pollFirst();
        return new LlmResponse(content, "mock-model", 0, 0);
    }

    /** All requests received, in order — for asserting prompts, not just outputs. */
    public List<LlmRequest> calls() {
        return List.copyOf(calls);
    }
}
