package vn.ots.qc.consumer.template.portals.sample.modules.items.tests;

import org.testng.Assert;
import org.testng.annotations.Test;
import vn.ots.qc.api.core.auth.Actor;
import vn.ots.qc.api.fixture.UniqueData;
import vn.ots.qc.consumer.template.base.BaseProjectApiTest;
import vn.ots.qc.consumer.template.portals.sample.modules.items.model.items.CreateItemRequest;

/**
 * Kiểm thử khói (Smoke Test) API mẫu theo chuẩn FLI.
 *
 * <p>DỮ LIỆU — Tạo bản ghi riêng biệt qua {@code UniqueData} và đăng ký xoá tự động qua {@code
 * resources()}.
 */
public final class SmokeApiTest extends BaseProjectApiTest {
  @Test(
      groups = "smoke",
      description = "API0.1 Kiểm tra endpoint health và tạo mới bản ghi mẫu kèm dọn dẹp tự động")
  public void callsTheInProcessSampleApi() {
    Actor actor = Actor.anonymous();

    // step 1 — "Gọi endpoint kiểm tra sức khoẻ hệ thống (/health) và xác nhận HTTP 200 cùng trace."
    var response = sampleClient().health(actor);
    response.requireStatus(200);
    Assert.assertEquals(response.json().path("status").asText(), "ok");
    Assert.assertEquals(context().traces().size(), 1);

    // step 2 — "Tạo mới bản ghi mẫu với tên duy nhất và đăng ký dọn dẹp tự động vào
    // ResourceLedger."
    var created =
        sampleClient()
            .createItem(actor, new CreateItemRequest(UniqueData.value("template-item-")))
            .requireStatus(201);
    String itemId = created.json().path("id").asText();
    resources()
        .register(
            "sample-item",
            itemId,
            () -> sampleClient().deleteItem(actor, itemId).requireStatus(200));
  }
}
