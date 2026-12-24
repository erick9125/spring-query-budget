package io.github.erick9125.querybudget.sql;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.erick9125.querybudget.model.QueryType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class QueryTypeDetectorTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '~',
      value = {
        "select 1 | SELECT",
        "/* insert */ Select 1 | SELECT",
        "(select 1) union (select 2) | SELECT",
        "insert into t values (?) | INSERT",
        "UPDATE t set a = 1 | UPDATE",
        "delete from t | DELETE",
        "create table t (a int) | DDL",
        "truncate table t | DDL",
        "{? = call f(?)} | CALL",
        "exec p | CALL",
        "with a as (select 1) select * from a | SELECT",
        "with a as (select 1), b(x) as (select 2) insert into t select * from a | INSERT",
        "with recursive a as materialized (select 1) update t set x = 1 | UPDATE",
        "with a as (delete from t returning *) select * from a | SELECT",
        "merge into t using s on (1 = 1) | OTHER",
        "with a as (select 1) merge into t using a on (1 = 1) | OTHER",
        "select 'open | SELECT",
        "set schema x | OTHER",
        "~~ | OTHER"
      })
  void detectsTheMainVerb(String sql, QueryType expected) {
    assertThat(QueryTypeDetector.detect(sql)).isEqualTo(expected);
  }
}
