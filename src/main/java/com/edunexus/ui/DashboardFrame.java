package com.edunexus.ui;

import com.edunexus.config.DBConnection;
import com.edunexus.config.DatabaseBackupService;
import com.edunexus.config.DatabaseInitializer;
import com.edunexus.security.RolePermissions;
import com.edunexus.security.RolePermissions.Action;
import com.edunexus.security.RolePermissions.Module;
import com.edunexus.model.Admin;
import com.edunexus.util.AppException;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JFileChooser;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.filechooser.FileNameExtensionFilter;

public final class DashboardFrame extends javax.swing.JFrame {
    private static final Color NAVY = new Color(0x13, 0x1D, 0x35);
    private static final Color PRIMARY = new Color(0x4F, 0x46, 0xE5);
    private static final Color MUTED = new Color(0x67, 0x72, 0x85);

    private final Admin admin;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel content = new JPanel(cardLayout);
    private final JPanel sidebar = new JPanel(new BorderLayout());
    private final Map<String, EntityPanel> entities = new LinkedHashMap<>();
    private final Map<String, JButton> navigationButtons = new LinkedHashMap<>();
    private final DashboardPanel dashboard = new DashboardPanel();
    private final UserAccountsPanel userAccounts;
    private JLabel accountName;
    private JLabel brandName;
    private JLabel sectionTitle;
    private JButton profileButton;
    private JButton signOutButton;
    private boolean sidebarCollapsed;
    private boolean darkMode;

    public DashboardFrame(Admin admin) {
        super("EduNexus | Campus Management");
        if (admin == null || !admin.isAdmin()) {
            throw new SecurityException("The administrator dashboard requires an ADMIN account.");
        }
        this.admin = admin;
        this.userAccounts = new UserAccountsPanel(this::refreshDashboard);
        setDefaultCloseOperation(javax.swing.JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1180, 760));
        setSize(1360, 860);
        setExtendedState(javax.swing.JFrame.MAXIMIZED_BOTH);
        setLocationRelativeTo(null);
        getContentPane().setLayout(new BorderLayout());
        add(buildNavigation(), BorderLayout.WEST);
        add(buildWorkspace(), BorderLayout.CENTER);
        content.add(dashboard, "dashboard");
        content.add(userAccounts, "users");
        addEntity("students", studentsPage());
        addEntity("courses", coursesPage());
        addEntity("teachers", teachersPage());
        addEntity("attendance", attendancePage());
        addEntity("exams", examsPage());
        addEntity("results", resultsPage());
        addEntity("fees", feesPage());
        addEntity("payments", paymentsPage());
        showPage("dashboard");
        dashboard.refresh();
    }

    private JPanel buildNavigation() {
        sidebar.setBackground(NAVY);
        sidebar.setPreferredSize(new Dimension(226, 0));
        JPanel brand = new JPanel(new BorderLayout(0, 3));
        brand.setBackground(NAVY);
        brand.setBorder(BorderFactory.createEmptyBorder(24, 20, 25, 16));
        brandName = new JLabel("EduNexus");
        brandName.setForeground(Color.WHITE);
        brandName.setFont(brandName.getFont().deriveFont(Font.BOLD, 24f));
        JLabel label = new JLabel("CAMPUS MANAGEMENT");
        label.setForeground(new Color(0xA8, 0xB3, 0xC8));
        label.setFont(label.getFont().deriveFont(Font.BOLD, 9f));
        brand.add(brandName, BorderLayout.NORTH);
        brand.add(label, BorderLayout.CENTER);
        sidebar.add(brand, BorderLayout.NORTH);

        JPanel links = new JPanel(new GridLayout(0, 1, 0, 5));
        links.setBackground(NAVY);
        links.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        addNavButton(links, "Overview", "dashboard");
        addNavButton(links, "Students", "students");
        addNavButton(links, "Courses", "courses");
        addNavButton(links, "Teachers", "teachers");
        addNavButton(links, "Attendance", "attendance");
        addNavButton(links, "Examinations", "exams");
        addNavButton(links, "Results", "results");
        addNavButton(links, "Fees", "fees");
        addNavButton(links, "Payments", "payments");
        addNavButton(links, "User access", "users");
        sidebar.add(links, BorderLayout.CENTER);

        JPanel account = new JPanel(new BorderLayout(0, 8));
        account.setBackground(NAVY);
        account.setBorder(BorderFactory.createEmptyBorder(14, 16, 20, 16));
        accountName = new JLabel("<html><b>" + escape(admin.fullName()) + "</b><br><font color='#A8B3C8'>"
                + escape(admin.role()) + "</font></html>");
        accountName.setForeground(Color.WHITE);
        JButton profile = new JButton("Admin profile");
        profile.addActionListener(event -> AdminProfileDialog.show(this, admin, updatedName ->
                accountName.setText("<html><b>" + escape(updatedName) + "</b><br><font color='#A8B3C8'>"
                        + escape(admin.role()) + "</font></html>")));
        JButton logout = new JButton("Sign out");
        logout.addActionListener(event -> {
            dispose();
            System.exit(0);
        });
        account.add(accountName, BorderLayout.NORTH);
        profileButton = profile;
        signOutButton = logout;
        account.add(profileButton, BorderLayout.CENTER);
        account.add(signOutButton, BorderLayout.SOUTH);
        sidebar.add(account, BorderLayout.SOUTH);
        return sidebar;
    }

    private JPanel buildWorkspace() {
        JPanel workspace = new JPanel(new BorderLayout());
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xE2, 0xE8, 0xF0)),
                BorderFactory.createEmptyBorder(14, 26, 14, 24)));
        sectionTitle = new JLabel("Student information system");
        sectionTitle.setForeground(MUTED);
        JButton collapse = new JButton("Collapse");
        collapse.setToolTipText("Collapse or expand the navigation sidebar");
        collapse.addActionListener(event -> toggleSidebar(collapse));
        JPanel titleArea = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleArea.setOpaque(false);
        titleArea.add(collapse);
        titleArea.add(sectionTitle);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JLabel date = new JLabel(java.time.LocalDate.now().toString());
        date.setForeground(MUTED);
        JTextField globalSearch = new JTextField(16);
        globalSearch.putClientProperty("JTextField.placeholderText", "Search all records");
        JButton search = new JButton("Search");
        search.addActionListener(event -> showGlobalSearch(globalSearch.getText()));
        globalSearch.addActionListener(event -> showGlobalSearch(globalSearch.getText()));
        JButton backup = new JButton("Backup");
        backup.addActionListener(event -> chooseBackup());
        JButton restore = new JButton("Restore");
        restore.addActionListener(event -> chooseRestore());
        JButton reset = new JButton("Reset demo");
        reset.addActionListener(event -> resetDemoData());
        JButton theme = new JButton("Dark mode");
        theme.addActionListener(event -> toggleTheme(theme));
        JButton refresh = new JButton("Refresh data");
        refresh.addActionListener(event -> refreshAll());
        right.add(date);
        right.add(globalSearch);
        right.add(search);
        right.add(backup);
        right.add(restore);
        right.add(reset);
        right.add(theme);
        right.add(refresh);
        topBar.add(titleArea, BorderLayout.WEST);
        topBar.add(right, BorderLayout.EAST);
        workspace.add(topBar, BorderLayout.NORTH);
        workspace.add(content, BorderLayout.CENTER);
        return workspace;
    }

    private void showGlobalSearch(String term) {
        String value = term == null ? "" : term.trim();
        if (value.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter a name, student ID, enrollment number, email or course.",
                    "Global search", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        DefaultTableModel results = new DefaultTableModel(new Object[] {"Type", "ID", "Name", "Details"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        String sql = "SELECT 'Student' AS Type, id AS ID, full_name AS Name, "
                + "student_code || ' / ' || enrollment_no || ' / ' || email || ' / ' || phone AS Details "
                + "FROM students WHERE lower(full_name || ' ' || student_code || ' ' || enrollment_no || ' ' "
                + "|| email || ' ' || phone) LIKE ? "
                + "UNION ALL SELECT 'Teacher', id, full_name, email || ' / ' || department || ' / ' || phone "
                + "FROM teachers WHERE lower(full_name || ' ' || email || ' ' || department || ' ' || phone) LIKE ? "
                + "UNION ALL SELECT 'Course', id, name, code || ' / ' || duration_years || ' years' "
                + "FROM courses WHERE lower(name || ' ' || code) LIKE ? ORDER BY 1, 3";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            String pattern = "%" + value.toLowerCase(java.util.Locale.ROOT) + "%";
            statement.setString(1, pattern);
            statement.setString(2, pattern);
            statement.setString(3, pattern);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    results.addRow(new Object[] {rows.getString(1), rows.getInt(2), rows.getString(3), rows.getString(4)});
                }
            }
            if (results.getRowCount() == 0) {
                JOptionPane.showMessageDialog(this, "No matching records were found.",
                        "Global search", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JTable table = new JTable(results);
                table.setAutoCreateRowSorter(true);
                table.setRowHeight(28);
                JOptionPane.showMessageDialog(this, new JScrollPane(table),
                        "Search results (" + results.getRowCount() + ")", JOptionPane.PLAIN_MESSAGE);
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Global search failed: " + e.getMessage(),
                    "Search error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void chooseBackup() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save EduNexus database backup");
        chooser.setSelectedFile(new java.io.File("edunexus-backup.db"));
        chooser.setFileFilter(new FileNameExtensionFilter("SQLite database (*.db)", "db"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            Path backup = DatabaseBackupService.createBackup(chooser.getSelectedFile().toPath());
            JOptionPane.showMessageDialog(this, "Database backup saved:\n" + backup,
                    "Backup complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException | SQLException e) {
            JOptionPane.showMessageDialog(this, "Could not create the backup: " + e.getMessage(),
                    "Backup failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void chooseRestore() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose an EduNexus SQLite backup");
        chooser.setFileFilter(new FileNameExtensionFilter("SQLite database (*.db)", "db"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        if (JOptionPane.showConfirmDialog(this,
                "Restoring replaces the current data. A safety backup will be created first. Continue?",
                "Confirm database restore", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
                != JOptionPane.YES_OPTION) return;
        try {
            DatabaseBackupService.restore(chooser.getSelectedFile().toPath());
            refreshAll();
            JOptionPane.showMessageDialog(this, "Database restored successfully.",
                    "Restore complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException | SQLException e) {
            JOptionPane.showMessageDialog(this, "Could not restore the database: " + e.getMessage(),
                    "Restore failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void resetDemoData() {
        if (JOptionPane.showConfirmDialog(this,
                "This replaces all student, course, teacher, attendance, exam, result and fee data with demo records. "
                        + "A safety backup will be created first. Continue?",
                "Confirm demo reset", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
                != JOptionPane.YES_OPTION) return;
        try {
            Path backup = DatabaseBackupService.createAutomaticBackup("before-demo-reset");
            DatabaseInitializer.resetToDemoData();
            refreshAll();
            JOptionPane.showMessageDialog(this, "Demo data restored. Safety backup:\n" + backup,
                    "Reset complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException | SQLException | AppException e) {
            JOptionPane.showMessageDialog(this, "Could not reset demo data: " + e.getMessage(),
                    "Reset failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void toggleTheme(JButton button) {
        darkMode = !darkMode;
        UiTheme.setup(darkMode);
        button.setText(darkMode ? "Light mode" : "Dark mode");
        for (Window window : Window.getWindows()) UiTheme.refresh(window);
        refreshAll();
    }

    private void addNavButton(JPanel parent, String label, String key) {
        if ("users".equals(key) && !RolePermissions.allows(
                com.edunexus.model.Role.ADMIN, Module.USERS, Action.READ)) {
            throw new SecurityException("The user-access section must remain administrator-only.");
        }
        JButton button = new JButton(label);
        button.setIcon(new ModuleIcon(key, new Color(0xB8, 0xC4, 0xDA)));
        button.setIconTextGap(12);
        button.putClientProperty("navLabel", label);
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
        parent.add(button);
    }

    private void showPage(String key) {
        cardLayout.show(content, key);
        for (Map.Entry<String, JButton> entry : navigationButtons.entrySet()) {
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
        if (sectionTitle != null) {
            sectionTitle.setText(navigationButtons.containsKey(key)
                    ? (String) navigationButtons.get(key).getClientProperty("navLabel")
                    : "Student information system");
        }
    }

    private void toggleSidebar(JButton button) {
        sidebarCollapsed = !sidebarCollapsed;
        sidebar.setPreferredSize(new Dimension(sidebarCollapsed ? 76 : 226, 0));
        brandName.setText(sidebarCollapsed ? "E" : "EduNexus");
        accountName.setVisible(!sidebarCollapsed);
        profileButton.setText(sidebarCollapsed ? "Profile" : "Admin profile");
        signOutButton.setText(sidebarCollapsed ? "Exit" : "Sign out");
        button.setText(sidebarCollapsed ? "Expand" : "Collapse");
        for (Map.Entry<String, JButton> entry : navigationButtons.entrySet()) {
            JButton nav = entry.getValue();
            String label = (String) nav.getClientProperty("navLabel");
            nav.setText(sidebarCollapsed ? "" : label);
            nav.setHorizontalAlignment(sidebarCollapsed ? SwingConstants.CENTER : SwingConstants.LEFT);
            nav.setToolTipText(sidebarCollapsed ? label : null);
        }
        sidebar.revalidate();
        sidebar.repaint();
    }

    private void addEntity(String key, EntityPanel.Page page) {
        EntityPanel panel = new EntityPanel(page, this::refreshDashboard);
        entities.put(key, panel);
        content.add(panel, key);
    }

    private void refreshAll() {
        for (EntityPanel panel : entities.values()) {
            panel.refresh();
        }
        refreshDashboard();
    }

    private void refreshDashboard() {
        dashboard.refresh();
    }

    private EntityPanel.Page studentsPage() {
        return new EntityPanel.Page("Students", "Student", "Manage admissions, contact information and enrolment.",
                "students",
                "SELECT s.id AS ID, s.student_code AS Code, s.full_name AS Student, "
                        + "s.enrollment_no AS Enrollment, s.email AS Email, s.phone AS Phone, "
                        + "s.gender AS Gender, c.name AS Course, s.academic_year AS AcademicYear, "
                        + "s.admission_date AS Admitted, s.status AS Status FROM students s "
                        + "JOIN courses c ON c.id = s.course_id ORDER BY s.full_name",
                EntityPanel.Field.text("student_code", "Student code", true),
                EntityPanel.Field.text("full_name", "Full name", true),
                EntityPanel.Field.text("enrollment_no", "Enrollment number", true),
                EntityPanel.Field.text("email", "Email", true),
                EntityPanel.Field.text("phone", "Phone", true),
                EntityPanel.Field.select("gender", "Gender", true, "Male", "Female", "Other"),
                EntityPanel.Field.text("address", "Address", false),
                EntityPanel.Field.choice("course_id", "Course", "SELECT id, name FROM courses ORDER BY name", true),
                EntityPanel.Field.integer("academic_year", "Academic year", true, 1),
                EntityPanel.Field.date("admission_date", "Admission date (yyyy-MM-dd)", true),
                EntityPanel.Field.select("status", "Status", true, "ACTIVE", "INACTIVE"));
    }

    private EntityPanel.Page coursesPage() {
        return new EntityPanel.Page("Courses", "Course", "Maintain programmes, fees and assigned faculty.",
                "courses",
                "SELECT c.id AS ID, c.code AS Code, c.name AS Course, c.duration_years AS Years, "
                        + "c.total_fee AS \"Total fee\", COALESCE(t.full_name, 'Unassigned') AS Teacher, "
                        + "(SELECT COUNT(*) FROM students s WHERE s.course_id = c.id) AS Students "
                        + "FROM courses c LEFT JOIN teachers t ON t.id = c.teacher_id ORDER BY c.name",
                EntityPanel.Field.text("code", "Course code", true),
                EntityPanel.Field.text("name", "Course name", true),
                EntityPanel.Field.integer("duration_years", "Duration (years)", true, 1),
                EntityPanel.Field.money("total_fee", "Total fee", true, 0.01),
                EntityPanel.Field.choice("teacher_id", "Teacher", "SELECT id, full_name FROM teachers ORDER BY full_name", false));
    }

    private EntityPanel.Page teachersPage() {
        return new EntityPanel.Page("Teachers", "Teacher", "Manage faculty profiles and contact details.",
                "teachers",
                "SELECT t.id AS ID, t.full_name AS Teacher, t.email AS Email, t.phone AS Phone, "
                        + "t.department AS Department, t.qualification AS Qualification, "
                        + "(SELECT COUNT(*) FROM courses c WHERE c.teacher_id = t.id) AS Courses "
                        + "FROM teachers t ORDER BY t.full_name",
                EntityPanel.Field.text("full_name", "Full name", true),
                EntityPanel.Field.text("email", "Email", true),
                EntityPanel.Field.text("phone", "Phone", true),
                EntityPanel.Field.text("department", "Department", true),
                EntityPanel.Field.text("qualification", "Qualification", false));
    }

    private EntityPanel.Page attendancePage() {
        return new EntityPanel.Page("Attendance", "Attendance record", "Record and review daily student attendance.",
                "attendance",
                "SELECT a.id AS ID, s.student_code AS Code, s.full_name AS Student, "
                        + "a.att_date AS AttendanceDate, a.status AS AttendanceStatus "
                        + "FROM attendance a JOIN students s ON s.id = a.student_id ORDER BY a.att_date DESC, s.full_name",
                EntityPanel.Field.choice("student_id", "Student", "SELECT id, student_code || ' - ' || full_name "
                        + "FROM students ORDER BY full_name", true),
                EntityPanel.Field.date("att_date", "Date (yyyy-MM-dd)", true),
                EntityPanel.Field.select("status", "Status", true, "PRESENT", "ABSENT", "LEAVE"));
    }

    private EntityPanel.Page examsPage() {
        return new EntityPanel.Page("Examinations", "Examination", "Schedule exams by course, subject and date.",
                "examinations",
                "SELECT e.id AS ID, e.name AS Examination, c.name AS Course, e.subject AS Subject, "
                        + "e.max_marks AS \"Max marks\", e.exam_date AS ExamDate FROM examinations e "
                        + "JOIN courses c ON c.id = e.course_id ORDER BY e.exam_date DESC",
                EntityPanel.Field.text("name", "Examination name", true),
                EntityPanel.Field.choice("course_id", "Course", "SELECT id, name FROM courses ORDER BY name", true),
                EntityPanel.Field.text("subject", "Subject", true),
                EntityPanel.Field.integer("max_marks", "Maximum marks", true, 1),
                EntityPanel.Field.date("exam_date", "Exam date (yyyy-MM-dd)", true));
    }

    private EntityPanel.Page resultsPage() {
        return new EntityPanel.Page("Results", "Result", "Record marks and review grades and pass status.",
                "results",
                "SELECT r.id AS ID, s.student_code AS Code, s.full_name AS Student, e.name AS Examination, "
                        + "e.subject AS Subject, r.marks AS Marks, e.max_marks AS Maximum, "
                        + "ROUND(r.marks * 100.0 / e.max_marks, 1) AS PercentValue, "
                        + "CASE WHEN r.marks * 100.0 / e.max_marks >= 90 THEN 'A+' "
                        + "WHEN r.marks * 100.0 / e.max_marks >= 80 THEN 'A' "
                        + "WHEN r.marks * 100.0 / e.max_marks >= 70 THEN 'B' "
                        + "WHEN r.marks * 100.0 / e.max_marks >= 60 THEN 'C' "
                        + "WHEN r.marks * 100.0 / e.max_marks >= 50 THEN 'D' ELSE 'F' END AS Grade "
                        + ", CASE WHEN r.marks * 100.0 / e.max_marks >= 50 THEN 'PASS' ELSE 'FAIL' END AS Outcome "
                        + "FROM results r JOIN students s ON s.id = r.student_id "
                        + "JOIN examinations e ON e.id = r.exam_id ORDER BY e.exam_date DESC, s.full_name",
                EntityPanel.Field.choice("exam_id", "Examination", "SELECT e.id, e.name || ' / ' || e.subject || "
                        + "' - ' || c.name FROM examinations e JOIN courses c ON c.id = e.course_id "
                        + "ORDER BY e.exam_date DESC", true),
                EntityPanel.Field.choice("student_id", "Student", "SELECT id, student_code || ' - ' || full_name "
                        + "FROM students ORDER BY full_name", true),
                EntityPanel.Field.integer("marks", "Marks earned", true, 0));
    }

    private EntityPanel.Page feesPage() {
        return new EntityPanel.Page("Fees", "Fee record", "Track tuition, payments, balances and receipts.",
                "fees",
                "SELECT f.id AS ID, s.student_code AS Code, s.full_name AS Student, f.title AS Fee, "
                        + "f.amount AS Amount, f.paid_amount AS Paid, (f.amount - f.paid_amount) AS Balance, "
                        + "CASE WHEN f.paid_amount >= f.amount THEN 'PAID' "
                        + "WHEN f.paid_amount > 0 THEN 'PARTIAL' ELSE 'PENDING' END AS FeeStatus, "
                        + "f.due_date AS DueDate, f.payment_date AS PaymentDate, f.receipt_no AS Receipt "
                        + "FROM fees f JOIN students s ON s.id = f.student_id ORDER BY f.due_date",
                EntityPanel.Field.choice("student_id", "Student", "SELECT id, student_code || ' - ' || full_name "
                        + "FROM students ORDER BY full_name", true),
                EntityPanel.Field.text("title", "Fee title", true),
                EntityPanel.Field.money("amount", "Amount", true, 0.01),
                EntityPanel.Field.date("due_date", "Due date (yyyy-MM-dd)", true));
    }

    private EntityPanel.Page paymentsPage() {
        return new EntityPanel.Page("Payment history", "Payment", "Record and review individual fee payments.",
                "fee_payments",
                "SELECT p.id AS ID, s.student_code AS Code, s.full_name AS Student, f.title AS Fee, "
                        + "p.amount AS Amount, p.payment_date AS PaymentDate, p.receipt_no AS Receipt "
                        + "FROM fee_payments p JOIN fees f ON f.id = p.fee_id "
                        + "JOIN students s ON s.id = f.student_id ORDER BY p.payment_date DESC, p.id DESC",
                EntityPanel.Field.choice("fee_id", "Fee", "SELECT f.id, s.student_code || ' - ' || s.full_name "
                        + "|| ' / ' || f.title || ' / balance ' || (f.amount - f.paid_amount) "
                        + "FROM fees f JOIN students s ON s.id = f.student_id "
                        + "ORDER BY s.full_name, f.title", true),
                EntityPanel.Field.money("amount", "Payment amount", true, 0.01),
                EntityPanel.Field.date("payment_date", "Payment date (yyyy-MM-dd)", true),
                EntityPanel.Field.text("receipt_no", "Receipt number", true));
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private final class DashboardPanel extends JPanel {
        private final JLabel students = new JLabel("0");
        private final JLabel activeStudents = new JLabel("0");
        private final JLabel courses = new JLabel("0");
        private final JLabel teachers = new JLabel("0");
        private final JLabel attendanceRate = new JLabel("0%");
        private final JLabel feesCollected = new JLabel("0");
        private final JLabel outstanding = new JLabel("0");
        private final JProgressBar attendanceChart = new JProgressBar(0, 100);
        private final JProgressBar feeCollectionChart = new JProgressBar(0, 100);
        private final JComboBox<java.time.YearMonth> monthSelector = new JComboBox<>();
        private Timer attendanceAnimation;
        private Timer feesAnimation;
        private final Map<JLabel, Timer> metricAnimations = new IdentityHashMap<>();
        private final Map<JLabel, Double> metricValues = new IdentityHashMap<>();
        private final DefaultTableModel activityModel = new DefaultTableModel(
                new Object[] {"Activity", "When"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        private final DefaultTableModel examModel = new DefaultTableModel(
                new Object[] {"Examination", "Course", "Date"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        private DashboardPanel() {
            super(new BorderLayout());
            setBorder(BorderFactory.createEmptyBorder(28, 30, 30, 30));
            JLabel title = new JLabel("Overview");
            title.setFont(title.getFont().deriveFont(Font.BOLD, 26f));
            JLabel subtitle = new JLabel("A live snapshot of your institution.");
            subtitle.setForeground(MUTED);
            JPanel intro = new JPanel(new BorderLayout(0, 5));
            intro.setOpaque(false);
            intro.add(title, BorderLayout.NORTH);
            intro.add(subtitle, BorderLayout.CENTER);

            JPanel body = new JPanel();
            body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
            body.setOpaque(false);
            body.add(intro);
            body.add(Box.createVerticalStrut(18));

            JPanel metricGrid = new JPanel(new GridLayout(0, 4, 14, 14));
            metricGrid.setOpaque(false);
            metricGrid.add(metric("Students", students, "Total enrolled"));
            metricGrid.add(metric("Teachers", teachers, "Faculty members"));
            metricGrid.add(metric("Courses", courses, "Programmes"));
            metricGrid.add(metric("Revenue collected", feesCollected, "Recorded payments"));
            metricGrid.add(metric("Attendance", attendanceRate, "Current month"));
            metricGrid.add(metric("Active students", activeStudents, "Currently enrolled"));
            metricGrid.add(metric("Pending fees", outstanding, "Outstanding balance"));
            body.add(metricGrid);
            body.add(Box.createVerticalStrut(18));

            JPanel charts = new JPanel(new GridLayout(1, 2, 20, 0));
            charts.setOpaque(false);
            for (int offset = 5; offset >= 0; offset--) {
                monthSelector.addItem(java.time.YearMonth.now().minusMonths(offset));
            }
            monthSelector.setToolTipText("Choose the reporting month");
            monthSelector.addActionListener(event -> refresh());
            configureChart(attendanceChart);
            configureChart(feeCollectionChart);
            charts.add(chart("Monthly attendance", attendanceChart, true));
            charts.add(chart("Monthly fee collection", feeCollectionChart, false));
            body.add(charts);
            body.add(Box.createVerticalStrut(18));

            JTable activity = new JTable(activityModel);
            JTable upcoming = new JTable(examModel);
            styleDashboardTable(activity);
            styleDashboardTable(upcoming);
            activity.putClientProperty("JTable.emptyText", "No recent activity yet");
            upcoming.putClientProperty("JTable.emptyText", "No upcoming examinations scheduled");
            JPanel dataPanels = new JPanel(new GridLayout(1, 2, 16, 0));
            dataPanels.setOpaque(false);
            dataPanels.add(sectionCard("Recent activity", activity));
            dataPanels.add(sectionCard("Upcoming examinations", upcoming));
            body.add(dataPanels);
            body.add(Box.createVerticalStrut(18));

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            actions.setOpaque(false);
            actions.add(quickAction("Add student", "students"));
            actions.add(quickAction("Mark attendance", "attendance"));
            actions.add(quickAction("Schedule exam", "exams"));
            actions.add(quickAction("Record payment", "payments"));
            JPanel actionCard = sectionCard("Quick actions", actions);
            body.add(actionCard);
            JScrollPane dashboardScroll = new JScrollPane(body);
            dashboardScroll.setBorder(BorderFactory.createEmptyBorder());
            dashboardScroll.setOpaque(false);
            dashboardScroll.getViewport().setOpaque(false);
            dashboardScroll.getVerticalScrollBar().setUnitIncrement(18);
            add(dashboardScroll, BorderLayout.CENTER);
        }

        private JPanel sectionCard(String title, Component component) {
            JPanel panel = new JPanel(new BorderLayout(0, 10));
            panel.setBackground(UIManager.getColor("Panel.background"));
            panel.putClientProperty("EduNexus.surface", true);
            panel.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
                    BorderFactory.createEmptyBorder(14, 16, 14, 16)));
            JLabel heading = new JLabel(title);
            heading.setFont(heading.getFont().deriveFont(Font.BOLD, 15f));
            panel.add(heading, BorderLayout.NORTH);
            if (component instanceof JTable table) {
                table.setFillsViewportHeight(true);
                table.getTableHeader().setReorderingAllowed(false);
                JScrollPane scroll = new JScrollPane(table);
                scroll.setPreferredSize(new Dimension(380, 190));
                scroll.setBorder(BorderFactory.createEmptyBorder());
                panel.add(scroll, BorderLayout.CENTER);
            } else {
                panel.add(component, BorderLayout.CENTER);
            }
            return panel;
        }

        private void styleDashboardTable(JTable table) {
            table.setRowHeight(34);
            table.setShowGrid(false);
            table.setIntercellSpacing(new Dimension(0, 1));
            table.setFillsViewportHeight(true);
            table.getTableHeader().setReorderingAllowed(false);
        }

        private JButton quickAction(String label, String key) {
            JButton action = new JButton(label);
            action.addActionListener(event -> {
                showPage(key);
                EntityPanel panel = entities.get(key);
                if (panel != null) {
                    panel.createRecord();
                }
            });
            return action;
        }

        private JPanel chart(String title, JProgressBar progress, boolean showMonth) {
            JPanel panel = new JPanel(new BorderLayout(0, 8));
            panel.setOpaque(false);
            JLabel label = new JLabel(title);
            label.setFont(label.getFont().deriveFont(Font.BOLD, 14f));
            JPanel heading = new JPanel(new BorderLayout());
            heading.setOpaque(false);
            heading.add(label, BorderLayout.WEST);
            if (showMonth) {
                heading.add(monthSelector, BorderLayout.EAST);
            }
            panel.add(heading, BorderLayout.NORTH);
            panel.add(progress, BorderLayout.CENTER);
            return panel;
        }

        private void configureChart(JProgressBar chart) {
            chart.setStringPainted(true);
            chart.setPreferredSize(new Dimension(200, 26));
            chart.setToolTipText("Calculated from saved attendance and fee records");
        }

        private JPanel metric(String label, JLabel value, String caption) {
            JPanel card = new JPanel(new BorderLayout(0, 7));
            card.setBackground(UIManager.getColor("Panel.background"));
            card.putClientProperty("EduNexus.surface", true);
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(0xE2, 0xE8, 0xF0)),
                    BorderFactory.createEmptyBorder(18, 18, 18, 16)));
            JLabel heading = new JLabel(label);
            heading.setForeground(MUTED);
            value.setFont(value.getFont().deriveFont(Font.BOLD, 29f));
            value.setForeground(PRIMARY);
            JLabel note = new JLabel(caption);
            note.setForeground(MUTED);
            card.add(heading, BorderLayout.NORTH);
            card.add(value, BorderLayout.CENTER);
            card.add(note, BorderLayout.SOUTH);
            return card;
        }

        private void refresh() {
            try (Connection connection = DBConnection.getConnection()) {
                java.time.YearMonth month = (java.time.YearMonth) monthSelector.getSelectedItem();
                if (month == null) {
                    month = java.time.YearMonth.now();
                }
                animateMetric(students, Double.parseDouble(count(connection, "SELECT COUNT(*) FROM students")),
                        "%.0f");
                animateMetric(activeStudents,
                        Double.parseDouble(count(connection, "SELECT COUNT(*) FROM students WHERE status = 'ACTIVE'")),
                        "%.0f");
                animateMetric(courses, Double.parseDouble(count(connection, "SELECT COUNT(*) FROM courses")), "%.0f");
                animateMetric(teachers, Double.parseDouble(count(connection, "SELECT COUNT(*) FROM teachers")), "%.0f");
                double attendance = sum(connection,
                        "SELECT COALESCE(100.0 * SUM(CASE WHEN status = 'PRESENT' THEN 1 ELSE 0 END) "
                                + "/ NULLIF(SUM(CASE WHEN status IN ('PRESENT', 'ABSENT') THEN 1 ELSE 0 END), 0), 0) "
                                + "FROM attendance WHERE strftime('%Y-%m', att_date) = ?",
                        month.toString());
                double collected = sum(connection, "SELECT COALESCE(SUM(amount), 0) FROM fee_payments");
                double pending = sum(connection, "SELECT COALESCE(SUM(amount - paid_amount), 0) FROM fees");
                double monthlyCollected = sum(connection,
                        "SELECT COALESCE(SUM(amount), 0) FROM fee_payments "
                                + "WHERE strftime('%Y-%m', payment_date) = ?", month.toString());
                double monthlyPending = sum(connection,
                        "SELECT COALESCE(SUM(amount - paid_amount), 0) FROM fees "
                                + "WHERE strftime('%Y-%m', due_date) = ?", month.toString());
                double monthlyTotal = monthlyCollected + monthlyPending;
                double collectedRate = monthlyTotal == 0 ? 0 : monthlyCollected * 100.0 / monthlyTotal;
                animateMetric(attendanceRate, attendance, "%.1f%%");
                animateMetric(feesCollected, collected, "Rs. %,.0f");
                animateMetric(outstanding, pending, "Rs. %,.0f");
                attendanceChart.setToolTipText("Attendance for " + month
                        + ", based on recorded present and absent entries");
                attendanceChart.setString(String.format("%.1f%%", attendance));
                animateChart(attendanceChart, (int) Math.round(attendance), true);
                animateChart(feeCollectionChart, (int) Math.round(collectedRate), false);
                feeCollectionChart.setToolTipText(String.format("Rs. %,.0f collected in %s",
                        monthlyCollected, month));
                feeCollectionChart.setString(String.format("Rs. %,.0f | %.1f%%",
                        monthlyCollected, collectedRate));
                activityModel.setRowCount(0);
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT message, created_at FROM activity_log ORDER BY id DESC LIMIT 10");
                     ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        activityModel.addRow(new Object[] {result.getString(1), result.getTimestamp(2)});
                    }
                }
                examModel.setRowCount(0);
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT e.name, c.name, e.exam_date FROM examinations e "
                                + "JOIN courses c ON c.id = e.course_id "
                                + "WHERE date(e.exam_date) >= date('now', 'localtime') "
                                + "ORDER BY date(e.exam_date), e.name LIMIT 6");
                     ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        examModel.addRow(new Object[] {result.getString(1), result.getString(2), result.getString(3)});
                    }
                }
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(DashboardFrame.this,
                        "Could not refresh dashboard: " + e.getMessage(), "EduNexus", JOptionPane.ERROR_MESSAGE);
            }
        }

        private String count(Connection connection, String sql) throws SQLException {
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {
                result.next();
                return Integer.toString(result.getInt(1));
            }
        }

        private double sum(Connection connection, String sql) throws SQLException {
            try (PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getDouble(1);
            }
        }

        private double sum(Connection connection, String sql, String value) throws SQLException {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, value);
                try (ResultSet result = statement.executeQuery()) {
                    result.next();
                    return result.getDouble(1);
                }
            }
        }

        private void animateChart(JProgressBar chart, int target, boolean attendance) {
            Timer running = attendance ? attendanceAnimation : feesAnimation;
            if (running != null) {
                running.stop();
            }
            Timer animation = new Timer(12, null);
            animation.addActionListener(event -> {
                int current = chart.getValue();
                if (current == target) {
                    animation.stop();
                } else {
                    chart.setValue(current + Integer.signum(target - current));
                }
            });
            if (attendance) {
                attendanceAnimation = animation;
            } else {
                feesAnimation = animation;
            }
            animation.start();
        }

        private void animateMetric(JLabel label, double target, String format) {
            Timer running = metricAnimations.remove(label);
            if (running != null) {
                running.stop();
            }
            double start = metricValues.getOrDefault(label, 0.0);
            int[] frame = {0};
            Timer animation = new Timer(15, null);
            animation.addActionListener(event -> {
                frame[0]++;
                double value = start + (target - start) * frame[0] / 16.0;
                metricValues.put(label, value);
                label.setText(String.format(format, value));
                if (frame[0] >= 16) {
                    metricValues.put(label, target);
                    label.setText(String.format(format, target));
                    animation.stop();
                    metricAnimations.remove(label);
                }
            });
            metricAnimations.put(label, animation);
            animation.start();
        }
    }
}
