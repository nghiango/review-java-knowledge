package lab.aiapps.embeddings.adapters.langchain;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lab.aiapps.embeddings.port.EmbeddingPort;

/** {@link EmbeddingPort} backed by LangChain4j's {@link EmbeddingModel}. */
public final class LangChain4jEmbeddingAdapter implements EmbeddingPort {
    private final EmbeddingModel model;

    public LangChain4jEmbeddingAdapter(EmbeddingModel model) {
        this.model = Objects.requireNonNull(model);
    }

    @Override
    public float[] embed(String text) {
        return model.embed(text).content().vector();
    }

    @Override
    public List<float[]> embedAll(List<String> texts) {
        var segments = new ArrayList<TextSegment>(texts.size());
        for (String t : texts) segments.add(TextSegment.from(t));
        Response<List<Embedding>> response = model.embedAll(segments);
        var out = new ArrayList<float[]>(texts.size());
        for (Embedding e : response.content()) out.add(e.vector());
        return out;
    }
}
