package com.edunexus.config;

import com.edunexus.util.AppException;
import com.edunexus.util.PasswordUtil;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;

public final class DatabaseInitializer {
    private static final String[] TABLES = {
        "CREATE TABLE IF NOT EXISTS admins (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "username VARCHAR(50) NOT NULL UNIQUE, password_hash VARCHAR(255) NOT NULL, "
                + "full_name VARCHAR(100) NOT NULL, role VARCHAR(10) NOT NULL DEFAULT 'ADMIN', "
                + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)",
        "CREATE TABLE IF NOT EXISTS user_accounts (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "username VARCHAR(50) NOT NULL UNIQUE, password_hash VARCHAR(255) NOT NULL, "
                + "role TEXT NOT NULL CHECK (role IN ('ADMIN', 'TEACHER', 'STUDENT')), "
                + "admin_id INTEGER UNIQUE, teacher_id INTEGER UNIQUE, student_id INTEGER UNIQUE, "
                + "active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)), "
                + "must_change_password INTEGER NOT NULL DEFAULT 1 CHECK (must_change_password IN (0, 1)), "
                + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "CHECK ((role = 'ADMIN' AND admin_id IS NOT NULL AND teacher_id IS NULL AND student_id IS NULL) "
                + "OR (role = 'TEACHER' AND admin_id IS NULL AND teacher_id IS NOT NULL AND student_id IS NULL) "
                + "OR (role = 'STUDENT' AND admin_id IS NULL AND teacher_id IS NULL AND student_id IS NOT NULL)), "
                + "FOREIGN KEY (admin_id) REFERENCES admins(id) ON DELETE CASCADE, "
                + "FOREIGN KEY (teacher_id) REFERENCES teachers(id) ON DELETE CASCADE, "
                + "FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE)",
        "CREATE TABLE IF NOT EXISTS teachers (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "full_name VARCHAR(100) NOT NULL, email VARCHAR(100) NOT NULL UNIQUE, phone VARCHAR(15) NOT NULL, "
                + "department VARCHAR(80) NOT NULL, qualification VARCHAR(80))",
        "CREATE TABLE IF NOT EXISTS courses (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "code VARCHAR(20) NOT NULL UNIQUE, name VARCHAR(100) NOT NULL, "
                + "duration_years INTEGER NOT NULL CHECK (duration_years > 0), "
                + "total_fee DECIMAL(10,2) NOT NULL CHECK (total_fee >= 0), teacher_id INTEGER, "
                + "FOREIGN KEY (teacher_id) REFERENCES teachers(id) ON DELETE SET NULL)",
        "CREATE TRIGGER IF NOT EXISTS validate_course_duration_insert BEFORE INSERT ON courses "
                + "WHEN NEW.duration_years <= 0 "
                + "BEGIN SELECT RAISE(ABORT, 'Course duration must be greater than zero'); END",
        "CREATE TRIGGER IF NOT EXISTS validate_course_duration_update BEFORE UPDATE OF duration_years ON courses "
                + "WHEN NEW.duration_years <= 0 "
                + "BEGIN SELECT RAISE(ABORT, 'Course duration must be greater than zero'); END",
        "CREATE TABLE IF NOT EXISTS students (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "student_code VARCHAR(20) NOT NULL UNIQUE, full_name VARCHAR(100) NOT NULL, "
                + "enrollment_no VARCHAR(30) NOT NULL UNIQUE, email VARCHAR(100) NOT NULL, phone VARCHAR(15) NOT NULL, "
                + "gender VARCHAR(10) NOT NULL CHECK (gender IN ('Male', 'Female', 'Other')), "
                + "address VARCHAR(255), course_id INTEGER NOT NULL, "
                + "academic_year INTEGER NOT NULL CHECK (academic_year > 0), admission_date TEXT NOT NULL, "
                + "status VARCHAR(10) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')), "
                + "FOREIGN KEY (course_id) REFERENCES courses(id) ON DELETE RESTRICT)",
        "CREATE TABLE IF NOT EXISTS attendance (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "student_id INTEGER NOT NULL, att_date TEXT NOT NULL, "
                + "status VARCHAR(10) NOT NULL CHECK (status IN ('PRESENT', 'ABSENT', 'LEAVE')), "
                + "CONSTRAINT uq_attendance UNIQUE (student_id, att_date), "
                + "FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE)",
        "CREATE TABLE IF NOT EXISTS examinations (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name VARCHAR(100) NOT NULL, course_id INTEGER NOT NULL, subject VARCHAR(100) NOT NULL, "
                + "max_marks INTEGER NOT NULL CHECK (max_marks > 0), exam_date TEXT NOT NULL, "
                + "FOREIGN KEY (course_id) REFERENCES courses(id) ON DELETE CASCADE)",
        "CREATE TABLE IF NOT EXISTS results (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "exam_id INTEGER NOT NULL, student_id INTEGER NOT NULL, marks INTEGER NOT NULL CHECK (marks >= 0), "
                + "CONSTRAINT uq_result UNIQUE (exam_id, student_id), "
                + "FOREIGN KEY (exam_id) REFERENCES examinations(id) ON DELETE CASCADE, "
                + "FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE)",
        "CREATE TABLE IF NOT EXISTS fees (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "student_id INTEGER NOT NULL, title VARCHAR(100) NOT NULL, "
                + "amount DECIMAL(10,2) NOT NULL CHECK (amount > 0), "
                + "paid_amount DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (paid_amount >= 0 AND paid_amount <= amount), "
                + "due_date TEXT NOT NULL, payment_date TEXT, "
                + "receipt_no VARCHAR(30), "
                + "FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE)",
        "CREATE TABLE IF NOT EXISTS fee_payments (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "fee_id INTEGER NOT NULL, amount DECIMAL(10,2) NOT NULL CHECK (amount > 0), "
                + "payment_date TEXT, receipt_no VARCHAR(30) NOT NULL UNIQUE, "
                + "FOREIGN KEY (fee_id) REFERENCES fees(id) ON DELETE CASCADE)",
        "CREATE TABLE IF NOT EXISTS activity_log (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "message VARCHAR(255) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)",
        "CREATE TABLE IF NOT EXISTS app_metadata (key VARCHAR(80) PRIMARY KEY, value VARCHAR(255) NOT NULL)",
        "CREATE INDEX IF NOT EXISTS idx_students_name ON students(full_name)",
        "CREATE INDEX IF NOT EXISTS idx_students_enrollment ON students(enrollment_no)",
        "CREATE INDEX IF NOT EXISTS idx_attendance_date ON attendance(att_date)",
        "CREATE INDEX IF NOT EXISTS idx_fees_student ON fees(student_id)",
        "CREATE INDEX IF NOT EXISTS idx_payments_fee ON fee_payments(fee_id)",
        "CREATE TRIGGER IF NOT EXISTS validate_result_marks_insert BEFORE INSERT ON results "
                + "WHEN NEW.marks > COALESCE((SELECT max_marks FROM examinations WHERE id = NEW.exam_id), 0) "
                + "BEGIN SELECT RAISE(ABORT, 'Marks exceed the examination maximum'); END",
        "CREATE TRIGGER IF NOT EXISTS validate_result_marks_update BEFORE UPDATE OF marks, exam_id ON results "
                + "WHEN NEW.marks > COALESCE((SELECT max_marks FROM examinations WHERE id = NEW.exam_id), 0) "
                + "BEGIN SELECT RAISE(ABORT, 'Marks exceed the examination maximum'); END"
    };

    private DatabaseInitializer() { }

    public static void initialize() {
        ensureDatabaseDirectory();
        try (Connection connection = DBConnection.getConnection();
             Statement statement = connection.createStatement()) {
            for (String table : TABLES) {
                statement.execute(table);
            }
            DatabaseMigrator.importH2IfNeeded(connection);
            normalizeLegacyDates(connection);
            createDefaultAdmin(connection);
            synchronizeAdminAccounts(connection);
            seedDemoData(connection);
        } catch (SQLException e) {
            throw new AppException("Could not initialize the EduNexus database: " + e.getMessage(), e);
        }
    }

    private static void ensureDatabaseDirectory() {
        String url = AppConfig.get("db.url", "jdbc:sqlite:./data/edunexus.db");
        if (!url.startsWith("jdbc:sqlite:")) return;
        String location = url.substring("jdbc:sqlite:".length()).split("\\?", 2)[0];
        Path parent = Path.of(location).getParent();
        if (parent == null) return;
        try {
            Files.createDirectories(parent);
        } catch (IOException e) {
            throw new AppException("Could not create the local database directory: " + e.getMessage(), e);
        }
    }

    public static void logActivity(String message) {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO activity_log(message) VALUES (?)")) {
            statement.setString(1, message);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new AppException("Could not record activity: " + e.getMessage(), e);
        }
    }

    public static void resetToDemoData() {
        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                for (String table : new String[] {
                        "fee_payments", "results", "attendance", "fees", "examinations",
                        "students", "courses", "teachers", "activity_log"}) {
                    statement.executeUpdate("DELETE FROM " + table);
                }
                seedDemoData(connection);
                try (PreparedStatement activity = connection.prepareStatement(
                        "INSERT INTO activity_log(message) VALUES (?)")) {
                    activity.setString(1, "Demo data reset");
                    activity.executeUpdate();
                }
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new AppException("Could not reset the demo data: " + e.getMessage(), e);
        }
    }

    private static void normalizeLegacyDates(Connection connection) throws SQLException {
        String[][] columns = {
            {"admins", "created_at", "datetime"},
            {"students", "admission_date", "date"},
            {"attendance", "att_date", "date"},
            {"examinations", "exam_date", "date"},
            {"fees", "due_date", "date"},
            {"fees", "payment_date", "date"},
            {"fee_payments", "payment_date", "date"},
            {"activity_log", "created_at", "datetime"}
        };
        try (Statement statement = connection.createStatement()) {
            for (String[] column : columns) {
                String formatter = "date".equals(column[2]) ? "date" : "datetime";
                statement.executeUpdate("UPDATE " + column[0] + " SET " + column[1] + " = " + formatter
                        + "(CAST(" + column[1] + " AS INTEGER) / 1000, 'unixepoch') "
                        + "WHERE typeof(" + column[1] + ") = 'integer'");
            }
        }
    }

    private static void createDefaultAdmin(Connection connection) throws SQLException {
        if (count(connection, "admins") == 0) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO admins(username, password_hash, full_name, role) VALUES(?, ?, ?, ?)")) {
                statement.setString(1, "admin");
                statement.setString(2, PasswordUtil.hash("Admin@123"));
                statement.setString(3, "System Administrator");
                statement.setString(4, "ADMIN");
                statement.executeUpdate();
            }
        }
    }

    private static void synchronizeAdminAccounts(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT OR IGNORE INTO user_accounts(username, password_hash, role, admin_id, must_change_password) "
                        + "SELECT username, password_hash, 'ADMIN', id, 0 FROM admins "
                        + "WHERE UPPER(role) = 'ADMIN'")) {
            statement.executeUpdate();
        }
    }

    private static void seedDemoData(Connection connection) throws SQLException {
        if (count(connection, "students") > 0) {
            return;
        }
        seedTeachers(connection);
        seedCourses(connection);
        seedStudents(connection);
        seedExamsAndResults(connection);
        seedFeesAndAttendance(connection);
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO activity_log(message) VALUES (?)")) {
            statement.setString(1, "EduNexus initialized with sample records");
            statement.executeUpdate();
        }
    }

    private static void seedTeachers(Connection connection) throws SQLException {
        String[][] teachers = {
            {"Sample Faculty 01", "faculty01@example.test", "0000000001", "Computer Science", "PhD"},
            {"Sample Faculty 02", "faculty02@example.test", "0000000002", "Mechanical Engineering", "M.Tech"},
            {"Sample Faculty 03", "faculty03@example.test", "0000000003", "Computer Applications", "MCA"},
            {"Sample Faculty 04", "faculty04@example.test", "0000000004", "Management", "MBA"}
        };
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO teachers(full_name, email, phone, department, qualification) VALUES (?, ?, ?, ?, ?)")) {
            for (String[] teacher : teachers) {
                for (int i = 0; i < teacher.length; i++) {
                    statement.setString(i + 1, teacher[i]);
                }
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void seedCourses(Connection connection) throws SQLException {
        String[][] courses = {
            {"BTCS", "B.Tech Computer Science", "4", "480000", "1"},
            {"BCA", "Bachelor of Computer Applications", "3", "180000", "3"},
            {"MBA", "Master of Business Administration", "2", "360000", "4"}
        };
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO courses(code, name, duration_years, total_fee, teacher_id) VALUES (?, ?, ?, ?, ?)")) {
            for (String[] course : courses) {
                statement.setString(1, course[0]);
                statement.setString(2, course[1]);
                statement.setInt(3, Integer.parseInt(course[2]));
                statement.setBigDecimal(4, new java.math.BigDecimal(course[3]));
                statement.setInt(5, Integer.parseInt(course[4]));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void seedStudents(Connection connection) throws SQLException {
        String[][] students = {
            {"STU0001", "Sample Student 01", "DEMO-2026-001", "student01@example.test", "0000000001", "Male", "Sample City", "BTCS", "2", "2024-07-18"},
            {"STU0002", "Sample Student 02", "DEMO-2026-002", "student02@example.test", "0000000002", "Female", "Sample City", "BTCS", "2", "2024-07-20"},
            {"STU0003", "Sample Student 03", "DEMO-2026-003", "student03@example.test", "0000000003", "Male", "Sample City", "BCA", "3", "2023-07-19"},
            {"STU0004", "Sample Student 04", "DEMO-2026-004", "student04@example.test", "0000000004", "Female", "Sample City", "BCA", "2", "2024-08-05"},
            {"STU0005", "Sample Student 05", "DEMO-2026-005", "student05@example.test", "0000000005", "Male", "Sample City", "MBA", "3", "2023-08-01"},
            {"STU0006", "Sample Student 06", "DEMO-2026-006", "student06@example.test", "0000000006", "Female", "Sample City", "MBA", "2", "2024-08-10"}
        };
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO students(student_code, full_name, enrollment_no, email, phone, gender, address, "
                        + "course_id, academic_year, admission_date) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, (SELECT id FROM courses WHERE code = ?), ?, ?)")) {
            for (String[] student : students) {
                for (int i = 0; i < 7; i++) {
                    statement.setString(i + 1, student[i]);
                }
                statement.setString(8, student[7]);
                statement.setInt(9, Integer.parseInt(student[8]));
                statement.setString(10, student[9]);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void seedExamsAndResults(Connection connection) throws SQLException {
        String[][] exams = {
            {"Mid Term", "BTCS", "Data Structures", "100", LocalDate.now().minusDays(20).toString()},
            {"Mid Term", "BCA", "Programming Fundamentals", "100", LocalDate.now().minusDays(18).toString()},
            {"Mid Term", "MBA", "Business Management", "100", LocalDate.now().minusDays(16).toString()}
        };
        try (PreparedStatement examStatement = connection.prepareStatement(
                "INSERT INTO examinations(name, course_id, subject, max_marks, exam_date) "
                        + "VALUES (?, (SELECT id FROM courses WHERE code = ?), ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS);
             PreparedStatement resultStatement = connection.prepareStatement(
                     "INSERT INTO results(exam_id, student_id, marks) "
                             + "SELECT ?, id, ? FROM students WHERE course_id = "
                             + "(SELECT id FROM courses WHERE code = ?)")) {
            for (String[] exam : exams) {
                examStatement.setString(1, exam[0]);
                examStatement.setString(2, exam[1]);
                examStatement.setString(3, exam[2]);
                examStatement.setInt(4, Integer.parseInt(exam[3]));
                examStatement.setString(5, exam[4]);
                examStatement.executeUpdate();
                try (ResultSet keys = examStatement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Could not retrieve the created exam ID.");
                    }
                    int examId = keys.getInt(1);
                    resultStatement.setInt(1, examId);
                    resultStatement.setInt(2, 78 + examId % 18);
                    resultStatement.setString(3, exam[1]);
                    resultStatement.executeUpdate();
                }
            }
        }
    }

    private static void seedFeesAndAttendance(Connection connection) throws SQLException {
        try (PreparedStatement fees = connection.prepareStatement(
                "INSERT INTO fees(student_id, title, amount, paid_amount, due_date, payment_date, receipt_no) "
                        + "SELECT s.id, 'Semester Tuition Fee', ROUND(c.total_fee / (c.duration_years * 2), 2), "
                        + "CASE WHEN s.id % 3 = 1 THEN ROUND(c.total_fee / (c.duration_years * 2), 2) "
                        + "WHEN s.id % 3 = 2 THEN ROUND(c.total_fee / (c.duration_years * 4), 2) ELSE 0 END, ?, "
                        + "CASE WHEN s.id % 3 = 0 THEN NULL ELSE ? END, "
                        + "CASE WHEN s.id % 3 = 0 THEN NULL ELSE 'RCP' || s.student_code END "
                        + "FROM students s JOIN courses c ON c.id = s.course_id");
             PreparedStatement attendance = connection.prepareStatement(
                     "INSERT INTO attendance(student_id, att_date, status) "
                             + "SELECT id, ?, CASE WHEN id % 4 = 0 THEN 'ABSENT' ELSE 'PRESENT' END FROM students")) {
            LocalDate today = LocalDate.now();
            fees.setString(1, today.plusDays(15).toString());
            fees.setString(2, today.minusDays(2).toString());
            fees.executeUpdate();
            try (Statement payments = connection.createStatement()) {
                payments.executeUpdate("INSERT INTO fee_payments(fee_id, amount, payment_date, receipt_no) "
                        + "SELECT id, paid_amount, payment_date, receipt_no FROM fees "
                        + "WHERE paid_amount > 0 AND receipt_no IS NOT NULL");
            }
            attendance.setString(1, today.toString());
            attendance.executeUpdate();
        }
    }

    private static int count(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            result.next();
            return result.getInt(1);
        }
    }
}
