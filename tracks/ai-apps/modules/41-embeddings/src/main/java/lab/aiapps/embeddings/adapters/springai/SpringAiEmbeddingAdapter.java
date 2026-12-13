package lab.aiapps.embeddings.adapters.springai;

import java.util.List;
import java.util.Objects;
import lab.aiapps.embeddings.port.EmbeddingPort;
import org.springframework.ai.embedding.EmbeddingModel;

/** {@link EmbeddingPort} backed by Spring AI's {@link EmbeddingModel} (OpenAI provider here). */
public final class SpringAiEmbeddingAdapter implements EmbeddingPort {
    private final EmbeddingModel model;

    public SpringAiEmbeddingAdapter(EmbeddingModel model) {
        this.model = Objects.requireNonNull(model);
    }

    @Override
    public float[] embed(String text) {
        return model.embed(text);
    }

    @Override
    public List<float[]> embedAll(List<String> texts) {
        return model.embed(texts);
    }
}
