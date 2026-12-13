# AI Design Patterns — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending. The checklist is pattern-shaped: in any LLM feature, ask —

- **Where's the port?** SDK types in domain code = missing Model Port.
- **What proves the test?** A mock that only echoes = missing Mock-as-Contract.
- **How are actions dispatched?** Reflection/eval = missing Tool Registry boundary.
- **Is context grounded?** Corpus text raw in the prompt = missing Grounded Prompt Template.
- **Where's the bound?** Any model-driven loop without a cap = missing Bounded Loop.
- **Where are the gates?** Step outputs fed forward unvalidated = missing Pipeline gates.
- **Is this an agent or a workflow?** Open-ended loop for an enumerable path = wrong pattern.

## Related

- [AI Design Patterns overview](index.md)
- [Concepts](concepts.md)
