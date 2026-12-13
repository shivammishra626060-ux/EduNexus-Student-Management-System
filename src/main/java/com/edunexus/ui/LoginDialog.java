package com.edunexus.ui;

import com.edunexus.config.UserAccountService;
import com.edunexus.model.AppUser;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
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

    public static AppUser show(java.awt.Frame owner) {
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
                AppUser user = authenticate(username.getText().trim(), new String(password.getPassword()));
                if (user == null) {
                    JOptionPane.showMessageDialog(dialog, "Username or password is incorrect.",
                            "Sign in failed", JOptionPane.ERROR_MESSAGE);
                } else {
                    dialog.getRootPane().putClientProperty("authenticatedUser", user);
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
        Object result = dialog.getRootPane().getClientProperty("authenticatedUser");
        return result instanceof AppUser ? (AppUser) result : null;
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

    static AppUser authenticate(String username, String password) throws SQLException {
        return UserAccountService.authenticate(username, password);
    }
}
