# Security

## Parameters

`QueryEvent` stores a `parameterFingerprint`, not the original bind values.
Fingerprints exist so identical parameter sets can be compared inside one
measurement without putting secrets into reports or logs.

HMAC-SHA256 with an ephemeral session key is planned for the fingerprinting
milestone.

## SQL text

SQL can still contain sensitive literals. Reports currently print the SQL already
present on the event. Sanitization or query identifiers will be added with the
normalizer. Parameter values must not be appended to those reports.

## Defaults

Reporting of parameter values stays off. Instrumentation stays disabled until a
test profile enables it.
