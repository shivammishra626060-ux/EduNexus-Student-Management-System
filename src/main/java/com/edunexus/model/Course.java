package com.edunexus.model;

/** teacherId and teacherName are null when no teacher is assigned. */
public record Course(int id, String code, String name, int durationYears, double totalFee,
                     Integer teacherId, String teacherName) {
    @Override
    public String toString() {
        return name;
    }
}
