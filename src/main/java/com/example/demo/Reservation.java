package com.example.demo;

import java.time.LocalDateTime;

public record Reservation(
        long id,
        long memberId,
        long slotId,
        String status,
        LocalDateTime reservedAt,
        LocalDateTime cancelledAt
) {}