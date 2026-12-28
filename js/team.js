
function displayTeam(members) {
    let table = document.getElementById("teamTable");
    let noEmployees = document.getElementById("noEmployees");

    table.innerHTML = "";

    if (members.length === 0) {
        noEmployees.style.display = "block";
        return;
    }

    noEmployees.style.display = "none";

    members.forEach(function(member) {
        let row = document.createElement("tr");

        let statusClass = member.status === "Active" ? "active" : "on-leave";

        row.innerHTML = `
            <td>${member.id}</td>
            <td><strong>${member.name}</strong></td>
            <td>${member.department}</td>
            <td>${member.designation}</td>
            <td>${member.email}</td>
            <td>
                <span class="team-status ${statusClass}">
                    ${member.status}
                </span>
            </td>
            <td>
                <button class="view-btn" data-id="${member.id}">
                    View
                </button>
            </td>
        `;

        table.appendChild(row);
    });
}

function updateStatistics() {
    document.getElementById("totalMembers").textContent =
        teamMembers.length;

    let active = teamMembers.filter(function(member) {
        return member.status === "Active";
    });

    let onLeave = teamMembers.filter(function(member) {
        return member.status === "On Leave";
    });

    let departments = [];

    teamMembers.forEach(function(member) {
        if (!departments.includes(member.department)) {
            departments.push(member.department);
        }
    });

    document.getElementById("activeMembers").textContent =
        active.length;

    document.getElementById("onLeaveMembers").textContent =
        onLeave.length;

    document.getElementById("totalDepartments").textContent =
        departments.length;
}

function filterTeam() {
    let searchValue = document.getElementById("teamSearch")
        .value.toLowerCase();

    let statusValue = document.getElementById("statusFilter").value;

    let filteredMembers = teamMembers.filter(function(member) {
        let matchesSearch =
            member.name.toLowerCase().includes(searchValue) ||
            member.id.toLowerCase().includes(searchValue) ||
            member.department.toLowerCase().includes(searchValue);

        let matchesStatus =
            statusValue === "All" || member.status === statusValue;

        return matchesSearch && matchesStatus;
    });

    displayTeam(filteredMembers);
}

document.getElementById("teamSearch").addEventListener("input", filterTeam);

document.getElementById("statusFilter").addEventListener("change", filterTeam);

document.getElementById("teamTable").addEventListener("click", function(event) {
    if (event.target.classList.contains("view-btn")) {
        let employeeId = event.target.getAttribute("data-id");

        let employee = teamMembers.find(function(member) {
            return member.id === employeeId;
        });

        if (employee) {
            alert(
                "Employee Details\n\n" +
                "ID: " + employee.id + "\n" +
                "Name: " + employee.name + "\n" +
                "Department: " + employee.department + "\n" +
                "Designation: " + employee.designation + "\n" +
                "Email: " + employee.email + "\n" +
                "Status: " + employee.status
            );
        }
    }
});

displayTeam(teamMembers);
updateStatistics();
