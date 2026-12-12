package com.edunexus.model;

import java.time.LocalDate;

public record Exam(int id, String name, int courseId, String courseName, String subject,
                   int maxMarks, LocalDate examDate) {
    @Override
    public String toString() {
        return name + " - " + subject + " (" + courseName + ")";
    }
}
