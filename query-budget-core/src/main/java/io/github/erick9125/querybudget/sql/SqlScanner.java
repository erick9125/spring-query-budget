package io.github.erick9125.querybudget.sql;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Splits SQL into coarse tokens without knowing the dialect.
 *
 * <p>When dialects disagree about where a token ends, or a token is never closed, scanning stops
 * and the result is marked as incomplete so callers can fall back to a safe behavior.
 */
final class SqlScanner {

  enum Kind {
    WHITESPACE,
    COMMENT,
    HINT,
    STRING,
    QUOTED_IDENTIFIER,
    NUMBER,
    WORD,
    SYMBOL
  }

  record Token(Kind kind, String text) {}

  record Result(List<Token> tokens, boolean complete) {}

  private static final int UNSAFE = -1;

  private final String sql;
  private final List<Token> tokens = new ArrayList<>();
  private int position;

  private SqlScanner(String sql) {
    this.sql = sql;
  }

  static Result scan(String sql) {
    return new SqlScanner(Objects.requireNonNull(sql, "sql")).scan();
  }

  private Result scan() {
    while (position < sql.length()) {
      if (!next()) {
        return new Result(List.copyOf(tokens), false);
      }
    }
    return new Result(List.copyOf(tokens), true);
  }

  private boolean next() {
    char current = sql.charAt(position);
    if (Character.isWhitespace(current)) {
      return add(Kind.WHITESPACE, endOfWhitespace());
    }
    if (sql.startsWith("--", position)) {
      return lineComment();
    }
    if (sql.startsWith("/*", position)) {
      return blockComment();
    }
    if (current == '\'') {
      return add(Kind.STRING, endOfQuoted(position, '\'', false));
    }
    if (current == '"' || current == '`') {
      return add(Kind.QUOTED_IDENTIFIER, endOfQuoted(position, current, false));
    }
    if (current == '[' && isIdentifierStart(charAt(position + 1))) {
      return bracket();
    }
    if (current == '$') {
      return dollar();
    }
    if (isDigit(current)) {
      return add(Kind.NUMBER, endOfNumber());
    }
    if (isIdentifierStart(current)) {
      return word();
    }
    if (current == '?' || current == ':') {
      return add(Kind.SYMBOL, endOfDigits(position + 1));
    }
    return add(Kind.SYMBOL, position + 1);
  }

  private boolean add(Kind kind, int end) {
    if (end == UNSAFE) {
      return false;
    }
    tokens.add(new Token(kind, sql.substring(position, end)));
    position = end;
    return true;
  }

  private int endOfWhitespace() {
    int end = position;
    while (end < sql.length() && Character.isWhitespace(sql.charAt(end))) {
      end++;
    }
    return end;
  }

  private boolean lineComment() {
    char next = charAt(position + 2);
    if (isDigit(next)) {
      // MySQL reads "5--3" as arithmetic, other databases as a comment.
      return false;
    }
    int end = position;
    while (end < sql.length() && sql.charAt(end) != '\n' && sql.charAt(end) != '\r') {
      end++;
    }
    return add(next == '+' ? Kind.HINT : Kind.COMMENT, end);
  }

  private boolean blockComment() {
    int close = sql.indexOf("*/", position + 2);
    if (close < 0) {
      return false;
    }
    int nested = sql.indexOf("/*", position + 2);
    if (nested >= 0 && nested < close) {
      // PostgreSQL and SQL Server nest comments, other databases do not.
      return false;
    }
    char marker = charAt(position + 2);
    return add(marker == '+' || marker == '!' ? Kind.HINT : Kind.COMMENT, close + 2);
  }

  private int endOfQuoted(int open, char quote, boolean backslashEscapes) {
    int index = open + 1;
    while (index < sql.length()) {
      char current = sql.charAt(index);
      if (current == '\\' && quote != '`') {
        if (backslashEscapes) {
          index += 2;
          continue;
        }
        char next = charAt(index + 1);
        if (next == quote) {
          // MySQL escapes the quote, standard SQL closes the literal.
          return UNSAFE;
        }
        if (next == '\\') {
          index += 2;
          continue;
        }
      }
      if (current == quote) {
        if (charAt(index + 1) == quote) {
          index += 2;
          continue;
        }
        return index + 1;
      }
      index++;
    }
    return UNSAFE;
  }

  private boolean bracket() {
    int close = sql.indexOf(']', position);
    if (close < 0) {
      return add(Kind.SYMBOL, position + 1);
    }
    String content = sql.substring(position, close);
    if (content.indexOf('\'') >= 0 || content.indexOf('"') >= 0) {
      return add(Kind.SYMBOL, position + 1);
    }
    return add(Kind.QUOTED_IDENTIFIER, close + 1);
  }

  private boolean dollar() {
    int tagEnd = position + 1;
    if (isDigit(charAt(tagEnd))) {
      return add(Kind.SYMBOL, endOfDigits(tagEnd));
    }
    while (Character.isLetterOrDigit(charAt(tagEnd)) || charAt(tagEnd) == '_') {
      tagEnd++;
    }
    if (charAt(tagEnd) != '$') {
      return add(Kind.SYMBOL, position + 1);
    }
    String tag = sql.substring(position, tagEnd + 1);
    int close = sql.indexOf(tag, tagEnd + 1);
    return add(Kind.STRING, close < 0 ? UNSAFE : close + tag.length());
  }

  private int endOfNumber() {
    int end = position;
    while (end < sql.length()) {
      char current = sql.charAt(end);
      boolean exponentSign =
          (current == '+' || current == '-')
              && (sql.charAt(end - 1) == 'e' || sql.charAt(end - 1) == 'E')
              && isDigit(charAt(end + 1))
              && !sql.startsWith("0x", position)
              && !sql.startsWith("0X", position);
      if (!Character.isLetterOrDigit(current)
          && current != '.'
          && current != '_'
          && !exponentSign) {
        break;
      }
      end++;
    }
    return end;
  }

  private boolean word() {
    int end = position + 1;
    while (end < sql.length() && isIdentifierPart(sql.charAt(end))) {
      end++;
    }
    if (charAt(end) == '\'') {
      switch (sql.substring(position, end).toLowerCase(Locale.ROOT)) {
        case "e" -> {
          return add(Kind.STRING, endOfQuoted(end, '\'', true));
        }
        case "n", "b", "x" -> {
          return add(Kind.STRING, endOfQuoted(end, '\'', false));
        }
        case "q", "nq" -> {
          // Oracle alternative quoting uses a custom closing delimiter.
          return false;
        }
        default -> {
          // Any other word is a regular token followed by a literal.
        }
      }
    }
    return add(Kind.WORD, end);
  }

  private int endOfDigits(int start) {
    int end = start;
    while (isDigit(charAt(end))) {
      end++;
    }
    return end;
  }

  private char charAt(int index) {
    return index < sql.length() ? sql.charAt(index) : '\0';
  }

  private static boolean isDigit(char value) {
    return value >= '0' && value <= '9';
  }

  private static boolean isIdentifierStart(char value) {
    return Character.isLetter(value) || value == '_';
  }

  private static boolean isIdentifierPart(char value) {
    return Character.isLetterOrDigit(value) || value == '_' || value == '$' || value == '#';
  }
}
