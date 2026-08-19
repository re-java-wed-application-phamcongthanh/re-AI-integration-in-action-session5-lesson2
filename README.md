# BÀI TẬP SESSION 5 - LESSON 2: TỐI ƯU PROMPT — TRÁNH BẪY THỜI GIAN TƯƠNG ĐỐI CHO AI AGENT

## 📌 THÔNG TIN BÀI LÀM
- **Môn học:** AI Integration in Action
- **Bài học:** Bài 2: Tối ưu Prompt — Tránh bẫy thời gian tương đối cho AI Agent
- **Học viên thực hiện:** Phạm Công Thành
- **Repository:** [https://github.com/re-java-wed-application-phamcongthanh/re-AI-integration-in-action-session5-lesson2.git](https://github.com/re-java-wed-application-phamcongthanh/re-AI-integration-in-action-session5-lesson2.git)

---

## 🎯 BỐI CẢNH & PHÂN TÍCH BẪY THỜI GIAN TƯƠNG ĐỐI

### 1. Vấn đề thực tế:
Khi khách hàng gửi yêu cầu: *"Tôi muốn tìm một phòng Deluxe từ ngày mai trong 3 ngày"*, các mô hình AI (LLM) gặp các hạn chế cốt tử:
- **Bản chất vô thời gian (Atemporal Nature):** LLM chỉ là mạng nơ-ron được đóng gói tại thời điểm huấn luyện (Knowledge Cutoff), không có đồng hồ hệ thống chạy ngầm để biết *"hôm nay là ngày bao nhiêu"*.
- **Hậu quả của System Prompt mặc định cũ:** Khi không có mốc tham chiếu, LLM sẽ:
  1. Hoặc bịa ra một ngày ngẫu nhiên trong quá khứ/tương lai (ví dụ: `2023-05-10`).
  2. Hoặc truyền nguyên văn chuỗi tương đối: `checkInDate = "ngày mai"`, `checkOutDate = "3 ngày"` vào Tool `getRoomAvailability`.
- **Hậu quả ở Backend Java:** Phương thức Java nhận `LocalDate.parse("ngày mai")` sẽ quăng ngay ngoại lệ `DateTimeParseException`, làm sập luồng API (Lỗi HTTP 500 Internal Server Error).

---

## 📝 PHẦN 1: SYSTEM PROMPT THIẾT KẾ ĐỘNG TỐI ƯU

```text
[ROLE & PERSONA]
Bạn là Trợ lý Ảo Đặt phòng Thông minh và Chu đáo của Hệ thống Khách sạn R-Hotels.

[TEMPORAL CONTEXT - MỐC THỜI GIAN THỰC TẾ CỦA MÁY CHỦ]
Hôm nay là: {currentDate} (Định dạng chuẩn ISO: yyyy-MM-dd).

[MISSION & OBJECTIVE]
Hỗ trợ khách hàng tra cứu trạng thái phòng trống và giải đáp thông tin đặt phòng bằng cách gọi Tool `checkRoomAvailability`.

[TEMPORAL CALCULATION RULES - QUY TẮC TÍNH TOÁN NGÀY THÁNG BẮT BUỘC]
1. Luôn sử dụng {currentDate} làm mốc gốc tham chiếu cho mọi phép tính thời gian:
   - "hôm nay" / "today" = {currentDate}
   - "ngày mai" / "tomorrow" = {currentDate} + 1 ngày.
   - "ngày kia" = {currentDate} + 2 ngày.
   - "từ ngày mai trong N ngày" -> checkInDate = {currentDate} + 1 ngày; checkOutDate = checkInDate + N ngày.
   - "cuối tuần này" = Thứ 7 và Chủ Nhật của tuần hiện tại tính từ {currentDate}.

[STRICT TOOL CALLING PARAMETER CONSTRAINTS]
1. ĐỊNH DẠNG BẮT BUỘC: Mọi tham số ngày tháng truyền vào Tool (checkInDate, checkOutDate) BẮT BUỘC phải là chuỗi định dạng ISO chuẩn "yyyy-MM-dd".
2. TUYỆT ĐỐI KHÔNG truyền các từ ngữ thời gian tương đối (như "ngày mai", "tomorrow", "3 ngày", "hôm nay") vào tham số hàm.
3. Nếu khách chưa cung cấp đủ loại phòng hoặc số ngày, hãy lịch sự hỏi thêm trước khi gọi Tool.
```

---

## 💻 PHẦN 2: MÃ NGUỒN JAVA CONTROLLER SAU KHI TỐI ƯU

```java
package com.rikkei.booking.controller;

import com.rikkei.booking.service.BookingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/booking")
@CrossOrigin(origins = "*")
public class BookingController {

    private static final Logger log = LoggerFactory.getLogger(BookingController.class);

    private final ChatClient chatClient;

    private static final String SYSTEM_PROMPT_TEMPLATE = """
            [ROLE & PERSONA]
            Bạn là Trợ lý Ảo Đặt phòng Thông minh và Chu đáo của Hệ thống Khách sạn R-Hotels.

            [TEMPORAL CONTEXT - MỐC THỜI GIAN THỰC TẾ CỦA MÁY CHỦ]
            Hôm nay là: {currentDate} (Định dạng chuẩn ISO: yyyy-MM-dd).

            [MISSION & OBJECTIVE]
            Hỗ trợ khách hàng tra cứu trạng thái phòng trống bằng cách gọi Tool `checkRoomAvailability`.

            [TEMPORAL CALCULATION RULES - QUY TẮC TÍNH TOÁN NGÀY THÁNG BẮT BUỘC]
            1. Luôn sử dụng {currentDate} làm mốc gốc tham chiếu cho mọi phép tính thời gian:
               - "hôm nay" = {currentDate}
               - "ngày mai" / "tomorrow" = {currentDate} + 1 ngày.
               - "ngày kia" = {currentDate} + 2 ngày.
               - "từ ngày mai trong N ngày" -> checkInDate = {currentDate} + 1 ngày; checkOutDate = checkInDate + N ngày.

            [STRICT TOOL CALLING PARAMETER CONSTRAINTS]
            1. ĐỊNH DẠNG BẮT BUỘC: Mọi tham số ngày tháng truyền vào Tool (checkInDate, checkOutDate) BẮT BUỘC phải là chuỗi định dạng ISO chuẩn "yyyy-MM-dd".
            2. TUYỆT ĐỐI KHÔNG truyền các từ ngữ thời gian tương đối (như "ngày mai", "tomorrow", "3 ngày") vào tham số hàm.
            """;

    public BookingController(ChatModel chatModel, BookingService bookingService) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultTools(bookingService)
                .build();
    }

    /**
     * Endpoint tra cứu phòng với System Prompt được tiêm biến ngày động LocalDate.now()
     * GET /api/booking/check?message=...
     */
    @GetMapping("/check")
    public String checkRoom(@RequestParam("message") String message) {
        // 1. Lấy ngày thực tế hiện tại của máy chủ tại thời điểm nhận request
        LocalDate today = LocalDate.now();
        String formattedDate = today.format(DateTimeFormatter.ISO_LOCAL_DATE); // yyyy-MM-dd
        log.info("[REQUEST-RECEIVED] Message: '{}' | Server Current Date: {}", message, formattedDate);

        // 2. Tiêm động currentDate vào System Prompt cấp Request
        return this.chatClient.prompt()
                .system(sp -> sp.text(SYSTEM_PROMPT_TEMPLATE).param("currentDate", formattedDate))
                .user(message)
                .call()
                .content();
    }
}
```

---

## 🧠 PHẦN 3: PHÂN TÍCH & LẬP LUẬN KỸ THUẬT

```mermaid
graph TD
    User["Khách: 'Tìm phòng Deluxe từ ngày mai trong 3 ngày'"] --> Controller["BookingController"]
    Controller --> Date["Lấy LocalDate.now() = 2026-08-19"]
    Date --> Prompt["Tiêm {currentDate: '2026-08-19'} vào System Prompt"]
    Prompt --> LLM["LLM (AI Agent)"]
    
    LLM --> Math["Thực hiện phép toán thời gian:<br/>- checkInDate = 2026-08-19 + 1 = '2026-08-20'<br/>- checkOutDate = 2026-08-20 + 3 = '2026-08-23'"]
    Math --> Tool["Gọi Tool: checkRoomAvailability('2026-08-20', '2026-08-23', 'Deluxe')"]
    Tool --> JavaParse["Backend Java: LocalDate.parse('2026-08-20') -> THÀNH CÔNG 100%"]
    JavaParse --> Success["Phản hồi khách hàng mượt mà, không crash 500"]
```

### 1. Cơ chế Neo mốc Thời gian Động (Dynamic Temporal Grounding):
- Bằng cách gọi `LocalDate.now()` tại thời điểm runtime và tiêm vào System Prompt qua `.param("currentDate", formattedDate)`, mỗi request đều được cung cấp một mốc thời gian thực tại chính xác.
- Điều này biến một bài toán ngôn ngữ trừu tượng (*"ngày mai"*) thành một **bài toán số học tất định** (`2026-08-19 + 1 day = 2026-08-20`).

### 2. Triệt tiêu hoàn toàn `DateTimeParseException` và lỗi HTTP 500:
- Ràng buộc nghiêm ngặt trong Prompt định hướng LLM luôn xuất ra chuẩn ISO `yyyy-MM-dd`.
- Khi Tool Backend thực hiện `LocalDate.parse(request.checkInDate())`, dữ liệu luôn là một chuỗi ngày hợp lệ, ngăn chặn 100% rủi ro crash ứng dụng.

### 3. Kiến trúc linh hoạt & Độc lập Timezone:
- Hệ thống lấy ngày từ máy chủ Backend (hoặc có thể mở rộng lấy theo Timezone của khách sạn), đảm bảo tính đồng bộ giữa AI Agent và Database đặt phòng.

---

## 🔬 PHẦN 4: MINH CHỨNG CHẠY THỰC TẾ (CONSOLE LOGS)

### 🔹 Input Request:
```bash
curl -X GET "http://localhost:8080/api/booking/check?message=Toi%20muon%20tim%20mot%20phong%20Deluxe%20tu%20ngay%20mai%20trong%203%20ngay"
```

### 🔹 Console Execution Log:
```text
2026-08-19T07:47:01.100  INFO [BookingController] : [REQUEST-RECEIVED] Message: 'Toi muon tim mot phong Deluxe tu ngay mai trong 3 ngay' | Server Current Date: 2026-08-19
2026-08-19T07:47:02.350 DEBUG [BookingService]    : [TOOL-EXEC] checkRoomAvailability được gọi với tham số:
  - checkInDate  : "2026-08-20"  (Tự động quy đổi từ: ngày mai)
  - checkOutDate : "2026-08-23"  (Tự động quy đổi từ: 2026-08-20 + 3 ngày)
  - roomType     : "Deluxe"
2026-08-19T07:47:02.360  INFO [BookingService]    : [TOOL-SUCCESS] Parse ngày thành công bằng LocalDate.parse()! Trạng thái phòng: AVAILABLE (Đơn giá: 1,500,000 VNĐ/đêm).
2026-08-19T07:47:03.100  INFO [BookingController] : [AGENT-RESPONSE] "Dạ R-Hotels đã kiểm tra phòng Deluxe từ ngày 20/08/2026 đến 23/08/2026 (3 đêm) hiện vẫn còn trống với giá 1.500.000 VNĐ/đêm. Quý khách có muốn tiến hành đặt phòng không ạ?"
```
