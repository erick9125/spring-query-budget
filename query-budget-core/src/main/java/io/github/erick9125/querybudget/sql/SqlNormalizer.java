package io.github.erick9125.querybudget.sql;

/**
 * Produces a comparable form of a SQL statement.
 *
 * <p>Whitespace is collapsed and comments are removed outside literals and quoted identifiers.
 * Placeholders, optimizer hints, letter case, and literal contents are preserved. SQL that cannot
 * be split safely is returned unchanged.
 */
public final class SqlNormalizer {

  private SqlNormalizer() {}

  public static String normalize(String sql) {
    SqlScanner.Result result = SqlScanner.scan(sql);
    if (!result.complete()) {
      return sql;
    }
    StringBuilder normalized = new StringBuilder(sql.length());
    boolean pendingSpace = false;
    for (SqlScanner.Token token : result.tokens()) {
      switch (token.kind()) {
        case WHITESPACE, COMMENT -> pendingSpace = true;
        default -> {
          if (pendingSpace && !normalized.isEmpty()) {
            normalized.append(' ');
          }
          pendingSpace = false;
          normalized.append(token.text());
        }
      }
    }
    return normalized.toString();
  }
}
