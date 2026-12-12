package com.edunexus.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class DatabaseBackupService {
    private DatabaseBackupService() { }

    public static Path createBackup(Path destination) throws IOException, SQLException {
        Path database = databasePath();
        Path target = destination.toAbsolutePath().normalize();
        if (database.equals(target)) throw new IOException("Choose a backup file outside the active database.");
        if (Files.exists(target)) throw new IOException("The selected backup file already exists.");
        Path parent = target.getParent();
        if (parent != null) Files.createDirectories(parent);
        try (var connection = DBConnection.getConnection();
             var statement = connection.prepareStatement("VACUUM INTO ?")) {
            statement.setString(1, target.toString());
            statement.execute();
            return target;
        }
    }

    public static Path createAutomaticBackup(String purpose) throws IOException, SQLException {
        Path database = databasePath();
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path backupDirectory = database.getParent() == null
                ? Path.of("data", "backups") : database.getParent().resolve("backups");
        String filename = database.getFileName() + "." + purpose + "-" + timestamp + ".db";
        return createBackup(backupDirectory.resolve(filename));
    }

    public static Path restore(Path source) throws IOException, SQLException {
        Path database = databasePath();
        Path backup = source.toAbsolutePath().normalize();
        if (!Files.isRegularFile(backup)) throw new IOException("The selected backup file does not exist.");
        if (database.equals(backup)) throw new IOException("The active database cannot be restored from itself.");
        validateBackup(backup);

        Path parent = database.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "edunexus-restore-", ".db");
        try {
            Files.copy(backup, temporary, StandardCopyOption.REPLACE_EXISTING);
            createAutomaticBackup("before-restore");
            try {
                Files.move(temporary, database, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temporary, database, StandardCopyOption.REPLACE_EXISTING);
            }
            return database;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void validateBackup(Path backup) throws SQLException, IOException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + backup)) {
            try (var statement = connection.createStatement();
                 var result = statement.executeQuery("PRAGMA integrity_check")) {
                if (!result.next() || !"ok".equalsIgnoreCase(result.getString(1))) {
                    throw new IOException("The selected file failed SQLite integrity validation.");
                }
            }
            try (var statement = connection.createStatement();
                 var tables = statement.executeQuery(
                         "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name IN "
                                 + "('admins', 'students', 'courses', 'teachers', 'fees')")) {
                if (!tables.next() || tables.getInt(1) != 5) {
                    throw new IOException("The selected file is not a complete EduNexus database backup.");
                }
            }
        }
    }

    private static Path databasePath() throws IOException {
        String url = AppConfig.get("db.url", "jdbc:sqlite:./data/edunexus.db");
        if (!url.startsWith("jdbc:sqlite:") || url.contains(":memory:")) {
            throw new IOException("Backup and restore require a file-based SQLite database.");
        }
        String location = url.substring("jdbc:sqlite:".length()).split("\\?", 2)[0];
        return Path.of(location).toAbsolutePath().normalize();
    }
}
