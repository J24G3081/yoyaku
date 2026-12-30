package com.example.demo;

import java.time.YearMonth;

public record Member(long id, String name, long teacherId, YearMonth targetMonth) {}