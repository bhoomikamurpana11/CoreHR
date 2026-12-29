# Hirearchy V2 — branding only

This is the previously delivered CoreHR Enterprise V2, with the product name
changed to Hirearchy. No Form 16, Form 130, annual tax module, new workflow,
new endpoint, new dependency or SQL migration from V3 is included.

The visible logo, page title, error messages, HR assistant label, outgoing
email subjects and newly generated payslip header say Hirearchy. The existing
green/cream layout and every V2 module are retained. Existing stored PDFs,
past emails and company names are not modified.

If your V2 already works, use Hirearchy_V2_Branding_Only.zip. After backing up
your existing files, merge the frontend and src subfolders from its coreHr
folder into your existing project, replacing only the included files.
It does not include application.yaml, Gradle files, SecurityConfig, database
scripts, or the DelegationService. No database changes are required. Restart
Spring Boot if you copied the backend branding files, restart Vite, and
hard refresh Ctrl+Shift+R.

The complete Hirearchy_V2.zip is a separately renamed copy of the original
V2 archive. It also includes the previously discussed one-line DelegationService
argument-count correction (the 6-argument EmployeeRepository.list call).
Use your own working application.yaml and DB/SMTP settings. Do not run
schema.sql or a migration just for the name change when already running V2.
The original Java package com.vinny.coreHr, API paths, Gradle configuration
and database names are deliberately unchanged.

Verification: the original V2's 10 frontend tests and React production build
were run after the branding changes. No live backend or database run was
performed for this branding-only update.
