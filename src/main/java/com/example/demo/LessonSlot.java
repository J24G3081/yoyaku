package com.example.demo;

import java.time.LocalDate;
import java.time.LocalTime;

public record LessonSlot(
        long id,
        LocalDate lessonDate,
        LocalTime startTime,
        LocalTime endTime,
        long teacherId,
        int capacity,
        boolean cancelled
) {}