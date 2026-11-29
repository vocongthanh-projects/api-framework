---
trigger: always_on
description: Quy chuẩn thiết kế API test, module boundary, assertions, fixtures, cleanup, SQL/NoSQL và bảo mật.
---

# Quy chuẩn Kiểm thử API & Kiến trúc Dự án (API Testing Standards)

Quy tắc bắt buộc cho cả Kỹ sư kiểm thử và Trợ lý AI khi phát triển / bảo trì test suite:

---

## 1. TỔ CHỨC TEST THEO FEATURE VÀ MỤC ĐÍCH
- Nhóm test theo feature/bounded context hoặc workflow nghiệp vụ để người đọc tìm được hành vi cần kiểm tra.
- Không áp đặt một feature chỉ có đúng một test class. Có thể tách suite theo mục tiêu, rủi ro hoặc vòng đời khi việc tách làm rõ trách nhiệm; tránh cả một class khổng lồ lẫn một class cho từng endpoint/biến thể dữ liệu.
- Tên class mô tả feature hoặc workflow, ví dụ `CredentialApiTest`, `CredentialLifecycleTest`, `OrderSyncApiTest`.
- Phân nhóm TestNG theo phạm vi thực thi (`smoke`, `integration`, `database`) khi CI hoặc người chạy cần chọn nhóm; đây không phải lý do để nhân bản cùng một scenario thành nhiều test class.

---

### 1.1 NGUYÊN TẮC THIẾT KẾ DOMAIN API CLIENT VÀ RANH GIỚI MODEL
- **Mỗi Feature / Bounded Context có Domain Client chuyên trách**:
  - Đặt tên theo nghiệp vụ: `<Feature>Client` hoặc `<Subsystem><Feature>Client` khi cần phân biệt rõ hệ thống/cổng, ví dụ `CitizenReflectionClient`, `InternalReflectionClient`, `CitizenAuthClient`.
  - Một client có thể chứa nhiều thao tác/API thuộc cùng một feature và cùng một ranh giới dịch vụ; không tạo một client riêng cho từng endpoint nhỏ.
  - **CẤM God Client**: Không gom API của nhiều feature hoặc nhiều phân hệ độc lập vào một client chỉ vì chúng cùng thuộc một sản phẩm. Khi client bắt đầu gánh các trách nhiệm nghiệp vụ độc lập, tách theo feature/bounded context.
  - Client chỉ điều phối request/response của API domain qua `ApiClient`; không đặt assertion, kịch bản test hoặc logic của Test Suite vào client.
- **Model thuộc về ranh giới API sở hữu contract**:
  - Request/response DTO của phân hệ phải nằm trong model package do phân hệ đó quản lý. **CẤM** phân hệ này import DTO từ phân hệ độc lập khác (ví dụ `cbkc_internal` import `ExternalReflectionDetail` từ `cbkc_external`).
  - DTO thuộc service nằm trong package model của service owner; nơi dùng khác import từ owner. Service dùng xuyên portal có owner riêng tại `services/<service>/{client,model}/`. Contract cấp portal hoặc trung lập không thuộc service riêng đặt trong `contracts/<domain>/`. Không tạo `shared.model` chỉ vì có nhiều nơi import.
  - Khi tách client, chuyển các DTO liên quan, response envelope và kiểu lồng nhau cần thiết cùng ranh giới; không để lại import chéo gián tiếp.
- **Quan hệ giữa Client và Test Suite**:
  - Các suite của feature kiểm tra hành vi smoke, data-driven và CRUD/lifecycle bằng Domain Client tương ứng thay vì tự dựng request lặp lại.
  - Test Suite E2E/workflow có thể phối hợp nhiều Domain Client để đi qua nhiều phân hệ; không nhân bản endpoint logic sang một God Client hoặc tạo suite trùng feature chỉ để phân loại loại test.
- **Cấu trúc package theo domain và ownership**:
  - Consumer nhiều domain dùng một cấu trúc thống nhất: `portals/<portal>/modules/<module>/{client/<service>,model/<service>,tests}/`.
  - `portal` là một domain/hệ thống sản phẩm độc lập; `module` là nhóm chức năng/tab bên trong portal; `service` là nhóm endpoint cùng trách nhiệm trong module. HTTP verbs là thao tác trong client, không tạo package/client riêng theo verb.
  - Service client và model có package con cùng tên service. Nếu module chỉ có một service, vẫn giữ package service để nhất quán.
  - Workflow xuyên nhiều module/portal đặt tại `workflows/<workflow>/tests/`. Infrastructure consumer (`auth`, `base`, `config`, `data`, `runtime`) ở package gốc.
  - Contract cấp portal nhưng không thuộc service riêng đặt tại `portals/<portal>/contracts/<domain>/`; service dùng xuyên portal đặt dưới owner `services/<service>/{client,model}/`. Nơi dùng khác import từ owner.
  - Đây là package convention, không phải Maven module. Chỉ tạo Maven module/POM riêng khi cần boundary build, dependency hoặc release riêng.

---

## 2. ASSERT THEO CHUẨN BUSINESS & BÁO CÁO THẬT (KHÔNG NẮN THEO LOGIC SAI CỦA BACKEND)
- **Kiểm thử là tấm gương phản chiếu chất lượng thật**:
  - Assertion phải dựa hoàn toàn vào **Tài liệu đặc tả (BRD/PRD), Business Logic chuẩn, và Chuẩn HTTP RESTful**.
  - **TUYỆT ĐỐI KHÔNG "uốn nắn" Assertion để làm bài test xanh ảo**:
    - ❌ **CẤM**: Thấy Backend validate sai vẫn trả `200 OK` thì sửa assert thành `statusCode == 200` để cho test pass.
    - ❌ **CẤM**: Bỏ qua assert các trường dữ liệu bị thiếu hoặc sai lệch kiểu dữ liệu để "lách" qua kiểm thử.
    - ❌ **CẤM**: Viết logic workaround trong test code để che đậy lỗi của hệ thống.
  - ✅ **BẮT BUỘC**:
    - Assert nghiêm ngặt theo đúng Business & Status Code quy chuẩn (ví dụ: tạo mới thành công `201`/`200`, lỗi validate phải `400 Bad Request`, không có quyền `401`/`403`, không tìm thấy `404`).
    - Khi Backend xử lý sai, bài test **PHẢI BỊ FAIL**. Giữ nguyên failure và báo cáo BUG thực tế cho đội ngũ phát triển sửa lỗi.

### 2.1 Kiểm tra response chặt chẽ
- Với endpoint được kỳ vọng trả JSON, body rỗng, JSON lỗi, thiếu field bắt buộc hoặc sai kiểu dữ liệu phải làm test fail; không đặt assertion trong `if (!body.isBlank())` để bỏ qua trường hợp không có body.
- Không coi field `data` bị thiếu hoặc không phải array là kết quả rỗng. Xác nhận response envelope, `data` và kiểu dữ liệu trước khi kiểm tra số lượng phần tử.
- Với tìm kiếm, kiểm tra cả tổng số lượng và nội dung item khớp điều kiện theo contract. Với điều kiện không có kết quả, xác nhận response hợp lệ và count bằng 0.
- Không viết nhiều expected value thay thế nhau (ví dụ business code `0` hoặc `200`) nếu contract không quy định cả hai.

### 2.2 Khẳng định tính nhất quán tuyệt đối giữa List View và Detail View (List vs Detail Status Inconsistency is 100% Bug)
- **Thực tế kiểm thử**:
  - Mọi thực thể nghiệp vụ (hồ sơ, sự vụ, đơn hàng, yêu cầu) luôn có trạng thái hiển thị ở cả **Danh sách (List API)** và **Chi tiết (Detail API)**.
  - Trạng thái này (bao gồm cả mã trạng thái `status` và chuỗi hiển thị `statusText`) **BẮT BUỘC PHẢI GIỐNG NHAU 100%**.
  - Nếu ngoài List hiển thị một trạng thái nhưng khi truy vấn Detail lại hiển thị một trạng thái khác (hoặc ngược lại do lỗi cache, query từ read-replica lệch, hay worker cập nhật không đồng thời), thì **100% ĐÓ LÀ BUG CỦA HỆ THỐNG/BACKEND**.
- **Quy tắc kiểm thử**:
  - Đây không phải kiểm tra phụ hay edge case, mà là **logic testcase nghiệp vụ cơ bản, bắt buộc phải có trong mọi luồng kiểm thử trạng thái**, tuyệt đối không được bỏ sót.
  - Mọi kịch bản kiểm tra sau khi chuyển trạng thái (như `RECEIVED` -> `PROCESSING` -> `DONE`) hoặc kịch bản smoke/regression tra cứu chi tiết đều phải đối chiếu chéo giữa List View và Detail View.
  - Khi phát hiện sai lệch: Bài test **BẮT BUỘC PHẢI FAIL** với thông điệp rõ ràng:
    `[<Subsystem>] STATE INCONSISTENCY BUG DETECTED: Status in List view ('%s') does not match status in Detail view ('%s')`.
    Tuyệt đối không bỏ qua hoặc uốn nắn assertion để test pass.

### 2.3 Chủ Động Lên Tiếng Khi Phát Hiện Mâu Thuẫn Dữ Liệu Hoặc Luồng Nghiệp Vụ (Proactive Anomaly & Inconsistency Flagging)
- **Yêu cầu đối với Trợ lý AI và Kỹ sư kiểm thử**:
  - Khi phân tích dữ liệu nhận về từ API / Database hoặc quan sát payload request, nếu phát hiện bất kỳ sự mâu thuẫn nội tại hoặc phi lý nào giữa các trường dữ liệu (Data Inconsistency / Business Logic Conflict), AI **TUYỆT ĐỐI KHÔNG ĐƯỢC IM LẶNG** hay âm thầm uốn nắn kịch bản kiểm thử để che giấu lỗi.
  - AI **BẮT BUỘC PHẢI LẬP TỨC LÊN TIẾNG**, thông báo rõ ràng cho User:
    1. **Bản ghi vi phạm / Entity bị ảnh hưởng** (ID, mã tham chiếu, thời gian).
    2. **Cặp trường mâu thuẫn**: Chỉ rõ giá trị của trường $A$ xung đột với trường $B$ (Ví dụ: mã địa bàn không khớp tên địa bàn, trạng thái vi phạm xung đột giữa các bước, thông tin người dùng xung đột).
    3. **Phân tích rủi ro / Nghiệp vụ**: Giải thích vì sao dữ liệu này xung đột (ví dụ: dữ liệu do module AI map sai khi lưu DB, hay do dữ liệu test của môi trường staging bị clone/mock lệch).
  - Trong kịch bản kiểm thử: Viết assertions rõ ràng và fail có message chi tiết nếu tính toàn vẹn của dữ liệu bị phá vỡ.

### 2.4 CẤM FALLBACK CHE LỖI HOẶC LÀM TEST PASS GIẢ
- Test phải phản ánh đúng kết quả mà người dùng thực tế nhận được. Nếu API trả dữ liệu null/thiếu field, sai trạng thái, lỗi HTTP, không tìm thấy bản ghi hoặc không đồng bộ đúng, test phải fail tại assertion tương ứng và báo rõ lỗi.
- **CẤM** dùng nhánh dự phòng để đổi sang endpoint, actor, bản ghi, dữ liệu, trạng thái hoặc expected value khác sau khi luồng chính thất bại, nhằm giữ test xanh. Ví dụ: API tra cứu theo mã không có dữ liệu thì chuyển sang endpoint khác rồi coi như đạt; không thấy bản ghi cần cập nhật thì âm thầm lấy bản ghi bất kỳ; nhận `null` thì bỏ qua bước kiểm tra.
- **CẤM** bỏ qua assertion bằng `if (status == 200)`, `if (value != null)`, `ifPresent(...)`, `hasNonNull(...)` hoặc `catch` rồi tiếp tục khi điều kiện đó là điều test đang cần xác minh. Hãy assert status/field bắt buộc trước, sau đó mới kiểm tra giá trị. Chỉ dùng điều kiện để rẽ nhánh khi chính điều kiện đó là một phần của đặc tả test và mọi nhánh đều có assertion rõ ràng.
- **CẤM** nới lỏng kết quả bằng nhiều giá trị thay thế (`DONE || PROCESSED`), default khi đọc response (`asText(defaultValue)`), hoặc assertion tổng quát chỉ xác nhận response không null, nếu contract không cho phép các kết quả đó.
- Khi precondition không tồn tại hoặc fixture không hợp lệ, test phải fail rõ ràng. Chỉ được tạo fixture thay thế nếu đó là bước chuẩn bị được khai báo trước trong chính kịch bản; fixture phải được xác minh đúng trạng thái ban đầu, và không được thay đổi âm thầm mục tiêu hoặc ý nghĩa nghiệp vụ của test.
- Polling/eventually và retry có giới hạn được phép để chờ cùng một điều kiện nghiệp vụ cuối cùng (ví dụ đồng bộ bất đồng bộ). Hết timeout hoặc hết retry mà điều kiện chưa đạt thì test phải fail; không đổi điều kiện mong đợi hay chuyển sang kết quả dễ đạt hơn. Retry ở tầng HTTP phải tuân thủ policy an toàn của framework, không biến response lỗi thành pass.
- **Phạm vi UI automation:** fallback giữa các selector/locator để tìm cùng một control UI có thể dùng khi selector chính không ổn định, miễn là locator thay thế cùng đại diện cho control và hành động nghiệp vụ dự kiến. Đây là fallback định vị phần tử; không được dùng để thay đổi kết quả kỳ vọng hoặc che lỗi nghiệp vụ/API phía sau thao tác UI.
- Ví dụ đúng: `response.requireStatus(200); Assert.assertNotNull(response.value()); Assert.assertEquals(response.value().status(), expectedStatus);` Nếu endpoint hoặc dữ liệu bắt buộc không đáp ứng, để test fail và ghi nhận lỗi thay vì chuyển qua nhánh thành công giả.

### 2.5 NGUYÊN TẮC DỰ ÁN MỚI & BÁO CÁO THAY ĐỔI DỮ LIỆU (NEW PROJECT EVOLUTION & DATA DRIFT REPORTING)
- **Bối cảnh thực tế trong dự án mới**:
  - Khi triển khai dự án kiểm thử mới, mục tiêu cốt lõi ban đầu là **ráp nối toàn bộ API để đi full luồng E2E hoàn chỉnh** theo đúng tài liệu đặc tả nghiệp vụ chuẩn (BRD/PRD).
  - Dữ liệu trên môi trường phát triển (Dev) hoặc Staging trong giai đoạn này thường **chưa hoàn thiện, còn thiếu hoặc mang tính chất giả lập** (ví dụ: dữ liệu giả lập từ hệ thống tích hợp bên thứ ba/VMS/Camera, mã địa bàn test gán tạm thời, luồng nghiệp vụ backend đang được liên tục chỉnh sửa, fix bug hoặc cập nhật).
  - Sau một thời gian (ví dụ 1 tuần, 1 tháng sau), dữ liệu thực tế trên môi trường có thể bị reset, làm sạch, hoặc backend đã cập nhật luồng xử lý mới (Data Drift / Flow Evolution).
- **Nguyên tắc hành xử bắt buộc đối với Kỹ sư kiểm thử và Trợ lý AI**:
  1. **Tuyệt đối không nắn assertion theo dữ liệu sai**: Luôn giữ assertion theo đúng Business Logic chuẩn và đặc tả HTTP RESTful chuẩn. Khi dữ liệu môi trường sai, bài test phải fail để phản ánh đúng thực tế.
  2. **Khi Test Case FAIL do Assertion — CẤM tự ý sửa assertion để ép xanh**:
     - ❌ **NGHIÊM CẤM**: Tự ý sửa expected value, nới lỏng assertion hoặc bỏ qua trường dữ liệu fail chỉ để bài test pass ảo.
     - ✅ **BẮT BUỘC PHẢI BÁO CÁO NGAY CHO USER**: Nêu rõ test case bị fail, giá trị mong đợi (Expected) theo nghiệp vụ chuẩn, giá trị thực tế nhận được từ API (Actual), và yêu cầu User kiểm tra lại môi trường vì tại thời điểm kiểm thử, dữ liệu hoặc luồng nghiệp vụ có thể đã được backend cập nhật hoặc thay đổi.
  3. **Tách biệt giữa Lỗi Hệ Thống (Bug) và Thay Đổi Yêu Cầu (Requirement Drift)**:
     - Failure từ assertion là bằng chứng kiểm thử quan trọng giúp User nhận biết: Đây là BUG Backend cần đội phát triển sửa lại, hay là Yêu cầu nghiệp vụ mới đã thay đổi cần cập nhật lại kịch bản kiểm thử.

### 2.6 PHẠM VI KIỂM THỬ TRƯỜNG DỮ LIỆU: ĐẶC TẢ BA VS HIỂN THỊ UI (FIELD ASSERTION SCOPE: BA CONTRACT VS UI PRESENTATION)
- **Nguyên tắc cốt lõi (Tối thiểu phải luôn nhắc User)**:
  - Khi phân tích kịch bản kiểm thử hoặc thiết kế các assertion kiểm tra cấu trúc dữ liệu của API, AI **BẮT BUỘC PHẢI LUÔN NHẮC USER NGUYÊN TẮC**:
    1. **Trường hợp BA có define rõ ràng danh sách field dưới BE**:
       - Chỉ khi tài liệu đặc tả (BRD/PRD/API Contract/Tech Spec) có định nghĩa rõ ràng, cụ thể các trường (fields) bắt buộc phải có dưới Backend trong payload response $ightarrow$ Lúc đó mới assert và kiểm tra kỹ lưỡng từng field để đối chiếu khớp 100% với contract backend.
    2. **Trường hợp BA KHÔNG define chi tiết từng field BE**:
       - Khi tài liệu đặc tả chỉ mô tả màn hình giao diện (UI/UX) mà không định nghĩa chi tiết từng field backend $ightarrow$ Phạm vi kiểm thử **BẮT BUỘC TẬP TRUNG CHECK CÁC FIELD ĐƯỢC HIỂN THỊ VỀ MẶT UI**.
       - Mọi thông tin hiển thị trên giao diện người dùng (ví dụ: Mã định danh, Tên hiển thị, Thời gian ghi nhận, Địa điểm, Trạng thái xử lý, Người phụ trách...) bắt buộc phải có trường dữ liệu tương ứng trong API response và trả về chính xác để UI render.
       - Tuyệt đối không tự ý suy đoán hoặc viết assertion ép buộc những trường kỹ thuật nội bộ không được BA mô tả và cũng không hiển thị trên UI.

---

## 3. LUÔN KIỂM TRA TRẠNG THÁI TRƯỚC VÀ SAU ACTION (BEFORE - ACTION - AFTER VERIFICATION)
- **Nguyên tắc "3 Bước Xác Thực Trạng Thái" cho mọi thao tác biến đổi dữ liệu (C-U-D)**:
  - Tuyệt đối không chỉ tin tưởng vào mã HTTP response (`200 OK`) từ API. Bắt buộc đối chiếu trạng thái thực tế tại Database / Hệ thống trước và sau khi hành động xảy ra.
- **Quy trình chuẩn**:
  1. **BEFORE (Trước khi tác động)**:
     - Kiểm tra trạng thái xuất phát điểm:
       - *Create*: Xác nhận bản ghi chưa tồn tại (count = 0 hoặc query không ra).
       - *Update/Patch*: Xác nhận bản ghi đang mang giá trị cũ $A$.
       - *Delete*: Xác nhận bản ghi đang tồn tại và hợp lệ trong Database trước khi gọi xóa.
  2. **ACTION (Thực thi hành động)**:
     - Gọi API endpoint (POST, PUT, PATCH, DELETE) và kiểm tra HTTP status code + response format.
  3. **AFTER (Sau khi tác động)**:
     - Kiểm chứng trực tiếp tại Database (hoặc API query độc lập):
       - *Create*: Bản ghi đã được ghi vào Database với đúng schema, đúng giá trị các trường.
       - *Update/Patch*: Chỉ các trường được chỉ định bị thay đổi sang giá trị mới $B$, các trường khác giữ nguyên.
       - *Delete*: Kiểm tra bản ghi đã bị xóa sạch (Hard Delete: `count == 0` trong DB) hoặc chuyển cờ `is_deleted = true` (nếu nghiệp vụ quy định Soft Delete).
- **Mục tiêu**: Phát hiện triệt để các lỗi "ngầm" (API trả thành công nhưng Database không lưu, lưu thiếu trường, hoặc không xóa thật sự).

### 3.1 Cleanup phải đáng tin cậy và không xóa nhầm
- Đăng ký cleanup ngay sau khi lấy được ID resource. Chỉ cleanup ID do chính test run tạo và track; không quét/xóa theo prefix chung trên môi trường dùng chung.
- Không xóa ID khỏi danh sách theo dõi trong `finally`. Chỉ bỏ ID sau khi API xác nhận xóa và trạng thái sau xóa đã được kiểm chứng.
- Không nuốt exception, không chỉ ghi log rồi pass, và không xóa danh sách ID còn lỗi. Cleanup thất bại phải làm test/class fail; class-level cleanup có thể retry các ID còn track.
- Tránh gọi DELETE lần hai cho resource đã được xóa và xác minh thành công; cleanup hook cần kiểm tra trạng thái tracking trước khi gọi.
- Nếu assertion hỏng trước khi lấy được ID sau thao tác tạo, thiết kế test nên lấy ID từ create response hoặc có cơ chế cleanup có giới hạn theo run ID riêng, không dùng prefix dùng chung.

---

## 4. TÁCH BIỆT TUYỆT ĐỐI CODE LOGIC VÀ TEST DATA (KHÔNG HARDCODE TRONG CODE)
- **Code kiểm thử chỉ chứa Logic Điều khiển & Khẳng định (Assertions)**:
  - Thân hàm `@Test` và Client code đóng vai trò bộ khung thực thi (Executor).
  - **Tuyệt đối không nhúng Test Data vào trong Code Logic**:
    - ❌ **CẤM**: Hardcode chuỗi JSON payload, giá trị magic string, email, phone, tên test cụ thể trong thân hàm Java.
    - ❌ **CẤM**: Viết câu lệnh `if-else` cứng để kiểm tra riêng cho từng giá trị dữ liệu cụ thể trong code.
  - ✅ **BẮT BUỘC**:
    - Dữ liệu kiểm thử, kịch bản, case biên, boundary values, expected status phải tách riêng vào file:
      - `src/test/resources/testdata/<feature>.csv` cho Data-Driven Testing qua `CsvDataProvider`.
      - `src/test/resources/payloads/` hoặc JSON template cho các payload phức tạp.
    - Câu truy vấn database nằm trong:
      - `src/test/resources/nosql/<query>.json` cho NoSQL/MongoDB.
      - `src/test/resources/sql/<query>.sql` cho SQL/Relational DB.
    - Sử dụng placeholder `${param}` hoặc `{{param}}` để nạp tham số động vào dữ liệu/truy vấn.
- Không dùng fallback chứa dữ liệu kịch bản trong Java (`asText("...")`, magic number, default tên/value, fallback URL/domain). Field bắt buộc thiếu trong resource/config phải báo lỗi rõ ràng qua `require()` để fixture lỗi không biến thành một kịch bản khác.
- Tuyệt đối không hardcode `wardCode`, mã tỉnh (`provinceCode`), tên tỉnh hay toạ độ địa bàn trong Java code. Toàn bộ thông tin địa bàn hành chính phải được đưa ra `src/test/resources/testdata/<feature>.csv` hoặc quản lý qua `Config.TestLocation` nạp từ `test.location.*` trong `config-local.properties`.
- Chỉ giữ trong Java các hằng số thuộc contract/schema (HTTP path, tên field, enum protocol); URL, portal/tenant/environment ID, credential và mọi expected/test value phải đến từ config hoặc fixture phù hợp.
- Tách dữ liệu test khỏi config: expected status, keyword, payload value và boundary case nằm trong fixture; endpoint, tenant code, timeout môi trường và credential nằm trong config.

---

## 5. QUY CHUẨN NGÔN NGỮ: CODE TIẾNG ANH TOÀN BỘ — COMMENT TIẾNG VIỆT
- **Toàn bộ Code thực thi viết bằng Tiếng Anh (100% English Code)**:
  - Tên class, interface, method, biến, hằng số, enum, model, builder, payload key.
  - Tên test method (theo chuẩn `createsCredentialSuccessfully`, `verifiesHardDeleteInMongoDb`, v.v.).
  - Các thông điệp Assertion và log runtime (`Assert.assertEquals(actual, expected, "Credential document must exist in MongoDB")`).
  - Tên file tài nguyên (`.csv`, `.json`, `.sql`), tên branch, git commit messages.
  - Mục đích: Đảm bảo tính chuẩn hóa quốc tế, chuyên nghiệp và tương thích hoàn toàn với các công cụ CI/CD, linter, report parser.
- **Toàn bộ Comment & Chú thích viết bằng Tiếng Việt (Vietnamese Comments)**:
  - JavaDoc mô tả mục đích của Class, Method, Test Suite.
  - Comment từng bước thực hiện (Step 1: Tạo credential qua API; Step 2: Xác thực trạng thái ban đầu tại MongoDB...).
  - Giải thích lý do nghiệp vụ, logic phức tạp, cảnh báo kỹ thuật hoặc edge case.
  - Mục đích: Giúp đội ngũ QC/QA và Developers người Việt nắm bắt luồng kiểm thử ngay lập tức mà không gặp rào cản ngôn ngữ.

---

## 6. TRUY VẤN DATABASE: SỬ DỤNG MODULE CHUẨN TỪ FRAMEWORK
- **Sử dụng module chuẩn của Framework**:
  - Dùng `vn.ots.qc.api:framework-nosql` (`NoSqlClient`, `NoSqlQueryLoader`, `NoSqlConfig`); không khai báo MongoDB driver trực tiếp trong consumer nếu đã được kéo bắc cầu từ module này.
  - Dùng `framework-sql` cho JDBC API. Vì module trung lập vendor không đóng gói JDBC driver, consumer khai báo driver đúng loại database theo version được tổ chức phê duyệt và quản lý version tập trung.
- **Database chỉ dùng để READ/VERIFY trong kiểm thử**:
  - Thao tác xóa hoặc dọn dẹp dữ liệu phải đi qua API của ứng dụng để mô phỏng đúng luồng người dùng thực tế. Không xóa tắt trực tiếp bằng lệnh DB DELETE.

---

## 7. CẤU TRÚC PACKAGE CONSUMER CHUẨN

Glossary: `portal` là domain/hệ thống sản phẩm; `module` là nhóm chức năng/tab trong portal; `service` là nhóm endpoint cùng trách nhiệm trong module; Maven module là project con có POM riêng.

```text
src/test/java/<package_root>/
├── auth/                         # auth adapter/session của consumer
├── base/                         # base test và wiring của consumer
├── config/                       # config consumer
├── data/                         # data provider/fixture loader
├── runtime/                      # runtime factories
├── portals/
│   └── <portal>/
│       ├── contracts/<domain>/model/ # contract portal không thuộc service riêng
│       └── modules/
│           └── <module>/
│               ├── client/<service>/
│               ├── model/<service>/
│               └── tests/
├── services/<service>/{client,model}/ # owner service dùng xuyên portal
├── contracts/<domain>/model/    # contract trung lập không thuộc service riêng
└── workflows/<workflow>/tests/   # kịch bản phối hợp nhiều module/portal

src/test/resources/
├── config.properties
├── nosql/                        # query NoSQL (.json)
├── sql/                          # query SQL (.sql)
└── testdata/                     # CSV/JSON payload fixtures
```

Mỗi client/model thuộc module và service sở hữu contract. Suite feature nằm trong module; suite phối hợp nhiều module/portal nằm trong `workflows/`. Không tạo package theo HTTP verb, không gom DTO không liên quan vào một model folder toàn cục và không tạo Maven module chỉ để phân nhóm package.
---

## 8. BẢO MẬT & THỰC THI AN TOÀN
- Không hardcode credentials, secrets, tokens, domain/IP thật trong Git.
- Cấu hình nhạy cảm nằm ở `config-local.properties` (gitignored) hoặc biến môi trường.
- AI không tự ý thực thi các lệnh tấn công mạng/quét trực tiếp ngoài phạm vi cho phép.

---

## 9. LUỒNG NGHIỆP VỤ TRẢI DÀI ĐA HỆ THỐNG (CROSS-SYSTEM E2E — KHÔNG CHỈ VIẾT CRUD ĐƠN LẺ)
- **Tư duy hành trình nghiệp vụ xuyên hệ thống:** Không chỉ dừng ở happy path CRUD trên 1 endpoint đơn lẻ. Khi nghiệp vụ đi qua nhiều phân hệ/phần mềm, bắt buộc thiết kế test trong `workflows/<workflow>/tests/`.
- **Mẫu 1 — Chuỗi liên thông đa hệ thống qua API (`Hệ thống A -> Hệ thống B -> Hệ thống C`):**
  - Toàn bộ hành trình tạo/điều phối ở A -> chuyển tiếp/xử lý ở B -> nhận/cập nhật trạng thái ở C -> đồng bộ ngược về A phải chạy end-to-end bằng **API workflow**, kiểm chứng chuyển trạng thái (state machine), idempotency, bounded polling (tuyệt đối không `Thread.sleep`), lan truyền lỗi và cleanup dữ liệu cuối luồng.
- **Mẫu 2 — Phối hợp Hybrid với tầng UI (`Hệ thống A [API] <-> Hệ thống B [UI]`):**
  - Khi bài toán cần kiểm tra giao diện ở phần mềm B dựa trên dữ liệu đổ từ phần mềm A (ví dụ cổng điều hành A đẩy dữ liệu xuống app mobile B và ngược lại): tầng API chịu trách nhiệm **seed/trigger dữ liệu chuẩn từ A** và **verify dữ liệu đồng bộ ngược về A** sau khi UI ở B thao tác, tránh dùng UI click dây chuyền mong manh qua 2 hệ thống độc lập.
- **Thiếu ngữ cảnh nguồn dữ liệu đầu vào (Luật chống Loop & Hỏi Human):**
  - Khi ticket AC viết ngắn gọn (ví dụ "Xử lý sự vụ / Từ chối sự vụ") mà không rõ dữ liệu sinh ra từ đâu: (1) tra mục `flows` (`seedRef`) trong `.plane-automation.json` và đọc đúng file code thật đó; (2) nếu chưa có, tìm tối đa **1 lượt** trong `workflows/` và `parent`/`relations` trên Plane; (3) nếu vẫn chưa rõ, **DỪNG NGAY và hỏi QC** (tối đa 3 câu ngắn: nguồn sinh dữ liệu/API, role tạo & xử lý, yêu cầu đồng bộ ngược). Cấm tuyệt đối loop tìm kiếm lan man hoặc tự bịa endpoint.

---

## 10. ĐỘ PHỦ TESTCASE & GIAO THỨC KHI GẶP CASE KHÔNG THỂ AUTOMATION
- **5 nhóm độ phủ bắt buộc khi sinh testcase từ requirement/Plane:**
  1. **Happy Path:** Đúng Acceptance Criteria chính.
  2. **Validation & Boundary:** Rỗng, sai kiểu/định dạng, vượt biên độ dài, trùng lặp, chuyển trạng thái sai luồng.
  3. **Auth & RBAC Negative:** `401`/`403`, từ chối truy cập chéo role/tenant/phân hệ.
  4. **State Persistence & Cleanup:** Kiểm chứng Before–Action–After (kèm SQL/NoSQL nếu có) và dọn sạch bản ghi test tự tạo.
  5. **Cross-System Propagation:** Kiểm chứng liên thông `A -> B -> C` hoặc phối hợp Hybrid `A [API] <-> B [UI]` khi nghiệp vụ trải dài nhiều hệ thống.
- **Khi gặp case KHÔNG thể làm Automation (tuyệt đối không fake pass và không bỏ sót im lặng):**
  - **Cấm:** Không bypass CAPTCHA/bảo mật, không hạ assertion, không viết test giả cho qua.
  - **Phân loại rõ nguyên nhân bị chặn (Category + Severity):**
    - `MANUAL_ONLY`: CAPTCHA, sinh trắc học phần cứng, cảm biến vật lý, OTP SMS/ngân hàng thật không có test hook.
    - `NEEDS_TESTABILITY_HOOK`: Thiếu API seed/cleanup, thiếu cơ chế bypass OTP ở staging, thiếu test hook từ Dev.
    - `BLOCKED_BY_SPEC`: AC mâu thuẫn/thiếu rõ ràng, thiếu Swagger/API contract.
    - **Quy tắc phân luồng xử lý (`critical` vs `non_critical`):**
      - `critical`: Bị kẹt ngay trên **luồng happy path A–Z cốt lõi** (không auth được, thiếu API/seed cốt lõi, thiếu contract chính) → ghi vào `qa_record_gap` (`severity: 'critical'`) và **DỪNG NGAY để hỏi Human** trước khi đi tiếp.
      - `non_critical`: Chỉ kẹt ở **nhánh phụ / edge case / partial hook** không ảnh hưởng happy path A–Z → ghi vào `qa_record_gap` (`severity: 'non_critical'`), **tiếp tục đi hết luồng automation → verify → CI/CD**, rồi báo cáo tổng hợp sau khi chạy qua Bug Triage Hub + Telegram.
  - **Báo cáo minh bạch cho QC:** Xuất tách bạch danh sách **Automated Cases** và **Manual / Blocked Cases** (`Critical` vs `Non-Critical`, kèm bước test tay + đề xuất cụ thể cho Dev/BA để tháo gỡ).
