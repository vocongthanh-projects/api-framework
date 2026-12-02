package vn.ots.qc.consumer.template.portals.sample.modules.items.tests;

import org.testng.Assert;
import org.testng.annotations.Test;
import vn.ots.qc.api.core.auth.Actor;
import vn.ots.qc.api.fixture.UniqueData;
import vn.ots.qc.consumer.template.base.BaseProjectApiTest;
import vn.ots.qc.consumer.template.data.CsvDataProvider;
import vn.ots.qc.consumer.template.portals.sample.modules.items.model.items.CreateItemRequest;

/**
 * Kiểm thử API hướng dữ liệu (CSV Data-Driven) theo chuẩn FLI.
 *
 * <p>DỮ LIỆU — Đọc bộ dữ liệu từ {@code sample-items.csv}, sinh tên duy nhất và dọn sạch từng bản
 * ghi sau test.
 */
public final class CsvDataDrivenApiTest extends BaseProjectApiTest {
  @Test(
      dataProvider = "sampleItems",
      dataProviderClass = CsvDataProvider.class,
      groups = "smoke",
      description = "API0.2 Tạo bản ghi API theo từng dòng dữ liệu CSV và dọn sạch tự động")
  public void createsItemsFromCsv(String caseName, String itemName, int expectedStatus) {
    // step 1 — "Gửi yêu cầu tạo bản ghi theo dòng dữ liệu CSV và kiểm tra mã trạng thái kỳ vọng."
    var created =
        sampleClient()
            .createItem(Actor.anonymous(), new CreateItemRequest(UniqueData.value(itemName + "-")))
            .requireStatus(expectedStatus);
    String itemId = created.json().path("id").asText();
    Assert.assertFalse(itemId.isBlank(), "case: " + caseName);

    // step 2 — "Đăng ký xoá bản ghi vừa tạo vào sổ dọn dẹp tài nguyên."
    resources()
        .register(
            "sample-item-" + caseName,
            itemId,
            () -> sampleClient().deleteItem(Actor.anonymous(), itemId).requireStatus(200));
  }
}
