
-- CLINIC TOKEN & APPOINTMENT QUEUE SYSTEM
-- Database: Microsoft SQL Server 2025 Express

IF DB_ID('clinic_queue_db') IS NULL
    CREATE DATABASE clinic_queue_db;
GO

USE clinic_queue_db;
GO

-- TABLE 1: USERS

IF OBJECT_ID('dbo.users', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.users (
        id INT IDENTITY(1,1) PRIMARY KEY,
        username VARCHAR(60) NOT NULL UNIQUE,
        password_hash VARCHAR(255) NOT NULL,
        role VARCHAR(20) NOT NULL
            CHECK (role IN ('ADMIN', 'RECEPTIONIST')),
        active BIT NOT NULL DEFAULT 1
    );
END;
GO

-- TABLE 2: DOCTORS

IF OBJECT_ID('dbo.doctors', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.doctors (
        id INT IDENTITY(1,1) PRIMARY KEY,
        name VARCHAR(100) NOT NULL,
        specialization VARCHAR(100) NOT NULL,
        start_time TIME NOT NULL,
        end_time TIME NOT NULL,
        interval_minutes INT NOT NULL,
        daily_limit INT NOT NULL,
        active BIT NOT NULL DEFAULT 1,

        CONSTRAINT CK_doctor_hours
            CHECK (end_time > start_time),

        CONSTRAINT CK_doctor_interval
            CHECK (interval_minutes BETWEEN 5 AND 120),

        CONSTRAINT CK_doctor_limit
            CHECK (daily_limit BETWEEN 1 AND 200)
    );
END;
GO

-- TABLE 3: DOCTOR SLOTS

IF OBJECT_ID('dbo.doctor_slots', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.doctor_slots (
        doctor_id INT NOT NULL,
        visit_date DATE NOT NULL,
        slot_time TIME NOT NULL,
        available BIT NOT NULL DEFAULT 0,

        CONSTRAINT PK_doctor_slots
            PRIMARY KEY (doctor_id, visit_date, slot_time),

        CONSTRAINT FK_slots_doctor
            FOREIGN KEY (doctor_id)
            REFERENCES dbo.doctors(id)
    );
END;
GO

-- TABLE 4: APPOINTMENTS

IF OBJECT_ID('dbo.appointments', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.appointments (
        id INT IDENTITY(1,1) PRIMARY KEY,
        doctor_id INT NOT NULL,
        visit_date DATE NOT NULL,
        slot_time TIME NOT NULL,
        token INT NOT NULL,
        patient_name VARCHAR(100) NOT NULL,
        phone VARCHAR(20) NOT NULL,

        status VARCHAR(20) NOT NULL DEFAULT 'WAITING',

        created_at DATETIME2 NOT NULL
            DEFAULT SYSDATETIME(),

        updated_at DATETIME2 NOT NULL
            DEFAULT SYSDATETIME(),

        CONSTRAINT CK_appointment_status
            CHECK (status IN (
                'WAITING',
                'IN_CONSULTATION',
                'COMPLETED',
                'CANCELLED'
            )),

        CONSTRAINT FK_appointment_doctor
            FOREIGN KEY (doctor_id)
            REFERENCES dbo.doctors(id)
    );
END;
GO

-- PREVENT DUPLICATE TOKENS

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'unique_token'
      AND object_id = OBJECT_ID('dbo.appointments')
)
BEGIN
    CREATE UNIQUE INDEX unique_token
    ON dbo.appointments (doctor_id, visit_date, token);
END;
GO

-- PREVENT DOUBLE BOOKING OF ACTIVE SLOTS

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'unique_slot'
      AND object_id = OBJECT_ID('dbo.appointments')
)
BEGIN
    CREATE UNIQUE INDEX unique_slot
    ON dbo.appointments (doctor_id, visit_date, slot_time)
    WHERE status <> 'CANCELLED';
END;
GO

-- ONE ACTIVE CONSULTATION PER DOCTOR PER DAY

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'one_consultation'
      AND object_id = OBJECT_ID('dbo.appointments')
)
BEGIN
    CREATE UNIQUE INDEX one_consultation
    ON dbo.appointments (doctor_id, visit_date)
    WHERE status = 'IN_CONSULTATION';
END;
GO

-- AUTOMATICALLY UPDATE MODIFICATION TIME

CREATE OR ALTER TRIGGER dbo.trg_appointments_updated_at
ON dbo.appointments
AFTER UPDATE
AS
BEGIN
    SET NOCOUNT ON;

    IF TRIGGER_NESTLEVEL() > 1 RETURN;

    UPDATE a
    SET updated_at = SYSDATETIME()
    FROM dbo.appointments a
    INNER JOIN inserted i ON a.id = i.id;
END;
GO

-- VERIFY ALL TABLES

SELECT name AS table_name
FROM sys.tables
WHERE schema_id = SCHEMA_ID('dbo')
ORDER BY name;
GO
