package com.edunexus.model;

import java.time.LocalDate;

public record Attendance(int id, int studentId, String studentName, LocalDate date, boolean present) {
}
