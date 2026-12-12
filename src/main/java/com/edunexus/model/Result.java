package com.edunexus.model;

import com.edunexus.util.GradeUtil;

public record Result(int id, int examId, String examName, String subject, int studentId,
                     String studentName, int marks, int maxMarks) {

    public double percentage() {
        return maxMarks == 0 ? 0 : marks * 100.0 / maxMarks;
    }

    public String grade() {
        return GradeUtil.grade(percentage());
    }

    public boolean passed() {
        return percentage() >= 50;
    }
}
