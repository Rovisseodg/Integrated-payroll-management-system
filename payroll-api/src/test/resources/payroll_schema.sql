-- Database: payroll

-- DROP DATABASE IF EXISTS payroll;


--  Integrated Payroll Information Management System — PostgreSQL schema
--  Prototype step 1: database


DROP TABLE IF EXISTS anomaly, audit_log, notification, validation, variable_item,
                     payroll_file, app_user CASCADE;
DROP TABLE IF EXISTS department, employee CASCADE;
DROP FUNCTION IF EXISTS trg_variable_item_immutable(), trg_payroll_file_transfer_guard(),
                        trg_payroll_file_audit_status() CASCADE;


-- 1. Tables


CREATE TABLE department (
    id          SERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    manager_id  INT                      -- FK added after employee is created
);

CREATE TABLE employee (
    id               SERIAL PRIMARY KEY,
    employee_number  VARCHAR(20)   NOT NULL UNIQUE,
    last_name        VARCHAR(100)  NOT NULL,
    first_name       VARCHAR(100)  NOT NULL,
    email            VARCHAR(150)  NOT NULL UNIQUE,
    department_id    INT           NOT NULL REFERENCES department(id),
    job_title        VARCHAR(100),
    base_salary      NUMERIC(12,2) NOT NULL CHECK (base_salary >= 0),
    active           BOOLEAN       NOT NULL DEFAULT TRUE
);

ALTER TABLE department
    ADD CONSTRAINT fk_department_manager
    FOREIGN KEY (manager_id) REFERENCES employee(id);

CREATE TABLE app_user (
    id             SERIAL PRIMARY KEY,
    username       VARCHAR(50)  NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL,
    role           VARCHAR(20)  NOT NULL
                   CHECK (role IN ('EMPLOYEE','MANAGER','HR','ACCOUNTING','ADMIN')),
    employee_id    INT UNIQUE REFERENCES employee(id)   -- 0..1 employee per account
);

CREATE TABLE payroll_file (
    id                  SERIAL PRIMARY KEY,
    employee_id         INT         NOT NULL REFERENCES employee(id),
    period              CHAR(7)     NOT NULL CHECK (period ~ '^\d{4}-(0[1-9]|1[0-2])$'),
    overall_status      VARCHAR(30) NOT NULL DEFAULT 'DRAFT'
                        CHECK (overall_status IN ('DRAFT','PENDING_MANAGER','PENDING_ACCOUNTING',
                               'VALIDATED','TRANSFERRED','REJECTED','TRANSFER_FAILED')),
    created_at          TIMESTAMP   NOT NULL DEFAULT NOW(),
    submitted_at        TIMESTAMP,                -- last submission to the manager (reset on reopening)
    transferred_at      TIMESTAMP,
    external_reference  VARCHAR(50),
    UNIQUE (employee_id, period)             -- one file per employee per period
);

CREATE TABLE variable_item (
    id                  SERIAL PRIMARY KEY,
    employee_id         INT         NOT NULL REFERENCES employee(id),
    payroll_file_id     INT         NOT NULL REFERENCES payroll_file(id),
    type                VARCHAR(30) NOT NULL
                        CHECK (type IN ('BONUS','OVERTIME','ABSENCE','DEDUCTION','ADVANCE')),
    amount_or_duration  NUMERIC(12,2) NOT NULL CHECK (amount_or_duration >= 0),
    period              DATE        NOT NULL,
    status              VARCHAR(15) NOT NULL DEFAULT 'PENDING'
                        CHECK (status IN ('PENDING','APPROVED','REJECTED'))
);

CREATE TABLE validation (
    id               SERIAL PRIMARY KEY,
    payroll_file_id  INT         NOT NULL REFERENCES payroll_file(id),
    user_id          INT         NOT NULL REFERENCES app_user(id),
    level            VARCHAR(15) NOT NULL CHECK (level IN ('MANAGER','ACCOUNTING')),
    decision         VARCHAR(10) NOT NULL CHECK (decision IN ('APPROVED','REJECTED')),
    comment          TEXT,
    validated_at     TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE TABLE notification (
    id               SERIAL PRIMARY KEY,
    user_id          INT         NOT NULL REFERENCES app_user(id),
    payroll_file_id  INT         REFERENCES payroll_file(id),
    type             VARCHAR(40) NOT NULL,
    message          TEXT        NOT NULL,
    is_read          BOOLEAN     NOT NULL DEFAULT FALSE,
    sent_at          TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE TABLE audit_log (
    id            SERIAL PRIMARY KEY,
    user_id       INT REFERENCES app_user(id),   -- NULL for system actions
    action        VARCHAR(50) NOT NULL,
    target        VARCHAR(100),
    performed_at  TIMESTAMP   NOT NULL DEFAULT NOW(),
    details       TEXT
);

-- UC2: an employee reports an anomaly on a payroll file
CREATE TABLE anomaly (
    id               SERIAL PRIMARY KEY,
    payroll_file_id  INT         NOT NULL REFERENCES payroll_file(id),
    employee_id      INT         NOT NULL REFERENCES employee(id),   -- employee who reports
    comment          TEXT        NOT NULL,
    status           VARCHAR(15) NOT NULL DEFAULT 'OPEN'
                     CHECK (status IN ('OPEN','RESOLVED')),
    created_at       TIMESTAMP   NOT NULL DEFAULT NOW(),
    resolved_at      TIMESTAMP,
    resolved_by      INT REFERENCES app_user(id),                    -- HR agent who closes it
    -- an anomaly is resolved if and only if it has a resolution date
    CHECK ((status = 'RESOLVED') = (resolved_at IS NOT NULL))
);


-- 2. Indexes

CREATE INDEX idx_employee_department  ON employee(department_id);
CREATE INDEX idx_payroll_file_status  ON payroll_file(overall_status);
CREATE INDEX idx_variable_item_file   ON variable_item(payroll_file_id);
CREATE INDEX idx_validation_file      ON validation(payroll_file_id);
CREATE INDEX idx_notification_user    ON notification(user_id, is_read);
CREATE INDEX idx_audit_target         ON audit_log(target);
CREATE INDEX idx_anomaly_file         ON anomaly(payroll_file_id);
CREATE INDEX idx_anomaly_status       ON anomaly(status);


-- 3. Business rules enforced in the database (safety net)
--    The Java API applies the same rules; these triggers protect
--    integrity even if the database is accessed directly.


-- Rule 2: no insert/update of variable items on an already transferred file
CREATE FUNCTION trg_variable_item_immutable() RETURNS trigger AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM payroll_file
               WHERE id = NEW.payroll_file_id AND overall_status = 'TRANSFERRED') THEN
        RAISE EXCEPTION 'Payroll file % already transferred: modification not allowed', NEW.payroll_file_id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER variable_item_immutable
    BEFORE INSERT OR UPDATE ON variable_item
    FOR EACH ROW EXECUTE FUNCTION trg_variable_item_immutable();

-- Rule 1: transfer impossible without an ACCOUNTING validation = APPROVED
CREATE FUNCTION trg_payroll_file_transfer_guard() RETURNS trigger AS $$
BEGIN
    IF NEW.overall_status = 'TRANSFERRED' AND OLD.overall_status <> 'TRANSFERRED' THEN
        IF NOT EXISTS (SELECT 1 FROM validation
                       WHERE payroll_file_id = NEW.id
                         AND level = 'ACCOUNTING' AND decision = 'APPROVED') THEN
            RAISE EXCEPTION 'Payroll file %: transfer refused, missing accounting approval', NEW.id;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER payroll_file_transfer_guard
    BEFORE UPDATE OF overall_status ON payroll_file
    FOR EACH ROW EXECUTE FUNCTION trg_payroll_file_transfer_guard();

-- Rule 3: every status change is logged
CREATE FUNCTION trg_payroll_file_audit_status() RETURNS trigger AS $$
BEGIN
    IF NEW.overall_status IS DISTINCT FROM OLD.overall_status THEN
        INSERT INTO audit_log(action, target, details)
        VALUES ('STATUS_CHANGE', 'payroll_file:' || NEW.id,
                OLD.overall_status || ' -> ' || NEW.overall_status);
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER payroll_file_audit_status
    AFTER UPDATE OF overall_status ON payroll_file
    FOR EACH ROW EXECUTE FUNCTION trg_payroll_file_audit_status();


-- 4. Demo data
--    Password of all test accounts: Passw0rd!  (BCrypt hash)

INSERT INTO department(name) VALUES ('Human Resources'), ('Accounting'), ('IT');

INSERT INTO employee(employee_number, last_name, first_name, email, department_id, job_title, base_salary) VALUES
 ('EMP-0001','OUEDRAOGO','Awa',   'awa.ouedraogo@example.bf',   1,'HR Manager',        450000),
 ('EMP-0002','SAWADOGO', 'Issa',  'issa.sawadogo@example.bf',   2,'Accountant',        400000),
 ('EMP-0003','KABORE',   'Salif', 'salif.kabore@example.bf',    3,'IT Team Lead',      500000),
 ('EMP-0004','TRAORE',   'Fatou', 'fatou.traore@example.bf',    3,'Developer',         350000),
 ('EMP-0005','ZONGO',    'Ali',   'ali.zongo@example.bf',       3,'Support Technician',250000),
 ('EMP-0006','COMPAORE', 'Mariam','mariam.compaore@example.bf', 1,'HR Assistant',      300000);

UPDATE department SET manager_id = 1 WHERE id = 1;
UPDATE department SET manager_id = 2 WHERE id = 2;
UPDATE department SET manager_id = 3 WHERE id = 3;

INSERT INTO app_user(username, password_hash, role, employee_id) VALUES
 ('admin',      '$2b$10$FS8.SO37c9cLKCnuO0FL1.RO2kIdUkDiSZpzurHOnxSRd39.Gp7OK','ADMIN',      NULL),
 ('hr',         '$2b$10$FS8.SO37c9cLKCnuO0FL1.RO2kIdUkDiSZpzurHOnxSRd39.Gp7OK','HR',         6),
 ('accounting', '$2b$10$FS8.SO37c9cLKCnuO0FL1.RO2kIdUkDiSZpzurHOnxSRd39.Gp7OK','ACCOUNTING', 2),
 ('it_manager', '$2b$10$FS8.SO37c9cLKCnuO0FL1.RO2kIdUkDiSZpzurHOnxSRd39.Gp7OK','MANAGER',    3),
 ('fatou',      '$2b$10$FS8.SO37c9cLKCnuO0FL1.RO2kIdUkDiSZpzurHOnxSRd39.Gp7OK','EMPLOYEE',   4);

-- Payroll files for period 2026-09, IT team
INSERT INTO payroll_file(employee_id, period, overall_status, submitted_at) VALUES
 (4,'2026-09','PENDING_MANAGER', NOW() - INTERVAL '1 day'),
 (5,'2026-09','DRAFT', NULL);

INSERT INTO variable_item(employee_id, payroll_file_id, type, amount_or_duration, period, status) VALUES
 (4, 1,'BONUS',    15000,'2026-09-30','PENDING'),
 (4, 1,'OVERTIME',     6,'2026-09-30','PENDING'),
 (5, 2,'ABSENCE',      2,'2026-09-30','PENDING');

INSERT INTO notification(user_id, payroll_file_id, type, message) VALUES
 (4, 1, 'ITEM_PENDING', 'Variable items for Fatou TRAORE are awaiting your validation (period 2026-09).');
