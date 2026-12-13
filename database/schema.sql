PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS admins (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  username TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  full_name TEXT NOT NULL,
  role TEXT NOT NULL DEFAULT 'ADMIN',
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_accounts (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  username TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('ADMIN', 'TEACHER', 'STUDENT')),
  admin_id INTEGER UNIQUE,
  teacher_id INTEGER UNIQUE,
  student_id INTEGER UNIQUE,
  active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
  must_change_password INTEGER NOT NULL DEFAULT 1 CHECK (must_change_password IN (0, 1)),
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CHECK (
    (role = 'ADMIN' AND admin_id IS NOT NULL AND teacher_id IS NULL AND student_id IS NULL) OR
    (role = 'TEACHER' AND admin_id IS NULL AND teacher_id IS NOT NULL AND student_id IS NULL) OR
    (role = 'STUDENT' AND admin_id IS NULL AND teacher_id IS NULL AND student_id IS NOT NULL)
  ),
  FOREIGN KEY (admin_id) REFERENCES admins(id) ON DELETE CASCADE,
  FOREIGN KEY (teacher_id) REFERENCES teachers(id) ON DELETE CASCADE,
  FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS teachers (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  full_name TEXT NOT NULL,
  email TEXT NOT NULL UNIQUE,
  phone TEXT NOT NULL,
  department TEXT NOT NULL,
  qualification TEXT
);

CREATE TABLE IF NOT EXISTS courses (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  code TEXT NOT NULL UNIQUE,
  name TEXT NOT NULL,
  duration_years INTEGER NOT NULL CHECK (duration_years > 0),
  total_fee NUMERIC NOT NULL CHECK (total_fee >= 0),
  teacher_id INTEGER,
  FOREIGN KEY (teacher_id) REFERENCES teachers(id) ON DELETE SET NULL
);

CREATE TRIGGER IF NOT EXISTS validate_course_duration_insert
BEFORE INSERT ON courses
WHEN NEW.duration_years <= 0
BEGIN
  SELECT RAISE(ABORT, 'Course duration must be greater than zero');
END;

CREATE TRIGGER IF NOT EXISTS validate_course_duration_update
BEFORE UPDATE OF duration_years ON courses
WHEN NEW.duration_years <= 0
BEGIN
  SELECT RAISE(ABORT, 'Course duration must be greater than zero');
END;

CREATE TABLE IF NOT EXISTS students (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  student_code TEXT NOT NULL UNIQUE,
  full_name TEXT NOT NULL,
  enrollment_no TEXT NOT NULL UNIQUE,
  email TEXT NOT NULL,
  phone TEXT NOT NULL,
  gender TEXT NOT NULL CHECK (gender IN ('Male', 'Female', 'Other')),
  address TEXT,
  course_id INTEGER NOT NULL,
  academic_year INTEGER NOT NULL CHECK (academic_year > 0),
  admission_date TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
  FOREIGN KEY (course_id) REFERENCES courses(id) ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS attendance (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  student_id INTEGER NOT NULL,
  att_date TEXT NOT NULL,
  status TEXT NOT NULL CHECK (status IN ('PRESENT', 'ABSENT', 'LEAVE')),
  UNIQUE (student_id, att_date),
  FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS examinations (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  course_id INTEGER NOT NULL,
  subject TEXT NOT NULL,
  max_marks INTEGER NOT NULL CHECK (max_marks > 0),
  exam_date TEXT NOT NULL,
  FOREIGN KEY (course_id) REFERENCES courses(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS results (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  exam_id INTEGER NOT NULL,
  student_id INTEGER NOT NULL,
  marks INTEGER NOT NULL CHECK (marks >= 0),
  UNIQUE (exam_id, student_id),
  FOREIGN KEY (exam_id) REFERENCES examinations(id) ON DELETE CASCADE,
  FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS fees (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  student_id INTEGER NOT NULL,
  title TEXT NOT NULL,
  amount NUMERIC NOT NULL CHECK (amount > 0),
  paid_amount NUMERIC NOT NULL DEFAULT 0 CHECK (paid_amount >= 0 AND paid_amount <= amount),
  due_date TEXT NOT NULL,
  payment_date TEXT,
  receipt_no TEXT,
  FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS fee_payments (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  fee_id INTEGER NOT NULL,
  amount NUMERIC NOT NULL CHECK (amount > 0),
  payment_date TEXT,
  receipt_no TEXT NOT NULL UNIQUE,
  FOREIGN KEY (fee_id) REFERENCES fees(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS activity_log (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  message TEXT NOT NULL,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS app_metadata (
  key TEXT PRIMARY KEY,
  value TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_students_name ON students(full_name);
CREATE INDEX IF NOT EXISTS idx_students_enrollment ON students(enrollment_no);
CREATE INDEX IF NOT EXISTS idx_attendance_date ON attendance(att_date);
CREATE INDEX IF NOT EXISTS idx_fees_student ON fees(student_id);
CREATE INDEX IF NOT EXISTS idx_payments_fee ON fee_payments(fee_id);

CREATE TRIGGER IF NOT EXISTS validate_result_marks_insert
BEFORE INSERT ON results
WHEN NEW.marks > COALESCE((SELECT max_marks FROM examinations WHERE id = NEW.exam_id), 0)
BEGIN
  SELECT RAISE(ABORT, 'Marks exceed the examination maximum');
END;

CREATE TRIGGER IF NOT EXISTS validate_result_marks_update
BEFORE UPDATE OF marks, exam_id ON results
WHEN NEW.marks > COALESCE((SELECT max_marks FROM examinations WHERE id = NEW.exam_id), 0)
BEGIN
  SELECT RAISE(ABORT, 'Marks exceed the examination maximum');
END;
