package com.edunexus.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.edunexus.config.FeePaymentService;
import com.edunexus.util.CsvExporter;
import com.edunexus.util.PdfExporter;
import com.edunexus.util.PasswordUtil;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseIntegrationTest {
    @TempDir
    Path temporaryDirectory;

    @BeforeEach
    void initializeDatabase() {
        System.setProperty("db.url", "jdbc:sqlite:" + temporaryDirectory.resolve("test.db"));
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
    void sqliteSupportsCoreCrudConstraintsAndRelationships() throws Exception {
        int teacherId;
        int courseId;
        int studentId;
        int examId;
        int feeId;
        try (var connection = DBConnection.getConnection()) {
            assertEquals(6, count(connection, "students"));
            assertEquals(4, count(connection, "teachers"));
            try (var statement = connection.createStatement();
                 var result = statement.executeQuery("PRAGMA foreign_keys")) {
                assertTrue(result.next());
                assertEquals(1, result.getInt(1));
            }

            try (var insert = connection.prepareStatement(
                    "INSERT INTO teachers(full_name, email, phone, department) VALUES(?, ?, ?, ?)")) {
                insert.setString(1, "Test Faculty");
                insert.setString(2, "faculty@example.test");
                insert.setString(3, "0000000101");
                insert.setString(4, "Testing");
                insert.executeUpdate();
            }
            teacherId = lastId(connection);

            try (var insert = connection.prepareStatement(
                    "INSERT INTO courses(code, name, duration_years, total_fee, teacher_id) VALUES(?, ?, ?, ?, ?)")) {
                insert.setString(1, "TEST");
                insert.setString(2, "Test Course");
                insert.setInt(3, 2);
                insert.setBigDecimal(4, new BigDecimal("2000.00"));
                insert.setInt(5, teacherId);
                insert.executeUpdate();
            }
            courseId = lastId(connection);

            try (var insert = connection.prepareStatement(
                    "INSERT INTO students(student_code, full_name, enrollment_no, email, phone, gender, address, "
                            + "course_id, academic_year, admission_date) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                insert.setString(1, "TST001");
                insert.setString(2, "Test Student");
                insert.setString(3, "TEST-ENR-001");
                insert.setString(4, "student@example.test");
                insert.setString(5, "0000000102");
                insert.setString(6, "Other");
                insert.setString(7, "Test address");
                insert.setInt(8, courseId);
                insert.setInt(9, 1);
                insert.setString(10, LocalDate.now().toString());
                insert.executeUpdate();
            }
            studentId = lastId(connection);
            assertThrows(SQLException.class, () -> {
                try (var duplicate = connection.prepareStatement(
                        "INSERT INTO students(student_code, full_name, enrollment_no, email, phone, gender, "
                                + "course_id, academic_year, admission_date) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    duplicate.setString(1, "TST002");
                    duplicate.setString(2, "Duplicate");
                    duplicate.setString(3, "TEST-ENR-001");
                    duplicate.setString(4, "duplicate@example.test");
                    duplicate.setString(5, "0000000103");
                    duplicate.setString(6, "Other");
                    duplicate.setInt(7, courseId);
                    duplicate.setInt(8, 1);
                    duplicate.setString(9, LocalDate.now().toString());
                    duplicate.executeUpdate();
                }
            });
            try (var update = connection.prepareStatement(
                    "UPDATE students SET phone = ? WHERE id = ?")) {
                update.setString(1, "0000000104");
                update.setInt(2, studentId);
                update.executeUpdate();
            }

            Date firstAttendanceDate = Date.valueOf(java.time.YearMonth.now().atDay(1));
            try (var insert = connection.prepareStatement(
                    "INSERT INTO attendance(student_id, att_date, status) VALUES(?, ?, ?)")) {
                insert.setInt(1, studentId);
                insert.setString(2, firstAttendanceDate.toString());
                insert.setString(3, "LEAVE");
                insert.executeUpdate();
            }
            assertThrows(SQLException.class, () -> {
                try (var duplicate = connection.prepareStatement(
                        "INSERT INTO attendance(student_id, att_date, status) VALUES(?, ?, ?)")) {
                    duplicate.setInt(1, studentId);
                    duplicate.setString(2, firstAttendanceDate.toString());
                    duplicate.setString(3, "PRESENT");
                    duplicate.executeUpdate();
                }
            });
            try (var insert = connection.prepareStatement(
                    "INSERT INTO attendance(student_id, att_date, status) VALUES(?, ?, ?)")) {
                insert.setInt(1, studentId);
                insert.setString(2, java.time.YearMonth.now().atDay(2).toString());
                insert.setString(3, "ABSENT");
                insert.executeUpdate();
                insert.setString(2, java.time.YearMonth.now().atDay(3).toString());
                insert.setString(3, "PRESENT");
                insert.executeUpdate();
            }
            try (var query = connection.prepareStatement(
                    "SELECT ROUND(100.0 * SUM(CASE WHEN status = 'PRESENT' THEN 1 ELSE 0 END) "
                            + "/ NULLIF(SUM(CASE WHEN status IN ('PRESENT', 'ABSENT') THEN 1 ELSE 0 END), 0), 1) "
                            + "FROM attendance WHERE student_id = ? AND strftime('%Y-%m', att_date) = ?")) {
                query.setInt(1, studentId);
                query.setString(2, java.time.YearMonth.now().toString());
                try (var result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals(50.0, result.getDouble(1));
                }
            }

            try (var insert = connection.prepareStatement(
                    "INSERT INTO examinations(name, course_id, subject, max_marks, exam_date) VALUES(?, ?, ?, ?, ?)")) {
                insert.setString(1, "Test exam");
                insert.setInt(2, courseId);
                insert.setString(3, "Testing");
                insert.setInt(4, 50);
                insert.setString(5, LocalDate.now().toString());
                insert.executeUpdate();
            }
            examId = lastId(connection);
            try (var insert = connection.prepareStatement(
                    "INSERT INTO results(exam_id, student_id, marks) VALUES(?, ?, ?)")) {
                insert.setInt(1, examId);
                insert.setInt(2, studentId);
                insert.setInt(3, 49);
                insert.executeUpdate();
            }
            assertThrows(SQLException.class, () -> {
                try (var invalid = connection.prepareStatement(
                        "UPDATE results SET marks = 51 WHERE exam_id = ? AND student_id = ?")) {
                    invalid.setInt(1, examId);
                    invalid.setInt(2, studentId);
                    invalid.executeUpdate();
                }
            });

            try (var insert = connection.prepareStatement(
                    "INSERT INTO fees(student_id, title, amount, paid_amount, due_date) VALUES(?, ?, ?, 0, ?)")) {
                insert.setInt(1, studentId);
                insert.setString(2, "Test fee");
                insert.setBigDecimal(3, new BigDecimal("1000.00"));
                insert.setString(4, LocalDate.now().plusDays(30).toString());
                insert.executeUpdate();
            }
            feeId = lastId(connection);
        }
        FeePaymentService.save(null, feeId, new BigDecimal("600.00"),
                Date.valueOf(LocalDate.now()), "TEST-RCP-001");
        assertThrows(IllegalArgumentException.class, () -> FeePaymentService.save(
                null, feeId, new BigDecimal("500.00"), Date.valueOf(LocalDate.now()), "TEST-RCP-002"));
        int paymentId;
        try (var connection = DBConnection.getConnection();
             var query = connection.prepareStatement("SELECT p.id, f.paid_amount FROM fee_payments p "
                     + "JOIN fees f ON f.id = p.fee_id WHERE p.fee_id = ?")) {
            query.setInt(1, feeId);
            try (var result = query.executeQuery()) {
                assertTrue(result.next());
                paymentId = result.getInt(1);
                assertEquals(0, new BigDecimal("600").compareTo(result.getBigDecimal(2)));
            }
        }
        FeePaymentService.save(paymentId, feeId, new BigDecimal("700.00"),
                Date.valueOf(LocalDate.now()), "TEST-RCP-003");
        try (var connection = DBConnection.getConnection();
             var query = connection.prepareStatement("SELECT paid_amount FROM fees WHERE id = ?")) {
            query.setInt(1, feeId);
            try (var result = query.executeQuery()) {
                assertTrue(result.next());
                assertEquals(0, new BigDecimal("700").compareTo(result.getBigDecimal(1)));
            }
        }
        FeePaymentService.delete(paymentId);
        try (var connection = DBConnection.getConnection();
             var query = connection.prepareStatement("SELECT paid_amount FROM fees WHERE id = ?")) {
            query.setInt(1, feeId);
            try (var result = query.executeQuery()) {
                assertTrue(result.next());
                assertEquals(0, BigDecimal.ZERO.compareTo(result.getBigDecimal(1)));
            }
        }
        try (var connection = DBConnection.getConnection()) {
            assertThrows(SQLException.class, () -> {
                try (var invalid = connection.prepareStatement(
                        "UPDATE fees SET paid_amount = 1100 WHERE id = ?")) {
                    invalid.setInt(1, feeId);
                    invalid.executeUpdate();
                }
            });

            try (var query = connection.prepareStatement("SELECT phone FROM students WHERE id = ?")) {
                query.setInt(1, studentId);
                try (var result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("0000000104", result.getString(1));
                }
            }
            try (var delete = connection.prepareStatement("DELETE FROM students WHERE id = ?")) {
                delete.setInt(1, studentId);
                delete.executeUpdate();
            }
            assertEquals(0, countById(connection, "attendance", "student_id", studentId));
            assertEquals(0, countById(connection, "results", "student_id", studentId));
            assertEquals(0, countById(connection, "fees", "student_id", studentId));
            try (var delete = connection.prepareStatement("DELETE FROM courses WHERE id = ?")) {
                delete.setInt(1, courseId);
                delete.executeUpdate();
            }
            try (var delete = connection.prepareStatement("DELETE FROM teachers WHERE id = ?")) {
                delete.setInt(1, teacherId);
                delete.executeUpdate();
            }
        }

        String hashed = PasswordUtil.hash("change-me-123");
        assertFalse(hashed.contains("change-me-123"));
        assertTrue(PasswordUtil.verify("change-me-123", hashed));
        assertFalse(PasswordUtil.verify("wrong-password", hashed));
    }

    @Test
    void domainModulesSupportCreateReadUpdateDelete() throws Exception {
        int adminId;
        int teacherId;
        int courseId;
        int studentId;
        int attendanceId;
        int examId;
        int resultId;
        int feeId;
        LocalDate today = LocalDate.now();

        try (var connection = DBConnection.getConnection()) {
            try (var insert = connection.prepareStatement(
                    "INSERT INTO admins(username, password_hash, full_name, role) VALUES(?, ?, ?, ?)")) {
                insert.setString(1, "crud-admin");
                insert.setString(2, PasswordUtil.hash("crud-password"));
                insert.setString(3, "CRUD Admin");
                insert.setString(4, "ADMIN");
                insert.executeUpdate();
            }
            adminId = lastId(connection);
            try (var update = connection.prepareStatement(
                    "UPDATE admins SET full_name = ? WHERE id = ?")) {
                update.setString(1, "Updated CRUD Admin");
                update.setInt(2, adminId);
                assertEquals(1, update.executeUpdate());
            }
            try (var query = connection.prepareStatement("SELECT full_name FROM admins WHERE id = ?")) {
                query.setInt(1, adminId);
                try (var result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("Updated CRUD Admin", result.getString(1));
                }
            }

            try (var insert = connection.prepareStatement(
                    "INSERT INTO teachers(full_name, email, phone, department) VALUES(?, ?, ?, ?)")) {
                insert.setString(1, "CRUD Teacher");
                insert.setString(2, "crud-teacher@example.test");
                insert.setString(3, "0000000201");
                insert.setString(4, "Testing");
                insert.executeUpdate();
            }
            teacherId = lastId(connection);
            try (var update = connection.prepareStatement("UPDATE teachers SET department = ? WHERE id = ?")) {
                update.setString(1, "Updated Department");
                update.setInt(2, teacherId);
                assertEquals(1, update.executeUpdate());
            }
            try (var query = connection.prepareStatement("SELECT department FROM teachers WHERE id = ?")) {
                query.setInt(1, teacherId);
                try (var result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("Updated Department", result.getString(1));
                }
            }

            try (var insert = connection.prepareStatement(
                    "INSERT INTO courses(code, name, duration_years, total_fee, teacher_id) VALUES(?, ?, ?, ?, ?)")) {
                insert.setString(1, "CRUD");
                insert.setString(2, "CRUD Course");
                insert.setInt(3, 1);
                insert.setBigDecimal(4, new BigDecimal("500.00"));
                insert.setInt(5, teacherId);
                insert.executeUpdate();
            }
            courseId = lastId(connection);
            try (var invalid = connection.prepareStatement(
                    "INSERT INTO courses(code, name, duration_years, total_fee) VALUES(?, ?, 0, 0)")) {
                invalid.setString(1, "BAD-DURATION");
                invalid.setString(2, "Invalid course");
                assertThrows(SQLException.class, invalid::executeUpdate);
            }
            try (var invalid = connection.prepareStatement(
                    "UPDATE courses SET duration_years = 0 WHERE id = ?")) {
                invalid.setInt(1, courseId);
                assertThrows(SQLException.class, invalid::executeUpdate);
            }
            try (var update = connection.prepareStatement("UPDATE courses SET name = ? WHERE id = ?")) {
                update.setString(1, "Updated CRUD Course");
                update.setInt(2, courseId);
                assertEquals(1, update.executeUpdate());
            }
            try (var query = connection.prepareStatement("SELECT name FROM courses WHERE id = ?")) {
                query.setInt(1, courseId);
                try (var result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("Updated CRUD Course", result.getString(1));
                }
            }

            try (var insert = connection.prepareStatement(
                    "INSERT INTO students(student_code, full_name, enrollment_no, email, phone, gender, "
                            + "course_id, academic_year, admission_date) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                insert.setString(1, "CRUD-STU");
                insert.setString(2, "CRUD Student");
                insert.setString(3, "CRUD-ENR");
                insert.setString(4, "crud-student@example.test");
                insert.setString(5, "0000000202");
                insert.setString(6, "Other");
                insert.setInt(7, courseId);
                insert.setInt(8, 1);
                insert.setString(9, today.toString());
                insert.executeUpdate();
            }
            studentId = lastId(connection);
            try (var update = connection.prepareStatement("UPDATE students SET email = ? WHERE id = ?")) {
                update.setString(1, "updated-student@example.test");
                update.setInt(2, studentId);
                assertEquals(1, update.executeUpdate());
            }
            try (var query = connection.prepareStatement("SELECT email FROM students WHERE id = ?")) {
                query.setInt(1, studentId);
                try (var result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("updated-student@example.test", result.getString(1));
                }
            }

            try (var insert = connection.prepareStatement(
                    "INSERT INTO attendance(student_id, att_date, status) VALUES(?, ?, ?)")) {
                insert.setInt(1, studentId);
                insert.setString(2, today.toString());
                insert.setString(3, "PRESENT");
                insert.executeUpdate();
            }
            attendanceId = lastId(connection);
            try (var update = connection.prepareStatement("UPDATE attendance SET status = ? WHERE id = ?")) {
                update.setString(1, "ABSENT");
                update.setInt(2, attendanceId);
                assertEquals(1, update.executeUpdate());
            }
            try (var query = connection.prepareStatement("SELECT status FROM attendance WHERE id = ?")) {
                query.setInt(1, attendanceId);
                try (var result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("ABSENT", result.getString(1));
                }
            }
            try (var delete = connection.prepareStatement("DELETE FROM attendance WHERE id = ?")) {
                delete.setInt(1, attendanceId);
                assertEquals(1, delete.executeUpdate());
            }

            try (var insert = connection.prepareStatement(
                    "INSERT INTO examinations(name, course_id, subject, max_marks, exam_date) "
                            + "VALUES(?, ?, ?, ?, ?)")) {
                insert.setString(1, "CRUD Exam");
                insert.setInt(2, courseId);
                insert.setString(3, "Testing");
                insert.setInt(4, 100);
                insert.setString(5, today.toString());
                insert.executeUpdate();
            }
            examId = lastId(connection);
            try (var update = connection.prepareStatement("UPDATE examinations SET name = ? WHERE id = ?")) {
                update.setString(1, "Updated CRUD Exam");
                update.setInt(2, examId);
                assertEquals(1, update.executeUpdate());
            }
            try (var query = connection.prepareStatement("SELECT name FROM examinations WHERE id = ?")) {
                query.setInt(1, examId);
                try (var result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("Updated CRUD Exam", result.getString(1));
                }
            }
            try (var insert = connection.prepareStatement(
                    "INSERT INTO results(exam_id, student_id, marks) VALUES(?, ?, ?)")) {
                insert.setInt(1, examId);
                insert.setInt(2, studentId);
                insert.setInt(3, 70);
                insert.executeUpdate();
            }
            resultId = lastId(connection);
            try (var update = connection.prepareStatement("UPDATE results SET marks = ? WHERE id = ?")) {
                update.setInt(1, 80);
                update.setInt(2, resultId);
                assertEquals(1, update.executeUpdate());
            }
            try (var query = connection.prepareStatement("SELECT marks FROM results WHERE id = ?")) {
                query.setInt(1, resultId);
                try (var result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals(80, result.getInt(1));
                }
            }
            try (var delete = connection.prepareStatement("DELETE FROM results WHERE id = ?")) {
                delete.setInt(1, resultId);
                assertEquals(1, delete.executeUpdate());
            }
            try (var delete = connection.prepareStatement("DELETE FROM examinations WHERE id = ?")) {
                delete.setInt(1, examId);
                assertEquals(1, delete.executeUpdate());
            }

            try (var insert = connection.prepareStatement(
                    "INSERT INTO fees(student_id, title, amount, paid_amount, due_date) VALUES(?, ?, ?, 0, ?)")) {
                insert.setInt(1, studentId);
                insert.setString(2, "CRUD Fee");
                insert.setBigDecimal(3, new BigDecimal("500.00"));
                insert.setString(4, today.plusDays(30).toString());
                insert.executeUpdate();
            }
            feeId = lastId(connection);
            try (var update = connection.prepareStatement("UPDATE fees SET title = ? WHERE id = ?")) {
                update.setString(1, "Updated CRUD Fee");
                update.setInt(2, feeId);
                assertEquals(1, update.executeUpdate());
            }
            try (var query = connection.prepareStatement("SELECT title FROM fees WHERE id = ?")) {
                query.setInt(1, feeId);
                try (var result = query.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("Updated CRUD Fee", result.getString(1));
                }
            }
        }

        FeePaymentService.save(null, feeId, new BigDecimal("100.00"),
                Date.valueOf(today), "CRUD-RCP-001");
        int paymentId;
        try (var connection = DBConnection.getConnection();
             var query = connection.prepareStatement("SELECT id FROM fee_payments WHERE receipt_no = ?")) {
            query.setString(1, "CRUD-RCP-001");
            try (var result = query.executeQuery()) {
                assertTrue(result.next());
                paymentId = result.getInt(1);
            }
        }
        FeePaymentService.save(paymentId, feeId, new BigDecimal("150.00"),
                Date.valueOf(today), "CRUD-RCP-002");
        try (var connection = DBConnection.getConnection();
             var query = connection.prepareStatement("SELECT paid_amount FROM fees WHERE id = ?")) {
            query.setInt(1, feeId);
            try (var result = query.executeQuery()) {
                assertTrue(result.next());
                assertEquals(0, new BigDecimal("150.00").compareTo(result.getBigDecimal(1)));
            }
        }
        FeePaymentService.delete(paymentId);
        try (var connection = DBConnection.getConnection()) {
            try (var delete = connection.prepareStatement("DELETE FROM fees WHERE id = ?")) {
                delete.setInt(1, feeId);
                assertEquals(1, delete.executeUpdate());
            }
            try (var delete = connection.prepareStatement("DELETE FROM students WHERE id = ?")) {
                delete.setInt(1, studentId);
                assertEquals(1, delete.executeUpdate());
            }
            try (var delete = connection.prepareStatement("DELETE FROM courses WHERE id = ?")) {
                delete.setInt(1, courseId);
                assertEquals(1, delete.executeUpdate());
            }
            try (var delete = connection.prepareStatement("DELETE FROM teachers WHERE id = ?")) {
                delete.setInt(1, teacherId);
                assertEquals(1, delete.executeUpdate());
            }
            try (var delete = connection.prepareStatement("DELETE FROM admins WHERE id = ?")) {
                delete.setInt(1, adminId);
                assertEquals(1, delete.executeUpdate());
            }
        }
    }

    @Test
    void databaseInitializationPreservesExistingRecords() throws Exception {
        try (var connection = DBConnection.getConnection();
             var insert = connection.prepareStatement("INSERT INTO activity_log(message) VALUES(?)")) {
            insert.setString(1, "persistence-check");
            insert.executeUpdate();
        }

        DatabaseInitializer.initialize();

        try (var connection = DBConnection.getConnection();
             var query = connection.prepareStatement(
                     "SELECT COUNT(*) FROM activity_log WHERE message = ?")) {
            query.setString(1, "persistence-check");
            try (var result = query.executeQuery()) {
                assertTrue(result.next());
                assertEquals(1, result.getInt(1));
            }
            assertEquals(6, count(connection, "students"));
        }
    }

    @Test
    void backupCanBeRestoredWithoutLosingTheOriginalBackup() throws Exception {
        int originalActivityCount;
        try (var connection = DBConnection.getConnection()) {
            originalActivityCount = count(connection, "activity_log");
        }
        Path backup = temporaryDirectory.resolve("backup.db");
        DatabaseBackupService.createBackup(backup);
        assertTrue(java.nio.file.Files.isRegularFile(backup));

        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement("INSERT INTO activity_log(message) VALUES(?)")) {
            statement.setString(1, "temporary data");
            statement.executeUpdate();
        }
        DatabaseBackupService.restore(backup);

        try (var connection = DBConnection.getConnection()) {
            assertEquals(originalActivityCount, count(connection, "activity_log"));
        }
        assertTrue(java.nio.file.Files.isRegularFile(backup));
        try (var backups = java.nio.file.Files.list(temporaryDirectory.resolve("backups"))) {
            assertTrue(backups.anyMatch(path -> path.getFileName().toString().contains("before-restore")));
        }
    }

    @Test
    void csvAndPdfReportsAreWritten() throws Exception {
        Path csv = temporaryDirectory.resolve("students.csv");
        Path pdf = temporaryDirectory.resolve("students.pdf");
        Path receipt = temporaryDirectory.resolve("fee-receipt.pdf");
        var headers = java.util.List.of("Student", "Enrollment");
        var rows = java.util.List.of(java.util.List.of("Sample Student", "TEST-001"));
        CsvExporter.export(csv.toFile(), headers, rows);
        PdfExporter.exportTable(pdf.toFile(), "Students", headers, rows);
        PdfExporter.exportReceipt(receipt.toFile(), "RCP-TEST-001", "Sample Student", "STU-001",
                "Tuition", 250, 500, LocalDate.now());
        assertTrue(java.nio.file.Files.size(csv) > 10);
        assertTrue(java.nio.file.Files.size(pdf) > 100);
        assertTrue(java.nio.file.Files.size(receipt) > 100);
        assertTrue(java.nio.file.Files.readString(csv).contains("TEST-001"));
        assertTrue(new String(java.nio.file.Files.readAllBytes(pdf), java.nio.charset.StandardCharsets.ISO_8859_1)
                .startsWith("%PDF"));
        assertTrue(new String(java.nio.file.Files.readAllBytes(receipt), java.nio.charset.StandardCharsets.ISO_8859_1)
                .startsWith("%PDF"));
    }

    @Test
    void csvExportNeutralizesSpreadsheetFormulaCells() throws Exception {
        Path csv = temporaryDirectory.resolve("untrusted-values.csv");
        CsvExporter.export(csv.toFile(), List.of("Value"), List.of(
                List.of("=HYPERLINK(\"https://example.test\")"),
                List.of("  +1+1"),
                List.of("\t@SUM(A1:A2)")));

        String content = java.nio.file.Files.readString(csv, java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(content.contains("\"'=HYPERLINK(\"\"https://example.test\"\")\""));
        assertTrue(content.contains("\"'  +1+1\""));
        assertTrue(content.contains("\"'\t@SUM(A1:A2)\""));
    }

    private static int count(java.sql.Connection connection, String table) throws SQLException {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            result.next();
            return result.getInt(1);
        }
    }

    private static int countById(java.sql.Connection connection, String table, String column, int id)
            throws SQLException {
        try (var statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?")) {
            statement.setInt(1, id);
            try (var result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    private static int lastId(java.sql.Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT last_insert_rowid()")) {
            result.next();
            return result.getInt(1);
        }
    }
}
