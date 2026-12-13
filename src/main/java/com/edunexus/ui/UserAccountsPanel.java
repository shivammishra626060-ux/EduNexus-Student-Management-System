package com.edunexus.ui;

import com.edunexus.config.DatabaseInitializer;
import com.edunexus.config.UserAccountService;
import com.edunexus.model.AccountSummary;
import com.edunexus.model.LinkedProfile;
import com.edunexus.model.Role;
import com.edunexus.util.AppException;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPasswordField;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.UIManager;

public final class UserAccountsPanel extends JPanel {
    private final Runnable onChanged;
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[] {"ID", "Role", "Username", "Linked profile", "Status", "Password reset required"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JTextField search = new JTextField(22);
    private final JButton resetPassword = new JButton("Reset password");
    private final JButton toggleAccess = new JButton("Disable access");
    private final JButton deleteAccount = new JButton("Delete account");

    public UserAccountsPanel(Runnable onChanged) {
        super(new BorderLayout(0, 14));
        this.onChanged = onChanged;
        setBorder(BorderFactory.createEmptyBorder(26, 30, 26, 30));
        buildHeader();
        buildTable();
        buildActions();
        refresh();
    }

    public void refresh() {
        List<AccountSummary> accounts = UserAccountService.listAccounts();
        model.setRowCount(0);
        for (AccountSummary account : accounts) {
            model.addRow(new Object[] {account.id(), account.role(), account.username(), account.fullName(),
                    account.active() ? "Active" : "Disabled", account.mustChangePassword() ? "Yes" : "No"});
        }
        updateSelectionActions();
    }

    private void buildHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 12));
        header.setOpaque(false);
        JPanel titleBlock = new JPanel(new BorderLayout(0, 4));
        titleBlock.setOpaque(false);
        JLabel title = new JLabel("User access");
        title.setFont(title.getFont().deriveFont(java.awt.Font.BOLD, 25f));
        JLabel subtitle = new JLabel("Provision teacher and student logins with a one-time password.");
        subtitle.setForeground(new java.awt.Color(0x67, 0x72, 0x85));
        titleBlock.add(title, BorderLayout.NORTH);
        titleBlock.add(subtitle, BorderLayout.CENTER);

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        search.putClientProperty("JTextField.placeholderText", "Search accounts");
        search.setToolTipText("Filter accounts by role, username, profile, or status");
        search.setPreferredSize(new Dimension(230, 38));
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                filter();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                filter();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                filter();
            }

            private void filter() {
                String value = search.getText().trim();
                sorter.setRowFilter(value.isEmpty() ? null
                        : RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(value)));
            }
        });
        JButton create = new JButton("Create account");
        create.addActionListener(event -> createAccount());
        JButton reload = new JButton("Refresh");
        reload.addActionListener(event -> runSafely(this::refresh));
        controls.add(search);
        controls.add(create);
        controls.add(reload);
        header.add(titleBlock, BorderLayout.WEST);
        header.add(controls, BorderLayout.EAST);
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
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 42));
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(java.awt.Font.BOLD));
        table.getColumnModel().getColumn(0).setMinWidth(0);
        table.getColumnModel().getColumn(0).setMaxWidth(0);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateSelectionActions();
            }
        });
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")));
        add(scroll, BorderLayout.CENTER);
    }

    private void buildActions() {
        JPanel actions = new JPanel();
        actions.setOpaque(false);
        resetPassword.addActionListener(event -> resetSelectedPassword());
        toggleAccess.addActionListener(event -> toggleSelectedAccess());
        deleteAccount.addActionListener(event -> deleteSelectedAccount());
        actions.add(resetPassword);
        actions.add(toggleAccess);
        actions.add(deleteAccount);
        add(actions, BorderLayout.SOUTH);
        updateSelectionActions();
    }

    private void createAccount() {
        JComboBox<Role> role = new JComboBox<>(new Role[] {Role.TEACHER, Role.STUDENT});
        JComboBox<LinkedProfile> profile = new JComboBox<>();
        JTextField username = new JTextField(20);
        JPasswordField temporaryPassword = new JPasswordField(20);
        reloadProfiles(role, profile);
        role.addActionListener(event -> reloadProfiles(role, profile));

        JPanel form = new JPanel(new GridBagLayout());
        addRow(form, 0, "Role", role);
        addRow(form, 1, "Linked profile", profile);
        addRow(form, 2, "Username", username);
        addRow(form, 3, "Temporary password (10+ characters)", temporaryPassword);
        int answer = JOptionPane.showConfirmDialog(this, form, "Create user account",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            temporaryPassword.setText("");
            return;
        }
        try {
            LinkedProfile selected = (LinkedProfile) profile.getSelectedItem();
            if (selected == null) {
                throw new IllegalArgumentException("There are no unlinked profiles for this role.");
            }
            String password = new String(temporaryPassword.getPassword());
            int accountId = UserAccountService.createLinkedAccount(
                    (Role) role.getSelectedItem(), selected.id(), username.getText(), password);
            DatabaseInitializer.logActivity("Provisioned a " + role.getSelectedItem() + " login");
            refresh();
            onChanged.run();
            JOptionPane.showMessageDialog(this, "Account created. The user must change the temporary password "
                    + "at first sign-in.", "Account created", JOptionPane.INFORMATION_MESSAGE);
            int viewRow = findViewRow(accountId);
            if (viewRow >= 0) {
                table.setRowSelectionInterval(viewRow, viewRow);
            }
        } catch (IllegalArgumentException | AppException e) {
            showError(e.getMessage());
        } finally {
            temporaryPassword.setText("");
        }
    }

    private void reloadProfiles(JComboBox<Role> role, JComboBox<LinkedProfile> profile) {
        profile.removeAllItems();
        try {
            for (LinkedProfile item : UserAccountService.availableProfiles((Role) role.getSelectedItem())) {
                profile.addItem(item);
            }
        } catch (RuntimeException e) {
            showError("Could not load profiles: " + e.getMessage());
        }
    }

    private void resetSelectedPassword() {
        int row = selectedModelRow();
        if (row < 0 || isAdministrator(row)) {
            return;
        }
        JPasswordField password = new JPasswordField(20);
        int answer = JOptionPane.showConfirmDialog(this, password,
                "Set a temporary password (10+ characters)", JOptionPane.OK_CANCEL_OPTION);
        if (answer != JOptionPane.OK_OPTION) {
            password.setText("");
            return;
        }
        try {
            UserAccountService.resetTemporaryPassword(accountId(row), new String(password.getPassword()));
            DatabaseInitializer.logActivity("Reset a non-admin account password");
            refresh();
            onChanged.run();
            JOptionPane.showMessageDialog(this, "Password reset. The user must change it at next sign-in.",
                    "Password reset", JOptionPane.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException | AppException e) {
            showError(e.getMessage());
        } finally {
            password.setText("");
        }
    }

    private void toggleSelectedAccess() {
        int row = selectedModelRow();
        if (row < 0 || isAdministrator(row)) {
            return;
        }
        boolean enable = "Disabled".equals(model.getValueAt(row, 4));
        if (JOptionPane.showConfirmDialog(this,
                (enable ? "Enable" : "Disable") + " access for " + model.getValueAt(row, 2) + "?",
                "Confirm account change", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
                != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            UserAccountService.setActive(accountId(row), enable);
            DatabaseInitializer.logActivity((enable ? "Enabled" : "Disabled") + " a non-admin account");
            refresh();
            onChanged.run();
        } catch (IllegalArgumentException | AppException e) {
            showError(e.getMessage());
        }
    }

    private void deleteSelectedAccount() {
        int row = selectedModelRow();
        if (row < 0 || isAdministrator(row)) {
            return;
        }
        if (JOptionPane.showConfirmDialog(this,
                "Delete login access for " + model.getValueAt(row, 3)
                        + "? The teacher/student record will remain.",
                "Confirm account deletion", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
                != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            UserAccountService.deleteLinkedAccount(accountId(row));
            DatabaseInitializer.logActivity("Deleted a non-admin login account");
            refresh();
            onChanged.run();
        } catch (IllegalArgumentException | AppException e) {
            showError(e.getMessage());
        }
    }

    private int selectedModelRow() {
        int selected = table.getSelectedRow();
        return selected < 0 ? -1 : table.convertRowIndexToModel(selected);
    }

    private int accountId(int modelRow) {
        return ((Number) model.getValueAt(modelRow, 0)).intValue();
    }

    private boolean isAdministrator(int modelRow) {
        return Role.ADMIN.equals(model.getValueAt(modelRow, 1));
    }

    private int findViewRow(int accountId) {
        for (int row = 0; row < model.getRowCount(); row++) {
            if (accountId(row) == accountId) {
                return table.convertRowIndexToView(row);
            }
        }
        return -1;
    }

    private void updateSelectionActions() {
        int row = selectedModelRow();
        boolean editable = row >= 0 && !isAdministrator(row);
        resetPassword.setEnabled(editable);
        toggleAccess.setEnabled(editable);
        deleteAccount.setEnabled(editable);
        if (editable) {
            toggleAccess.setText("Disabled".equals(model.getValueAt(row, 4))
                    ? "Enable access" : "Disable access");
        } else {
            toggleAccess.setText("Disable access");
        }
    }

    private void runSafely(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            showError(e.getMessage());
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message == null ? "The operation failed." : message,
                "User access", JOptionPane.ERROR_MESSAGE);
    }

    private static void addRow(JPanel panel, int row, String label, Component input) {
        GridBagConstraints labelConstraints = new GridBagConstraints();
        labelConstraints.gridx = 0;
        labelConstraints.gridy = row;
        labelConstraints.anchor = GridBagConstraints.LINE_START;
        labelConstraints.insets = new Insets(6, 6, 6, 12);
        panel.add(new JLabel(label), labelConstraints);
        GridBagConstraints valueConstraints = new GridBagConstraints();
        valueConstraints.gridx = 1;
        valueConstraints.gridy = row;
        valueConstraints.weightx = 1;
        valueConstraints.fill = GridBagConstraints.HORIZONTAL;
        valueConstraints.insets = new Insets(6, 6, 6, 6);
        panel.add(input, valueConstraints);
    }
}
