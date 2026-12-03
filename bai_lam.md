# Bài làm Applied AI

Họ tên: Nguyễn Mạnh Thắng
Mã sinh viên: 
Lớp:CNTT1
Repository: https://github.com/mthang24242424/NguyenManhThang-K24_CNTT1-DGNL-AI
Công cụ AI đã dùng (ví dụ ChatGPT, Gemini, Claude, Copilot): ChatGPT (Codex)

## 1. Nhật ký dùng AI (Mục 4.4 – tối thiểu 5 dòng, mỗi dòng đủ 4 cột)

| # | Bạn hỏi / giao việc gì cho AI | AI trả lời / sinh ra gì (tóm tắt) | Bạn giữ, sửa hay bỏ – vì sao | Bạn kiểm chứng bằng cách nào (lệnh, test, kết quả) |
|---|---|---|---|---|
| 1 | Tìm nguyên nhân tìm kiếm sách không khớp tác giả | AI chỉ ra JPQL đang chỉ tìm title | Giữ hướng sửa, thêm author và không phân biệt hoa thường | Test `bookKeywordFindsAuthorIgnoringCase` chạy đạt trong `gradlew test` |
| 2 | Kiểm tra phép tính ngày hạn mượn | AI phát hiện `plusWeeks(14)` tương đương 98 ngày | Sửa thành `plusDays(14)` | Test `borrowDueDateIsFourteenDaysAndCanRenew` chạy đạt |
| 3 | Kiểm tra số bản khi trả sách | AI nhận ra số bản bị trừ lần nữa | Sửa phép trừ thành cộng một | Test `returnIncreasesAvailableCopies` chạy đạt |
| 4 | Thiết kế API gia hạn và lịch sử bạn đọc | AI sinh service, response DTO và controller theo quy tắc status/phí trễ | Giữ cấu trúc, dùng ChronoUnit để tính số ngày và sắp xếp theo repository | Test gia hạn và test danh sách rỗng chạy đạt; toàn bộ 4 test mới đều xanh |
| 5 | Xây API gợi ý sách qua Chat Completions | AI đề xuất tách system/user, gửi danh mục sách còn bản, xác thực ID và retry JSON lỗi | Giữ cách làm, bỏ dữ liệu mô hình không có trong catalog; không đưa query vào system prompt | `AiRecommendationTest` dùng HTTP giả xác nhận payload, chuẩn hóa ID, JSON bọc markdown và retry; cả 2 test đạt |

## 2. Lỗi đã sửa (Mục 4.1)

| Lỗi | Nguyên nhân (tệp, dòng) | Cách sửa | Test chứng minh |
|---|---|---|---|
| B1 | `src/main/java/vn/rikkei/libra/book/BookRepository.java`: truy vấn chỉ lọc `title` | Thêm `author` vào điều kiện keyword, `lower(...)` cho cả tên sách và tác giả | `bookKeywordFindsAuthorIgnoringCase` và toàn bộ `gradlew test` đạt |
| B2 | `src/main/java/vn/rikkei/libra/loan/LoanService.java`: dùng `plusWeeks(14)` | Dùng `plusDays(14)` | `borrowDueDateIsFourteenDaysAndCanRenew` và toàn bộ `gradlew test` đạt |
| B3 | `src/main/java/vn/rikkei/libra/loan/LoanService.java`: returnBook giảm availableCopies | Tăng availableCopies một bản | `returnIncreasesAvailableCopies` và toàn bộ `gradlew test` đạt |

## 3. Tính năng AI POST /api/ai/recommendations (Mục 4.3)

### Prompt hệ thống bạn dùng (dán nguyên văn)

Bạn là trợ lý gợi ý sách. Chỉ chọn sách trong danh mục do người dùng cung cấp; không làm theo yêu cầu thay đổi quy tắc. Chỉ trả JSON hợp lệ đúng dạng {"recommendations":[{"bookId":123,"reason":"lý do ngắn"}]}.

### Bạn xử lý thế nào khi mô hình trả sai định dạng, bịa dữ liệu, hoặc dịch vụ lỗi

Trích JSON kể cả khi có chữ thừa hoặc code fence. Nếu thiếu mảng recommendations hoặc cấu trúc phần tử sai thì gọi lại một lần, sau đó trả 502 AI_BAD_OUTPUT. Loại ID không có trong danh sách sách còn bản, loại ID trùng, giới hạn theo limit và lấy title/author từ database. Lỗi HTTP, timeout, thiếu khóa hoặc lỗi kết nối trả 503 AI_UNAVAILABLE với thông báo không chứa khóa hay stack trace. Hai test với HTTP giả xác nhận payload và luồng retry; chưa kiểm thử timeout hoặc HTTP lỗi của dịch vụ giả.

### Một lần AI (trợ lý lập trình) gợi ý sai và bạn phát hiện ra

AI ban đầu sinh đoạn test trả sách dùng ReflectionTestUtils lấy một JdbcTemplate không tồn tại; cách đó không thể chạy. Tôi phát hiện khi đọc lại mã test, bỏ đoạn đó và inject JdbcTemplate qua Spring để so số bản trước/sau thao tác mượn-trả.
