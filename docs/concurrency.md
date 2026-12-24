# Concurrency and isolation

`QueryBudgetTemplate` opens one capture session per measurement:

- the session belongs to the thread that starts the measurement
- it is always closed, even when the measured code throws
- a new measurement never sees events from a previous one
- nested measurements on the same thread throw `IllegalStateException`
- concurrent measurements on different threads do not affect each other

The session is stored in a `ThreadLocal` and does not follow work to other
threads: `@Async`, `CompletableFuture`, executors, virtual threads started
inside the operation, or reactive pipelines. Those queries are **not counted**.

## Capture limits

A measurement keeps up to 10,000 executions by default. When it runs more, it
fails instead of reporting incomplete metrics. Change the limit with `CaptureOptions`.

## Stacked data sources

When an instrumented data source delegates to another instrumented one, such as a
routing data source, each execution is recorded once, with the innermost name.
