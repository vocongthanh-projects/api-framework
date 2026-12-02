package vn.ots.qc.api.core.wait;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;
import vn.ots.qc.api.core.context.TestContext;
import vn.ots.qc.api.core.context.TestContextHolder;
import vn.ots.qc.api.core.security.Redactor;
import vn.ots.qc.api.core.trace.StepTrace;

/**
 * Bounded condition poller for asynchronous API state transitions and eventual consistency (Pattern
 * A / Pattern B cross-system workflows). Replaces fixed {@code Thread.sleep} calls.
 */
public final class BoundedPoller {
  private static final Redactor REDACTOR = new Redactor();

  private BoundedPoller() {}

  public static <T> T pollUntil(
      String description,
      Duration timeout,
      Duration interval,
      Supplier<T> action,
      Predicate<T> predicate) {
    Objects.requireNonNull(description, "description is required");
    Objects.requireNonNull(timeout, "timeout is required");
    Objects.requireNonNull(interval, "interval is required");
    Objects.requireNonNull(action, "action is required");
    Objects.requireNonNull(predicate, "predicate is required");
    if (timeout.isZero() || timeout.isNegative()) {
      throw new IllegalArgumentException("timeout must be positive");
    }
    if (interval.isZero() || interval.isNegative()) {
      throw new IllegalArgumentException("interval must be positive");
    }

    Instant startedAt = Instant.now();
    long deadlineNanos = System.nanoTime() + timeout.toNanos();
    T lastValue = null;

    try {
      while (System.nanoTime() < deadlineNanos) {
        lastValue = action.get();
        if (predicate.test(lastValue)) {
          recordStepIfActive(startedAt, "poll: " + description, "PASSED", null);
          return lastValue;
        }
        long remainingMillis = (deadlineNanos - System.nanoTime()) / 1_000_000L;
        if (remainingMillis <= 0) {
          break;
        }
        long sleepMillis = Math.min(interval.toMillis(), remainingMillis);
        if (sleepMillis > 0) {
          Thread.sleep(sleepMillis);
        }
      }
      String failure =
          description
              + " was not satisfied within "
              + timeout.toMillis()
              + "ms (last value: "
              + REDACTOR.text(String.valueOf(lastValue))
              + ")";
      recordStepIfActive(startedAt, "poll: " + description, "FAILED", failure);
      throw new AssertionError(failure);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      recordStepIfActive(startedAt, "poll: " + description, "FAILED", "Interrupted");
      throw new IllegalStateException("Interrupted while polling: " + description, interrupted);
    }
  }

  private static void recordStepIfActive(
      Instant startedAt, String description, String status, String error) {
    TestContext current = TestContextHolder.getOrNull();
    if (current != null) {
      long durationMillis = Math.max(0L, Duration.between(startedAt, Instant.now()).toMillis());
      current.recordStep(
          new StepTrace(
              startedAt,
              description,
              durationMillis,
              status,
              error == null ? null : REDACTOR.text(error)));
    }
  }
}
