package com.edunexus.ui;

import com.edunexus.config.DBConnection;
import com.edunexus.config.FeePaymentService;
import com.edunexus.config.DatabaseInitializer;
import com.edunexus.util.AppException;
import com.edunexus.util.CsvExporter;
import com.edunexus.util.PdfExporter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

public final class EntityPanel extends JPanel {
    private final Page page;
    private final Runnable onChanged;
    private final Access access;
    private final DefaultTableModel model = new DefaultTableModel();
    private final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JTextField search = new JTextField(22);

    public EntityPanel(Page page, Runnable onChanged) {
        super(new BorderLayout(0, 14));
        this.page = page;
        this.onChanged = onChanged;
        this.access = page.access;
        setBorder(BorderFactory.createEmptyBorder(26, 30, 26, 30));
        buildHeader();
        buildTable();
        refresh();
    }

    public void refresh() {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(page.query);
             ResultSet results = statement.executeQuery()) {
            int columns = results.getMetaData().getColumnCount();
            Object[] names = new Object[columns];
            for (int i = 1; i <= columns; i++) {
                names[i - 1] = results.getMetaData().getColumnLabel(i);
            }

            List<Object[]> rows = new ArrayList<>();
            while (results.next()) {
                Object[] row = new Object[columns];
                for (int i = 0; i < columns; i++) {
                    row[i] = results.getObject(i + 1);
                }
                rows.add(row);
            }
            table.clearSelection();
            model.setDataVector(rows.toArray(new Object[0][]), names);
        } catch (SQLException e) {
            throw new AppException("Could not load " + page.title.toLowerCase() + ": " + e.getMessage(), e);
        }
    }

    public void createRecord() {
        if (!access.create()) {
            showError("Your role cannot create records in this section.");
            return;
        }
        editRecord(null);
    }

    private void buildHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 12));
        header.setOpaque(false);
        JPanel titleBlock = new JPanel(new BorderLayout(0, 4));
        titleBlock.setOpaque(false);
        JLabel title = new JLabel(page.title);
        title.setFont(title.getFont().deriveFont(java.awt.Font.BOLD, 25f));
        JLabel subtitle = new JLabel(page.description);
        subtitle.setForeground(new java.awt.Color(0x67, 0x72, 0x85));
        titleBlock.add(title, BorderLayout.NORTH);
        titleBlock.add(subtitle, BorderLayout.CENTER);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        search.putClientProperty("JTextField.placeholderText", "Search records");
        search.setToolTipText("Filter this table by any visible value");
        search.setPreferredSize(new Dimension(230, 38));
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) { filter(); }
            @Override
            public void removeUpdate(DocumentEvent event) { filter(); }
            @Override
            public void changedUpdate(DocumentEvent event) { filter(); }
            private void filter() {
                String value = search.getText().trim();
                sorter.setRowFilter(value.isEmpty() ? null : RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(value)));
            }
        });
        actions.add(search);
        if (access.export()) {
            actions.add(actionButton("Export CSV", this::exportCsv));
            actions.add(actionButton("Export PDF", this::exportPdf));
        }
        header.add(titleBlock, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
    }

    private void buildTable() {
        table.setRowHeight(40);
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(false);
        table.setRowSorter(sorter);
        table.setFillsViewportHeight(true);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setBackground(UIManager.getColor("Table.background"));
        table.setSelectionBackground(new java.awt.Color(0xDB, 0xE7, 0xFF));
        table.setSelectionForeground(new java.awt.Color(0x17, 0x2B, 0x4D));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 42));
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(java.awt.Font.BOLD));
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")));
        add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel();
        footer.setOpaque(false);
        if (access.create()) {
            footer.add(actionButton("Add", () -> editRecord(null)));
        }
        if (access.update()) {
            footer.add(actionButton("Edit selected", this::editSelected));
        }
        if (access.delete()) {
            footer.add(actionButton("Delete selected", this::deleteSelected));
        }
        if ("attendance".equals(page.table) && page.monthlyReport) {
            footer.add(actionButton("Monthly report", this::showMonthlyAttendance));
        }
        if ("fee_payments".equals(page.table)) {
            footer.add(actionButton("Print receipt", this::printReceipt));
        }
        footer.add(actionButton("Refresh", this::refresh));
        JLabel count = new JLabel("Select a row to edit or delete");
        count.setHorizontalAlignment(SwingConstants.RIGHT);
        count.setForeground(new java.awt.Color(0x67, 0x72, 0x85));
        footer.add(count);
        add(footer, BorderLayout.SOUTH);
    }

    private void showMonthlyAttendance() {
        String input = JOptionPane.showInputDialog(this, "Month (yyyy-MM):",
                YearMonth.now().toString());
        if (input == null) return;
        YearMonth month;
        try {
            month = YearMonth.parse(input.trim());
        } catch (java.time.format.DateTimeParseException e) {
            showError("Enter the month in yyyy-MM format.");
            return;
        }
        DefaultTableModel report = new DefaultTableModel(
                new Object[] {"Code", "Student", "Present", "Absent", "Leave", "Attendance %"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        String sql = "SELECT s.student_code, s.full_name, "
                + "SUM(CASE WHEN a.status = 'PRESENT' THEN 1 ELSE 0 END), "
                + "SUM(CASE WHEN a.status = 'ABSENT' THEN 1 ELSE 0 END), "
                + "SUM(CASE WHEN a.status = 'LEAVE' THEN 1 ELSE 0 END), "
                + "ROUND(100.0 * SUM(CASE WHEN a.status = 'PRESENT' THEN 1 ELSE 0 END) "
                + "/ NULLIF(SUM(CASE WHEN a.status IN ('PRESENT', 'ABSENT') THEN 1 ELSE 0 END), 0), 1) "
                + "FROM students s LEFT JOIN attendance a ON a.student_id = s.id "
                + "AND strftime('%Y-%m', a.att_date) = ? GROUP BY s.id ORDER BY s.full_name";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, month.toString());
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    report.addRow(new Object[] {results.getString(1), results.getString(2),
                            results.getInt(3), results.getInt(4), results.getInt(5),
                            results.getObject(6) == null ? "N/A" : results.getDouble(6) + "%"});
                }
            }
            JTable table = new JTable(report);
            table.setAutoCreateRowSorter(true);
            table.setRowHeight(26);
            JOptionPane.showMessageDialog(this, new JScrollPane(table),
                    "Attendance report - " + month, JOptionPane.PLAIN_MESSAGE);
        } catch (SQLException e) {
            showError("Could not create the monthly attendance report: " + e.getMessage());
        }
    }

    private void printReceipt() {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            showError("Select a payment first.");
            return;
        }
        int row = table.convertRowIndexToModel(selected);
        int paymentId = ((Number) model.getValueAt(row, 0)).intValue();
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save fee receipt");
        chooser.setSelectedFile(new File("fee-receipt-" + paymentId + ".pdf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        String sql = "SELECT p.receipt_no, s.full_name, s.student_code, f.title, p.amount, f.amount, p.payment_date "
                + "FROM fee_payments p JOIN fees f ON f.id = p.fee_id "
                + "JOIN students s ON s.id = f.student_id WHERE p.id = ?";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, paymentId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    showError("The selected payment no longer exists.");
                    return;
                }
                String date = result.getString(7);
                if (date == null) {
                    showError("This legacy payment has no date and cannot be printed as a receipt.");
                    return;
                }
                PdfExporter.exportReceipt(chooser.getSelectedFile(), result.getString(1), result.getString(2),
                        result.getString(3), result.getString(4), result.getBigDecimal(5).doubleValue(),
                        result.getBigDecimal(6).doubleValue(), LocalDate.parse(date));
            }
            JOptionPane.showMessageDialog(this, "Receipt saved successfully.",
                    "Receipt", JOptionPane.INFORMATION_MESSAGE);
        } catch (SQLException | RuntimeException e) {
            showError("Could not create the fee receipt: " + e.getMessage());
        }
    }

    private JButton actionButton(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(event -> {
            try {
                action.run();
            } catch (RuntimeException e) {
                showError(e.getMessage());
            }
        });
        return button;
    }

    private void editSelected() {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            showError("Select a record first.");
            return;
        }
        int row = table.convertRowIndexToModel(selected);
        editRecord(((Number) model.getValueAt(row, 0)).intValue());
    }

    private void editRecord(Integer id) {
        Form form = new Form(page.fields);
        if (id != null) {
            loadForm(id, form);
        }
        String title = (id == null ? "Add " : "Edit ") + page.singular;
        while (JOptionPane.showConfirmDialog(this, form.panel, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                List<Object> values = form.values();
                save(id, values);
                DatabaseInitializer.logActivity((id == null ? "Added " : "Updated ") + page.singular.toLowerCase());
                refresh();
                onChanged.run();
                JOptionPane.showMessageDialog(this, page.singular + (id == null ? " added." : " updated."),
                        "EduNexus", JOptionPane.INFORMATION_MESSAGE);
                return;
            } catch (IllegalArgumentException | SQLException e) {
                showError(e.getMessage());
            }
        }
    }

    private void loadForm(int id, Form form) {
        StringBuilder sql = new StringBuilder("SELECT ");
        for (int i = 0; i < page.fields.size(); i++) {
            if (i > 0) sql.append(", ");
            sql.append(page.fields.get(i).column);
        }
        sql.append(" FROM ").append(page.table).append(" WHERE id = ?");
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            statement.setInt(1, id);
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    throw new AppException("That record no longer exists.", new SQLException("Record not found."));
                }
                for (int i = 0; i < page.fields.size(); i++) {
                    form.setValue(i, results.getObject(i + 1));
                }
            }
        } catch (SQLException e) {
            throw new AppException("Could not load the selected record: " + e.getMessage(), e);
        }
    }

    private void save(Integer id, List<Object> values) throws SQLException {
        if (id == null && !access.create() || id != null && !access.update()) {
            throw new SecurityException("Your role cannot change records in this section.");
        }
        if ("fee_payments".equals(page.table)) {
            FeePaymentService.save(id,
                    (Integer) values.get(fieldIndex("fee_id")),
                    (BigDecimal) values.get(fieldIndex("amount")),
                    (java.sql.Date) values.get(fieldIndex("payment_date")),
                    (String) values.get(fieldIndex("receipt_no")));
            return;
        }
        StringBuilder sql = new StringBuilder();
        if (id == null) {
            sql.append("INSERT INTO ").append(page.table).append(" (");
            appendColumns(sql);
            sql.append(") VALUES (");
            for (int i = 0; i < values.size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append('?');
            }
            sql.append(')');
        } else {
            sql.append("UPDATE ").append(page.table).append(" SET ");
            for (int i = 0; i < page.fields.size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append(page.fields.get(i).column).append(" = ?");
            }
            sql.append(" WHERE id = ?");
        }
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            validateBusinessRules(connection, values, id);
            for (int i = 0; i < values.size(); i++) {
                setSqliteValue(statement, i + 1, values.get(i));
            }
            if (id != null) {
                statement.setInt(values.size() + 1, id);
            }
            statement.executeUpdate();
        }
    }

    private void setSqliteValue(PreparedStatement statement, int index, Object value) throws SQLException {
        if (value instanceof java.sql.Date date) {
            statement.setString(index, date.toLocalDate().toString());
        } else {
            statement.setObject(index, value);
        }
    }

    private void validateBusinessRules(Connection connection, List<Object> values, Integer id) throws SQLException {
        if ("fees".equals(page.table)) {
            BigDecimal amount = (BigDecimal) values.get(fieldIndex("amount"));
            BigDecimal paid = BigDecimal.ZERO;
            if (hasField("paid_amount")) {
                paid = (BigDecimal) values.get(fieldIndex("paid_amount"));
            } else if (id != null) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT paid_amount FROM fees WHERE id = ?")) {
                    statement.setInt(1, id);
                    try (ResultSet result = statement.executeQuery()) {
                        if (result.next()) paid = result.getBigDecimal(1);
                    }
                }
            }
            if (paid.compareTo(amount) > 0) {
                throw new IllegalArgumentException("The fee total cannot be lower than payments already recorded.");
            }
        } else if ("results".equals(page.table)) {
            int examId = (Integer) values.get(fieldIndex("exam_id"));
            int studentId = (Integer) values.get(fieldIndex("student_id"));
            int marks = (Integer) values.get(fieldIndex("marks"));
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT e.max_marks, e.course_id, s.course_id FROM examinations e "
                            + "JOIN students s ON s.id = ? WHERE e.id = ?")) {
                statement.setInt(1, studentId);
                statement.setInt(2, examId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        throw new IllegalArgumentException("Select a valid examination and student.");
                    }
                    if (result.getInt(2) != result.getInt(3)) {
                        throw new IllegalArgumentException("The student must belong to the examination course.");
                    }
                    if (marks > result.getInt(1)) {
                        throw new IllegalArgumentException("Marks cannot exceed the examination maximum.");
                    }
                }
            }
        }
    }

    private boolean hasField(String column) {
        return page.fields.stream().anyMatch(field -> field.column.equals(column));
    }

    private int fieldIndex(String column) {
        for (int i = 0; i < page.fields.size(); i++) {
            if (page.fields.get(i).column.equals(column)) return i;
        }
        throw new IllegalStateException("Missing configured field: " + column);
    }

    private void appendColumns(StringBuilder sql) {
        for (int i = 0; i < page.fields.size(); i++) {
            if (i > 0) sql.append(", ");
            sql.append(page.fields.get(i).column);
        }
    }

    private void deleteSelected() {
        if (!access.delete()) {
            showError("Your role cannot delete records in this section.");
            return;
        }
        int selected = table.getSelectedRow();
        if (selected < 0) {
            showError("Select a record first.");
            return;
        }
        int row = table.convertRowIndexToModel(selected);
        int id = ((Number) model.getValueAt(row, 0)).intValue();
        if (JOptionPane.showConfirmDialog(this, "Delete this " + page.singular.toLowerCase() + "?",
                "Confirm delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            if ("fee_payments".equals(page.table)) {
                FeePaymentService.delete(id);
            } else {
                try (Connection connection = DBConnection.getConnection();
                     PreparedStatement statement = connection.prepareStatement(
                             "DELETE FROM " + page.table + " WHERE id = ?")) {
                    statement.setInt(1, id);
                    statement.executeUpdate();
                }
            }
            DatabaseInitializer.logActivity("Deleted " + page.singular.toLowerCase());
            refresh();
            onChanged.run();
            JOptionPane.showMessageDialog(this, page.singular + " deleted.",
                    "EduNexus", JOptionPane.INFORMATION_MESSAGE);
        } catch (SQLException | IllegalArgumentException e) {
            showError("Could not delete record: " + e.getMessage());
        }
    }

    private void exportCsv() {
        export(false);
    }

    private void exportPdf() {
        export(true);
    }

    private void export(boolean pdf) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(page.title.toLowerCase().replace(' ', '-') + (pdf ? ".pdf" : ".csv")));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        List<String> headers = new ArrayList<>();
        for (int i = 0; i < model.getColumnCount(); i++) {
            headers.add(model.getColumnName(i));
        }
        List<List<String>> rows = new ArrayList<>();
        for (int row = 0; row < table.getRowCount(); row++) {
            int modelRow = table.convertRowIndexToModel(row);
            List<String> values = new ArrayList<>();
            for (int column = 0; column < model.getColumnCount(); column++) {
                Object value = model.getValueAt(modelRow, column);
                values.add(value == null ? "" : value.toString());
            }
            rows.add(values);
        }
        try {
            if (pdf) {
                PdfExporter.exportTable(chooser.getSelectedFile(), page.title, headers, rows);
            } else {
                CsvExporter.export(chooser.getSelectedFile(), headers, rows);
            }
            JOptionPane.showMessageDialog(this, "Export saved successfully.", "Export", JOptionPane.INFORMATION_MESSAGE);
        } catch (RuntimeException e) {
            showError(e.getMessage());
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message == null ? "The operation failed." : message,
                "EduNexus", JOptionPane.ERROR_MESSAGE);
    }

    public static final class Page {
        private final String title;
        private final String singular;
        private final String description;
        private final String table;
        private final String query;
        private final List<Field> fields;
        private final Access access;
        private final boolean monthlyReport;

        public Page(String title, String singular, String description, String table, String query, Field... fields) {
            this(title, singular, description, table, query, Access.admin(), true, fields);
        }

        public Page(String title, String singular, String description, String table, String query,
                    Access access, Field... fields) {
            this(title, singular, description, table, query, access, false, fields);
        }

        public Page(String title, String singular, String description, String table, String query,
                    Access access, boolean monthlyReport, Field... fields) {
            this.title = title;
            this.singular = singular;
            this.description = description;
            this.table = table;
            this.query = query;
            this.access = java.util.Objects.requireNonNull(access);
            this.monthlyReport = monthlyReport;
            this.fields = List.of(fields);
        }
    }

    public record Access(boolean create, boolean update, boolean delete, boolean export) {
        public static Access admin() {
            return new Access(true, true, true, true);
        }

        public static Access readOnly(boolean export) {
            return new Access(false, false, false, export);
        }

        public static Access attendanceEditor() {
            return new Access(true, true, false, true);
        }

        public static Access courseEditor() {
            return new Access(true, true, true, true);
        }
    }

    public static final class Field {
        private final String column;
        private final String label;
        private final Kind kind;
        private final boolean required;
        private final BigDecimal minimum;
        private final String optionsQuery;
        private final List<String> options;

        private Field(String column, String label, Kind kind, boolean required, BigDecimal minimum,
                      String optionsQuery, List<String> options) {
            this.column = column;
            this.label = label;
            this.kind = kind;
            this.required = required;
            this.minimum = minimum;
            this.optionsQuery = optionsQuery;
            this.options = options;
        }

        public static Field text(String column, String label, boolean required) {
            return new Field(column, label, Kind.TEXT, required, null, null, List.of());
        }

        public static Field integer(String column, String label, boolean required, int minimum) {
            return new Field(column, label, Kind.INTEGER, required, BigDecimal.valueOf(minimum), null, List.of());
        }

        public static Field money(String column, String label, boolean required, double minimum) {
            return new Field(column, label, Kind.MONEY, required, BigDecimal.valueOf(minimum), null, List.of());
        }

        public static Field date(String column, String label, boolean required) {
            return new Field(column, label, Kind.DATE, required, null, null, List.of());
        }

        public static Field bool(String column, String label) {
            return new Field(column, label, Kind.BOOLEAN, true, null, null, List.of());
        }

        public static Field choice(String column, String label, String query, boolean required) {
            return new Field(column, label, Kind.CHOICE, required, null, query, List.of());
        }

        public static Field select(String column, String label, boolean required, String... options) {
            return new Field(column, label, Kind.SELECT, required, null, null, List.of(options));
        }
    }

    private enum Kind { TEXT, INTEGER, MONEY, DATE, BOOLEAN, CHOICE, SELECT }

    private static final class Choice {
        private final Object value;
        private final String label;
        private Choice(Object value, String label) { this.value = value; this.label = label; }
        @Override public String toString() { return label; }
    }

    private static final class Form {
        private final JPanel panel = new JPanel(new GridBagLayout());
        private final List<Field> fields;
        private final List<Component> inputs = new ArrayList<>();

        private Form(List<Field> fields) {
            this.fields = fields;
            panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            for (int i = 0; i < fields.size(); i++) {
                Field field = fields.get(i);
                GridBagConstraints label = new GridBagConstraints();
                label.gridx = 0;
                label.gridy = i;
                label.anchor = GridBagConstraints.LINE_START;
                label.insets = new Insets(6, 6, 6, 12);
                panel.add(new JLabel(field.label), label);
                Component input = createInput(field);
                GridBagConstraints value = new GridBagConstraints();
                value.gridx = 1;
                value.gridy = i;
                value.weightx = 1;
                value.fill = GridBagConstraints.HORIZONTAL;
                value.insets = new Insets(6, 6, 6, 6);
                panel.add(input, value);
                inputs.add(input);
            }
        }

        private Component createInput(Field field) {
            if (field.kind == Kind.CHOICE) {
                JComboBox<Choice> choices = new JComboBox<>();
                if (!field.required) choices.addItem(new Choice(null, "Not assigned"));
                try (Connection connection = DBConnection.getConnection();
                     PreparedStatement statement = connection.prepareStatement(field.optionsQuery);
                     ResultSet results = statement.executeQuery()) {
                    while (results.next()) choices.addItem(new Choice(results.getInt(1), results.getString(2)));
                } catch (SQLException e) {
                    throw new AppException("Could not load options for " + field.label + ": " + e.getMessage(), e);
                }
                choices.setPreferredSize(new Dimension(260, 30));
                return choices;
            }
            if (field.kind == Kind.SELECT) {
                JComboBox<Choice> choices = new JComboBox<>();
                for (String option : field.options) {
                    choices.addItem(new Choice(option, option));
                }
                choices.setPreferredSize(new Dimension(260, 30));
                return choices;
            }
            if (field.kind == Kind.BOOLEAN) {
                return new JComboBox<>(new String[] {"Present", "Absent"});
            }
            JTextField text = new JTextField(22);
            if (field.kind == Kind.DATE) {
                text.setToolTipText("Use yyyy-MM-dd, for example 2026-07-18");
            }
            return text;
        }

        private void setValue(int index, Object value) {
            Field field = fields.get(index);
            Component input = inputs.get(index);
            if (field.kind == Kind.CHOICE || field.kind == Kind.SELECT) {
                JComboBox<?> combo = (JComboBox<?>) input;
                for (int i = 0; i < combo.getItemCount(); i++) {
                    Choice option = (Choice) combo.getItemAt(i);
                    Object selectedValue = field.kind == Kind.CHOICE && value != null
                            ? ((Number) value).intValue() : value;
                    if (java.util.Objects.equals(option.value, selectedValue)) {
                        combo.setSelectedIndex(i);
                        return;
                    }
                }
            } else if (field.kind == Kind.BOOLEAN) {
                ((JComboBox<?>) input).setSelectedIndex(Boolean.TRUE.equals(value) ? 0 : 1);
            } else if (value != null) {
                String text;
                if (value instanceof java.sql.Date) {
                    text = ((java.sql.Date) value).toLocalDate().toString();
                } else {
                    text = value.toString();
                }
                ((JTextField) input).setText(text);
            }
        }

        private List<Object> values() {
            List<Object> values = new ArrayList<>();
            for (int i = 0; i < fields.size(); i++) {
                Field field = fields.get(i);
                Component input = inputs.get(i);
                if (field.kind == Kind.CHOICE || field.kind == Kind.SELECT) {
                    Choice choice = (Choice) ((JComboBox<?>) input).getSelectedItem();
                    if (choice == null || choice.value == null) {
                        if (field.required) throw new IllegalArgumentException(field.label + " is required.");
                        values.add(null);
                    } else {
                        values.add(choice.value);
                    }
                    continue;
                }
                if (field.kind == Kind.BOOLEAN) {
                    values.add(((JComboBox<?>) input).getSelectedIndex() == 0);
                    continue;
                }
                String value = ((JTextField) input).getText().trim();
                if (value.isEmpty()) {
                    if (field.required) throw new IllegalArgumentException(field.label + " is required.");
                    values.add(null);
                    continue;
                }
                values.add(parse(field, value));
            }
            return values;
        }

        private Object parse(Field field, String value) {
            try {
                switch (field.kind) {
                    case TEXT:
                        if ("email".equals(field.column)) {
                            return com.edunexus.util.Validator.email(value);
                        }
                        if ("phone".equals(field.column)) {
                            return com.edunexus.util.Validator.phone(value);
                        }
                        return value;
                    case INTEGER:
                        int integer = Integer.parseInt(value);
                        if (field.minimum != null && BigDecimal.valueOf(integer).compareTo(field.minimum) < 0) {
                            throw new IllegalArgumentException(field.label + " must be at least " + field.minimum + ".");
                        }
                        return integer;
                    case MONEY:
                        BigDecimal money = new BigDecimal(value);
                        if (field.minimum != null && money.compareTo(field.minimum) < 0) {
                            throw new IllegalArgumentException(field.label + " must be at least " + field.minimum + ".");
                        }
                        return money;
                    case DATE:
                        return java.sql.Date.valueOf(LocalDate.parse(value));
                    default:
                        throw new IllegalArgumentException("Unsupported input type.");
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(field.label + " must be a valid number.");
            } catch (java.time.format.DateTimeParseException e) {
                throw new IllegalArgumentException(field.label + " must use yyyy-MM-dd format.");
            }
        }
    }
}
