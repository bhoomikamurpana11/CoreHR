
const editButton = document.getElementById("editProfileBtn");

if (editButton) {
    editButton.addEventListener("click", function () {
        alert("Profile editing feature will be available soon!");
    });
}

// ===== LEAVE MANAGEMENT =====

const leaveForm = document.getElementById("leaveForm");
const openLeaveForm = document.getElementById("openLeaveForm");
const leaveHistoryBody = document.getElementById("leaveHistoryBody");

if (openLeaveForm) {
    openLeaveForm.addEventListener("click", function () {
        document.getElementById("leaveFormSection").scrollIntoView({
            behavior: "smooth"
        });
    });
}

if (leaveForm) {
    leaveForm.addEventListener("submit", function (event) {
        event.preventDefault();

        const type = document.getElementById("leaveType").value;
        const days = Number(document.getElementById("leaveDays").value);
        const start = document.getElementById("startDate").value;
        const end = document.getElementById("endDate").value;
        const reason = document.getElementById("leaveReason").value.trim();

        if (new Date(end) < new Date(start)) {
            alert("End date cannot be before start date.");
            return;
        }

        if (days < 1 || !reason) {
            alert("Please enter valid leave details.");
            return;
        }

        const requestId = "LV-" + Date.now().toString().slice(-5);

        const row = document.createElement("tr");

        const values = [
            requestId,
            type,
            start,
            end,
            days
        ];

        values.forEach(function (value) {
            const cell = document.createElement("td");
            cell.textContent = value;
            row.appendChild(cell);
        });

        const statusCell = document.createElement("td");
        const status = document.createElement("span");

        status.className = "status pending";
        status.textContent = "Pending";

        statusCell.appendChild(status);
        row.appendChild(statusCell);

        leaveHistoryBody.prepend(row);

        alert("Your leave request has been submitted successfully!");

        leaveForm.reset();
    });
}

// =====================================
// MY EXPENSES FUNCTIONALITY
// =====================================

const expenseForm = document.getElementById("expenseForm");
const showExpenseForm = document.getElementById("showExpenseForm");
const expenseHistoryBody = document.getElementById("expenseHistoryBody");

// Scroll to expense form
if (showExpenseForm) {
    showExpenseForm.addEventListener("click", function () {
        document.getElementById("expenseFormSection").scrollIntoView({
            behavior: "smooth"
        });
    });
}

// Submit expense
if (expenseForm) {
    expenseForm.addEventListener("submit", function (event) {
        event.preventDefault();

        const category = document.getElementById("expenseCategory").value;
        const amount = Number(document.getElementById("expenseAmount").value);
        const date = document.getElementById("expenseDate").value;
        const description = document.getElementById("expenseDescription").value.trim();

        if (!category || amount <= 0 || !date || !description) {
            alert("Please fill all required fields correctly.");
            return;
        }

        const expenseId = "EX-" + Date.now().toString().slice(-5);

        // Create new table row
        const row = document.createElement("tr");

        const formattedDate = new Date(date + "T00:00:00")
            .toLocaleDateString("en-GB", {
                day: "2-digit",
                month: "short",
                year: "numeric"
            });

        const values = [
            expenseId,
            category,
            formattedDate,
            "₹" + amount.toLocaleString("en-IN"),
            description
        ];

        values.forEach(function (value) {
            const cell = document.createElement("td");
            cell.textContent = value;
            row.appendChild(cell);
        });

        // Pending status
        const statusCell = document.createElement("td");
        const status = document.createElement("span");

        status.className = "status pending";
        status.textContent = "Pending";

        statusCell.appendChild(status);
        row.appendChild(statusCell);

        // Add new request to top
        expenseHistoryBody.prepend(row);

        alert("Expense submitted successfully!");

        expenseForm.reset();
    });
}

// =====================================
// PAYROLL & PAYSLIP FUNCTIONALITY
// =====================================

const downloadButtons = document.querySelectorAll(".download-button");

downloadButtons.forEach(function (button) {

    button.addEventListener("click", function () {

        const month = button.dataset.month;

        const payslipContent = `
========================================
              COREHR
          SALARY PAYSLIP
========================================

Employee Name : Aarav Shah
Employee ID   : NX-EMP-1024
Department    : Technology
Designation   : Software Engineer

Salary Month  : ${month}

----------------------------------------
EARNINGS
----------------------------------------
Basic Salary                 Rs. 30,000
House Rent Allowance         Rs. 15,000
Special Allowance            Rs. 12,000
Other Allowances             Rs.  8,000

----------------------------------------
DEDUCTIONS
----------------------------------------
Provident Fund               Rs.  3,000
Professional Tax & Others    Rs.  2,000

----------------------------------------
Gross Salary                 Rs. 65,000
Total Deductions             Rs.  5,000

NET SALARY                   Rs. 60,000
========================================

This is a computer-generated demo payslip.
`;

        const file = new Blob([payslipContent], {
            type: "text/plain"
        });

        const url = URL.createObjectURL(file);

        const link = document.createElement("a");
        link.href = url;
        link.download = "CoreHR_Payslip_" +
            month.replace(" ", "_") + ".txt";

        document.body.appendChild(link);
        link.click();
        link.remove();

        URL.revokeObjectURL(url);

    });

});

// ===== NOTIFICATIONS =====

const markAllRead = document.getElementById("markAllRead");

if (markAllRead) {
    markAllRead.addEventListener("click", function () {

        const unreadItems = document.querySelectorAll(
            ".notification-item.unread"
        );

        unreadItems.forEach(function (item) {
            item.classList.remove("unread");

            const dot = item.querySelector(".unread-dot");

            if (dot) {
                dot.remove();
            }
        });

        const unreadCount = document.getElementById("unreadCount");

        if (unreadCount) {
            unreadCount.textContent = "0";
        }

        markAllRead.textContent = "All caught up!";
    });
}

// ===== SETTINGS PAGE =====

const saveSettings = document.getElementById("saveSettings");

if (saveSettings) {
    saveSettings.addEventListener("click", function () {

        const name = document.getElementById("settingsName").value.trim();
        const email = document.getElementById("settingsEmail").value.trim();
        const phone = document.getElementById("settingsPhone").value.trim();

        if (!name || !email || !phone) {
            alert("Please fill in all profile details.");
            return;
        }

        alert("Your settings have been saved successfully!");
    });
}

const changePasswordBtn = document.getElementById("changePasswordBtn");

if (changePasswordBtn) {
    changePasswordBtn.addEventListener("click", function () {
        alert("Password management will be available after backend integration.");
    });
}
