package com.edunexus.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.edunexus.config.DBConnection;
import com.edunexus.config.DatabaseInitializer;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoleScopedQueriesTest {
    @TempDir
    Path temporaryDirectory;

    @BeforeEach
    void initializeDatabase() {
        System.setProperty("db.url", "jdbc:sqlite:" + temporaryDirectory.resolve("role-scopes.db"));
        System.setProperty("db.legacy.h2.url",
                "jdbc:h2:file:" + temporaryDirectory.resolve("no-legacy") + ";IFEXISTS=TRUE");
        DatabaseInitializer.initialize();
    }

    @AfterEach
    void clearOverrides() {
        System.clearProperty("db.url");
        System.clearProperty("db.legacy.h2.url");
    }

    @Test
    void teacherQueriesOnlyReturnRecordsFromAssignedCourses() throws Exception {
        int teacherId = profileId("teachers", "faculty01@example.test");
        assertQueryMatches(RoleScopedQueries.teacherCourses(teacherId),
                "SELECT id FROM courses WHERE teacher_id = ?", teacherId);
        assertQueryMatches(RoleScopedQueries.teacherStudents(teacherId),
                "SELECT s.id FROM students s JOIN courses c ON c.id = s.course_id WHERE c.teacher_id = ?",
                teacherId);
        assertQueryMatches(RoleScopedQueries.teacherAttendance(teacherId),
                "SELECT a.id FROM attendance a JOIN students s ON s.id = a.student_id "
                        + "JOIN courses c ON c.id = s.course_id WHERE c.teacher_id = ?", teacherId);
        assertQueryMatches(RoleScopedQueries.teacherExaminations(teacherId),
                "SELECT e.id FROM examinations e JOIN courses c ON c.id = e.course_id WHERE c.teacher_id = ?",
                teacherId);
        assertQueryMatches(RoleScopedQueries.teacherResults(teacherId),
                "SELECT r.id FROM results r JOIN examinations e ON e.id = r.exam_id "
                        + "JOIN courses c ON c.id = e.course_id WHERE c.teacher_id = ?", teacherId);
    }

    @Test
    void studentQueriesOnlyReturnRecordsLinkedToThatStudent() throws Exception {
        int studentId = profileId("students", "student01@example.test");
        assertQueryMatches(RoleScopedQueries.studentProfile(studentId),
                "SELECT id FROM students WHERE id = ?", studentId);
        assertQueryMatches(RoleScopedQueries.studentCourse(studentId),
                "SELECT c.id FROM courses c JOIN students s ON s.course_id = c.id WHERE s.id = ?", studentId);
        assertQueryMatches(RoleScopedQueries.studentAttendance(studentId),
                "SELECT id FROM attendance WHERE student_id = ?", studentId);
        assertQueryMatches(RoleScopedQueries.studentResults(studentId),
                "SELECT id FROM results WHERE student_id = ?", studentId);
        assertQueryMatches(RoleScopedQueries.studentFees(studentId),
                "SELECT id FROM fees WHERE student_id = ?", studentId);
        assertQueryMatches(RoleScopedQueries.studentPayments(studentId),
                "SELECT p.id FROM fee_payments p JOIN fees f ON f.id = p.fee_id WHERE f.student_id = ?",
                studentId);
    }

    @Test
    void rejectsInvalidProfileIdsBeforeBuildingQueries() {
        assertThrows(IllegalArgumentException.class, () -> RoleScopedQueries.studentFees(0));
        assertThrows(IllegalArgumentException.class, () -> RoleScopedQueries.teacherResults(-1));
    }

    private void assertQueryMatches(String scopedQuery, String expectedScope, int profileId) throws Exception {
        Set<Integer> expectedIds = readIds(expectedScope, profileId);
        assertFalse(expectedIds.isEmpty(), "The fixture must exercise this scoped query.");
        assertEquals(expectedIds, readIds(scopedQuery, null));
    }

    private Set<Integer> readIds(String sql, Integer profileId) throws Exception {
        Set<Integer> ids = new HashSet<>();
        try (var connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (profileId != null) {
                statement.setInt(1, profileId);
            }
            try (var result = statement.executeQuery()) {
                while (result.next()) {
                    ids.add(result.getInt(1));
                }
            }
        }
        return ids;
    }

    private int profileId(String table, String email) throws Exception {
        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement("SELECT id FROM " + table + " WHERE email = ?")) {
            statement.setString(1, email);
            try (var result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getInt(1);
            }
        }
    }
}
