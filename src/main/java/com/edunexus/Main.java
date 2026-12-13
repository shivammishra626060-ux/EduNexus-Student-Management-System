package com.edunexus;

import com.edunexus.config.DatabaseInitializer;
import com.edunexus.model.AppUser;
import com.edunexus.model.Admin;
import com.edunexus.model.Role;
import com.edunexus.ui.DashboardFrame;
import com.edunexus.ui.LoginDialog;
import com.edunexus.ui.PasswordChangeDialog;
import com.edunexus.ui.RoleDashboardFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public final class Main {
    private Main() { }

    public static void main(String[] args) {
        com.edunexus.ui.UiTheme.setup(false);
        try {
            DatabaseInitializer.initialize();
        } catch (RuntimeException e) {
            JOptionPane.showMessageDialog(null, e.getMessage(), "EduNexus could not start",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        SwingUtilities.invokeLater(() -> {
            AppUser user = LoginDialog.show(null);
            if (user == null) {
                return;
            }
            if (user.mustChangePassword() && !PasswordChangeDialog.show(null, user, true)) {
                return;
            }
            if (user.role() == Role.ADMIN) {
                Admin admin = new Admin(user.profileId(), user.username(), user.fullName(), user.role().name());
                new DashboardFrame(admin).setVisible(true);
            } else {
                new RoleDashboardFrame(user).setVisible(true);
            }
        });
    }
}
