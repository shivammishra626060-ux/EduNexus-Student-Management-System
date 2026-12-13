package com.edunexus.ui;

import com.edunexus.config.UserAccountService;
import com.edunexus.model.AppUser;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingConstants;

public final class PasswordChangeDialog {
    private PasswordChangeDialog() {
    }

    public static boolean show(java.awt.Window owner, AppUser user, boolean required) {
        JDialog dialog = new JDialog(owner, "Change password", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel form = new JPanel(new GridBagLayout());
        JPasswordField current = new JPasswordField(24);
        JPasswordField next = new JPasswordField(24);
        JPasswordField confirm = new JPasswordField(24);
        addRow(form, 0, "Current / temporary password", current);
        addRow(form, 1, "New password (at least 10 characters)", next);
        addRow(form, 2, "Confirm new password", confirm);
        JButton save = new JButton("Change password");
        JButton cancel = new JButton(required ? "Exit" : "Cancel");
        JPanel actions = new JPanel();
        actions.add(save);
        actions.add(cancel);
        save.addActionListener(event -> {
            try {
                String newPassword = new String(next.getPassword());
                if (!newPassword.equals(new String(confirm.getPassword()))) {
                    throw new IllegalArgumentException("New password and confirmation do not match.");
                }
                UserAccountService.changePassword(user, new String(current.getPassword()), newPassword);
                dialog.getRootPane().putClientProperty("passwordChanged", Boolean.TRUE);
                dialog.dispose();
            } catch (IllegalArgumentException e) {
                JOptionPane.showMessageDialog(dialog, e.getMessage(), "Password not changed",
                        JOptionPane.WARNING_MESSAGE);
            } catch (RuntimeException e) {
                JOptionPane.showMessageDialog(dialog, "Could not change the password: " + e.getMessage(),
                        "Password error", JOptionPane.ERROR_MESSAGE);
            } finally {
                current.setText("");
                next.setText("");
                confirm.setText("");
            }
        });
        cancel.addActionListener(event -> dialog.dispose());
        JLabel heading = new JLabel(required
                ? "Set a private password before continuing."
                : "Confirm your current password to continue.", SwingConstants.CENTER);
        JPanel content = new JPanel(new BorderLayout(8, 12));
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(18, 18, 14, 18));
        content.add(heading, BorderLayout.NORTH);
        content.add(form, BorderLayout.CENTER);
        content.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.getRootPane().setDefaultButton(save);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
        return Boolean.TRUE.equals(dialog.getRootPane().getClientProperty("passwordChanged"));
    }

    private static void addRow(JPanel panel, int row, String label, JPasswordField input) {
        GridBagConstraints labelConstraints = new GridBagConstraints();
        labelConstraints.gridx = 0;
        labelConstraints.gridy = row;
        labelConstraints.anchor = GridBagConstraints.LINE_START;
        labelConstraints.insets = new Insets(6, 4, 6, 12);
        panel.add(new JLabel(label), labelConstraints);
        GridBagConstraints inputConstraints = new GridBagConstraints();
        inputConstraints.gridx = 1;
        inputConstraints.gridy = row;
        inputConstraints.weightx = 1;
        inputConstraints.fill = GridBagConstraints.HORIZONTAL;
        inputConstraints.insets = new Insets(6, 4, 6, 4);
        panel.add(input, inputConstraints);
    }
}
