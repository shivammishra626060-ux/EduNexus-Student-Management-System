package com.edunexus.model;

import java.time.LocalDate;

public record Student(int id, String studentCode, String fullName, String enrollmentNo, String email,
                      String phone, String gender, String address, int courseId, String courseName,
                      int academicYear, LocalDate admissionDate) {
    @Override
    public String toString() {
        return studentCode + " - " + fullName;
    }
}
