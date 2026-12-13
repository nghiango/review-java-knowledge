package lab.aiapps.llmintegration.port;

/** Optional generation knobs; null means "provider default". */
public record LlmOptions(Integer maxTokens, Double temperature) {
    public static LlmOptions defaults() {
        return new LlmOptions(null, null);
    }
}
