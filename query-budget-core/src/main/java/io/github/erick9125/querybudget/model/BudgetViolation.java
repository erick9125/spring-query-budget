package io.github.erick9125.querybudget.model;

import java.util.Objects;

public record BudgetViolation(
    BudgetViolationType type, String message, long actual, long expected) {

  public BudgetViolation {
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(message, "message");
  }
}
