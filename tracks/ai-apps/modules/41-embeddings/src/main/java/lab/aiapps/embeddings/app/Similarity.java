package lab.aiapps.embeddings.app;

/** Vector math the domain owns — no adapter needed to rank results. */
public final class Similarity {

    private Similarity() {}

    /** Cosine similarity in [-1, 1]. 1 = same direction (semantically closest). */
    public static double cosine(float[] a, float[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException(
                    "dimension mismatch: " + a.length + " vs " + b.length);
        }
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            na += (double) a[i] * a[i];
            nb += (double) b[i] * b[i];
        }
        if (na == 0 || nb == 0) return 0; // zero vector: no direction, define as orthogonal
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }
}
