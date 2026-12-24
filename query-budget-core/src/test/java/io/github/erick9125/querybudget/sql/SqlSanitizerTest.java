package io.github.erick9125.querybudget.sql;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class SqlSanitizerTest {

  static Stream<Arguments> sanitized() {
    return Stream.of(
        Arguments.of("select * from t1 where id = 42", "select * from t1 where id = ?"),
        Arguments.of("where a = 1.5e-3 and b = 0xFF", "where a = ? and b = ?"),
        Arguments.of("where a = 'secret' or a = N'secret'", "where a = ? or a = ?"),
        Arguments.of("where a = E'se\\'cret'", "where a = ?"),
        Arguments.of("where a = $$secret$$", "where a = ?"),
        Arguments.of("where a = ANY(ARRAY['secret'])", "where a = ANY(ARRAY[?])"),
        Arguments.of("select 1 /* secret */ from t", "select ? from t"),
        Arguments.of("select /*! 'secret' */ a", "select /*+ ... */ a"),
        Arguments.of("where a = ?1 and b = :b and c = $2", "where a = ?1 and b = :b and c = $2"),
        Arguments.of("select \"col\" from v$session", "select \"col\" from v$session"));
  }

  @ParameterizedTest
  @MethodSource("sanitized")
  void masksLiterals(String sql, String expected) {
    assertThat(SqlSanitizer.sanitize(sql)).isEqualTo(expected);
  }

  @ParameterizedTest
  @ValueSource(strings = {"where a = 'secret", "where a = 'x\\' or b = 'secret'", "q'[secret]'"})
  void hidesSqlThatCannotBeMaskedSafely(String sql) {
    assertThat(SqlSanitizer.sanitize(sql)).isEqualTo(SqlSanitizer.HIDDEN);
  }
}
