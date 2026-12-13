package com.edunexus.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.edunexus.config.DatabaseInitializer;
import com.edunexus.model.AppUser;
import com.edunexus.model.Role;
import com.edunexus.config.UserAccountService;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LoginDialogTest {
    @TempDir
    Path temporaryDirectory;

    @BeforeEach
    void initializeDatabase() {
        System.setProperty("db.url", "jdbc:sqlite:" + temporaryDirectory.resolve("login-test.db"));
        System.setProperty("db.legacy.h2.url",
                "jdbc:h2:file:" + temporaryDirectory.resolve("no-legacy") + ";IFEXISTS=TRUE");
        DatabaseInitializer.initialize();
    }

    @AfterEach
    void clearOverrides() {
        System.clearProperty("db.url");
        System.clearProperty("db.legacy.h2.url");
    }

    @Test
    void authenticatesSeededAdminAndRejectsInvalidCredentials() throws Exception {
        AppUser admin = LoginDialog.authenticate("admin", "Admin@123");

        assertEquals("admin", admin.username());
        assertEquals("System Administrator", admin.fullName());
        assertEquals(Role.ADMIN, admin.role());
        assertNull(LoginDialog.authenticate("admin", "incorrect-password"));
        assertNull(LoginDialog.authenticate("", "Admin@123"));
        UserAccountService.changePassword(admin, "Admin@123", "Admin@123-new");
        assertNull(LoginDialog.authenticate("admin", "Admin@123"));
        assertEquals(Role.ADMIN, LoginDialog.authenticate("admin", "Admin@123-new").role());
    }
}
