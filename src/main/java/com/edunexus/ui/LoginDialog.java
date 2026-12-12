package com.edunexus.ui;

import com.edunexus.config.DBConnection;
import com.edunexus.model.Admin;
import com.edunexus.util.PasswordUtil;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

public final class LoginDialog {
    private LoginDialog() { }

    public static Admin show(java.awt.Frame owner) {
        JDialog dialog = new JDialog(owner, "Sign in to EduNexus", true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel content = new JPanel(new BorderLayout(12, 14));
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 28, 22, 28));
        JLabel title = new JLabel("Welcome back", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(24f));
        JLabel subtitle = new JLabel("Sign in to manage your campus", SwingConstants.CENTER);
        JPanel heading = new JPanel(new BorderLayout(4, 4));
        heading.add(title, BorderLayout.NORTH);
        heading.add(subtitle, BorderLayout.CENTER);

        JTextField username = new JTextField("admin", 22);
        JPasswordField password = new JPasswordField(22);
        JPanel form = new JPanel(new GridBagLayout());
        addField(form, "Username", username, 0);
        addField(form, "Password", password, 1);
        JLabel demo = new JLabel("First-run demo login: admin / Admin@123", SwingConstants.CENTER);
        demo.setForeground(new java.awt.Color(0x67, 0x72, 0x85));
        JButton signIn = new JButton("Sign in");
        signIn.addActionListener(event -> {
            try {
                Admin admin = authenticate(username.getText().trim(), new String(password.getPassword()));
                if (admin == null) {
                    JOptionPane.showMessageDialog(dialog, "Username or password is incorrect.",
                            "Sign in failed", JOptionPane.ERROR_MESSAGE);
                } else {
                    dialog.getRootPane().putClientProperty("authenticatedAdmin", admin);
                    dialog.dispose();
                }
            } catch (SQLException | RuntimeException e) {
                JOptionPane.showMessageDialog(dialog, "Could not sign in: " + e.getMessage(),
                        "Database error", JOptionPane.ERROR_MESSAGE);
            } finally {
                password.setText("");
            }
        });
        JPanel footer = new JPanel(new BorderLayout(6, 8));
        footer.add(demo, BorderLayout.NORTH);
        footer.add(signIn, BorderLayout.SOUTH);
        content.add(heading, BorderLayout.NORTH);
        content.add(form, BorderLayout.CENTER);
        content.add(footer, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.getRootPane().setDefaultButton(signIn);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
        Object result = dialog.getRootPane().getClientProperty("authenticatedAdmin");
        return result instanceof Admin ? (Admin) result : null;
    }

    private static void addField(JPanel panel, String label, JTextField input, int row) {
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

    private static Admin authenticate(String username, String password) throws SQLException {
        if (username.isEmpty() || password.isEmpty()) return null;
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, username, password_hash, full_name, role FROM admins WHERE username = ?")) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next() || !PasswordUtil.verify(password, result.getString("password_hash"))) {
                    return null;
                }
                return new Admin(result.getInt("id"), result.getString("username"),
                        result.getString("full_name"), result.getString("role"));
            }
        }
    }
}
