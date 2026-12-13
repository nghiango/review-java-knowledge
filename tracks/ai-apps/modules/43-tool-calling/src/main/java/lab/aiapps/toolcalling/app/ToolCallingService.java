package lab.aiapps.toolcalling.app;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lab.aiapps.llmintegration.port.LlmOptions;
import lab.aiapps.llmintegration.port.LlmPort;
import lab.aiapps.llmintegration.port.LlmRequest;

/**
 * Tool-calling loop on top of {@link LlmPort}. The model is told the tool catalog and a JSON
 * contract: reply {@code {"tool": "<name>", "args": {...}}} to call, or anything else to finish.
 * Works identically across every adapter (mock included) because the tool channel is ordinary chat
 * — the SDK-specific function-calling APIs are an alternative transport for the same loop, not a
 * different feature.
 */
public final class ToolCallingService {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final LlmPort llm;
    private final Map<String, Tool> tools;
    private final int maxRounds;

    public ToolCallingService(LlmPort llm, List<Tool> tools, int maxRounds) {
        this.llm = Objects.requireNonNull(llm);
        this.tools = new LinkedHashMap<>();
        for (Tool t : tools) this.tools.put(t.name(), t);
        if (maxRounds < 1) throw new IllegalArgumentException("maxRounds must be >= 1");
        this.maxRounds = maxRounds;
    }

    private String systemPrompt() {
        var catalog = new StringBuilder();
        for (Tool t : tools.values()) {
            catalog.append("- ").append(t.name()).append(": ").append(t.description()).append('\n');
        }
        return "You can call tools. To call one, reply with ONLY a JSON object"
                + " {\"tool\": \"<name>\", \"args\": {...}} and nothing else. To give the final"
                + " answer, reply with plain text.\nTools:\n"
                + catalog;
    }

    /** Parse the model's reply: a leading {"tool":...} JSON object is a call; else final text. */
    private static JsonNode parseCall(String content) {
        String s = content.strip();
        if (!s.startsWith("{")) return null;
        try {
            JsonNode node = JSON.readTree(s);
            return node.hasNonNull("tool") ? node : null;
        } catch (Exception e) {
            return null; // not JSON — treat as final answer
        }
    }

    public String run(String userMessage, StringBuilder trace) {
        var transcript = new StringBuilder(userMessage);
        for (int round = 0; round < maxRounds; round++) {
            var response =
                    llm.chat(
                            new LlmRequest(
                                    systemPrompt(),
                                    transcript.toString(),
                                    new LlmOptions(1024, 0.0)));
            JsonNode call = parseCall(response.content());
            if (call == null) return response.content();

            String name = call.get("tool").asText();
            JsonNode args = call.path("args");
            Tool tool = tools.get(name);
            String result;
            if (tool == null) {
                // Unknown tool: feed the error back instead of crashing — the model can recover.
                result = "error: unknown tool " + name;
            } else {
                try {
                    result = tool.handler().apply(args);
                } catch (Exception e) {
                    result = "error: " + e.getMessage();
                }
            }
            if (trace != null)
                trace.append(name)
                        .append('(')
                        .append(args)
                        .append(") -> ")
                        .append(result)
                        .append('\n');
            transcript
                    .append("\n[tool result] ")
                    .append(name)
                    .append(": ")
                    .append(result)
                    .append("\nContinue.");
        }
        throw new IllegalStateException("tool loop exceeded " + maxRounds + " rounds");
    }
}
