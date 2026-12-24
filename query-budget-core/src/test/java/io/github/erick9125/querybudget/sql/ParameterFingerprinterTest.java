package io.github.erick9125.querybudget.sql;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ParameterFingerprinterTest {

  private final ParameterFingerprinter fingerprinter = new ParameterFingerprinter();

  static Stream<Arguments> equalValues() {
    UUID uuid = UUID.randomUUID();
    return Stream.of(
        Arguments.of("a", new String("a")),
        Arguments.of(null, null),
        Arguments.of(1000L, Long.valueOf(1000L)),
        Arguments.of(new BigDecimal("1.50"), new BigDecimal("1.50")),
        Arguments.of(new byte[] {1, 2}, new byte[] {1, 2}),
        Arguments.of(new int[] {1, 2}, new int[] {1, 2}),
        Arguments.of(List.of("a", "b"), Arrays.asList("a", "b")),
        Arguments.of(uuid, UUID.fromString(uuid.toString())),
        Arguments.of(LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 2)),
        Arguments.of(new Timestamp(5), new Timestamp(5)));
  }

  @ParameterizedTest
  @MethodSource("equalValues")
  void equalValuesShareAFingerprint(Object first, Object second) {
    assertThat(fingerprint(first)).isEqualTo(fingerprint(second));
  }

  static Stream<Arguments> differentValues() {
    Timestamp nanos = new Timestamp(5);
    nanos.setNanos(5_000_001);
    return Stream.of(
        Arguments.of("1", 1),
        Arguments.of(null, "null"),
        Arguments.of("", null),
        Arguments.of(new byte[] {1}, new byte[] {2}),
        Arguments.of(List.of("ab", "c"), List.of("a", "bc")),
        Arguments.of("\ud800", "?"),
        Arguments.of(new Timestamp(5), nanos));
  }

  @ParameterizedTest
  @MethodSource("differentValues")
  void differentValuesHaveDifferentFingerprints(Object first, Object second) {
    assertThat(fingerprint(first)).isNotEqualTo(fingerprint(second));
  }

  @Test
  void valuesWithoutReliableEqualityNeverMatch() {
    ByteArrayInputStream stream = new ByteArrayInputStream(new byte[] {1});

    assertThat(fingerprint(stream)).isNotEqualTo(fingerprint(stream));
  }

  @Test
  void bindingOrderDoesNotMatterButPositionsDo() {
    QueryParameter one = new QueryParameter("1", "a");
    QueryParameter two = new QueryParameter("2", "b");

    String expected = fingerprinter.fingerprint(List.of(List.of(one, two)));

    assertThat(fingerprinter.fingerprint(List.of(List.of(two, one)))).isEqualTo(expected);
    assertThat(
            fingerprinter.fingerprint(
                List.of(List.of(new QueryParameter("1", "b"), new QueryParameter("2", "a")))))
        .isNotEqualTo(expected);
  }

  @Test
  void batchBoundariesAreSignificant() {
    QueryParameter value = new QueryParameter("1", "a");

    assertThat(fingerprinter.fingerprint(List.of(List.of(value), List.of(value))))
        .isNotEqualTo(fingerprinter.fingerprint(List.of(List.of(value, value))));
  }

  @Test
  void doesNotExposeValuesAndUsesAKeyPerInstance() {
    assertThat(fingerprint("secret")).matches("[0-9a-f]{64}");
    assertThat(fingerprint("secret"))
        .isNotEqualTo(
            new ParameterFingerprinter()
                .fingerprint(List.of(List.of(new QueryParameter("1", "secret")))));
    assertThat(new QueryParameter("1", "secret").toString()).doesNotContain("secret");
  }

  private String fingerprint(Object value) {
    return fingerprinter.fingerprint(List.of(List.of(new QueryParameter("1", value))));
  }
}
