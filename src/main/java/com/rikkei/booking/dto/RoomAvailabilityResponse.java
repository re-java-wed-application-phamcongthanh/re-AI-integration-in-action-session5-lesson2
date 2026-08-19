package com.rikkei.booking.dto;

public record RoomAvailabilityResponse(
        String roomType,
        String checkInDate,
        String checkOutDate,
        boolean isAvailable,
        double pricePerNight,
        String note
) {}
