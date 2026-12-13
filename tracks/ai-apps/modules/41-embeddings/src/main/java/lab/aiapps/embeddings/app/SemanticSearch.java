package lab.aiapps.embeddings.app;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import lab.aiapps.embeddings.port.EmbeddingPort;

/**
 * Minimal in-memory semantic search over the port — the shape every embedding feature shares: embed
 * the corpus once, embed the query, rank by cosine. Real deployments swap the in-memory list for a
 * vector index (pgvector, a dedicated store); the port boundary stays identical.
 */
public final class SemanticSearch {
    private final EmbeddingPort embeddings;

    public SemanticSearch(EmbeddingPort embeddings) {
        this.embeddings = Objects.requireNonNull(embeddings);
    }

    public record Hit(String text, double score) {}

    /** Rank the corpus by cosine similarity to the query, best first, up to {@code limit}. */
    public List<Hit> search(String query, List<String> corpus, int limit) {
        float[] q = embeddings.embed(query);
        // One batched call, not one call per document — batching is the whole point of embedAll.
        List<float[]> vectors = embeddings.embedAll(corpus);
        var hits = new java.util.ArrayList<Hit>(corpus.size());
        for (int i = 0; i < corpus.size(); i++) {
            hits.add(new Hit(corpus.get(i), Similarity.cosine(q, vectors.get(i))));
        }
        hits.sort(Comparator.comparingDouble(Hit::score).reversed());
        return hits.subList(0, Math.min(limit, hits.size()));
    }
}
