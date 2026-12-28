
function displayLeaves(requests) {
    let table = document.getElementById("leaveTable");
    let emptyMessage = document.getElementById("noLeaveRequests");

    table.innerHTML = "";

    if (requests.length === 0) {
        emptyMessage.style.display = "block";
        return;
    }

    emptyMessage.style.display = "none";

    requests.forEach(function(request) {
        let row = document.createElement("tr");

        let statusClass = request.status.toLowerCase();

        let actionButtons = "";

        if (request.status === "Pending") {
            actionButtons = `
                <button class="approve-btn" data-id="${request.id}">
                    Approve
                </button>
                <button class="reject-btn" data-id="${request.id}">
                    Reject
                </button>
            `;
        } else {
            actionButtons = "Completed";
        }

        row.innerHTML = `
            <td>${request.id}</td>
            <td>${request.employee}</td>
            <td>${request.type}</td>
            <td>${request.from}</td>
            <td>${request.to}</td>
            <td>${request.days}</td>
            <td>${request.reason}</td>
            <td>
                <span class="leave-status ${statusClass}">
                    ${request.status}
                </span>
            </td>
            <td>${actionButtons}</td>
        `;

        table.appendChild(row);
    });
}

function updateLeaveStatistics() {
    document.getElementById("totalRequests").textContent =
        leaveRequests.length;

    document.getElementById("pendingRequests").textContent =
        leaveRequests.filter(function(request) {
            return request.status === "Pending";
        }).length;

    document.getElementById("approvedRequests").textContent =
        leaveRequests.filter(function(request) {
            return request.status === "Approved";
        }).length;

    document.getElementById("rejectedRequests").textContent =
        leaveRequests.filter(function(request) {
            return request.status === "Rejected";
        }).length;
}

function filterLeaves() {
    let searchValue = document.getElementById("leaveSearch")
        .value.toLowerCase();

    let statusValue = document.getElementById("leaveStatusFilter").value;

    let filteredRequests = leaveRequests.filter(function(request) {
        let matchesSearch =
            request.employee.toLowerCase().includes(searchValue) ||
            request.type.toLowerCase().includes(searchValue) ||
            request.id.toLowerCase().includes(searchValue);

        let matchesStatus =
            statusValue === "All" || request.status === statusValue;

        return matchesSearch && matchesStatus;
    });

    displayLeaves(filteredRequests);
}

document.getElementById("leaveSearch").addEventListener("input", filterLeaves);

document.getElementById("leaveStatusFilter").addEventListener("change", filterLeaves);

document.getElementById("leaveTable").addEventListener("click", function(event) {
    let requestId = event.target.getAttribute("data-id");

    if (!requestId) {
        return;
    }

    let request = leaveRequests.find(function(item) {
        return item.id === requestId;
    });

    if (!request || request.status !== "Pending") {
        return;
    }

    if (event.target.classList.contains("approve-btn")) {
        request.status = "Approved";
    }

    if (event.target.classList.contains("reject-btn")) {
        request.status = "Rejected";
    }

    updateLeaveStatistics();
    filterLeaves();
});

displayLeaves(leaveRequests);
updateLeaveStatistics();
