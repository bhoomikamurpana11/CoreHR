
// Display team members

let teamTable = document.getElementById("teamTable");
let searchInput = document.querySelector(".search-box");
let statusFilter = document.getElementById("statusFilter");
let noEmployees = document.getElementById("noEmployees");

function displayTeam(members) {

    teamTable.innerHTML = "";

    if (members.length === 0) {
        noEmployees.style.display = "block";
    } else {
        noEmployees.style.display = "none";
    }

    members.forEach(function (member) {

        let row = document.createElement("tr");

        row.innerHTML = `
            <td>${member.name}</td>
            <td>${member.id}</td>
            <td>${member.department}</td>
            <td>${member.designation}</td>
            <td>${member.email}</td>
            <td>
                <span class="status ${member.status === "Active" ? "approved" : "pending"}">
                    ${member.status}
                </span>
            </td>
            <td>
                <button class="review-btn" data-id="${member.id}">
                    View
                </button>
            </td>
        `;

        teamTable.appendChild(row);
    });

    updateStatistics(members);
}


// Update team statistics

function updateStatistics(members) {

    let total = teamMembers.length;

    let active = teamMembers.filter(function (member) {
        return member.status === "Active";
    }).length;

    let onLeave = teamMembers.filter(function (member) {
        return member.status === "On Leave";
    }).length;

    document.getElementById("totalMembers").innerText = total;
    document.getElementById("activeMembers").innerText = active;
    document.getElementById("onLeaveMembers").innerText = onLeave;
}


// Search and filter

function filterTeam() {

    let searchValue = searchInput.value.toLowerCase();
    let selectedStatus = statusFilter.value;

    let result = teamMembers.filter(function (member) {

        let matchesSearch =
            member.name.toLowerCase().includes(searchValue) ||
            member.id.toLowerCase().includes(searchValue) ||
            member.department.toLowerCase().includes(searchValue);

        let matchesStatus =
            selectedStatus === "all" ||
            member.status === selectedStatus;

        return matchesSearch && matchesStatus;
    });

    displayTeam(result);
}


// Event listeners

searchInput.addEventListener("input", filterTeam);

statusFilter.addEventListener("change", filterTeam);


// Initial display

displayTeam(teamMembers);
