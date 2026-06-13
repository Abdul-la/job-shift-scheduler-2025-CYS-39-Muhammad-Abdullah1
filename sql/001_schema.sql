-- Shift scheduler schema (replaces background-job tables if present)
CREATE DATABASE IF NOT EXISTS job_scheduler
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE job_scheduler;

DROP TABLE IF EXISTS shift_trades;
DROP TABLE IF EXISTS time_off_requests;
DROP TABLE IF EXISTS assignments;
DROP TABLE IF EXISTS shifts;
DROP TABLE IF EXISTS schedule_periods;
DROP TABLE IF EXISTS shift_templates;
DROP TABLE IF EXISTS employees;

CREATE TABLE employees (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    name                VARCHAR(255) NOT NULL,
    email               VARCHAR(255) NULL,
    role_title          VARCHAR(128) NOT NULL DEFAULT 'Staff',
    max_hours_per_week  DECIMAL(5,2) NOT NULL DEFAULT 40.00,
    hourly_rate         DECIMAL(10,2) NOT NULL DEFAULT 15.00,
    active              TINYINT(1) NOT NULL DEFAULT 1,
    created_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE=InnoDB;

CREATE TABLE shift_templates (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(128) NOT NULL,
    start_time      TIME NOT NULL,
    end_time        TIME NOT NULL,
    role_required   VARCHAR(128) NULL,
    color           VARCHAR(7) NOT NULL DEFAULT '#3b82f6',
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE=InnoDB;

CREATE TABLE schedule_periods (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    week_start      DATE NOT NULL,
    week_end        DATE NOT NULL,
    status          ENUM('DRAFT', 'PUBLISHED') NOT NULL DEFAULT 'DRAFT',
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    UNIQUE KEY uk_period_week (week_start)
) ENGINE=InnoDB;

CREATE TABLE shifts (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_id       BIGINT NOT NULL,
    template_id     BIGINT NULL,
    shift_date      DATE NOT NULL,
    start_time      TIME NOT NULL,
    end_time        TIME NOT NULL,
    role_required   VARCHAR(128) NULL,
    headcount       INT NOT NULL DEFAULT 1,
    notes           VARCHAR(512) NULL,
    CONSTRAINT fk_shift_period FOREIGN KEY (period_id) REFERENCES schedule_periods(id) ON DELETE CASCADE,
    CONSTRAINT fk_shift_template FOREIGN KEY (template_id) REFERENCES shift_templates(id) ON DELETE SET NULL,
    INDEX idx_shifts_period_date (period_id, shift_date)
) ENGINE=InnoDB;

CREATE TABLE assignments (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    shift_id        BIGINT NOT NULL,
    employee_id     BIGINT NOT NULL,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_assignment_shift FOREIGN KEY (shift_id) REFERENCES shifts(id) ON DELETE CASCADE,
    CONSTRAINT fk_assignment_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE,
    UNIQUE KEY uk_shift_employee (shift_id, employee_id)
) ENGINE=InnoDB;

CREATE TABLE time_off_requests (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id     BIGINT NOT NULL,
    request_date    DATE NOT NULL,
    reason          VARCHAR(255) NULL,
    status          ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'APPROVED',
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_timeoff_employee FOREIGN KEY (employee_id) REFERENCES employees(id) ON DELETE CASCADE,
    UNIQUE KEY uk_employee_date (employee_id, request_date)
) ENGINE=InnoDB;

CREATE TABLE shift_trades (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    shift_id        BIGINT NOT NULL,
    requester_employee_id BIGINT NOT NULL,
    target_employee_id    BIGINT NULL,
    status          ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_trade_shift FOREIGN KEY (shift_id) REFERENCES shifts(id) ON DELETE CASCADE,
    CONSTRAINT fk_trade_requester FOREIGN KEY (requester_employee_id) REFERENCES employees(id) ON DELETE CASCADE,
    CONSTRAINT fk_trade_target FOREIGN KEY (target_employee_id) REFERENCES employees(id) ON DELETE SET NULL
) ENGINE=InnoDB;
