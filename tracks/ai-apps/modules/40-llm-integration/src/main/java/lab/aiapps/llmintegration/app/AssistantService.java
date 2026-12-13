package lab.aiapps.llmintegration.app;

import java.util.Objects;
import lab.aiapps.llmintegration.port.LlmOptions;
import lab.aiapps.llmintegration.port.LlmPort;
import lab.aiapps.llmintegration.port.LlmRequest;

/** Domain service — depends on the port only, never on an SDK. */
public final class AssistantService {
    private static final String SYSTEM_PROMPT =
            "You are a concise backend-engineering assistant. Answer in at most five sentences.";

    private final LlmPort llm;

    public AssistantService(LlmPort llm) {
        this.llm = Objects.requireNonNull(llm);
    }

    public String answer(String question) {
        var response = llm.chat(new LlmRequest(SYSTEM_PROMPT, question, LlmOptions.defaults()));
        return response.content();
    }
}
