package io.github.erick9125.querybudget.sql;

/**
 * Masks literals so SQL can be shown in reports and logs.
 *
 * <p>Double-quoted text is treated as an identifier, as in standard SQL, and is not masked.
 */
public final class SqlSanitizer {

  static final String HIDDEN = "<SQL hidden: literals could not be masked safely>";

  private SqlSanitizer() {}

  public static String sanitize(String sql) {
    SqlScanner.Result result = SqlScanner.scan(sql);
    if (!result.complete()) {
      return HIDDEN;
    }
    StringBuilder sanitized = new StringBuilder(sql.length());
    for (SqlScanner.Token token : result.tokens()) {
      switch (token.kind()) {
        case STRING, NUMBER -> sanitized.append('?');
        case COMMENT -> sanitized.append(' ');
        case HINT -> sanitized.append(token.text().startsWith("--") ? " " : "/*+ ... */");
        default -> sanitized.append(token.text());
      }
    }
    return SqlNormalizer.normalize(sanitized.toString());
  }
}
