package lab.aiapps.embeddings;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import lab.aiapps.embeddings.adapters.mock.MockEmbeddingAdapter;
import lab.aiapps.embeddings.app.SemanticSearch;
import lab.aiapps.embeddings.app.Similarity;
import org.junit.jupiter.api.Test;

class SemanticSearchTest {
    private final SemanticSearch search = new SemanticSearch(new MockEmbeddingAdapter());

    @Test
    void search_ranks_most_similar_document_first() {
        var hits =
                search.search(
                        "postgres connection pool",
                        List.of(
                                "kubernetes pod eviction policy",
                                "postgres database connection pool tuning",
                                "frontend css grid layout"),
                        3);
        assertThat(hits.get(0).text()).contains("postgres");
        assertThat(hits.get(0).score()).isGreaterThan(hits.get(1).score());
    }

    @Test
    void search_respects_limit() {
        var hits = search.search("anything", List.of("a", "b", "c", "d"), 2);
        assertThat(hits).hasSize(2);
    }

    @Test
    void cosine_identical_vectors_score_one() {
        float[] v = {0.5f, 0.5f, 0.5f, 0.5f};
        assertThat(Similarity.cosine(v, v))
                .isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-6));
    }
}
