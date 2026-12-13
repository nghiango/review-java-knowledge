package lab.aiapps.embeddings.port;

import java.util.List;

/**
 * Domain-facing embedding port. Turns text into a dense vector; similarity between vectors
 * approximates semantic similarity between texts. Adapters translate to a concrete SDK (Spring AI,
 * LangChain4j, mock). The domain sees only {@code float[]} — never an SDK type.
 */
public interface EmbeddingPort {
    /** Embed one text. The vector's dimension and normalization are the adapter's choice. */
    float[] embed(String text);

    /** Embed a batch in one provider call — always prefer this over looping {@link #embed}. */
    List<float[]> embedAll(List<String> texts);
}
