package io.github.erick9125.querybudget.sql;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Array;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Turns bind values into keyed hashes that can be compared but not read back.
 *
 * <p>Each instance uses its own random key, so fingerprints are only comparable when they come from
 * the same instance. Values without a reliable notion of equality, such as streams, always produce
 * a different fingerprint and are therefore never reported as duplicates.
 */
public final class ParameterFingerprinter {

  private static final String ALGORITHM = "HmacSHA256";
  private static final SecureRandom RANDOM = new SecureRandom();

  private final SecretKeySpec key;
  private final AtomicLong opaqueValues = new AtomicLong();

  public ParameterFingerprinter() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    this.key = new SecretKeySpec(bytes, ALGORITHM);
  }

  /**
   * Fingerprints the parameters of one execution.
   *
   * @param parameterSets one entry per batch item, or a single entry for a regular execution
   */
  public String fingerprint(List<List<QueryParameter>> parameterSets) {
    Objects.requireNonNull(parameterSets, "parameterSets");
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (DataOutputStream output = new DataOutputStream(bytes)) {
      output.writeInt(parameterSets.size());
      for (List<QueryParameter> parameters : parameterSets) {
        List<QueryParameter> sorted =
            parameters.stream().sorted(Comparator.comparing(QueryParameter::key)).toList();
        output.writeInt(sorted.size());
        for (QueryParameter parameter : sorted) {
          writeText(output, parameter.key());
          writeValue(output, parameter.value());
        }
      }
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
    try {
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(key);
      return HexFormat.of().formatHex(mac.doFinal(bytes.toByteArray()));
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException(ALGORITHM + " is not available", exception);
    }
  }

  private void writeValue(DataOutputStream output, Object value) throws IOException {
    if (value == null) {
      writeText(output, "null");
      return;
    }
    if (value instanceof byte[] binary) {
      writeText(output, "bytes");
      output.writeInt(binary.length);
      output.write(binary);
      return;
    }
    if (value.getClass().isArray()) {
      int length = Array.getLength(value);
      writeText(output, value.getClass().getName());
      output.writeInt(length);
      for (int index = 0; index < length; index++) {
        writeValue(output, Array.get(value, index));
      }
      return;
    }
    if (value instanceof List<?> list) {
      writeText(output, "list");
      output.writeInt(list.size());
      for (Object element : list) {
        writeValue(output, element);
      }
      return;
    }
    String text = comparableText(value);
    if (text == null) {
      writeText(output, "opaque");
      output.writeLong(opaqueValues.incrementAndGet());
    } else {
      writeText(output, value.getClass().getName());
      writeText(output, text);
    }
  }

  private static String comparableText(Object value) {
    if (value instanceof Timestamp timestamp) {
      return timestamp.getTime() + ":" + timestamp.getNanos();
    }
    if (value instanceof Date date) {
      return Long.toString(date.getTime());
    }
    if (value instanceof Calendar calendar) {
      return calendar.getTimeInMillis() + ":" + calendar.getTimeZone().getID();
    }
    if (value instanceof Enum<?> constant) {
      return constant.name();
    }
    String packageName = value.getClass().getPackageName();
    boolean plainValue =
        value instanceof String
            || value instanceof Character
            || value instanceof Boolean
            || value instanceof UUID
            || (value instanceof Number
                && (packageName.equals("java.lang") || packageName.equals("java.math")))
            || packageName.equals("java.time");
    return plainValue ? value.toString() : null;
  }

  private static void writeText(DataOutputStream output, String text) throws IOException {
    output.writeInt(text.length());
    output.writeChars(text);
  }
}
