package com.edunexus.util;

/** Converts a percentage into a grade. */
public final class GradeUtil {
    private GradeUtil() { }

    public static String grade(double percentage) {
        if (percentage >= 90) return "A+";
        if (percentage >= 80) return "A";
        if (percentage >= 70) return "B";
        if (percentage >= 60) return "C";
        if (percentage >= 50) return "D";
        return "F";
    }
}
