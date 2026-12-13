package lab.aiapps.embeddings;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import lab.aiapps.embeddings.adapters.mock.MockEmbeddingAdapter;
import lab.aiapps.embeddings.app.Similarity;
import org.junit.jupiter.api.Test;

class MockEmbeddingAdapterTest {
    private final MockEmbeddingAdapter adapter = new MockEmbeddingAdapter();

    @Test
    void embed_is_deterministic_and_normalized() {
        float[] a = adapter.embed("spring boot health check");
        float[] b = adapter.embed("spring boot health check");
        assertThat(a).isEqualTo(b);
        assertThat(a).hasSize(MockEmbeddingAdapter.DIMENSIONS);
        double norm = 0;
        for (float v : a) norm += (double) v * v;
        assertThat(Math.sqrt(norm)).isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-5));
    }

    @Test
    void embed_texts_sharing_words_score_higher_than_disjoint_texts() {
        float[] q = adapter.embed("database connection pool");
        float[] near = adapter.embed("connection pool sizing for postgres");
        float[] far = adapter.embed("kubernetes pod eviction policy");
        assertThat(Similarity.cosine(q, near)).isGreaterThan(Similarity.cosine(q, far));
    }

    @Test
    void embedAll_embeds_every_text_in_one_call() {
        List<float[]> out = adapter.embedAll(List.of("alpha", "beta", "gamma"));
        assertThat(out).hasSize(3);
        assertThat(out.get(0)).isEqualTo(adapter.embed("alpha"));
    }
}
