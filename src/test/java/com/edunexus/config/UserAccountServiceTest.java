package com.edunexus.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.edunexus.model.AppUser;
import com.edunexus.model.Role;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UserAccountServiceTest {
    @TempDir
    Path temporaryDirectory;

    @BeforeEach
    void initializeDatabase() {
        System.setProperty("db.url", "jdbc:sqlite:" + temporaryDirectory.resolve("accounts.db"));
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
    void provisionsTeacherAndStudentAccountsAndEnforcesPasswordLifecycle() throws Exception {
        int teacherId = profileId("teachers", "faculty01@example.test");
        int studentId = profileId("students", "student01@example.test");
        int teacherAccountId = UserAccountService.createLinkedAccount(
                Role.TEACHER, teacherId, "teacher.one", "Teacher-temp-123");
        int studentAccountId = UserAccountService.createLinkedAccount(
                Role.STUDENT, studentId, "student.one", "Student-temp-123");

        AppUser teacher = UserAccountService.authenticate("teacher.one", "Teacher-temp-123");
        AppUser student = UserAccountService.authenticate("student.one", "Student-temp-123");
        assertEquals(Role.TEACHER, teacher.role());
        assertEquals(teacherId, teacher.profileId());
        assertTrue(teacher.mustChangePassword());
        assertEquals(Role.STUDENT, student.role());
        assertEquals(studentId, student.profileId());
        assertTrue(student.mustChangePassword());

        DatabaseInitializer.initialize();
        assertEquals(studentId,
                UserAccountService.authenticate("student.one", "Student-temp-123").profileId());
        UserAccountService.changePassword(teacher, "Teacher-temp-123", "Teacher-private-456");
        AppUser updatedTeacher = UserAccountService.authenticate("teacher.one", "Teacher-private-456");
        assertEquals(Role.TEACHER, updatedTeacher.role());
        assertFalse(updatedTeacher.mustChangePassword());
        assertNull(UserAccountService.authenticate("teacher.one", "Teacher-temp-123"));
        assertThrows(IllegalArgumentException.class, () -> UserAccountService.createLinkedAccount(
                Role.TEACHER, teacherId, "second.teacher", "Another-temp-123"));

        UserAccountService.setActive(studentAccountId, false);
        assertNull(UserAccountService.authenticate("student.one", "Student-temp-123"));
        UserAccountService.setActive(studentAccountId, true);
        UserAccountService.resetTemporaryPassword(studentAccountId, "Student-reset-456");
        assertTrue(UserAccountService.authenticate("student.one", "Student-reset-456").mustChangePassword());

        UserAccountService.deleteLinkedAccount(teacherAccountId);
        assertNull(UserAccountService.authenticate("teacher.one", "Teacher-private-456"));
        assertEquals(6, count("students"));
        assertEquals(4, count("teachers"));
    }

    @Test
    void adminCannotProvisionInvalidOrAdministrativeLinkedAccounts() throws Exception {
        int teacherId = profileId("teachers", "faculty01@example.test");
        int studentId = profileId("students", "student01@example.test");
        assertThrows(IllegalArgumentException.class, () -> UserAccountService.createLinkedAccount(
                Role.ADMIN, teacherId, "bad.admin", "Valid-temp-pass"));
        assertThrows(IllegalArgumentException.class, () -> UserAccountService.createLinkedAccount(
                Role.TEACHER, teacherId, "x", "Valid-temp-pass"));
        assertThrows(IllegalArgumentException.class, () -> UserAccountService.createLinkedAccount(
                Role.TEACHER, teacherId, "valid.teacher", "short"));
        assertThrows(IllegalArgumentException.class, () -> UserAccountService.createLinkedAccount(
                Role.TEACHER, -1, "valid.teacher", "Valid-temp-pass"));
        UserAccountService.createLinkedAccount(Role.TEACHER, teacherId, "shared.username", "Valid-temp-pass");
        assertThrows(IllegalArgumentException.class, () -> UserAccountService.createLinkedAccount(
                Role.STUDENT, studentId, "shared.username", "Valid-temp-pass"));
        int adminAccountId = accountId(Role.ADMIN);
        assertThrows(IllegalArgumentException.class, () -> UserAccountService.setActive(adminAccountId, false));
        assertEquals(Role.ADMIN, UserAccountService.authenticate("admin", "Admin@123").role());
    }

    private int profileId(String table, String email) throws Exception {
        try (var connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id FROM " + table + " WHERE email = ?")) {
            statement.setString(1, email);
            try (var result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getInt(1);
            }
        }
    }

    private int count(String table) throws Exception {
        try (var connection = DBConnection.getConnection();
             var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            assertTrue(result.next());
            return result.getInt(1);
        }
    }

    private int accountId(Role role) throws Exception {
        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement("SELECT id FROM user_accounts WHERE role = ?")) {
            statement.setString(1, role.name());
            try (var result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getInt(1);
            }
        }
    }
}
