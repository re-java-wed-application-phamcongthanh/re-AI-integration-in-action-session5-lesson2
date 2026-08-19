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
