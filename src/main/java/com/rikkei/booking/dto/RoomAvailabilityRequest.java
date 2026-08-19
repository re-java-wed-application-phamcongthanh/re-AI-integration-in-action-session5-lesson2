package com.rikkei.booking.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

public record RoomAvailabilityRequest(
        @JsonPropertyDescription("Ngày nhận phòng định dạng ISO yyyy-MM-dd (ví dụ: 2026-08-20)")
        String checkInDate,

        @JsonPropertyDescription("Ngày trả phòng định dạng ISO yyyy-MM-dd (ví dụ: 2026-08-23)")
        String checkOutDate,

        @JsonPropertyDescription("Loại phòng khách muốn đặt (ví dụ: Deluxe, Standard, Suite)")
        String roomType
) {}
