
let departmentGrid = document.getElementById("departmentGrid");
let departmentSearch = document.getElementById("departmentSearch");

let totalDepartments = document.getElementById("totalDepartments");
let departmentEmployees = document.getElementById("departmentEmployees");
let largestDepartment = document.getElementById("largestDepartment");

let addDepartmentBtn = document.getElementById("addDepartmentBtn");
let departmentModal = document.getElementById("departmentModal");
let closeDepartmentModal = document.getElementById("closeDepartmentModal");
let departmentForm = document.getElementById("departmentForm");

let newDepartmentName = document.getElementById("newDepartmentName");
let departmentHead = document.getElementById("departmentHead");

let noDepartments = document.getElementById("noDepartments");

function displayDepartments(list) {
    departmentGrid.innerHTML = "";

    if (list.length === 0) {
        noDepartments.style.display = "block";
        return;
    }

    noDepartments.style.display = "none";

    list.forEach(function(department) {
        let card = document.createElement("div");
        card.className = "department-card";

        let icon = document.createElement("div");
        icon.className = "department-icon";
        icon.textContent = "🏢";

        let name = document.createElement("h3");
        name.textContent = department.name;

        let head = document.createElement("p");
        head.textContent = "Department Head: " + department.head;

        let count = document.createElement("p");
        count.textContent = "Employees: " + department.employees;

        let viewBtn = document.createElement("button");
        viewBtn.textContent = "View Details";

        viewBtn.addEventListener("click", function() {
            alert(
                "Department: " + department.name +
                "\nHead: " + department.head +
                "\nEmployees: " + department.employees
            );
        });

        card.appendChild(icon);
        card.appendChild(name);
        card.appendChild(head);
        card.appendChild(count);
        card.appendChild(viewBtn);

        departmentGrid.appendChild(card);
    });
}

function updateDepartmentStats() {
    totalDepartments.textContent = departmentList.length;

    let total = 0;
    let largest = null;

    departmentList.forEach(function(department) {
        total = total + department.employees;

        if (largest === null || department.employees > largest.employees) {
            largest = department;
        }
    });

    departmentEmployees.textContent = total;

    if (largest !== null) {
        largestDepartment.textContent = largest.name;
    } else {
        largestDepartment.textContent = "--";
    }
}

function filterDepartments() {
    let searchValue = departmentSearch.value.toLowerCase();

    let filteredList = departmentList.filter(function(department) {
        return department.name.toLowerCase().includes(searchValue);
    });

    displayDepartments(filteredList);
}

addDepartmentBtn.addEventListener("click", function() {
    departmentModal.style.display = "flex";
});

closeDepartmentModal.addEventListener("click", function() {
    departmentModal.style.display = "none";
});

departmentForm.addEventListener("submit", function(event) {
    event.preventDefault();

    let name = newDepartmentName.value.trim();
    let head = departmentHead.value.trim();

    if (name === "" || head === "") {
        alert("Please fill all fields.");
        return;
    }

    let exists = departmentList.some(function(department) {
        return department.name.toLowerCase() === name.toLowerCase();
    });

    if (exists) {
        alert("This department already exists.");
        return;
    }

    let newId = 1;

    departmentList.forEach(function(department) {
        if (department.id >= newId) {
            newId = department.id + 1;
        }
    });

    let newDepartment = {
        id: newId,
        name: name,
        head: head,
        employees: 0
    };

    departmentList.push(newDepartment);

    departmentForm.reset();
    departmentModal.style.display = "none";

    updateDepartmentStats();
    filterDepartments();

    alert("Department added successfully!");
});

departmentSearch.addEventListener("input", filterDepartments);

updateDepartmentStats();
displayDepartments(departmentList);
