# Testing AI-Generated Code — "Tests"

!!! info "Discipline track (`ai-augmented-dev`)"

Recursion acknowledged: the test of the testing practice is whether generated tests can fail.

## Honesty checks

- **Fails-when-wrong** — does the test go red if the impl is subtly incorrect? (deliberately
  break the impl and check)
- **Fails-on-contract, not refactor** — does it survive a correct re-implementation? (it
  should; internal-asserting tests break on harmless refactors)
- **Coverage of the edges you named** — the empty/null/boundary/concurrent cases are present
  because *you* listed them.

## Related

- [Testing AI Code overview](index.md)
- [Concepts](concepts.md)
