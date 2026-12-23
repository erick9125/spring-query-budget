# Query normalization

SQL normalization is scheduled for the next milestone.

The core currently trusts `QueryEvent.normalizedSql()` and
`QueryEvent.parameterFingerprint()`. Capture code must supply deterministic
values and must not place raw parameter values on the event.

The planned normalizer will:

- collapse whitespace outside literals
- remove non-semantic comments safely
- keep placeholders
- preserve quoted identifiers
- leave literal contents unchanged
- produce deterministic output

It will stay conservative. A universal SQL parser is out of scope for `0.1.0`.
