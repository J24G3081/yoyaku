package com.example.demo;

import java.time.DayOfWeek;

public record Teacher(long id, String code, String name, DayOfWeek day1, DayOfWeek day2) {
    public boolean teachesOn(DayOfWeek dayOfWeek) {
        return day1 == dayOfWeek || day2 == dayOfWeek;
    }
}