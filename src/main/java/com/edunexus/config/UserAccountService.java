package com.edunexus.config;

import com.edunexus.model.AccountSummary;
import com.edunexus.model.AppUser;
import com.edunexus.model.LinkedProfile;
import com.edunexus.model.Role;
import com.edunexus.util.AppException;
import com.edunexus.util.PasswordUtil;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class UserAccountService {
    private UserAccountService() {
    }

    public static AppUser authenticate(String username, String password) throws SQLException {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            return null;
        }
        String sql = "SELECT ua.id, ua.username, ua.password_hash, ua.role, ua.must_change_password, "
                + "CASE ua.role WHEN 'ADMIN' THEN a.id WHEN 'TEACHER' THEN t.id ELSE s.id END AS profile_id, "
                + "CASE ua.role WHEN 'ADMIN' THEN a.full_name WHEN 'TEACHER' THEN t.full_name "
                + "ELSE s.full_name END AS full_name "
                + "FROM user_accounts ua LEFT JOIN admins a ON a.id = ua.admin_id "
                + "LEFT JOIN teachers t ON t.id = ua.teacher_id "
                + "LEFT JOIN students s ON s.id = ua.student_id "
                + "WHERE ua.username = ? AND ua.active = 1";
        try (var connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username.trim());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next() || !PasswordUtil.verify(password, result.getString("password_hash"))) {
                    return null;
                }
                Role role = Role.valueOf(result.getString("role"));
                return new AppUser(result.getInt("id"), role, result.getInt("profile_id"),
                        result.getString("username"), result.getString("full_name"),
                        result.getBoolean("must_change_password"));
            }
        }
    }

    public static int createLinkedAccount(Role role, int profileId, String username, String temporaryPassword) {
        if (role != Role.TEACHER && role != Role.STUDENT) {
            throw new IllegalArgumentException("Only teacher and student accounts can be provisioned here.");
        }
        String accountName = validateUsername(username);
        validatePassword(temporaryPassword);
        String profileColumn = role == Role.TEACHER ? "teacher_id" : "student_id";
        String profileTable = role == Role.TEACHER ? "teachers" : "students";
        String sql = "INSERT INTO user_accounts(username, password_hash, role, " + profileColumn + ") "
                + "SELECT ?, ?, ?, p.id FROM " + profileTable + " p "
                + "WHERE p.id = ? AND NOT EXISTS (SELECT 1 FROM user_accounts ua WHERE ua."
                + profileColumn + " = p.id)";
        try (var connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, accountName);
            statement.setString(2, PasswordUtil.hash(temporaryPassword));
            statement.setString(3, role.name());
            statement.setInt(4, profileId);
            if (statement.executeUpdate() != 1) {
                throw new IllegalArgumentException("Select an existing profile without a login account.");
            }
            try (var idQuery = connection.prepareStatement("SELECT id FROM user_accounts WHERE username = ?")) {
                idQuery.setString(1, accountName);
                try (ResultSet result = idQuery.executeQuery()) {
                    if (!result.next()) {
                        throw new SQLException("The new account could not be read back.");
                    }
                    return result.getInt(1);
                }
            }
        } catch (SQLException e) {
            if (isConstraintViolation(e)) {
                throw new IllegalArgumentException("That username is already in use.", e);
            }
            throw new AppException("Could not create the user account: " + e.getMessage(), e);
        }
    }

    public static List<AccountSummary> listAccounts() {
        String sql = "SELECT ua.id, ua.role, ua.username, ua.active, ua.must_change_password, "
                + "CASE ua.role WHEN 'ADMIN' THEN a.full_name WHEN 'TEACHER' THEN t.full_name "
                + "ELSE s.full_name END AS full_name "
                + "FROM user_accounts ua LEFT JOIN admins a ON a.id = ua.admin_id "
                + "LEFT JOIN teachers t ON t.id = ua.teacher_id "
                + "LEFT JOIN students s ON s.id = ua.student_id ORDER BY ua.role, full_name";
        List<AccountSummary> accounts = new ArrayList<>();
        try (var connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                accounts.add(new AccountSummary(result.getInt("id"), Role.valueOf(result.getString("role")),
                        result.getString("username"), result.getString("full_name"),
                        result.getBoolean("active"), result.getBoolean("must_change_password")));
            }
            return accounts;
        } catch (SQLException e) {
            throw new AppException("Could not load user accounts: " + e.getMessage(), e);
        }
    }

    public static List<LinkedProfile> availableProfiles(Role role) {
        if (role != Role.TEACHER && role != Role.STUDENT) {
            throw new IllegalArgumentException("Choose a teacher or student role.");
        }
        String profileColumn = role == Role.TEACHER ? "teacher_id" : "student_id";
        String profileTable = role == Role.TEACHER ? "teachers" : "students";
        String sql = "SELECT p.id, p.full_name FROM " + profileTable + " p "
                + "LEFT JOIN user_accounts ua ON ua." + profileColumn + " = p.id "
                + "WHERE ua.id IS NULL ORDER BY p.full_name";
        List<LinkedProfile> profiles = new ArrayList<>();
        try (var connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                profiles.add(new LinkedProfile(result.getInt(1), result.getString(2)));
            }
            return profiles;
        } catch (SQLException e) {
            throw new AppException("Could not load available profiles: " + e.getMessage(), e);
        }
    }

    public static void setActive(int accountId, boolean active) {
        try (var connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE user_accounts SET active = ? WHERE id = ? AND role <> 'ADMIN'")) {
            statement.setBoolean(1, active);
            statement.setInt(2, accountId);
            if (statement.executeUpdate() != 1) {
                throw new IllegalArgumentException("The selected non-admin account no longer exists.");
            }
        } catch (SQLException e) {
            throw new AppException("Could not update account status: " + e.getMessage(), e);
        }
    }

    public static void resetTemporaryPassword(int accountId, String temporaryPassword) {
        validatePassword(temporaryPassword);
        try (var connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE user_accounts SET password_hash = ?, must_change_password = 1 "
                             + "WHERE id = ? AND role <> 'ADMIN'")) {
            statement.setString(1, PasswordUtil.hash(temporaryPassword));
            statement.setInt(2, accountId);
            if (statement.executeUpdate() != 1) {
                throw new IllegalArgumentException("The selected non-admin account no longer exists.");
            }
        } catch (SQLException e) {
            throw new AppException("Could not reset the password: " + e.getMessage(), e);
        }
    }

    public static void deleteLinkedAccount(int accountId) {
        try (var connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM user_accounts WHERE id = ? AND role <> 'ADMIN'")) {
            statement.setInt(1, accountId);
            if (statement.executeUpdate() != 1) {
                throw new IllegalArgumentException("The selected non-admin account no longer exists.");
            }
        } catch (SQLException e) {
            throw new AppException("Could not delete the user account: " + e.getMessage(), e);
        }
    }

    public static void changePassword(AppUser user, String currentPassword, String newPassword) {
        if (user == null) {
            throw new IllegalArgumentException("Sign in before changing the password.");
        }
        validatePassword(newPassword);
        try (var connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                String currentHash;
                try (PreparedStatement query = connection.prepareStatement(
                        "SELECT password_hash FROM user_accounts WHERE id = ? AND active = 1")) {
                    query.setInt(1, user.accountId());
                    try (ResultSet result = query.executeQuery()) {
                        if (!result.next()) {
                            throw new IllegalArgumentException("This account is no longer active.");
                        }
                        currentHash = result.getString(1);
                    }
                }
                if (!PasswordUtil.verify(currentPassword, currentHash)) {
                    throw new IllegalArgumentException("The current password is incorrect.");
                }
                String newHash = PasswordUtil.hash(newPassword);
                try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE user_accounts SET password_hash = ?, must_change_password = 0 WHERE id = ?")) {
                    update.setString(1, newHash);
                    update.setInt(2, user.accountId());
                    update.executeUpdate();
                }
                if (user.role() == Role.ADMIN) {
                    try (PreparedStatement update = connection.prepareStatement(
                            "UPDATE admins SET password_hash = ? WHERE id = ?")) {
                        update.setString(1, newHash);
                        update.setInt(2, user.profileId());
                        update.executeUpdate();
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new AppException("Could not change the password: " + e.getMessage(), e);
        }
    }

    private static String validateUsername(String value) {
        String username = value == null ? "" : value.trim();
        if (!username.matches("[A-Za-z0-9._-]{3,50}")) {
            throw new IllegalArgumentException("Username must be 3-50 letters, digits, dots, underscores or hyphens.");
        }
        return username;
    }

    private static void validatePassword(String value) {
        if (value == null || value.length() < 10) {
            throw new IllegalArgumentException("Password must contain at least 10 characters.");
        }
    }

    private static boolean isConstraintViolation(SQLException exception) {
        String message = exception.getMessage();
        return exception.getErrorCode() == 19 || message != null && message.contains("constraint");
    }
}
