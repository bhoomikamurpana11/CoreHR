-- Optional fresh local database. Skip if you already have the companies table.
CREATE DATABASE IF NOT EXISTS CoreHr;
USE CoreHr;
CREATE TABLE IF NOT EXISTS companies (
    company_id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE
);

-- Run the whole file for a fresh or existing CoreHR database. Existing companies are preserved.
CREATE TABLE IF NOT EXISTS roles (
    id INT PRIMARY KEY,
    name VARCHAR(30) NOT NULL UNIQUE
);
INSERT IGNORE INTO roles(id,name) VALUES (1,'SUPER_ADMIN'),(2,'HR'),(3,'MANAGER'),(4,'EMPLOYEE');

CREATE TABLE IF NOT EXISTS employees (
    id INT AUTO_INCREMENT PRIMARY KEY,
    company_id INT NOT NULL,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    phone VARCHAR(30) NOT NULL DEFAULT '',
    department VARCHAR(100) NOT NULL,
    designation VARCHAR(100) NOT NULL,
    manager_id INT NULL,
    role_id INT NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    password_reset_pending BOOLEAN NOT NULL DEFAULT TRUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    auth_version INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY employee_company_id (company_id,id),
    FOREIGN KEY (company_id) REFERENCES companies(company_id),
    FOREIGN KEY (company_id,manager_id) REFERENCES employees(company_id,id),
    FOREIGN KEY (role_id) REFERENCES roles(id)
);
CREATE TABLE IF NOT EXISTS leave_balances (
    employee_id INT PRIMARY KEY,
    casual INT NOT NULL DEFAULT 12,
    sick INT NOT NULL DEFAULT 10,
    earned INT NOT NULL DEFAULT 15,
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    CHECK (casual >= 0 AND sick >= 0 AND earned >= 0)
);
CREATE TABLE IF NOT EXISTS leave_requests (
    id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    leave_type VARCHAR(20) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    days INT NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    INDEX leave_employee_dates(employee_id,start_date,end_date)
);
CREATE TABLE IF NOT EXISTS expense_claims (
    id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    category VARCHAR(100) NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    expense_date DATE NOT NULL,
    description VARCHAR(1000) NOT NULL,
    receipt_name VARCHAR(255),
    receipt_type VARCHAR(100),
    receipt_data MEDIUMBLOB,
    status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    CHECK (amount > 0)
);
CREATE TABLE IF NOT EXISTS notifications (
    id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    message VARCHAR(1000) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (employee_id) REFERENCES employees(id)
);
CREATE TABLE IF NOT EXISTS audit_logs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    company_id INT NOT NULL,
    actor_id INT NOT NULL,
    action VARCHAR(60) NOT NULL,
    record_type VARCHAR(30) NOT NULL,
    record_id INT NOT NULL,
    previous_value TEXT,
    updated_value TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (company_id,actor_id) REFERENCES employees(company_id,id),
    INDEX audit_record(company_id,record_type,record_id)
);
CREATE TABLE IF NOT EXISTS payslips (
    id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    pay_month DATE NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_data MEDIUMBLOB NOT NULL,
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    UNIQUE(employee_id,pay_month)
);
