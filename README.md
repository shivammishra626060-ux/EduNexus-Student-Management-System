# EduNexus Student Management System

EduNexus is an offline-capable Java desktop application for common campus administration workflows. It uses Java Swing for the UI, JDBC for persistence, and a local SQLite database. No external database service or account is required.

## Features

- Role-based sign-in for administrators, teachers, and students with PBKDF2-hashed passwords
- Separate administrator, assigned-course teacher, and student-owned information dashboards
- Admin-provisioned teacher/student accounts, temporary passwords, forced first-login password changes,
  account activation, and password resets
- Database-backed dashboard metrics, month-selectable attendance and fee collection, upcoming examinations, and quick actions
- Collapsible icon navigation, role-specific dark mode, and shared modern styling across management tables
- Student records with add, edit, delete, and search
- Teacher and course management
- Daily attendance with present, absent, and leave statuses, duplicate prevention, and monthly reports
- Examinations, marks, automatic percentage/grade/pass status, and result history
- Fee balances, payment history, and printable PDF receipts
- CSV exports and PDF receipts
- Local database backup and restore, demo-data reset, and light/dark themes
- Sample records created automatically on first launch

## Screenshots

![EduNexus sign-in screen](docs/screenshots/login.png)

![EduNexus dashboard](docs/screenshots/dashboard.png)

The screenshots use the included synthetic demo data. Do not add screenshots containing real student records to a public repository.

## Technology

- Java 17 language/API target (builds with Java 17 or newer)
- Java Swing with FlatLaf
- SQLite with JDBC
- Maven
- OpenPDF for PDF receipts
- JUnit 5 integration tests

The project targets Java 17 (`maven.compiler.release=17`) and runs with JDK 17 or newer. Maven 3.9+ is recommended.

## Requirements

- JDK 17 or newer
- Maven 3.9 or newer (on `PATH` or installed under `%USERPROFILE%\.maven`)
- Windows: use `build.bat` to build and run tests, or `run.bat` to build, test and launch

Dependencies are downloaded during the first Maven build. Afterward, the packaged application uses local files and does not require network access or a database server.

## Build and run

From the project root:

```powershell
mvn clean package
java -jar target/edunexus-1.0.0.jar
```

On Windows, build and run the test suite:

```bat
build.bat
```

To build, test, and launch the app:

```bat
run.bat
```

`run.bat` builds the runnable JAR (including tests) and starts the application. Both scripts check for Java 17+ and locate Maven on `PATH` or in the standard user Maven install directory. The local database is created at `data/edunexus.db` on first launch and persists across restarts. The `data/` directory is excluded from Git.

## Demo login

- **Username:** `admin`
- **Password:** `Admin@123`

Change the demo password in the Admin Profile screen before storing real information. This account is intended only for local demonstrations.

## Roles and account provisioning

- **Admin:** full management access, including creating teacher/student logins from existing profiles.
- **Teacher:** reads assigned courses and student rosters; can manage attendance, examinations, and results
  for assigned courses. Teachers cannot manage accounts, fees, or delete examinations/results.
- **Student:** read-only access to their own profile, course, attendance, results, fee balances, and payment
  history.
- New teacher/student accounts receive an admin-set temporary password and must change it at first sign-in.
  Admins can disable accounts, reset a temporary password, or remove login access without deleting the linked
  teacher/student record.

## Existing H2 data

EduNexus now uses SQLite for normal operation. If an earlier EduNexus H2 database is present at the configured legacy location, startup imports its records into SQLite once, creates a timestamped backup of the H2 file, and leaves the original H2 file in place. The SQLite database is not overwritten when it already contains data. New installations can start directly with SQLite and do not need H2 or MySQL installed.

## Project structure

```text
database/
  schema.sql                 SQLite schema
src/main/java/com/edunexus/
  Main.java
  config/                    SQLite initialization, migration, backup, and services
  model/                     Domain records
  ui/                        Login, dashboard, profile, and management screens
  util/                      Validation, password hashing, and export helpers
src/main/resources/
  db.properties.example      Optional local database configuration
src/test/java/               Database integration tests
docs/screenshots/            Login and dashboard screenshots
build.bat                    Windows build and test helper
run.bat                      Windows build-and-run helper
```

## Tests

Run the integration tests and build the runnable JAR:

```powershell
mvn clean test package
```

The test suite covers SQLite CRUD/constraints, attendance calculations, fee payments, backup/restore, password hashing and login, grades, table search/sorting, and CSV/PDF output. Passing these tests does not constitute end-to-end testing of every Swing workflow.

## Data and privacy

The database, backups, local configuration, and build output are ignored by Git. Back up `data/edunexus.db` before removing local data. Use only synthetic records and demo credentials in screenshots or public demonstrations.
