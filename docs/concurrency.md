# Concurrency and isolation

Capture isolation is not implemented yet.

The planned `0.1.0` session model:

- one measurement session per thread
- cleanup in `try-finally`
- no leftover events from a previous measurement
- explicit rejection of nested measurements
- no static list of captured queries

`ThreadLocal` will not propagate automatically to `@Async`, `CompletableFuture`,
separately created executors, virtual threads started independently, or reactive
pipelines. The first release guarantees capture only inside the synchronous
instrumented context.
