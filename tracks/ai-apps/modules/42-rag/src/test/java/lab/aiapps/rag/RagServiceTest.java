package lab.aiapps.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import lab.aiapps.embeddings.adapters.mock.MockEmbeddingAdapter;
import lab.aiapps.embeddings.app.SemanticSearch;
import lab.aiapps.llmintegration.adapters.mock.MockLlmAdapter;
import lab.aiapps.rag.app.RagService;
import org.junit.jupiter.api.Test;

class RagServiceTest {

    private RagService service(MockLlmAdapter llm) {
        return new RagService(new SemanticSearch(new MockEmbeddingAdapter()), llm, 2);
    }

    private static final List<String> CORPUS =
            List.of(
                    "HikariCP's maximumPoolSize defaults to 10 connections.",
                    "Kubernetes evicts pods when nodes run out of memory.",
                    "CSS grid uses fr units for flexible tracks.");

    @Test
    void answer_grounds_the_prompt_in_retrieved_chunks() {
        var llm = new MockLlmAdapter(java.util.Map.of());
        var answer = service(llm).answer("What is the default HikariCP pool size?", CORPUS);

        var sent = llm.calls().get(0);
        assertThat(sent.userMessage()).contains("maximumPoolSize defaults to 10");
        assertThat(sent.userMessage()).contains("<source 1>");
        assertThat(sent.systemPrompt()).contains("ONLY the provided context");
        // And the unrelated CSS doc is not in the top-2 context.
        assertThat(sent.userMessage()).doesNotContain("css grid");
        assertThat(answer.sources()).hasSize(2);
    }

    @Test
    void answer_returns_llm_content_and_sources() {
        var llm = new MockLlmAdapter(java.util.Map.of());
        var answer = service(llm).answer("kubernetes pods memory", CORPUS);
        assertThat(answer.content()).isNotBlank();
        assertThat(answer.sources().get(0)).contains("Kubernetes");
    }

    @Test
    void constructor_rejects_nonpositive_topK() {
        assertThatThrownBy(
                        () ->
                                new RagService(
                                        new SemanticSearch(new MockEmbeddingAdapter()),
                                        new MockLlmAdapter(java.util.Map.of()),
                                        0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
