package com.edunexus.config;

import com.edunexus.util.AppException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

final class DatabaseMigrator {
    private DatabaseMigrator() { }

    static void importH2IfNeeded(Connection target) {
        String legacyUrl = AppConfig.get("db.legacy.h2.url",
                "jdbc:h2:file:./data/edunexus;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
        if (!legacyUrl.startsWith("jdbc:h2:file:") || migrationRecorded(target)) {
            return;
        }

        Path legacyFile = Path.of(legacyUrl.substring("jdbc:h2:file:".length()).split(";", 2)[0] + ".mv.db");
        if (!Files.isRegularFile(legacyFile)) {
            return;
        }
        if (hasLocalRecords(target)) {
            System.err.println("H2 import skipped because the SQLite database already contains records. "
                    + "The H2 database was left untouched.");
            return;
        }

        Path backup = backupLegacyDatabase(legacyFile);
        String readOnlyUrl = legacyUrl + ";IFEXISTS=TRUE;ACCESS_MODE_DATA=r";
        String user = AppConfig.get("db.legacy.h2.user", "sa");
        String password = AppConfig.get("db.legacy.h2.password", "");
        try (Connection source = DriverManager.getConnection(readOnlyUrl, user, password)) {
            boolean previousAutoCommit = target.getAutoCommit();
            target.setAutoCommit(false);
            try {
                copy(source, target);
                try (PreparedStatement marker = target.prepareStatement(
                        "INSERT INTO app_metadata(key, value) VALUES('h2-import', ?)")) {
                    marker.setString(1, backup.toString());
                    marker.executeUpdate();
                }
                target.commit();
                System.out.println("Imported existing records from H2. Source preserved; backup: " + backup);
            } catch (SQLException e) {
                target.rollback();
                throw e;
            } finally {
                target.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            throw new AppException("Could not import the existing H2 database. The source and its backup "
                    + "were preserved: " + e.getMessage(), e);
        }
    }

    private static void copy(Connection source, Connection target) throws SQLException {
        copyRows(source, target,
                "SELECT id, username, password_hash, full_name, role, created_at FROM admins",
                "INSERT INTO admins(id, username, password_hash, full_name, role, created_at) VALUES(?, ?, ?, ?, ?, ?)");
        copyRows(source, target,
                "SELECT id, full_name, email, phone, department, qualification FROM teachers",
                "INSERT INTO teachers(id, full_name, email, phone, department, qualification) VALUES(?, ?, ?, ?, ?, ?)");
        copyRows(source, target,
                "SELECT id, code, name, duration_years, total_fee, teacher_id FROM courses",
                "INSERT INTO courses(id, code, name, duration_years, total_fee, teacher_id) VALUES(?, ?, ?, ?, ?, ?)");
        copyRows(source, target,
                "SELECT id, student_code, full_name, enrollment_no, email, phone, gender, address, course_id, "
                        + "academic_year, admission_date FROM students",
                "INSERT INTO students(id, student_code, full_name, enrollment_no, email, phone, gender, address, "
                        + "course_id, academic_year, admission_date) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
        copyAttendance(source, target);
        copyRows(source, target,
                "SELECT id, name, course_id, subject, max_marks, exam_date FROM examinations",
                "INSERT INTO examinations(id, name, course_id, subject, max_marks, exam_date) VALUES(?, ?, ?, ?, ?, ?)");
        copyRows(source, target,
                "SELECT id, exam_id, student_id, marks FROM results",
                "INSERT INTO results(id, exam_id, student_id, marks) VALUES(?, ?, ?, ?)");
        copyRows(source, target,
                "SELECT id, student_id, title, amount, paid_amount, due_date, payment_date, receipt_no FROM fees",
                "INSERT INTO fees(id, student_id, title, amount, paid_amount, due_date, payment_date, receipt_no) "
                        + "VALUES(?, ?, ?, ?, ?, ?, ?, ?)");
        copyLegacyPayments(target);
        copyRows(source, target,
                "SELECT id, message, created_at FROM activity_log",
                "INSERT INTO activity_log(id, message, created_at) VALUES(?, ?, ?)");
    }

    private static void copyRows(Connection source, Connection target, String selectSql, String insertSql)
            throws SQLException {
        try (Statement query = source.createStatement();
             ResultSet rows = query.executeQuery(selectSql);
             PreparedStatement insert = target.prepareStatement(insertSql)) {
            int columns = rows.getMetaData().getColumnCount();
            while (rows.next()) {
                for (int i = 1; i <= columns; i++) {
                    setSqliteValue(insert, i, rows.getObject(i));
                }
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private static void copyAttendance(Connection source, Connection target) throws SQLException {
        try (Statement query = source.createStatement();
             ResultSet rows = query.executeQuery("SELECT id, student_id, att_date, present FROM attendance");
             PreparedStatement insert = target.prepareStatement(
                     "INSERT INTO attendance(id, student_id, att_date, status) VALUES(?, ?, ?, ?)")) {
            while (rows.next()) {
                insert.setInt(1, rows.getInt("id"));
                insert.setInt(2, rows.getInt("student_id"));
                setSqliteValue(insert, 3, rows.getObject("att_date"));
                insert.setString(4, rows.getBoolean("present") ? "PRESENT" : "ABSENT");
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private static void setSqliteValue(PreparedStatement statement, int index, Object value) throws SQLException {
        if (value instanceof java.sql.Date date) {
            statement.setString(index, date.toLocalDate().toString());
        } else if (value instanceof LocalDate date) {
            statement.setString(index, date.toString());
        } else if (value instanceof java.sql.Timestamp timestamp) {
            statement.setString(index, timestamp.toLocalDateTime().toString().replace('T', ' '));
        } else if (value instanceof LocalDateTime dateTime) {
            statement.setString(index, dateTime.toString().replace('T', ' '));
        } else {
            statement.setObject(index, value);
        }
    }

    private static void copyLegacyPayments(Connection target) throws SQLException {
        try (Statement rows = target.createStatement();
             ResultSet fees = rows.executeQuery(
                     "SELECT id, paid_amount, payment_date, receipt_no FROM fees WHERE paid_amount > 0");
             PreparedStatement payment = target.prepareStatement(
                     "INSERT INTO fee_payments(fee_id, amount, payment_date, receipt_no) VALUES(?, ?, ?, ?)")) {
            while (fees.next()) {
                int feeId = fees.getInt("id");
                payment.setInt(1, feeId);
                payment.setBigDecimal(2, fees.getBigDecimal("paid_amount"));
                setSqliteValue(payment, 3, fees.getObject("payment_date"));
                String receipt = fees.getString("receipt_no");
                payment.setString(4, receipt == null || receipt.isBlank() ? "LEGACY-" + feeId : receipt);
                payment.addBatch();
            }
            payment.executeBatch();
        }
    }

    private static boolean migrationRecorded(Connection connection) {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT 1 FROM app_metadata WHERE key = 'h2-import'");
             ResultSet result = query.executeQuery()) {
            return result.next();
        } catch (SQLException e) {
            throw new AppException("Could not check the local database migration status: " + e.getMessage(), e);
        }
    }

    private static boolean hasLocalRecords(Connection connection) {
        try (Statement query = connection.createStatement();
             ResultSet result = query.executeQuery(
                     "SELECT (SELECT COUNT(*) FROM admins) + (SELECT COUNT(*) FROM students) "
                             + "+ (SELECT COUNT(*) FROM teachers) + (SELECT COUNT(*) FROM courses) "
                             + "+ (SELECT COUNT(*) FROM fees) + (SELECT COUNT(*) FROM activity_log)")) {
            result.next();
            return result.getLong(1) > 0;
        } catch (SQLException e) {
            throw new AppException("Could not check SQLite before importing H2: " + e.getMessage(), e);
        }
    }

    private static Path backupLegacyDatabase(Path legacyFile) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path backup = legacyFile.resolveSibling("backups")
                .resolve(legacyFile.getFileName() + ".pre-sqlite-" + timestamp);
        try {
            Files.createDirectories(backup.getParent());
            return Files.copy(legacyFile, backup, StandardCopyOption.COPY_ATTRIBUTES);
        } catch (IOException e) {
            throw new AppException("Could not back up the existing H2 database before import: " + e.getMessage(), e);
        }
    }
}
