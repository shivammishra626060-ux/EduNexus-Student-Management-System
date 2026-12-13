package com.edunexus.security;

public final class RoleScopedQueries {
    private RoleScopedQueries() {
    }

    public static String teacherCourses(int teacherId) {
        return query(teacherId, """
                SELECT c.id AS ID, c.code AS Code, c.name AS Course, c.duration_years AS Years,
                       (SELECT COUNT(*) FROM students s WHERE s.course_id = c.id) AS Students
                FROM courses c WHERE c.teacher_id = %d ORDER BY c.name
                """);
    }

    public static String teacherStudents(int teacherId) {
        return query(teacherId, """
                SELECT s.id AS ID, s.student_code AS Code, s.full_name AS Student,
                       s.enrollment_no AS Enrollment, c.name AS Course, s.academic_year AS Year,
                       s.status AS Status
                FROM students s JOIN courses c ON c.id = s.course_id
                WHERE c.teacher_id = %d ORDER BY s.full_name
                """);
    }

    public static String teacherAttendance(int teacherId) {
        return query(teacherId, """
                SELECT a.id AS ID, s.student_code AS Code, s.full_name AS Student, c.name AS Course,
                       a.att_date AS Date, a.status AS Status
                FROM attendance a JOIN students s ON s.id = a.student_id
                JOIN courses c ON c.id = s.course_id
                WHERE c.teacher_id = %d ORDER BY a.att_date DESC, s.full_name
                """);
    }

    public static String teacherExaminations(int teacherId) {
        return query(teacherId, """
                SELECT e.id AS ID, e.name AS Examination, c.name AS Course, e.subject AS Subject,
                       e.max_marks AS "Max marks", e.exam_date AS Date
                FROM examinations e JOIN courses c ON c.id = e.course_id
                WHERE c.teacher_id = %d ORDER BY e.exam_date DESC
                """);
    }

    public static String teacherResults(int teacherId) {
        return query(teacherId, """
                SELECT r.id AS ID, s.student_code AS Code, s.full_name AS Student, e.name AS Examination,
                       e.subject AS Subject, r.marks AS Marks, e.max_marks AS Maximum,
                       ROUND(100.0 * r.marks / e.max_marks, 1) AS Percentage,
                       CASE WHEN r.marks * 100.0 / e.max_marks >= 50 THEN 'PASS' ELSE 'FAIL' END AS Outcome
                FROM results r JOIN students s ON s.id = r.student_id
                JOIN examinations e ON e.id = r.exam_id JOIN courses c ON c.id = e.course_id
                WHERE c.teacher_id = %d ORDER BY e.exam_date DESC, s.full_name
                """);
    }

    public static String studentProfile(int studentId) {
        return query(studentId, """
                SELECT s.id AS ID, s.student_code AS StudentCode, s.full_name AS Name,
                       s.enrollment_no AS Enrollment, s.email AS Email, s.phone AS Phone,
                       s.gender AS Gender, s.address AS Address, c.name AS Course,
                       s.academic_year AS AcademicYear, s.admission_date AS Admitted, s.status AS Status
                FROM students s JOIN courses c ON c.id = s.course_id WHERE s.id = %d
                """);
    }

    public static String studentCourse(int studentId) {
        return query(studentId, """
                SELECT c.id AS ID, c.code AS Code, c.name AS Course, c.duration_years AS Years,
                       c.total_fee AS "Total fee", COALESCE(t.full_name, 'Unassigned') AS Teacher
                FROM courses c JOIN students s ON s.course_id = c.id
                LEFT JOIN teachers t ON t.id = c.teacher_id WHERE s.id = %d
                """);
    }

    public static String studentAttendance(int studentId) {
        return query(studentId, """
                SELECT a.id AS ID, a.att_date AS Date, a.status AS Status
                FROM attendance a WHERE a.student_id = %d ORDER BY a.att_date DESC
                """);
    }

    public static String studentResults(int studentId) {
        return query(studentId, """
                SELECT r.id AS ID, e.name AS Examination, e.subject AS Subject, r.marks AS Marks,
                       e.max_marks AS Maximum, ROUND(100.0 * r.marks / e.max_marks, 1) AS Percentage,
                       CASE WHEN r.marks * 100.0 / e.max_marks >= 90 THEN 'A+'
                            WHEN r.marks * 100.0 / e.max_marks >= 80 THEN 'A'
                            WHEN r.marks * 100.0 / e.max_marks >= 70 THEN 'B'
                            WHEN r.marks * 100.0 / e.max_marks >= 60 THEN 'C'
                            WHEN r.marks * 100.0 / e.max_marks >= 50 THEN 'D' ELSE 'F' END AS Grade,
                       CASE WHEN r.marks * 100.0 / e.max_marks >= 50 THEN 'PASS' ELSE 'FAIL' END AS Outcome
                FROM results r JOIN examinations e ON e.id = r.exam_id
                WHERE r.student_id = %d ORDER BY e.exam_date DESC
                """);
    }

    public static String studentFees(int studentId) {
        return query(studentId, """
                SELECT f.id AS ID, f.title AS Fee, f.amount AS Amount, f.paid_amount AS Paid,
                       (f.amount - f.paid_amount) AS Balance, f.due_date AS DueDate,
                       CASE WHEN f.paid_amount >= f.amount THEN 'PAID'
                            WHEN f.paid_amount > 0 THEN 'PARTIAL' ELSE 'PENDING' END AS Status
                FROM fees f WHERE f.student_id = %d ORDER BY f.due_date
                """);
    }

    public static String studentPayments(int studentId) {
        return query(studentId, """
                SELECT p.id AS ID, f.title AS Fee, p.amount AS Amount,
                       p.payment_date AS PaymentDate, p.receipt_no AS Receipt
                FROM fee_payments p JOIN fees f ON f.id = p.fee_id
                WHERE f.student_id = %d ORDER BY p.payment_date DESC, p.id DESC
                """);
    }

    private static String query(int profileId, String template) {
        if (profileId <= 0) {
            throw new IllegalArgumentException("A valid linked profile is required.");
        }
        return template.formatted(profileId);
    }
}
