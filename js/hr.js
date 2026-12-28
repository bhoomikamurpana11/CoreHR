
// HR DASHBOARD DATA

let hrEmployees = [
    {
        id: "EMP001",
        name: "Aarav Shah",
        department: "Engineering",
        status: "Active"
    },
    {
        id: "EMP002",
        name: "Neha Kapoor",
        department: "Human Resources",
        status: "Active"
    },
    {
        id: "EMP003",
        name: "Rohan Verma",
        department: "Marketing",
        status: "Active"
    },
    {
        id: "EMP004",
        name: "Ananya Mehta",
        department: "Finance",
        status: "Active"
    }
];

let hrLeaveRequests = [
    { id: "LEV001", status: "Pending" },
    { id: "LEV002", status: "Pending" },
    { id: "LEV003", status: "Approved" },
    { id: "LEV004", status: "Rejected" }
];

let hrAttendance = [
    { employeeId: "EMP001", status: "Present" },
    { employeeId: "EMP002", status: "Present" },
    { employeeId: "EMP003", status: "Present" },
    { employeeId: "EMP004", status: "Absent" }
];

let hrDepartments = [
    "Engineering",
    "Human Resources",
    "Marketing",
    "Finance",
    "Sales",
    "Operations"
];

// UPDATE DASHBOARD STATISTICS

function updateHRStatistics() {

    document.getElementById("totalEmployees").textContent =
        hrEmployees.length;

    let presentCount = hrAttendance.filter(function(employee) {
        return employee.status === "Present";
    }).length;

    document.getElementById("presentEmployees").textContent =
        presentCount;

    let pendingCount = hrLeaveRequests.filter(function(request) {
        return request.status === "Pending";
    }).length;

    document.getElementById("pendingLeaves").textContent =
        pendingCount;

    document.getElementById("pendingLeaveCount").textContent =
        pendingCount;

    document.getElementById("totalDepartments").textContent =
        hrDepartments.length;
}

// DISPLAY RECENT EMPLOYEES

function displayRecentEmployees() {

    let table = document.getElementById("recentEmployees");

    table.innerHTML = "";

    let recentEmployees = hrEmployees.slice(-3).reverse();

    recentEmployees.forEach(function(employee) {

        let row = document.createElement("tr");

        let nameCell = document.createElement("td");
        nameCell.textContent = employee.name;

        let departmentCell = document.createElement("td");
        departmentCell.textContent = employee.department;

        let statusCell = document.createElement("td");

        let status = document.createElement("span");
        status.className = "status-active";
        status.textContent = employee.status;

        statusCell.appendChild(status);

        row.appendChild(nameCell);
        row.appendChild(departmentCell);
        row.appendChild(statusCell);

        table.appendChild(row);
    });
}

// INITIALIZE DASHBOARD

updateHRStatistics();
displayRecentEmployees();
