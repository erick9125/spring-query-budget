# Security

## Parameters

`QueryEvent` stores a `parameterFingerprint`, not the original bind values.
Fingerprints exist so identical parameter sets can be compared inside one
measurement without putting secrets into reports or logs.

`ParameterFingerprinter` uses HMAC-SHA256 with a random key per instance, so a
fingerprint cannot be compared across measurements or reversed by guessing values.

## SQL text

SQL can contain sensitive literals. Reports, `QueryEvent.toString()`, and
`QueryPattern.toString()` mask them with `SqlSanitizer`. The `sql()` and
`normalizedSql()` accessors return the original literals: do not log them directly.

## Defaults

Reporting of parameter values stays off. Instrumentation stays disabled until a
test profile enables it.
