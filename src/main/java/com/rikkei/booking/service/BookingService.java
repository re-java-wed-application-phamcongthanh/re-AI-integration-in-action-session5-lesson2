package com.rikkei.booking.service;

import com.rikkei.booking.dto.RoomAvailabilityRequest;
import com.rikkei.booking.dto.RoomAvailabilityResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    @Tool(description = "Kiểm tra tính trạng còn phòng trống dựa trên ngày nhận phòng (checkInDate, định dạng yyyy-MM-dd), ngày trả phòng (checkOutDate, định dạng yyyy-MM-dd) và loại phòng (roomType). Trả về tình trạng phòng và đơn giá.")
    public RoomAvailabilityResponse checkRoomAvailability(RoomAvailabilityRequest request) {
        log.info("[TOOL-INVOKED] checkRoomAvailability called with checkIn: {}, checkOut: {}, roomType: {}",
                request.checkInDate(), request.checkOutDate(), request.roomType());

        // Bắt lỗi phòng thủ kiểm tra định dạng ngày yyyy-MM-dd
        try {
            LocalDate checkIn = LocalDate.parse(request.checkInDate());
            LocalDate checkOut = LocalDate.parse(request.checkOutDate());

            if (checkOut.isBefore(checkIn) || checkOut.isEqual(checkIn)) {
                return new RoomAvailabilityResponse(request.roomType(), request.checkInDate(), request.checkOutDate(),
                        false, 0, "Lỗi: Ngày trả phòng phải sau ngày nhận phòng ít nhất 1 ngày!");
            }

            boolean isAvailable = !"Suite".equalsIgnoreCase(request.roomType());
            double pricePerNight = "Deluxe".equalsIgnoreCase(request.roomType()) ? 1_500_000.0 : 800_000.0;

            log.info("[TOOL-SUCCESS] Parse ngày thành công! checkIn: {}, checkOut: {}, isAvailable: {}", checkIn, checkOut, isAvailable);

            return new RoomAvailabilityResponse(
                    request.roomType(),
                    request.checkInDate(),
                    request.checkOutDate(),
                    isAvailable,
                    pricePerNight,
                    isAvailable ? "Phòng còn trống sẵn sàng phục vụ" : "Phòng đã hết trong khoảng thời gian này"
            );
        } catch (DateTimeParseException e) {
            log.error("[TOOL-DATETIME-ERROR] Sai định dạng ngày! Raw checkIn: {}, checkOut: {}. Lỗi: {}",
                    request.checkInDate(), request.checkOutDate(), e.getMessage());
            throw new IllegalArgumentException("Lỗi định dạng ngày! Yêu cầu chuẩn ISO yyyy-MM-dd. Nhận được: " + request.checkInDate());
        }
    }
}
