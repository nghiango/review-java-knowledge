package lab.aiapps.toolcalling.app;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Objects;
import java.util.function.Function;

/**
 * A callable tool: name + description advertised to the model, and the handler that runs when the
 * model requests it. The handler gets the parsed JSON args; it should validate them —
 * model-produced arguments are untrusted input.
 */
public record Tool(String name, String description, Function<JsonNode, String> handler) {
    public Tool {
        Objects.requireNonNull(name);
        Objects.requireNonNull(description);
        Objects.requireNonNull(handler);
        if (name.isBlank() || !name.matches("[a-zA-Z0-9_-]+")) {
            throw new IllegalArgumentException("tool name must be an identifier: " + name);
        }
    }
}
