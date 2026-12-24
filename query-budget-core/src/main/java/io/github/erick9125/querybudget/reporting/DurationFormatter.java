package io.github.erick9125.querybudget.reporting;

import java.math.BigDecimal;
import java.time.Duration;

/** Renders durations as milliseconds without truncating the fractional part. */
public final class DurationFormatter {

  private DurationFormatter() {}

  public static String toMillis(Duration duration) {
    BigDecimal millis =
        BigDecimal.valueOf(duration.getSeconds())
            .movePointRight(3)
            .add(BigDecimal.valueOf(duration.getNano(), 6));
    return millis.stripTrailingZeros().toPlainString() + " ms";
  }
}
