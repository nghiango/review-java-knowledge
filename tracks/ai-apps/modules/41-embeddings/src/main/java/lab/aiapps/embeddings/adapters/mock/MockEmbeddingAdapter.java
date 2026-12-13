package lab.aiapps.embeddings.adapters.mock;

import java.util.ArrayList;
import java.util.List;
import lab.aiapps.embeddings.port.EmbeddingPort;

/**
 * Deterministic embedding for tests: each word hashes into a fixed-dimension accumulator (signed,
 * so unrelated words tend to cancel), then the vector is L2-normalized. Texts that share words
 * score high cosine; disjoint texts score near zero — enough structure to test ranking without a
 * model, a network, or a key.
 */
public final class MockEmbeddingAdapter implements EmbeddingPort {
    public static final int DIMENSIONS = 64;

    @Override
    public float[] embed(String text) {
        double[] acc = new double[DIMENSIONS];
        for (String word : text.toLowerCase(java.util.Locale.ROOT).split("[^a-z0-9]+")) {
            if (word.isEmpty()) continue;
            int h = word.hashCode();
            int slot = (h & 0x7fffffff) % DIMENSIONS;
            acc[slot] += (h & 1) == 0 ? 1.0 : -1.0;
        }
        double norm = 0;
        for (double v : acc) norm += v * v;
        norm = Math.sqrt(norm);
        float[] out = new float[DIMENSIONS];
        if (norm > 0) for (int i = 0; i < DIMENSIONS; i++) out[i] = (float) (acc[i] / norm);
        return out;
    }

    @Override
    public List<float[]> embedAll(List<String> texts) {
        var out = new ArrayList<float[]>(texts.size());
        for (String t : texts) out.add(embed(t));
        return out;
    }
}
