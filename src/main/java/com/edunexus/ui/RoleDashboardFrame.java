package com.edunexus.ui;

import com.edunexus.config.DBConnection;
import com.edunexus.model.AppUser;
import com.edunexus.model.Role;
import com.edunexus.security.RolePermissions;
import com.edunexus.security.RolePermissions.Action;
import com.edunexus.security.RolePermissions.Module;
import com.edunexus.security.RoleScopedQueries;
import com.edunexus.util.AppException;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

public final class RoleDashboardFrame extends JFrame {
    private static final Color NAVY = new Color(0x13, 0x1D, 0x35);
    private static final Color MUTED = new Color(0x67, 0x72, 0x85);

    private final AppUser user;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel content = new JPanel(cardLayout);
    private final JPanel sidebar = new JPanel(new BorderLayout());
    private final JPanel navigation = new JPanel(new GridLayout(0, 1, 0, 5));
    private final List<Module> registeredModules = new ArrayList<>();
    private final java.util.Map<String, JButton> navigationButtons = new LinkedHashMap<>();
    private JLabel brandName;
    private JLabel accountName;
    private JLabel sectionTitle;
    private JButton passwordButton;
    private JButton signOutButton;
    private boolean sidebarCollapsed;
    private boolean darkMode;

    public RoleDashboardFrame(AppUser user) {
        super("EduNexus | " + user.role().name() + " portal");
        if (user.role() == Role.ADMIN) {
            throw new IllegalArgumentException("Administrator accounts use the full dashboard.");
        }
        this.user = user;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1120, 720));
        setSize(1280, 820);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setLocationRelativeTo(null);
        buildLayout();
        buildPages();
        showPage("overview");
    }

    private void buildLayout() {
        JPanel root = new JPanel(new BorderLayout());
        sidebar.setBackground(NAVY);
        sidebar.setPreferredSize(new Dimension(230, 0));
        JPanel brand = new JPanel(new BorderLayout(0, 4));
        brand.setBackground(NAVY);
        brand.setBorder(BorderFactory.createEmptyBorder(24, 20, 24, 16));
        brandName = new JLabel("EduNexus");
        brandName.setForeground(Color.WHITE);
        brandName.setFont(brandName.getFont().deriveFont(Font.BOLD, 24f));
        JLabel subtitle = new JLabel(user.role().name() + " PORTAL");
        subtitle.setForeground(new Color(0xA8, 0xB3, 0xC8));
        brand.add(brandName, BorderLayout.NORTH);
        brand.add(subtitle, BorderLayout.CENTER);
        sidebar.add(brand, BorderLayout.NORTH);

        navigation.setBackground(NAVY);
        navigation.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        sidebar.add(navigation, BorderLayout.CENTER);
        JPanel account = new JPanel(new GridLayout(0, 1, 0, 8));
        account.setBackground(NAVY);
        account.setBorder(BorderFactory.createEmptyBorder(14, 16, 20, 16));
        accountName = new JLabel("<html><b>" + escape(user.fullName()) + "</b><br><font color='#A8B3C8'>"
                + user.role().name() + "</font></html>");
        accountName.setForeground(Color.WHITE);
        passwordButton = new JButton("Change password");
        passwordButton.addActionListener(event -> PasswordChangeDialog.show(this, user, false));
        signOutButton = new JButton("Sign out");
        signOutButton.addActionListener(event -> {
            dispose();
            System.exit(0);
        });
        account.add(accountName);
        account.add(passwordButton);
        account.add(signOutButton);
        sidebar.add(account, BorderLayout.SOUTH);

        JPanel workspace = new JPanel(new BorderLayout());
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xE2, 0xE8, 0xF0)),
                BorderFactory.createEmptyBorder(16, 24, 16, 24)));
        sectionTitle = new JLabel("Overview");
        sectionTitle.setForeground(MUTED);
        JButton collapse = new JButton("Collapse");
        collapse.setToolTipText("Collapse or expand the navigation sidebar");
        collapse.addActionListener(event -> toggleSidebar(collapse));
        JPanel titleArea = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleArea.setOpaque(false);
        titleArea.add(collapse);
        titleArea.add(sectionTitle);
        JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        headerActions.setOpaque(false);
        JButton theme = new JButton("Dark mode");
        theme.addActionListener(event -> toggleTheme(theme));
        JLabel date = new JLabel(java.time.LocalDate.now().toString());
        date.setForeground(MUTED);
        headerActions.add(date);
        headerActions.add(theme);
        header.add(titleArea, BorderLayout.WEST);
        header.add(headerActions, BorderLayout.EAST);
        workspace.add(header, BorderLayout.NORTH);
        workspace.add(content, BorderLayout.CENTER);
        root.add(sidebar, BorderLayout.WEST);
        root.add(workspace, BorderLayout.CENTER);
        setContentPane(root);
    }

    private void buildPages() {
        addPage("overview", "Overview", Module.OVERVIEW, new OverviewPanel());
        if (user.role() == Role.TEACHER) {
            addPage("profile", "My profile", Module.PROFILE, teacherProfile());
            addPage("courses", "My courses", Module.COURSES, teacherCourses());
            addPage("students", "My students", Module.STUDENTS, teacherStudents());
            addPage("attendance", "Attendance", Module.ATTENDANCE, teacherAttendance());
            addPage("exams", "Examinations", Module.EXAMS, teacherExams());
            addPage("results", "Results", Module.RESULTS, teacherResults());
        } else {
            addPage("profile", "My profile", Module.PROFILE, studentProfile());
            addPage("courses", "My course", Module.COURSES, studentCourses());
            addPage("attendance", "My attendance", Module.ATTENDANCE, studentAttendance());
            addPage("results", "My results", Module.RESULTS, studentResults());
            addPage("fees", "My fees", Module.FEES, studentFees());
            addPage("payments", "Payment history", Module.PAYMENTS, studentPayments());
        }
        if (!new LinkedHashSet<>(registeredModules).equals(
                new LinkedHashSet<>(navigationModules(user.role())))) {
            throw new IllegalStateException("The role dashboard pages do not match its navigation policy.");
        }
    }

    public static List<Module> navigationModules(Role role) {
        return switch (role) {
            case TEACHER -> List.of(Module.OVERVIEW, Module.PROFILE, Module.COURSES, Module.STUDENTS,
                    Module.ATTENDANCE, Module.EXAMS, Module.RESULTS);
            case STUDENT -> List.of(Module.OVERVIEW, Module.PROFILE, Module.COURSES, Module.ATTENDANCE,
                    Module.RESULTS, Module.FEES, Module.PAYMENTS);
            case ADMIN -> throw new IllegalArgumentException("Administrator navigation is built by DashboardFrame.");
        };
    }

    private void addPage(String key, String label, Module module, java.awt.Component page) {
        if (!RolePermissions.allows(user.role(), module, Action.READ)
                || !navigationModules(user.role()).contains(module)) {
            throw new SecurityException("Role configuration attempted to expose a restricted section.");
        }
        registeredModules.add(module);
        JButton button = new JButton(label);
        button.putClientProperty("navLabel", label);
        button.setIcon(new ModuleIcon(key, new Color(0xB8, 0xC4, 0xDA)));
        button.setIconTextGap(12);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setForeground(Color.WHITE);
        button.setBackground(NAVY);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 8));
        button.setToolTipText(label);
        button.addActionListener(event -> showPage(key));
        navigationButtons.put(key, button);
        navigation.add(button);
        content.add(page, key);
    }

    private void showPage(String key) {
        cardLayout.show(content, key);
        for (var entry : navigationButtons.entrySet()) {
            boolean selected = entry.getKey().equals(key);
            JButton button = entry.getValue();
            button.setBackground(selected ? new Color(0x27, 0x36, 0x58) : NAVY);
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 3, 0, 0,
                            selected ? new Color(0x62, 0x8B, 0xFF) : NAVY),
                    BorderFactory.createEmptyBorder(10, 11, 10, 8)));
            button.setIcon(new ModuleIcon(entry.getKey(),
                    selected ? new Color(0x91, 0xB1, 0xFF) : new Color(0xB8, 0xC4, 0xDA)));
        }
        sectionTitle.setText((String) navigationButtons.get(key).getClientProperty("navLabel"));
    }

    private void toggleSidebar(JButton button) {
        sidebarCollapsed = !sidebarCollapsed;
        sidebar.setPreferredSize(new Dimension(sidebarCollapsed ? 76 : 230, 0));
        brandName.setText(sidebarCollapsed ? "E" : "EduNexus");
        accountName.setVisible(!sidebarCollapsed);
        passwordButton.setText(sidebarCollapsed ? "Password" : "Change password");
        signOutButton.setText(sidebarCollapsed ? "Exit" : "Sign out");
        button.setText(sidebarCollapsed ? "Expand" : "Collapse");
        for (var entry : navigationButtons.entrySet()) {
            JButton nav = entry.getValue();
            String label = (String) nav.getClientProperty("navLabel");
            nav.setText(sidebarCollapsed ? "" : label);
            nav.setHorizontalAlignment(sidebarCollapsed ? SwingConstants.CENTER : SwingConstants.LEFT);
            nav.setToolTipText(sidebarCollapsed ? label : null);
        }
        sidebar.revalidate();
        sidebar.repaint();
    }

    private void toggleTheme(JButton button) {
        darkMode = !darkMode;
        UiTheme.setup(darkMode);
        button.setText(darkMode ? "Light mode" : "Dark mode");
        for (Window window : Window.getWindows()) {
            UiTheme.refresh(window);
        }
    }

    private void addPage(String key, String label, Module module, EntityPanel.Page page) {
        addPage(key, label, module, new EntityPanel(page, () -> { }));
    }

    private EntityPanel.Page teacherProfile() {
        int teacherId = user.profileId();
        return new EntityPanel.Page("My profile", "Teacher", "Your registered contact and department details.",
                "teachers",
                "SELECT id AS ID, full_name AS Name, email AS Email, phone AS Phone, "
                        + "department AS Department, qualification AS Qualification "
                        + "FROM teachers WHERE id = " + teacherId,
                access(Module.PROFILE),
                EntityPanel.Field.text("full_name", "Full name", true),
                EntityPanel.Field.text("email", "Email", true),
                EntityPanel.Field.text("phone", "Phone", true),
                EntityPanel.Field.text("department", "Department", true),
                EntityPanel.Field.text("qualification", "Qualification", false));
    }

    private EntityPanel.Page teacherCourses() {
        int teacherId = user.profileId();
        return new EntityPanel.Page("My courses", "Course", "Courses assigned to your teacher profile.",
                "courses",
                RoleScopedQueries.teacherCourses(teacherId),
                access(Module.COURSES),
                EntityPanel.Field.text("code", "Course code", true),
                EntityPanel.Field.text("name", "Course name", true),
                EntityPanel.Field.integer("duration_years", "Duration (years)", true, 1));
    }

    private EntityPanel.Page teacherStudents() {
        int teacherId = user.profileId();
        return new EntityPanel.Page("My students", "Student", "Students in your assigned courses.",
                "students",
                RoleScopedQueries.teacherStudents(teacherId),
                access(Module.STUDENTS),
                EntityPanel.Field.text("student_code", "Student code", true),
                EntityPanel.Field.text("full_name", "Full name", true),
                EntityPanel.Field.text("enrollment_no", "Enrollment number", true),
                EntityPanel.Field.text("email", "Email", true),
                EntityPanel.Field.text("phone", "Phone", true),
                EntityPanel.Field.select("gender", "Gender", true, "Male", "Female", "Other"),
                EntityPanel.Field.text("address", "Address", false),
                EntityPanel.Field.choice("course_id", "Course",
                        "SELECT id, name FROM courses WHERE teacher_id = " + teacherId + " ORDER BY name", true),
                EntityPanel.Field.integer("academic_year", "Academic year", true, 1),
                EntityPanel.Field.date("admission_date", "Admission date (yyyy-MM-dd)", true),
                EntityPanel.Field.select("status", "Status", true, "ACTIVE", "INACTIVE"));
    }

    private EntityPanel.Page teacherAttendance() {
        int teacherId = user.profileId();
        String students = "SELECT id, student_code || ' - ' || full_name FROM students WHERE course_id "
                + "IN (SELECT id FROM courses WHERE teacher_id = " + teacherId + ") ORDER BY full_name";
        return new EntityPanel.Page("Attendance", "Attendance record", "Mark attendance for assigned students.",
                "attendance",
                RoleScopedQueries.teacherAttendance(teacherId),
                access(Module.ATTENDANCE),
                EntityPanel.Field.choice("student_id", "Student", students, true),
                EntityPanel.Field.date("att_date", "Date (yyyy-MM-dd)", true),
                EntityPanel.Field.select("status", "Status", true, "PRESENT", "ABSENT", "LEAVE"));
    }

    private EntityPanel.Page teacherExams() {
        int teacherId = user.profileId();
        return new EntityPanel.Page("Examinations", "Examination", "Manage examinations for assigned courses.",
                "examinations",
                RoleScopedQueries.teacherExaminations(teacherId),
                access(Module.EXAMS),
                EntityPanel.Field.text("name", "Examination name", true),
                EntityPanel.Field.choice("course_id", "Course",
                        "SELECT id, name FROM courses WHERE teacher_id = " + teacherId + " ORDER BY name", true),
                EntityPanel.Field.text("subject", "Subject", true),
                EntityPanel.Field.integer("max_marks", "Maximum marks", true, 1),
                EntityPanel.Field.date("exam_date", "Exam date (yyyy-MM-dd)", true));
    }

    private EntityPanel.Page teacherResults() {
        int teacherId = user.profileId();
        String examChoice = "SELECT e.id, e.name || ' / ' || e.subject || ' - ' || c.name "
                + "FROM examinations e JOIN courses c ON c.id = e.course_id "
                + "WHERE c.teacher_id = " + teacherId + " ORDER BY e.exam_date DESC";
        String studentChoice = "SELECT s.id, s.student_code || ' - ' || s.full_name FROM students s "
                + "WHERE s.course_id IN (SELECT id FROM courses WHERE teacher_id = " + teacherId
                + ") ORDER BY s.full_name";
        return new EntityPanel.Page("Results", "Result", "Record and review results for assigned courses.",
                "results",
                RoleScopedQueries.teacherResults(teacherId),
                access(Module.RESULTS),
                EntityPanel.Field.choice("exam_id", "Examination", examChoice, true),
                EntityPanel.Field.choice("student_id", "Student", studentChoice, true),
                EntityPanel.Field.integer("marks", "Marks earned", true, 0));
    }

    private EntityPanel.Page studentProfile() {
        int studentId = user.profileId();
        return new EntityPanel.Page("My profile", "Student", "Your personal and academic record.",
                "students",
                RoleScopedQueries.studentProfile(studentId),
                access(Module.PROFILE),
                EntityPanel.Field.text("student_code", "Student code", true),
                EntityPanel.Field.text("full_name", "Full name", true),
                EntityPanel.Field.text("enrollment_no", "Enrollment number", true),
                EntityPanel.Field.text("email", "Email", true),
                EntityPanel.Field.text("phone", "Phone", true),
                EntityPanel.Field.select("gender", "Gender", true, "Male", "Female", "Other"),
                EntityPanel.Field.text("address", "Address", false),
                EntityPanel.Field.choice("course_id", "Course", "SELECT id, name FROM courses", true),
                EntityPanel.Field.integer("academic_year", "Academic year", true, 1),
                EntityPanel.Field.date("admission_date", "Admission date (yyyy-MM-dd)", true),
                EntityPanel.Field.select("status", "Status", true, "ACTIVE", "INACTIVE"));
    }

    private EntityPanel.Page studentCourses() {
        int studentId = user.profileId();
        return new EntityPanel.Page("My course", "Course", "Your enrolled course information.",
                "courses",
                RoleScopedQueries.studentCourse(studentId),
                access(Module.COURSES),
                EntityPanel.Field.text("code", "Course code", true),
                EntityPanel.Field.text("name", "Course name", true),
                EntityPanel.Field.integer("duration_years", "Duration (years)", true, 1),
                EntityPanel.Field.money("total_fee", "Total fee", true, 0.01));
    }

    private EntityPanel.Page studentAttendance() {
        int studentId = user.profileId();
        return new EntityPanel.Page("My attendance", "Attendance record", "Your attendance history.",
                "attendance",
                RoleScopedQueries.studentAttendance(studentId),
                access(Module.ATTENDANCE),
                EntityPanel.Field.choice("student_id", "Student",
                        "SELECT id, student_code || ' - ' || full_name FROM students WHERE id = " + studentId, true),
                EntityPanel.Field.date("att_date", "Date (yyyy-MM-dd)", true),
                EntityPanel.Field.select("status", "Status", true, "PRESENT", "ABSENT", "LEAVE"));
    }

    private EntityPanel.Page studentResults() {
        int studentId = user.profileId();
        return new EntityPanel.Page("My results", "Result", "Your examination results and grades.",
                "results",
                RoleScopedQueries.studentResults(studentId),
                access(Module.RESULTS),
                EntityPanel.Field.choice("exam_id", "Examination",
                        "SELECT id, name || ' / ' || subject FROM examinations", true),
                EntityPanel.Field.choice("student_id", "Student",
                        "SELECT id, student_code || ' - ' || full_name FROM students WHERE id = " + studentId, true),
                EntityPanel.Field.integer("marks", "Marks earned", true, 0));
    }

    private EntityPanel.Page studentFees() {
        int studentId = user.profileId();
        return new EntityPanel.Page("My fees", "Fee record", "Your fee totals and outstanding balances.",
                "fees",
                RoleScopedQueries.studentFees(studentId),
                access(Module.FEES),
                EntityPanel.Field.choice("student_id", "Student",
                        "SELECT id, student_code || ' - ' || full_name FROM students WHERE id = " + studentId, true),
                EntityPanel.Field.text("title", "Fee title", true),
                EntityPanel.Field.money("amount", "Amount", true, 0.01),
                EntityPanel.Field.date("due_date", "Due date (yyyy-MM-dd)", true));
    }

    private EntityPanel.Page studentPayments() {
        int studentId = user.profileId();
        return new EntityPanel.Page("Payment history", "Payment", "Your recorded payment history.",
                "fee_payments",
                RoleScopedQueries.studentPayments(studentId),
                access(Module.PAYMENTS),
                EntityPanel.Field.choice("fee_id", "Fee",
                        "SELECT id, title FROM fees WHERE student_id = " + studentId, true),
                EntityPanel.Field.money("amount", "Payment amount", true, 0.01),
                EntityPanel.Field.date("payment_date", "Payment date (yyyy-MM-dd)", true),
                EntityPanel.Field.text("receipt_no", "Receipt number", true));
    }

    private EntityPanel.Access access(Module module) {
        return new EntityPanel.Access(
                RolePermissions.allows(user.role(), module, Action.CREATE),
                RolePermissions.allows(user.role(), module, Action.UPDATE),
                RolePermissions.allows(user.role(), module, Action.DELETE),
                RolePermissions.allows(user.role(), module, Action.EXPORT));
    }

    private final class OverviewPanel extends JPanel {
        private OverviewPanel() {
            super(new BorderLayout(0, 16));
            setBorder(BorderFactory.createEmptyBorder(28, 30, 30, 30));
            JLabel title = new JLabel("Welcome, " + user.fullName());
            title.setFont(title.getFont().deriveFont(Font.BOLD, 26f));
            JLabel subtitle = new JLabel(user.role() == Role.TEACHER
                    ? "Manage learning activity for your assigned courses."
                    : "A private overview of your academic information.");
            subtitle.setForeground(MUTED);
            JPanel heading = new JPanel(new BorderLayout(0, 6));
            heading.setOpaque(false);
            heading.add(title, BorderLayout.NORTH);
            heading.add(subtitle, BorderLayout.CENTER);
            add(heading, BorderLayout.NORTH);
            add(buildMetrics(), BorderLayout.CENTER);
        }

        private JPanel buildMetrics() {
            JPanel cards = new JPanel(new GridLayout(1, 3, 16, 16));
            cards.setOpaque(false);
            try (var connection = DBConnection.getConnection()) {
                List<Metric> metrics = user.role() == Role.TEACHER
                        ? teacherMetrics(connection) : studentMetrics(connection);
                for (Metric metric : metrics) {
                    JPanel card = new JPanel(new BorderLayout(0, 8));
                    card.setBackground(UIManager.getColor("Panel.background"));
                    card.putClientProperty("EduNexus.surface", true);
                    card.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(new Color(0xE2, 0xE8, 0xF0)),
                            BorderFactory.createEmptyBorder(18, 18, 18, 18)));
                    JLabel label = new JLabel(metric.label());
                    label.setForeground(MUTED);
                    JLabel value = new JLabel(metric.value());
                    value.setFont(value.getFont().deriveFont(Font.BOLD, 26f));
                    card.add(label, BorderLayout.NORTH);
                    card.add(value, BorderLayout.CENTER);
                    cards.add(card);
                }
            } catch (SQLException e) {
                throw new AppException("Could not load your role dashboard: " + e.getMessage(), e);
            }
            return cards;
        }

        private List<Metric> teacherMetrics(java.sql.Connection connection) throws SQLException {
            int teacherId = user.profileId();
            return List.of(
                    new Metric("Assigned courses", scalar(connection,
                            "SELECT COUNT(*) FROM courses WHERE teacher_id = ?", teacherId)),
                    new Metric("Assigned students", scalar(connection,
                            "SELECT COUNT(*) FROM students WHERE course_id IN "
                                    + "(SELECT id FROM courses WHERE teacher_id = ?)", teacherId)),
                    new Metric("Examinations", scalar(connection,
                            "SELECT COUNT(*) FROM examinations WHERE course_id IN "
                                    + "(SELECT id FROM courses WHERE teacher_id = ?)", teacherId)));
        }

        private List<Metric> studentMetrics(java.sql.Connection connection) throws SQLException {
            int studentId = user.profileId();
            String course;
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT c.name FROM students s JOIN courses c ON c.id = s.course_id WHERE s.id = ?")) {
                query.setInt(1, studentId);
                try (ResultSet result = query.executeQuery()) {
                    course = result.next() ? result.getString(1) : "No course";
                }
            }
            String attendance = scalar(connection, "SELECT COALESCE(ROUND(100.0 * "
                    + "SUM(CASE WHEN status = 'PRESENT' THEN 1 ELSE 0 END) / "
                    + "NULLIF(SUM(CASE WHEN status IN ('PRESENT', 'ABSENT') THEN 1 ELSE 0 END), 0), 1), 0) "
                    + "FROM attendance WHERE student_id = ?", studentId) + "% attendance";
            String balance = scalar(connection,
                    "SELECT COALESCE(SUM(amount - paid_amount), 0) FROM fees WHERE student_id = ?", studentId);
            return List.of(new Metric("Enrolled course", course),
                    new Metric("Attendance", attendance),
                    new Metric("Outstanding fees", "Rs. " + balance));
        }

        private String scalar(java.sql.Connection connection, String sql, int id) throws SQLException {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, id);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return "0";
                    }
                    return result.getString(1);
                }
            }
        }
    }

    private record Metric(String label, String value) {
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
