package vn.ots.qc.api.core.wait;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;
import vn.ots.qc.api.core.context.TestContext;
import vn.ots.qc.api.core.context.TestContextHolder;

/**
 * Kiểm thử bộ chờ có cận trên {@link BoundedPoller} và ghi nhận {@code StepTrace} vào {@link
 * TestContext}.
 */
public class BoundedPollerTest {
  @AfterMethod
  public void clearContext() {
    TestContextHolder.clear();
  }

  @Test(
      description =
          "POL1.1 Dừng ngay khi điều kiện thoả mãn và ghi nhận StepTrace PASSED vào TestContext")
  public void resolvesImmediatelyWhenPredicateMatchesAndRecordsStep() {
    // step 1 — "Khởi tạo TestContext và gọi pollUntil đợi biến đếm chạm mốc 3."
    TestContext context = new TestContext("poller-pass");
    TestContextHolder.set(context);
    AtomicInteger counter = new AtomicInteger();

    int result =
        BoundedPoller.pollUntil(
            "chờ trạng thái đồng bộ đạt 3",
            Duration.ofSeconds(2),
            Duration.ofMillis(15),
            counter::incrementAndGet,
            val -> val >= 3);

    // step 2 — "Xác nhận giá trị trả về đúng bằng 3 và TestContext lưu 1 StepTrace PASSED."
    Assert.assertEquals(result, 3);
    Assert.assertEquals(context.steps().size(), 1);
    Assert.assertEquals(context.steps().get(0).status(), "PASSED");
    Assert.assertEquals(context.steps().get(0).description(), "poll: chờ trạng thái đồng bộ đạt 3");
  }

  @Test(
      description =
          "POL1.2 Ném AssertionError có che bí mật khi quá thời gian chờ và ghi StepTrace FAILED")
  public void failsCleanlyWithRedactionOnTimeout() {
    // step 1 — "Khởi tạo TestContext và gọi pollUntil với giá trị chứa Bearer token không bao giờ
    // khớp."
    TestContext context = new TestContext("poller-timeout");
    TestContextHolder.set(context);

    AssertionError thrown =
        Assert.expectThrows(
            AssertionError.class,
            () ->
                BoundedPoller.pollUntil(
                    "chờ tiến trình nền hoàn tất",
                    Duration.ofMillis(60),
                    Duration.ofMillis(15),
                    () -> "Authorization: Bearer super-secret-jwt-token",
                    val -> false));

    // step 2 — "Xác nhận thông báo lỗi và StepTrace đã che token nhạy cảm thành <redacted>."
    Assert.assertFalse(thrown.getMessage().contains("super-secret-jwt-token"));
    Assert.assertEquals(context.steps().size(), 1);
    Assert.assertEquals(context.steps().get(0).status(), "FAILED");
  }
}
