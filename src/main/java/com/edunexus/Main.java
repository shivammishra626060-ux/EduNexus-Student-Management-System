package com.edunexus;

import com.edunexus.config.DatabaseInitializer;
import com.edunexus.model.Admin;
import com.edunexus.ui.DashboardFrame;
import com.edunexus.ui.LoginDialog;
import com.formdev.flatlaf.FlatLightLaf;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public final class Main {
    private Main() { }

    public static void main(String[] args) {
        FlatLightLaf.setup();
        try {
            DatabaseInitializer.initialize();
        } catch (RuntimeException e) {
            JOptionPane.showMessageDialog(null, e.getMessage(), "EduNexus could not start",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        SwingUtilities.invokeLater(() -> {
            Admin admin = LoginDialog.show(null);
            if (admin != null) {
                new DashboardFrame(admin).setVisible(true);
            }
        });
    }
}
