package lab.aiapps.llmintegration.naive;

import lab.aiapps.llmintegration.port.LlmOptions;
import lab.aiapps.llmintegration.port.LlmPort;
import lab.aiapps.llmintegration.port.LlmRequest;
import lab.aiapps.llmintegration.port.LlmResponse;
import org.springframework.stereotype.Service;

/** Provides answers and case summaries for the support console. */
@Service
public class RefactoredAssistantService {

    private static final String SYSTEM_PROMPT =
            "You are a support assistant. Respond concisely and use plain language.";

    private final LlmPort llmPort;

    public RefactoredAssistantService(LlmPort llmPort) {
        this.llmPort = llmPort;
    }

    /** Answers a question from the support console using the supplied model options. */
    public String answer(String question, LlmOptions options) {
        return chat(question, options);
    }

    /** Condenses case notes into a short summary for the next support agent. */
    public String summarize(String notes, LlmOptions options) {
        return chat("Summarize these case notes for the next support agent:\n\n" + notes, options);
    }

    private String chat(String userMessage, LlmOptions options) {
        LlmRequest request = new LlmRequest(SYSTEM_PROMPT, userMessage, options);
        LlmResponse response;
        try {
            response = llmPort.chat(request);
        } catch (RuntimeException exception) {
            // Real backoff belongs in the resilience layer.
            response = llmPort.chat(request);
        }
        return response.content();
    }
}
