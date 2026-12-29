# CoreHR V2 — upgrade guide

This release extends the existing connected CoreHR project, keeping Java 21, Spring Boot, JdbcTemplate, MySQL, React, session authentication and mail. It is based on the previously delivered connected source, not a copy of your locally edited Windows installation.

## Upgrade without losing data

1. Stop the running frontend and backend; keep a copy of your existing project and export your CoreHR database using Workbench.
2. Extract this archive into a separate folder. Compare any changes you made locally (particularly your application.yaml, DB/mail settings, Spring Boot and Gradle versions) before merging. Do not keep two copies of SecurityConfig.java in different packages. The archive has a single intended Spring Security configuration.
3. In MySQL Workbench, open `database/upgrade_v2.sql`. Select your existing CoreHR database and execute the entire upgrade. This adds tables and backfills employee lifecycle state; it does not reset credentials, delete employees, replace leave balances or remove existing payslips. For a completely new database instead run `database/schema.sql`. If your live schema differs from the previously delivered one, compare first.
4. In the new project's PowerShell terminal set your existing DB and SMTP environment variables as in README.md. Check `java -version` (21). Run ` .\gradlew.bat clean test ` before starting; then ` .\gradlew.bat bootRun `.
5. In a second terminal, run `cd frontend`, `npm ci`, `npm run dev`. Open http://localhost:5173. Sign in using your existing account.
6. Verify original registration, sign-in/reset, individual/bulk employee creation, hierarchy, leave/expense approval and receipt access, notifications and original payslip download before using the new modules.

## New workflows

### 1. Onboarding and offboarding
- Create an employee through the original directory or CSV. The employee and onboarding tasks are created in the same transaction. Existing active accounts are backfilled as already onboarded, not forced to repeat onboarding.
- HR/Super Admin goes to **Employee lifecycle**, selects an employee and follows Document verification, Access setup, Asset assignment, Activation. Employees can use **My lifecycle** to submit evidence or comments; HR reviews/completes or returns tasks in sequence. PDF/JPEG/PNG evidence uses the existing attachment-size and signature rules. Checklist completion is tracked independently from account/password activation; the sensitive document and its download have employee/HR-only authorization.
- Activation requires the employee's password reset and completed prerequisite tasks. Asset assignment must be backed by an assigned asset or HR's no-asset explanation.
- Start offboarding under Employee lifecycle and enter the last working date and reason. Work through handover, asset return, pending workflow resolution, settlement reference, exit documents and access revocation. Transfer reports, return assets and resolve outstanding requests before final access revocation. Final revocation cannot occur before the last working date. It disables the account, invalidates sessions and revokes approval delegations. HR confirms settlements and access outside CoreHR manually; the system does not contact external IT services or banks. Employee and audit history are preserved.

### 2. Asset inventory
- HR/Super Admin opens **Asset inventory**, adds a unique tag, asset name/category (laptop, monitor, ID card, etc.), serial number and notes.
- Choose an available asset and assign it to an active employee. Return it from the same inventory screen; record maintenance or retirement only when unassigned. Every assignment/return/status change is logged.
- Employees can see their own assigned assets. Assets and asset history are scoped to the authenticated company and role.

### 3. Payroll and PDF payslips
- Go to **Payroll**, configure base monthly salary, allowances and fixed other deductions per employee. Existing employees' salaries cannot be inferred: first configure them. No automatic tax, PF, ESI or statutory rates are assumed.
- In **Leave management**, submit UNPAID leave if LOP is required. Manager and HR approvals remain required. Unpaid leave does not deduct Casual/Sick/Earned balances.
- Select a payroll month and generate a preview. The calculation is:
  - Gross = base salary + allowances.
  - LOP = gross × HR-approved unpaid calendar days within the selected month ÷ number of calendar days in that month (rounded to 2 decimals).
  - Net = gross − LOP − basic deductions + unpaid HR-approved eligible expense claims.
- A leave crossing months is clipped to its dates within that month. Reimbursement claims incurred by the month-end and still HR-approved and not previously paid/reserved are eligible; earlier unsettled claims carry forward. Employees overlapping the selected month receive their full configured monthly amount (no joining/exiting-day proration other than approved unpaid leave). Current month's payroll may be closed early; verify attendance/leave and salary data first. This is a simple configurable payroll model, not a statutory payroll engine.
- Resolve all errors (missing salary, pending unpaid leave, existing manually uploaded payslip for same period, or invalid net amount). Review the preview then finalise. The server recalculates under a transaction and checks the preview fingerprint before generating PDFs and reserving reimbursements. One run per company and month; duplicate payslips are refused. Finalised payroll is immutable in this release. There is no automated correction/reversal workflow, so review carefully.
- Employee can download their PDF from the original **Payslips** or **My payroll** page. HR may view generated statements. Existing uploaded PDFs remain intact.
- After payments have actually been completed outside CoreHR, enter a payment reference and mark the payroll paid. Reserved reimbursements are marked REIMBURSED with payment history in the same transaction. Manual expense reimbursement cannot pay a reserved claim twice. No money is transferred by this application.

### 4. Workforce analytics
- HR/Super Admin opens **Workforce analytics** and selects a date range and optional department.
- Headcount by department and lifecycle states reflect the current workforce; the time filter applies to approved days and reimbursement payments. Leave utilization shows approved calendar days by type (not a percentage of an unspecified annual entitlement).
- Payment month is the actual recorded reimbursement date, not the expense submission date. Migrated historical payments use a matching historical audit timestamp when available, otherwise are reported separately as missing payment dates. No cross-company data is returned.

### 5. HR assistant
- Employees open **HR assistant** and ask about their own leave balance/history, payslips/payroll, expenses or HR policies.
- HR/Super Admin can edit the company policy guidance. The policy guidance does not change the actual workflow validation or payroll configuration.
- Local rules-based assistance is available immediately. To enable Gemini AI classification (same general approach as the supplied Expense Tracker), configure an API key in the backend environment and restart:
  ```powershell
  $env:HR_AI_API_KEY = "YOUR_GEMINI_API_KEY"
  $env:HR_AI_MODEL = "gemini-2.5-flash"
  .\gradlew.bat bootRun
  ```
- With the employee's explicit opt-in, only the question text is sent to Gemini, not database records. Avoid putting confidential data into the question. The model identifies the intent; facts are then looked up by the service using the logged-in employee's company and ID. No model-written SQL, general HR admin queries, other employee salary or balance data, or external integrations are authorised. Without a key, opt-in, or successful model call the service uses limited local keyword matching. Actual Gemini response behavior requires a working configured API key and network connection.

### 6. Approval delegation
- An active manager uses **Approval delegation**, chooses another activated manager in the same company, selects Leave, Expense or Both, and enters start/end local times.
- During the interval, manager-stage requests from the delegator's direct reports appear in the delegate's approval queue, even if submitted before the delegation. The original manager can still see their direct reports' requests but cannot approve those routed to the delegate. HR final approval still follows the existing rules. Original reporting relationships are unchanged.
- The service rejects self-delegation, conflicting periods and chains, and prevents a delegate from approving their own request. Expired/revoked delegations restore the normal approver automatically. The actual approver and original manager are recorded in audit history. Newly submitted requests notify the effective approver; the existing queue refreshes periodically. No scheduled email is sent exactly at a future delegation's start/end.

## How the code fits your Expense Tracker knowledge

All six feature sets reuse the Controller → Service → Repository convention, explicit JdbcTemplate queries, RowMapper or queryForList, generated keys, DTOs, simple loops and if/else, Spring Security sessions, BCrypt, and transactional service methods. The new concepts are limited to date-range overlap, the payroll arithmetic in PayrollCalculator, PDFBox document generation, and the Gemini classifier's HTTP call. Controller, DTO, service and repository names reflect the corresponding module. Existing files are extended only where integration is required: employee creation, workflow approval, dashboard, payslips, and React navigation.

New schema: employee_lifecycle and lifecycle_tasks (1:N by employee); assets and asset_history; salary_configs, payroll_runs, payroll_records and payroll_claims; expense_payments; approval_delegations; hr_policies. The upgrade uses foreign keys, per-company unique asset tags, unique monthly payroll runs, unique payroll claim reservation and transactional service checks. All protected APIs use the employee resolved from Spring Security (never a user ID supplied by a caller as the identity); HR/admin checks and record ownership checks run in backend services.

## Verification and local acceptance checklist

- React: original 10 automated tests and production build passed in the execution environment.
- Java: source syntax parsing succeeded for 77 files; isolated compilation and execution of the real PayrollCalculator passed six arithmetic/validation cases. These are not a full Spring compilation.
- 10 new backend tests are included in AdvancedServiceTest alongside existing tests, covering payroll PDF/calculation, delegated approval, unpaid leave, double payment protection, offboarding asset protection and assistant authorization. Run them with Gradle locally.
- Full Gradle compilation/Java tests were blocked here by the Gradle distribution download. MySQL migration, SMTP delivery, actual PDF generation through the running backend, Gemini, and browser-to-database flows have not been verified here. Do not assume a production deployment is ready.

Recommended local smoke tests:
1. Log in as the previous Super Admin and employee; existing records, payslips, leave and notifications are present.
2. Create an employee (including a CSV row), verify temporary credential delivery, reset password, document submission, checklist completion and actual active status.
3. Assign asset and attempt retirement/offboarding before returning it (must reject). Return it, transfer reports, settle requests, finish offboarding after the last working date; account login and existing sessions must fail.
4. Submit two types of leave, complete manager and HR stages, verify paid balance decreases only on final approval, and unpaid balance is unchanged.
5. Configure a salary, complete an unpaid leave and an expense. Preview and check the calculation; change salary or an expense and confirm stale preview is rejected. Finalise, download PDF, attempt to manually reimburse reserved expense (reject), mark paid, verify claim is REIMBURSED and double-payment attempt rejects.
6. Schedule a manager delegation for a current interval; test a direct report's pre-existing leave and expense with both managers in separate browser sessions. Check correct approver, self-approval refusal, HR stage, revocation/expiry.
7. Verify analytics against SQL counts, date filters and recorded payments.
8. Ask assistant about own balance, payslip and another employee's salary. Verify it only reads authorised data, first with local mode, then with an explicitly configured Gemini key.
9. Test with two companies in separate sessions; neither should be able to access the other's assets, checklists, payroll, reports or delegates by changing an ID.

Production follow-ups: payroll jurisdiction-specific policy, salary/leave effective dating, formal correction runs, antivirus scanning, backups, rate limiting, monitoring, and end-to-end security/load testing. This release remains a development project.
