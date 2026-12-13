package com.edunexus.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GradeUtilTest {
    @Test
    void mapsGradeBoundariesAndFailingScores() {
        assertEquals("F", GradeUtil.grade(49.9));
        assertEquals("D", GradeUtil.grade(50));
        assertEquals("C", GradeUtil.grade(60));
        assertEquals("B", GradeUtil.grade(70));
        assertEquals("A", GradeUtil.grade(80));
        assertEquals("A+", GradeUtil.grade(90));
    }
}
