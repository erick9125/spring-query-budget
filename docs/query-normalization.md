# SQL analysis

SQL analysis works on text and does not know the database dialect. When dialects
disagree about a statement, it chooses the behavior that cannot merge different
queries or leak a literal.

## Normalization

`SqlNormalizer`:

- collapses whitespace outside literals and quoted identifiers
- removes comments, but keeps optimizer hints (`/*+ ... */`, `/*! ... */`, `--+`)
- keeps placeholders, letter case, and literal contents
- understands `'...'`, `"..."`, `` `...` ``, `[...]`, `E'...'`, and `$tag$...$tag$`

SQL that cannot be split safely is returned unchanged. That includes unclosed
literals, nested block comments, `\'` outside `E'...'`, `5--3`, and Oracle `q'[...]'`.

Queries that differ only in the number of `IN` placeholders are different patterns.

## Query type

`QueryTypeDetector` uses the first keyword. For `WITH ...` it uses the main verb
after the common table expressions. `MERGE` and unknown statements are `OTHER`.

## Masking

`SqlSanitizer` replaces string and numeric literals with `?` and drops comments
before SQL reaches a report. When masking is not safe, the whole statement is hidden.
Double-quoted text is treated as an identifier, as in standard SQL. MySQL
applications that use double quotes for strings should bind those values instead.

## Parameter fingerprints

`ParameterFingerprinter` hashes bind values with HMAC-SHA256 and a random key per
instance. The Java type is part of the hash, so `1` and `"1"` differ. Streams and
driver-specific objects have no reliable equality: each one gets a unique
fingerprint and is never counted as a duplicate.
