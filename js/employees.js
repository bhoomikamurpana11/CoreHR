
// GET HTML ELEMENTS

let employeeTable = document.getElementById("employeeTable");
let employeeSearch = document.getElementById("employeeSearch");
let departmentFilter = document.getElementById("departmentFilter");
let statusFilter = document.getElementById("statusFilter");

let employeeModal = document.getElementById("employeeModal");
let addEmployeeBtn = document.getElementById("addEmployeeBtn");
let closeModal = document.getElementById("closeModal");
let employeeForm = document.getElementById("employeeForm");

let noEmployees = document.getElementById("noEmployees");


// DISPLAY EMPLOYEES

function displayEmployees(list) {
    employeeTable.innerHTML = "";

    if (list.length === 0) {
        noEmployees.style.display = "block";
        return;
    }

    noEmployees.style.display = "none";

    list.forEach(function(employee) {
        let row = document.createElement("tr");

        let idCell = document.createElement("td");
        idCell.textContent = employee.id;

        let nameCell = document.createElement("td");
        nameCell.textContent = employee.name;

        let departmentCell = document.createElement("td");
        departmentCell.textContent = employee.department;

        let designationCell = document.createElement("td");
        designationCell.textContent = employee.designation;

        let emailCell = document.createElement("td");
        emailCell.textContent = employee.email;

        let statusCell = document.createElement("td");
        let statusSpan = document.createElement("span");

        statusSpan.textContent = employee.status;
        statusSpan.className = "employee-status";

        if (employee.status === "Active") {
            statusSpan.classList.add("active");
        } else {
            statusSpan.classList.add("on-leave");
        }

        statusCell.appendChild(statusSpan);

        let actionCell = document.createElement("td");
        actionCell.className = "employee-actions";

        let viewBtn = document.createElement("button");
        viewBtn.textContent = "View";

        viewBtn.addEventListener("click", function() {
            alert(
                "Employee Details\n\n" +
                "ID: " + employee.id + "\n" +
                "Name: " + employee.name + "\n" +
                "Department: " + employee.department + "\n" +
                "Designation: " + employee.designation + "\n" +
                "Email: " + employee.email + "\n" +
                "Status: " + employee.status
            );
        });

        actionCell.appendChild(viewBtn);

        row.appendChild(idCell);
        row.appendChild(nameCell);
        row.appendChild(departmentCell);
        row.appendChild(designationCell);
        row.appendChild(emailCell);
        row.appendChild(statusCell);
        row.appendChild(actionCell);

        employeeTable.appendChild(row);
    });
}


// UPDATE STATISTICS

function updateEmployeeStats() {
    document.getElementById("totalEmployees").textContent =
        employees.length;

    let activeCount = employees.filter(function(employee) {
        return employee.status === "Active";
    }).length;

    document.getElementById("activeEmployees").textContent =
        activeCount;

    let leaveCount = employees.filter(function(employee) {
        return employee.status === "On Leave";
    }).length;

    document.getElementById("employeesOnLeave").textContent =
        leaveCount;

    let uniqueDepartments = [];

    employees.forEach(function(employee) {
        if (!uniqueDepartments.includes(employee.department)) {
            uniqueDepartments.push(employee.department);
        }
    });

    document.getElementById("totalDepartments").textContent =
        uniqueDepartments.length;
}


// SEARCH AND FILTER

function filterEmployees() {
    let searchValue = employeeSearch.value.toLowerCase();
    let selectedDepartment = departmentFilter.value;
    let selectedStatus = statusFilter.value;

    let filteredEmployees = employees.filter(function(employee) {
        let matchesSearch =
            employee.name.toLowerCase().includes(searchValue) ||
            employee.id.toLowerCase().includes(searchValue);

        let matchesDepartment =
            selectedDepartment === "All" ||
            employee.department === selectedDepartment;

        let matchesStatus =
            selectedStatus === "All" ||
            employee.status === selectedStatus;

        return matchesSearch && matchesDepartment && matchesStatus;
    });

    displayEmployees(filteredEmployees);
}


// OPEN MODAL

addEmployeeBtn.addEventListener("click", function() {
    employeeModal.style.display = "flex";
});


// CLOSE MODAL

closeModal.addEventListener("click", function() {
    employeeModal.style.display = "none";
});


// ADD EMPLOYEE

employeeForm.addEventListener("submit", function(event) {
    event.preventDefault();

    let id = document.getElementById("newEmployeeId").value.trim();
    let name = document.getElementById("newEmployeeName").value.trim();
    let department = document.getElementById("newEmployeeDepartment").value;
    let designation = document.getElementById("newEmployeeDesignation").value.trim();
    let email = document.getElementById("newEmployeeEmail").value.trim();

    let alreadyExists = employees.some(function(employee) {
        return employee.id.toLowerCase() === id.toLowerCase();
    });

    if (alreadyExists) {
        alert("Employee ID already exists!");
        return;
    }

    let newEmployee = {
        id: id,
        name: name,
        department: department,
        designation: designation,
        email: email,
        status: "Active"
    };

    employees.push(newEmployee);

    employeeForm.reset();
    employeeModal.style.display = "none";

    updateEmployeeStats();
    filterEmployees();

    alert("Employee added successfully!");
});


// FILTER EVENTS

employeeSearch.addEventListener("input", filterEmployees);

departmentFilter.addEventListener("change", filterEmployees);

statusFilter.addEventListener("change", filterEmployees);


// INITIALIZE PAGE

displayEmployees(employees);
updateEmployeeStats();
