package io.github.erick9125.querybudget.sql;

import io.github.erick9125.querybudget.model.QueryType;
import java.util.Locale;

/** Classifies a SQL statement by its main verb. */
public final class QueryTypeDetector {

  private QueryTypeDetector() {}

  public static QueryType detect(String sql) {
    boolean commonTableExpression = false;
    int depth = 0;
    for (SqlScanner.Token token : SqlScanner.scan(sql).tokens()) {
      if (token.kind() == SqlScanner.Kind.SYMBOL && commonTableExpression) {
        if (token.text().equals("(")) {
          depth++;
        } else if (token.text().equals(")")) {
          depth--;
        }
      }
      if (token.kind() != SqlScanner.Kind.WORD || depth > 0) {
        continue;
      }
      String word = token.text().toUpperCase(Locale.ROOT);
      if (!commonTableExpression) {
        if (!word.equals("WITH")) {
          return typeOf(word);
        }
        commonTableExpression = true;
        continue;
      }
      switch (word) {
        case "SELECT", "INSERT", "UPDATE", "DELETE", "MERGE" -> {
          return typeOf(word);
        }
        default -> {
          // CTE names and modifiers come before the main verb.
        }
      }
    }
    return QueryType.OTHER;
  }

  private static QueryType typeOf(String word) {
    return switch (word) {
      case "SELECT" -> QueryType.SELECT;
      case "INSERT" -> QueryType.INSERT;
      case "UPDATE" -> QueryType.UPDATE;
      case "DELETE" -> QueryType.DELETE;
      case "CREATE", "ALTER", "DROP", "TRUNCATE" -> QueryType.DDL;
      case "CALL", "EXEC", "EXECUTE" -> QueryType.CALL;
      default -> QueryType.OTHER;
    };
  }
}
