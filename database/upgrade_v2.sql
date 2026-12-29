-- CoreHR V2: additive migration. Run after the original schema, before starting V2.
-- Back up your current database first. No DROP, DELETE or destructive ALTER.
USE coreHr;
CREATE TABLE IF NOT EXISTS employee_lifecycle (
    employee_id INT PRIMARY KEY,
    company_id INT NOT NULL,
    state VARCHAR(25) NOT NULL DEFAULT 'ONBOARDING',
    last_working_day DATE NULL,
    exit_reason VARCHAR(500) NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (company_id,employee_id) REFERENCES employees(company_id,id)
);
CREATE TABLE IF NOT EXISTS lifecycle_tasks (
    id INT AUTO_INCREMENT PRIMARY KEY,
    employee_id INT NOT NULL,
    phase VARCHAR(20) NOT NULL,
    task_code VARCHAR(40) NOT NULL,
    task_name VARCHAR(100) NOT NULL,
    sequence_no INT NOT NULL,
    owner_role VARCHAR(20) NOT NULL,
    due_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    comments VARCHAR(2000) NULL,
    completed_by INT NULL,
    completed_at TIMESTAMP NULL,
    document_name VARCHAR(255) NULL,
    document_type VARCHAR(100) NULL,
    document_data MEDIUMBLOB NULL,
    UNIQUE(employee_id,phase,task_code),
    FOREIGN KEY (employee_id) REFERENCES employee_lifecycle(employee_id),
    FOREIGN KEY (completed_by) REFERENCES employees(id)
);
CREATE TABLE IF NOT EXISTS assets (
    id INT AUTO_INCREMENT PRIMARY KEY,
    company_id INT NOT NULL,
    asset_tag VARCHAR(100) NOT NULL,
    asset_type VARCHAR(50) NOT NULL,
    asset_name VARCHAR(150) NOT NULL,
    condition_note VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    assigned_employee_id INT NULL,
    assigned_at TIMESTAMP NULL,
    UNIQUE(company_id,asset_tag),
    FOREIGN KEY (company_id) REFERENCES companies(company_id),
    FOREIGN KEY (company_id,assigned_employee_id) REFERENCES employees(company_id,id)
);
CREATE TABLE IF NOT EXISTS asset_history (
    id INT AUTO_INCREMENT PRIMARY KEY,
    asset_id INT NOT NULL,
    employee_id INT NULL,
    actor_id INT NOT NULL,
    action VARCHAR(30) NOT NULL,
    condition_note VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (asset_id) REFERENCES assets(id),
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    FOREIGN KEY (actor_id) REFERENCES employees(id)
);
CREATE TABLE IF NOT EXISTS salary_configs (
    employee_id INT PRIMARY KEY,
    base_salary DECIMAL(14,2) NOT NULL,
    allowances DECIMAL(14,2) NOT NULL DEFAULT 0,
    other_deductions DECIMAL(14,2) NOT NULL DEFAULT 0,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (employee_id) REFERENCES employees(id)
);
CREATE TABLE IF NOT EXISTS payroll_runs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    company_id INT NOT NULL,
    pay_month DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'FINALISED',
    finalised_by INT NOT NULL,
    finalised_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    paid_at TIMESTAMP NULL,
    paid_by INT NULL,
    payment_reference VARCHAR(100) NULL,
    UNIQUE(company_id,pay_month),
    FOREIGN KEY (company_id,finalised_by) REFERENCES employees(company_id,id),
    FOREIGN KEY (company_id,paid_by) REFERENCES employees(company_id,id)
);
CREATE TABLE IF NOT EXISTS payroll_records (
    id INT AUTO_INCREMENT PRIMARY KEY,
    run_id INT NOT NULL,
    employee_id INT NOT NULL,
    employee_name VARCHAR(255) NOT NULL,
    department VARCHAR(100) NOT NULL,
    designation VARCHAR(100) NOT NULL,
    base_salary DECIMAL(14,2) NOT NULL,
    allowances DECIMAL(14,2) NOT NULL,
    gross_pay DECIMAL(14,2) NOT NULL,
    calendar_days INT NOT NULL,
    unpaid_days INT NOT NULL,
    lop_deduction DECIMAL(14,2) NOT NULL,
    other_deductions DECIMAL(14,2) NOT NULL,
    reimbursements DECIMAL(14,2) NOT NULL,
    net_pay DECIMAL(14,2) NOT NULL,
    payslip_id INT NOT NULL,
    UNIQUE(run_id,employee_id),
    FOREIGN KEY (run_id) REFERENCES payroll_runs(id),
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    FOREIGN KEY (payslip_id) REFERENCES payslips(id)
);
CREATE TABLE IF NOT EXISTS payroll_claims (
    expense_id INT PRIMARY KEY,
    payroll_record_id INT NOT NULL,
    FOREIGN KEY (expense_id) REFERENCES expense_claims(id),
    FOREIGN KEY (payroll_record_id) REFERENCES payroll_records(id)
);
CREATE TABLE IF NOT EXISTS expense_payments (
    expense_id INT PRIMARY KEY,
    company_id INT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    payment_method VARCHAR(20) NOT NULL,
    paid_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    payment_reference VARCHAR(100) NULL,
    paid_by INT NOT NULL,
    FOREIGN KEY (expense_id) REFERENCES expense_claims(id),
    FOREIGN KEY (company_id,paid_by) REFERENCES employees(company_id,id)
);
CREATE TABLE IF NOT EXISTS approval_delegations (
    id INT AUTO_INCREMENT PRIMARY KEY,
    company_id INT NOT NULL,
    delegator_id INT NOT NULL,
    delegate_id INT NOT NULL,
    approval_type VARCHAR(20) NOT NULL,
    starts_at DATETIME NOT NULL,
    ends_at DATETIME NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (company_id,delegator_id) REFERENCES employees(company_id,id),
    FOREIGN KEY (company_id,delegate_id) REFERENCES employees(company_id,id),
    INDEX delegation_period(company_id,delegator_id,starts_at,ends_at)
);
CREATE TABLE IF NOT EXISTS hr_policies (
    company_id INT PRIMARY KEY,
    leave_policy TEXT NOT NULL,
    expense_policy TEXT NOT NULL,
    payroll_policy TEXT NOT NULL,
    FOREIGN KEY (company_id) REFERENCES companies(company_id)
);
-- Existing fully activated employees are grandfathered into ACTIVE employment.
-- Existing disabled accounts stay disabled; their employment history is preserved.
INSERT IGNORE INTO employee_lifecycle(employee_id,company_id,state)
SELECT id,company_id,CASE WHEN role_id<>1 AND active=TRUE AND password_reset_pending=TRUE THEN 'ONBOARDING' ELSE 'ACTIVE' END
FROM employees;

INSERT IGNORE INTO lifecycle_tasks(employee_id,phase,task_code,task_name,sequence_no,owner_role,due_date)
SELECT l.employee_id,'ONBOARDING',t.code,t.label,t.seq,t.owner,DATE_ADD(CURRENT_DATE,INTERVAL (t.seq*3) DAY)
FROM employee_lifecycle l
CROSS JOIN (
    SELECT 'DOCUMENT_VERIFICATION' AS code,'Document verification' AS label,1 AS seq,'EMPLOYEE' AS owner
    UNION ALL SELECT 'ACCESS_SETUP','Access setup',2,'HR'
    UNION ALL SELECT 'ASSET_ASSIGNED','Asset assigned',3,'HR'
    UNION ALL SELECT 'ACTIVE','Activate employment',4,'HR'
) t WHERE l.state='ONBOARDING';

-- Preserve historical manual payment dates only when the original audit trail records them.
INSERT IGNORE INTO expense_payments(expense_id,company_id,amount,payment_method,paid_at,paid_by)
SELECT x.id,e.company_id,x.amount,'MANUAL',a.created_at,a.actor_id
FROM expense_claims x JOIN employees e ON x.employee_id=e.id
JOIN audit_logs a ON a.id=(
    SELECT MAX(al.id) FROM audit_logs al
    WHERE al.company_id=e.company_id AND al.record_type='EXPENSE' AND al.record_id=x.id AND al.action='EXPENSE_REIMBURSED'
)
WHERE x.status='REIMBURSED';
