package vn.ots.qc.consumer.template.tests;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.testng.Assert;
import org.testng.annotations.Test;
import vn.ots.qc.api.sql.SqlClient;

/**
 * Kiểm thử kết nối cơ sở dữ liệu chỉ-đọc theo chuẩn FLI (chỉ kích hoạt khi chạy profile {@code
 * -Pdatabase-tests}).
 *
 * <p>DỮ LIỆU — Thực thi câu truy vấn chỉ-đọc {@code /sql/database-smoke.sql} mà không biến đổi dữ
 * liệu DB.
 */
public final class DatabaseSmokeTest {
  @Test(
      groups = "database",
      description = "DB0.1 Thực thi câu truy vấn kiểm tra kết nối cơ sở dữ liệu chỉ-đọc")
  public void executesReadOnlySmokeQuery() throws IOException, java.sql.SQLException {
    // step 1 — "Đọc nội dung câu truy vấn kiểm tra từ tài nguyên /sql/database-smoke.sql."
    String sql;
    try (var input = getClass().getResourceAsStream("/sql/database-smoke.sql")) {
      if (input == null) throw new IllegalStateException("Missing /sql/database-smoke.sql");
      sql = new String(input.readAllBytes(), StandardCharsets.UTF_8).trim();
    }

    // step 2 — "Mở kết nối SqlClient từ biến môi trường và xác nhận kết quả truy vấn trả về 1."
    try (SqlClient client = SqlClient.fromEnvironment()) {
      Assert.assertEquals(client.queryForLong(sql), 1L);
    }
  }
}
