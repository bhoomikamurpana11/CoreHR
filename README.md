# CoreHR — connected Java 21 / Spring Boot / MySQL / React portal

This is an extension of your original CoreHR project, not a new application. It retains the original package, Gradle setup, registration URL, companies table, mail configuration, React/Vite stack and green/cream design.

> **Already running CoreHR?** Start with [V2_UPGRADE.md](V2_UPGRADE.md) for the non-destructive database upgrade, new feature walkthroughs and actual verification status. The original features and setup reference below are retained.

## 1. What changed from the original

The provided initial schema contained only `companies(company_id, company_name, email)`. The original AuthService sent a randomly generated password but never stored it. There was no employee table, login, password reset, role authorization or HR module. The supplied Expense Tracker demonstrated Spring Security form login, BCrypt, UserDetailsService, JdbcTemplate, RowMapper, generated IDs, prepared statements and CSV row-level results. The implementation uses these same ideas.

## 2. Setup (Windows PowerShell)

1. Back up your existing database. Open MySQL Workbench and run **the entire** `database/schema.sql`. It uses CREATE TABLE IF NOT EXISTS and retains existing company rows. The supplied schema was inspected; your actual running local database was not available here. If you have additional tables/columns not in the supplied schema, compare before running.
2. Open the project folder (containing build.gradle).
3. Set real local environment variables. Never commit passwords.

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/coreHr"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "YOUR_MYSQL_PASSWORD"
$env:MAIL_USERNAME = "YOUR_GMAIL_ADDRESS"
$env:MAIL_PASSWORD = "YOUR_GMAIL_APP_PASSWORD"
.\gradlew.bat bootRun
```

Requires Java 21, MySQL 8+, working SMTP, the original Gradle distribution and access to Maven Central. Gradle and Spring Boot versions have been retained from the input project; the mail and security dependencies follow the Boot-managed version rather than mixing versions. If your local project has working versions different from the uploaded ZIP, keep the working version of the plugin and compatible Spring Boot dependencies.

For a company already registered under the **original registration-only version**, there is no saved password. The trusted local operator can provision its first administrator without deleting the company:

```powershell
$env:COREHR_BOOTSTRAP_EMAIL = "existing-company@example.com"
.\gradlew.bat bootRun
```

This operator-only startup task checks the existing companies table and refuses to run if the company already has employees. It creates the Super Admin and emails a new temporary password. After successful provisioning, stop the app, remove the environment variable, and start normally:

```powershell
Remove-Item Env:COREHR_BOOTSTRAP_EMAIL
.\gradlew.bat bootRun
```

Use a new email when registering a new company. Never use a real recipient for development testing without their permission. The mail sender must be configured; initial registration and employee creation intentionally fail and roll back when SMTP fails.

In a second terminal:

```powershell
cd frontend
npm ci
npm run dev
```

Open http://localhost:5173. The Vite proxy forwards /api to port 8080. To test direct backend requests use frontend/.env.example; same-origin proxy is recommended. For production use HTTPS, exact CORS origins, SESSION_COOKIE_SECURE=true, and same-site frontend/backend hosting.

## 3. Database additions and relationships

| Table | Purpose |
|---|---|
| companies (existing) | Organization and email |
| roles | SUPER_ADMIN, HR, MANAGER, EMPLOYEE |
| employees | Company ownership, unique login email, employee details, role, manager self-reference, BCrypt hash, reset flag, active flag, auth version |
| leave_balances | One balance per employee |
| leave_requests | Leave dates, type, days, reason and workflow status |
| expense_claims | Claim details, DECIMAL amount, receipt bytes and workflow status |
| notifications | Per-employee read/unread notifications |
| audit_logs | Actor, action, record type/id, previous/new values, timestamp |
| payslips | Admin-uploaded monthly employee PDF |

The composite employee manager foreign key (company_id,manager_id) prevents cross-company management links. A self join gets the manager name; a roles join gets the role. The employee service checks the full ancestor chain for cycles, including self-assignment. Department, designation and role are separate: use designations like Board Member, CEO, Director, Department Head or Specialist to represent real reporting levels. The chart doesn't hardcode these names.

Account creation is recorded in the audit table and employees.created_at; password_reset_pending is true until the first password reset succeeds. The account is ACTIVE only after reset; deactivated accounts cannot authenticate or use an existing session.

## 4. Implementation order and important code

### Phase 1 — Authentication and onboarding
- `AuthRepository.registerRequest()` inserts the existing company record and returns its generated company ID, just like the Expense Tracker's generated transaction ID.
- `AuthService.registerRequest()`: validates name/email, checks duplicates, creates the organization and Super Admin, generates the password once, encodes that exact password using BCrypt and sends the original temporary password by email. The database contains only the hash. Account creation, balance, notification and audit are in one transaction.
- `SecurityConfig` enables session-based Spring Security form login and BCrypt. `CustomUserDetailService.loadUserByUsername()` gets the login email and password hash via JDBC.
- `AuthService.current()`: fetches the authenticated employee from the DB on each protected endpoint and checks company, account active state, current account version and password reset flag. No client-provided user ID decides who is logged in.
- `reset()`: verifies the temporary password, enforces a new password of 12+ characters, updates the hash and marks activation. The old version invalidates old sessions; React signs in again with the new password and opens the correct dashboard.
- `ActivityService` adds persistent notifications. Non-credential messages are sent after the database transaction commits.

### Phase 2 — Employee management
- `EmployeeRepository`: plain SQL, RowMapper, prepared values and generated keys. The employee model has no password field so it cannot be accidentally returned.
- `EmployeeService.create()`: validates employee DTO and role, ensures globally unique email, checks same-company manager, inserts the employee and initial balance, audits creation and sends credentials. HR cannot create or modify other HR/Super Admin accounts; Super Admin can create HR/Manager/Employee accounts.
- `update()`: validates all fields, prevents reporting cycles by following manager IDs and using a visited set, audits previous/new details and manager changes. Login email is immutable here to avoid unverified account takeover; a verified email change feature is separate.
- `setActive()`: toggles account and increments auth_version. You must first reassign direct reports before deactivating a manager or demoting them to employee. Super Admin cannot be deactivated or demoted. Pending accounts can be sent new temporary credentials (old credentials are invalidated).
- `BulkEmployeeService.upload()`: reads a UTF-8 CSV using BufferedReader, validates the header, parses each row (quoted commas and doubled quotes are supported), resolves manager by email, calls the same employee creation service, and returns success/failure details per row. A separate proxied service gives each row its own transaction and avoids rolling back other valid rows. Managers must already exist or be listed earlier in the CSV. Blank lines are ignored. Embedded multiline CSV values are not supported.
- `EmployeeRepository.list()` and `profile()`: scoped to company; managers see only direct reports; employees see their own profile.
- `/api/employees/hierarchy`: the self join returns reporting relationships for admin/HR. React's `buildHierarchy()` groups children by manager ID and places no-manager employees at the roots. Each card displays real name, designation and initials (there was no profile-image field/asset in the supplied project). Clicking a card's report count collapses/expands its subtree. Refresh or revisit to see manager changes.

### Phase 3 — Leave and reimbursement
- `WorkflowRepository`: explicit insert/select/update SQL, model RowMappers, parameterized filters and conditional status updates.
- `WorkflowService.apply()`: checks date range/type/reason, leave balance less pending reservations, and overlapping outstanding/approved leaves. Days are inclusive calendar days (weekend/holiday policy not specified). Initial balances are sample defaults: Casual 12, Sick 10, Earned 15; configure these before using the portal in real operations.
- `decideLeave()`: the reporting manager (or their currently authorised delegate) approves/rejects PENDING requests; HR/Super Admin acts on MANAGER_APPROVED. HR approval and leave balance deduction are atomic. Rejecting at either step does not deduct balance.
- `submitExpense()`: uses BigDecimal, validates date/amount, accepts optional PDF/PNG/JPEG receipts up to 5 MB. Binary files are stored in MySQL and downloaded only after authorization. The basis of file type validation is a basic signature check, not malware scanning.
- `decideExpense()`: SUBMITTED -> MANAGER_APPROVED -> HR_APPROVED -> REIMBURSED. Reject at manager or HR stage. The reimbursed status records a completed payment; it does not transfer money.
- `transition()`: verifies the user and exact current status; self-approval is prohibited. Reporting-manager assignments are evaluated at approval time. A root employee without a manager must be assigned one before submitting a request; a HR/Super Admin who is also the direct manager may perform the manager and HR stages separately (audit records distinguish both). A stricter separation-of-duties policy can be added later.
- Concurrency: a company-row SELECT FOR UPDATE serializes dependent writes for that company. This is intentionally simple for the current scale. Conditional UPDATE also prevents double approvals/deductions. Transactions keep balances, status and audit entries consistent.

### Phase 4 — Dashboards, payslips, notifications, audit
- `DashboardService.dashboard()` returns the user's own balance/requests or scoped organizational/team counts. HR/Admin see all employees and company workflows; managers see direct reports; employees only their own workflows.
- `WorkflowService.history()` authorizes the request owner, assigned manager or HR/Admin before returning audit entries.
- `ActivityRepository` stores alerts and audit history. Employees can mark only their own notifications as read. HR/Super Admin can read organization audit logs.
- `publishPayslip()` lets HR/Super Admin upload PDF payslips for a selected employee and month. Employees can download only their own payslips. V2 also generates calculated payroll PDFs in the same table; see V2_UPGRADE.md.
- Credential email plus reset reminder is available; reminder is user-triggered from the password activation screen, not a scheduled background job. Other submission/approval/rejection/reimbursement and payslip notifications are sent via existing SMTP and written to MySQL. Failed non-credential email delivery keeps the in-app notification and logs a warning.

## 5. REST API reference

All endpoints except register, login and CSRF require an authenticated session. All business APIs additionally reject accounts with a pending password reset. React requests a CSRF token before each write and includes the session cookie and token header. No JWT, JPA or extra authentication library is introduced.

| Method | Endpoint | Use |
|---|---|---|
| GET | /api/auth/csrf | CSRF token |
| POST | /api/auth/register | Company registration JSON: name, email, adminName |
| POST | /api/auth/login | URL-encoded email/password |
| GET | /api/auth/me | Logged-in profile and reset status |
| POST | /api/auth/reset-password | currentPassword, newPassword |
| POST | /api/auth/reset-reminder | Send pending reset reminder |
| POST | /api/auth/logout | Sign out |
| GET | /api/dashboard | Scoped dashboard |
| GET / POST | /api/employees | Directory / create |
| GET / PUT | /api/employees/{id} | Profile / update |
| PATCH | /api/employees/{id}/active?active=false | Deactivate/activate |
| POST | /api/employees/{id}/reissue-credentials | Resend pending credentials |
| POST | /api/employees/bulk-upload | Multipart file |
| GET | /api/employees/hierarchy | Directory self join |
| GET | /api/leaves/balance | Own leave balance |
| GET / POST | /api/leaves | List/apply |
| POST | /api/leaves/{id}/decision | action APPROVE or REJECT, reason |
| GET / POST | /api/expenses | List / multipart submission |
| POST | /api/expenses/{id}/decision | APPROVE, REJECT or REIMBURSE, reason |
| GET | /api/expenses/{id}/receipt | Authorized attachment download |
| GET | /api/history/LEAVE/{id} or /api/history/EXPENSE/{id} | Authorized request history |
| GET | /api/notifications | Own notifications |
| PATCH | /api/notifications/{id}/read | Mark read |
| GET | /api/audit | HR/Admin company audit |
| GET / POST | /api/payslips | List own / admin publish multipart |
| GET | /api/payslips/{id}/file | Own payslip PDF |

Example employee JSON: {"name":"Asha Rao","email":"asha@example.com","phone":"9999999999","department":"Engineering","designation":"Manager","managerId":null,"role":"MANAGER"}.
Example leave JSON: {"leaveType":"CASUAL","startDate":"2027-01-12","endDate":"2027-01-13","reason":"Personal work"}.
Expense multipart fields: category, amount, expenseDate, description, optional receipt. Payslip fields: employeeId, month (first day of month), file.

## 6. Testing and verification

Original frontend `npm test`: all 10 unit tests passed in the execution environment, covering original registration validation, CSRF/cookie authentication request format, server error propagation and dynamic hierarchy cycle handling. `npm run build` passed. See V2_UPGRADE.md for the latest verification status.

Backend tests included in `src/test/java/com/vinny/coreHr/service/CoreHrServiceTest.java`: password reset gating and old session revocation, self-manager prevention, CSV partial success, final leave deduction, overlap/reservation checks, incorrect manager and expense reimbursement restriction. Run `./gradlew test` (Windows: `.\gradlew.bat test`) with dependencies available and your MySQL configuration. Original Spring context-load test requires a reachable database/configuration.

The execution environment used here could not download the existing Gradle wrapper distribution (network unreachable), did not have MySQL or real SMTP, so backend compilation, SQL execution, live email delivery, and end-to-end authorization/transaction tests remain unverified. The frontend integration is real API wiring, but browser-to-database integration must be verified locally. Do not deploy before completing the following checklist.

| Scenario | Expected outcome |
|---|---|
| Register new company with working SMTP | One company, one Super Admin, one email; no plaintext password |
| Sign in with temp password; try /api/dashboard before reset | 403 |
| Reset then sign in with new password | Active user and role-specific dashboard; old password rejected |
| Repeat company registration or duplicate employee email | 409, no second row |
| Register / add employee with broken SMTP | DB transaction rolls back |
| Create manager, employee assigned to manager | Chart shows correct parent/child |
| Try self-manager / multi-node cycle / different company ID | Rejected |
| CSV valid, duplicate email, invalid role, missing manager | Row-level result; valid row persists only |
| Manager signs in, views other manager's employee profile | 403/404 |
| Employee tries another employee's receipt or payslip ID | 403/404 |
| Deactivate account with no reports, use old session | 401 |
| Apply overlapping or excessive leave | Rejected, balance unchanged |
| Manager approves leave, HR approves once | First stage no deduction; final deducts once |
| Both roles reject at their respective stages | Status/history updated, no balance deduction |
| Employee submits expense with receipt | Own claim visible; direct manager can review |
| HR attempts expense approval before manager stage | 403 |
| Manager approves, HR approves, HR marks reimbursed | One valid progression; no self-approval |
| Leave/expense histories, notifications, HR audit | Correct actor/status; separate companies isolated |
| HR publishes employee PDF | Employee sees own document, other employees cannot download |

For Thunder Client session testing: GET /api/auth/csrf first, retain JSESSIONID, set X-CSRF-TOKEN to returned token for write requests. POST form-urlencoded /api/auth/login. Login rotates the session and clears CSRF, so get a fresh token afterward. For each write use session cookie and the current token. Login for different roles using separate cookie jars, not the same session.

## 7. Scope decisions / production hardening

- Strict reset (no skip), per the current brief; login uses email for all roles.
- Roles fixed to four access roles; titles/designations model board/CEO/director hierarchy without extra hardcoded reporting levels.
- New employees get 12/10/15 sample leave days, and leave counts calendar days. No policy accrual or holiday automation yet.
- INR expense and V2 payroll display; no automatic bank transfers or statutory tax calculation.
- Initial credential delivery inside the transaction is deliberately simple. A rare commit failure after SMTP acceptance can leave an unusable email; an enterprise deployment should use a durable outbox/activation token, resend/rate-limit and retry mechanism. Non-credential email is best-effort after commit. No SMTP was actually sent here.
- SMTP and DB secrets remain environment variables. Do not expose the service publicly before adding rate limiting, reset recovery for active accounts, malware scanning, policy configuration, backup/restore and a production security review. Use the role and tenant checks already implemented and test them on your real MySQL version.
