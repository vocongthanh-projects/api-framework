package vn.ots.qc.api.core.trace;

import java.time.Instant;
import java.util.Objects;

/** Immutable trace entry for a logical step executed within an API test or workflow. */
public record StepTrace(
    Instant timestamp, String description, long durationMillis, String status, String error) {
  public StepTrace {
    Objects.requireNonNull(timestamp, "timestamp is required");
    if (description == null || description.isBlank()) {
      throw new IllegalArgumentException("description is required");
    }
    Objects.requireNonNull(status, "status is required");
  }
}
