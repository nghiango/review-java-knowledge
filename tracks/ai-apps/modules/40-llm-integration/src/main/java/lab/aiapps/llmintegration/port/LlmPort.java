package lab.aiapps.llmintegration.port;

/** Domain-facing chat port. Adapters translate to a concrete SDK (Spring AI, LangChain4j, mock). */
public interface LlmPort {
    LlmResponse chat(LlmRequest request);
}
