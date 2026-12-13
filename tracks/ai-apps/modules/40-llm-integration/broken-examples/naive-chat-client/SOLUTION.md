# Solution: Naive ChatClient service

## Annotated code

<!-- --8<-- [start:annotated] -->
```java
package lab.aiapps.llmintegration.broken.naive;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class BrokenAssistantService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BrokenAssistantService.class);

    // Security issue: a live credential hard-coded in source ends up in git history,
    // builds, and decompiled jars — secrets belong in config/env, never code.
    private final String apiKey = "sk-demo-key";

    // Architecture issue: the domain depends on the vendor SDK (ChatClient) instead of a
    // port — untestable without the SDK, and a provider/model swap touches business code.
    @Autowired
    // Testing issue: field injection hides the dependency from constructors and tests.
    private ChatClient chatClient;

    public BrokenAssistantService() {
        // Security issue: the raw API key is printed to stdout/logs on every start.
        System.out.println("Initializing support assistant with OpenAI API key " + apiKey);
    }

    public String answer(String question) {
        // Maintainability issue: the system prompt literal is duplicated in two methods —
        // they drift apart on the next edit.
        String systemPrompt = "You are a support assistant. Respond concisely and use plain language.";
        // Resilience issue: unbounded retry on a metered, rate-limited API — a 429 or outage
        // loops forever, amplifying cost and never surfacing failure to the caller.
        while (true) {
            try {
                return chatClient.prompt()
                        .system(systemPrompt)
                        .user(question)
                        .call()
                        // Reliability issue: no timeouts are configured anywhere on this
                        // client — a hung model call parks the request thread indefinitely.
                        .content();
            } catch (Exception exception) {
                // Reliability issue: catching Exception retries non-retryable failures
                // (bad request, auth error) with the same blind loop, and swallows the cause.
                LOGGER.warn("Could not generate an answer. Retrying.", exception);
            }
        }
    }

    public String summarize(String notes) {
        String systemPrompt = "You are a support assistant. Respond concisely and use plain language.";
        String userMessage = "Summarize these case notes for the next support agent:\n\n" + notes;
        // Resource leak issue: a new ChatClient + OpenAiChatModel (and its HTTP machinery) is
        // constructed per call instead of reusing one configured client.
        ChatClient summaryClient = ChatClient.create(OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder().apiKey(apiKey).build())
                .build());
        return summaryClient.prompt()
                .system(systemPrompt)
                .user(userMessage)
                .call()
                .content();
    }
}
```
<!-- --8<-- [end:annotated] -->

## Issues

| # | Category | Severity | Location | Summary |
|---|---|---|---|---|
| 1 | Security issue | Critical | `apiKey` field | API key hard-coded in source |
| 2 | Security issue | High | constructor | Raw key printed to stdout/logs |
| 3 | Architecture issue | High | `chatClient` field | Domain depends on SDK `ChatClient`, not a port |
| 4 | Testing issue | Medium | `chatClient` field | Field injection hides the dependency |
| 5 | Maintainability issue | Medium | `answer`/`summarize` | System prompt literal duplicated |
| 6 | Resilience issue | High | `answer` loop | Unbounded retry, no backoff, no cap |
| 7 | Reliability issue | High | `answer` call | No timeouts on the model client |
| 8 | Reliability issue | Medium | `catch (Exception)` | Broad catch retries non-retryable failures |
| 9 | Resource leak issue | Medium | `summarize` | Fresh `ChatClient`/`OpenAiChatModel` per call |

## Issue details

**1–2 — credentials.** A hard-coded key is committed, shipped, and printed; rotation means a
redeploy and the leak is permanent in history. Keys come from environment/config and are
never logged — treat them like DB passwords.

**3–4 — coupling.** `ChatClient` is a vendor SDK type living in business code: every test
needs the SDK's fluent chain mocked or a live key, and a provider swap is a refactor, not a
config change. Field injection compounds it — nothing in the constructor advertises the
dependency. The module's `LlmPort` exists precisely to make this a property decision.

**5 — duplication.** Two copies of the same prompt will drift; a prompt is a versioned
artifact and belongs in one named constant (see prompt-engineering docs).

**6–8 — failure handling.** `while(true)` around a metered, rate-limited call is a retry
storm against the provider and an infinite hang against the caller; catching `Exception`
retries auth errors and bad requests identically; and no client timeouts mean a slow model
parks request threads. Bounded attempts, retry only what's retryable, explicit timeouts —
real backoff lives in the resilience layer (Resilience4j), not a hand-rolled loop.

**9 — per-call client construction.** Building `OpenAiChatModel` + `ChatClient` inside
`summarize` allocates HTTP machinery per request. Clients are expensive, thread-safe, and
should be built once and shared.

## Correct implementation

`lab.aiapps.llmintegration.naive.RefactoredAssistantService`: constructor-injected `LlmPort`,
one `SYSTEM_PROMPT` constant, no key handling at all (that's the adapter's config concern),
and a single bounded retry — with the deliberate note that real backoff belongs in the
resilience layer.

## Related

- [LLM Integration concepts](../../../../../../docs/tracks/ai-apps/llm-integration/concepts.md)
- [LLM Integration code review](../../../../../../docs/tracks/ai-apps/llm-integration/code-review.md)
