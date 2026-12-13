# Review: Naive ChatClient service

A Spring service answers support-console questions and summarizes case notes through a
model. It ships behind a support UI where latency, cost, and secrecy of credentials all
matter.

## Files

- `BrokenAssistantService.java`

## Review task

Review how the service obtains and uses its model client: dependency style, credential
handling, failure handling under a rate-limited external API, and what happens to tests and
to providers when the SDK or the model changes. Think about what a caller can and cannot
control, and what an on-call engineer can observe at 3am.

Write findings before opening `SOLUTION.md`.

## Verification

Run `./gradlew :modules:40-llm-integration:compileBrokenExamples` inside `tracks/ai-apps`.
