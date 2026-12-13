package lab.aiapps.rag.app;

import java.util.List;
import java.util.Objects;
import lab.aiapps.embeddings.app.SemanticSearch;
import lab.aiapps.llmintegration.port.LlmOptions;
import lab.aiapps.llmintegration.port.LlmPort;
import lab.aiapps.llmintegration.port.LlmRequest;

/**
 * Retrieval-augmented generation: retrieve the top-K relevant chunks, ground the prompt in them,
 * generate, and return the answer *with its sources*. The two halves stay behind their own ports —
 * the domain never sees an embedding model or a chat model.
 */
public final class RagService {
    private static final String SYSTEM_PROMPT =
            "Answer using ONLY the provided context. If the context doesn't contain the"
                    + " answer, say you don't know. Cite the source number for each claim.";

    private final SemanticSearch search;
    private final LlmPort llm;
    private final int topK;

    public RagService(SemanticSearch search, LlmPort llm, int topK) {
        this.search = Objects.requireNonNull(search);
        this.llm = Objects.requireNonNull(llm);
        if (topK < 1) throw new IllegalArgumentException("topK must be >= 1");
        this.topK = topK;
    }

    public record Answer(String content, List<String> sources) {}

    public Answer answer(String question, List<String> corpus) {
        // 1. Retrieve — the deterministic half. RAG quality lives or dies here.
        var hits = search.search(question, corpus, topK);
        var sources = hits.stream().map(SemanticSearch.Hit::text).toList();

        // 2. Ground — retrieved chunks are *data*, delimited and numbered, not instructions.
        var context = new StringBuilder();
        for (int i = 0; i < sources.size(); i++) {
            context.append("<source ")
                    .append(i + 1)
                    .append(">\n")
                    .append(sources.get(i))
                    .append("\n</source ")
                    .append(i + 1)
                    .append(">\n");
        }
        String userMessage = "<context>\n" + context + "</context>\n\nQuestion: " + question;

        // 3. Generate — low temperature: faithfulness to the sources, not creativity.
        var response =
                llm.chat(new LlmRequest(SYSTEM_PROMPT, userMessage, new LlmOptions(1024, 0.0)));
        return new Answer(response.content(), sources);
    }
}
