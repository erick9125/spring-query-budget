package io.github.erick9125.querybudget.sql;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class SqlNormalizerTest {

  static Stream<Arguments> normalized() {
    return Stream.of(
        Arguments.of("  select *\n\t from  t  ", "select * from t"),
        Arguments.of("/* dynamic query */ select 1", "select 1"),
        Arguments.of("select a/* x */from t", "select a from t"),
        Arguments.of("select 1 -- note\nfrom t", "select 1 from t"),
        Arguments.of("select 1 -- it's fine", "select 1"),
        Arguments.of("select /*+ INDEX(t i) */ a", "select /*+ INDEX(t i) */ a"),
        Arguments.of("select /*!40001 SQL_NO_CACHE */ a", "select /*!40001 SQL_NO_CACHE */ a"),
        Arguments.of("select 'a  -- b /* c */'  , 1", "select 'a  -- b /* c */' , 1"),
        Arguments.of("select 'it''s  ok'  from t", "select 'it''s  ok' from t"),
        Arguments.of("select \"my  col\"  from t", "select \"my  col\" from t"),
        Arguments.of("select `my  col`  from t", "select `my  col` from t"),
        Arguments.of("select [my  col--x]  from t", "select [my  col--x] from t"),
        Arguments.of("select $$a  -- b$$  , 1", "select $$a  -- b$$ , 1"),
        Arguments.of("select $x$a $$  b$x$  , 1", "select $x$a $$  b$x$ , 1"),
        Arguments.of("select E'it\\'s  x'  , 1", "select E'it\\'s  x' , 1"),
        Arguments.of("select 'c:\\\\'  , 1", "select 'c:\\\\' , 1"),
        Arguments.of(
            "where a = ?  and b = ?1 and c = :c and d = $1",
            "where a = ? and b = ?1 and c = :c and d = $1"),
        Arguments.of("", ""));
  }

  @ParameterizedTest
  @MethodSource("normalized")
  void normalizesWithoutTouchingLiterals(String sql, String expected) {
    assertThat(SqlNormalizer.normalize(sql)).isEqualTo(expected);
    assertThat(SqlNormalizer.normalize(expected)).isEqualTo(expected);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "select  'open",
        "select  \"open",
        "select  1 /* open",
        "select  $$open",
        "select  'a\\'  , 'b'",
        "select  /* a /* b */ c */ 1",
        "select  5--3",
        "select  q'[it's]'  from dual"
      })
  void leavesAmbiguousSqlUnchanged(String sql) {
    assertThat(SqlNormalizer.normalize(sql)).isEqualTo(sql);
  }
}
