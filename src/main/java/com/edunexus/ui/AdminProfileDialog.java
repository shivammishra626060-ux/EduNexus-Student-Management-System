package com.edunexus.ui;

import com.edunexus.config.DBConnection;
import com.edunexus.config.DatabaseInitializer;
import com.edunexus.model.Admin;
import com.edunexus.util.AppException;
import com.edunexus.util.PasswordUtil;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

final class AdminProfileDialog {
    private AdminProfileDialog() { }

    static void show(java.awt.Window owner, Admin admin, Consumer<String> onUpdated) {
        JDialog dialog = new JDialog(owner, "Admin profile", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        JPanel form = new JPanel(new GridBagLayout());
        JTextField name = new JTextField(admin.fullName(), 24);
        JTextField username = new JTextField(admin.username(), 24);
        username.setEditable(false);
        JPasswordField currentPassword = new JPasswordField(24);
        JPasswordField newPassword = new JPasswordField(24);
        JPasswordField confirmPassword = new JPasswordField(24);
        addRow(form, 0, "Full name", name);
        addRow(form, 1, "Username", username);
        addRow(form, 2, "Current password", currentPassword);
        addRow(form, 3, "New password (optional)", newPassword);
        addRow(form, 4, "Confirm new password", confirmPassword);

        JButton save = new JButton("Save profile");
        JButton cancel = new JButton("Cancel");
        JPanel actions = new JPanel();
        actions.add(save);
        actions.add(cancel);
        save.addActionListener(event -> {
            try {
                String fullName = name.getText().trim();
                if (fullName.isEmpty() || fullName.length() > 100) {
                    throw new IllegalArgumentException("Enter a name between 1 and 100 characters.");
                }
                String current = new String(currentPassword.getPassword());
                if (current.isEmpty()) throw new IllegalArgumentException("Enter your current password.");
                String newValue = new String(newPassword.getPassword());
                String confirmation = new String(confirmPassword.getPassword());
                if (!newValue.isEmpty() && newValue.length() < 10) {
                    throw new IllegalArgumentException("A new password must be at least 10 characters.");
                }
                if (!newValue.equals(confirmation)) {
                    throw new IllegalArgumentException("New password and confirmation do not match.");
                }
                try (var connection = DBConnection.getConnection();
                     ) {
                    connection.setAutoCommit(false);
                    try {
                        try (PreparedStatement query = connection.prepareStatement(
                                "SELECT password_hash FROM admins WHERE id = ?")) {
                            query.setInt(1, admin.id());
                            try (ResultSet result = query.executeQuery()) {
                                if (!result.next() || !PasswordUtil.verify(current, result.getString(1))) {
                                    throw new IllegalArgumentException("The current password is incorrect.");
                                }
                            }
                        }
                        String passwordHash = newValue.isEmpty() ? null : PasswordUtil.hash(newValue);
                        String sql = newValue.isEmpty()
                                ? "UPDATE admins SET full_name = ? WHERE id = ?"
                                : "UPDATE admins SET full_name = ?, password_hash = ? WHERE id = ?";
                        try (PreparedStatement update = connection.prepareStatement(sql)) {
                            update.setString(1, fullName);
                            if (newValue.isEmpty()) {
                                update.setInt(2, admin.id());
                            } else {
                                update.setString(2, passwordHash);
                                update.setInt(3, admin.id());
                            }
                            if (update.executeUpdate() != 1) {
                                throw new java.sql.SQLException("The admin profile no longer exists.");
                            }
                        }
                        try (PreparedStatement update = connection.prepareStatement(
                                "UPDATE user_accounts SET password_hash = COALESCE(?, password_hash) "
                                        + "WHERE admin_id = ?")) {
                            update.setString(1, passwordHash);
                            update.setInt(2, admin.id());
                            if (update.executeUpdate() != 1) {
                                throw new java.sql.SQLException("The admin login account is missing.");
                            }
                        }
                        connection.commit();
                    } catch (java.sql.SQLException | RuntimeException e) {
                        connection.rollback();
                        throw e;
                    } finally {
                        connection.setAutoCommit(true);
                    }
                }
                DatabaseInitializer.logActivity("Admin profile updated");
                onUpdated.accept(fullName);
                JOptionPane.showMessageDialog(dialog, "Admin profile saved.", "EduNexus",
                        JOptionPane.INFORMATION_MESSAGE);
                dialog.dispose();
            } catch (IllegalArgumentException e) {
                JOptionPane.showMessageDialog(dialog, e.getMessage(), "Profile not saved",
                        JOptionPane.WARNING_MESSAGE);
            } catch (java.sql.SQLException | AppException | IllegalStateException e) {
                JOptionPane.showMessageDialog(dialog, "Could not save the admin profile: " + e.getMessage(),
                        "Database error", JOptionPane.ERROR_MESSAGE);
            } finally {
                currentPassword.setText("");
                newPassword.setText("");
                confirmPassword.setText("");
            }
        });
        cancel.addActionListener(event -> dialog.dispose());
        JPanel content = new JPanel(new BorderLayout(8, 12));
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(18, 18, 14, 18));
        content.add(form, BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static void addRow(JPanel panel, int row, String label, JTextField input) {
        GridBagConstraints labelConstraints = new GridBagConstraints();
        labelConstraints.gridx = 0;
        labelConstraints.gridy = row;
        labelConstraints.anchor = GridBagConstraints.LINE_START;
        labelConstraints.insets = new Insets(6, 4, 6, 12);
        panel.add(new JLabel(label, SwingConstants.LEFT), labelConstraints);
        GridBagConstraints inputConstraints = new GridBagConstraints();
        inputConstraints.gridx = 1;
        inputConstraints.gridy = row;
        inputConstraints.weightx = 1;
        inputConstraints.fill = GridBagConstraints.HORIZONTAL;
        inputConstraints.insets = new Insets(6, 4, 6, 4);
        panel.add(input, inputConstraints);
    }
}
