package com.mesaro.reservation;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

public record GuestReservationChangeRequest(
        @NotNull(message = "Date is required")
        LocalDate date,

        @NotNull(message = "Time is required")
        LocalTime time,

        Integer utcOffsetMinutes,

        @NotNull(message = "Party size is required")
        @Min(value = 1, message = "Party size must be at least 1")
        Integer partySize
) {
}
