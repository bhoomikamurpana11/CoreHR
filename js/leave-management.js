
// GET HTML ELEMENTS

let leaveTable = document.getElementById("leaveTable");

let leaveSearch = document.getElementById("leaveSearch");
let leaveStatusFilter = document.getElementById("leaveStatusFilter");
let leaveTypeFilter = document.getElementById("leaveTypeFilter");

let noLeaveRequests = document.getElementById("noLeaveRequests");


// FORMAT DATE

function formatLeaveDate(date) {
    let parts = date.split("-");
    return parts[2] + "/" + parts[1] + "/" + parts[0];
}


// DISPLAY LEAVE REQUESTS

function displayLeaveRequests(list) {
    leaveTable.innerHTML = "";

    if (list.length === 0) {
        noLeaveRequests.style.display = "block";
        return;
    }

    noLeaveRequests.style.display = "none";

    list.forEach(function(request) {
        let row = document.createElement("tr");

        let values = [
            request.id,
            request.employeeName + " (" + request.employeeId + ")",
            request.leaveType,
            formatLeaveDate(request.from),
            formatLeaveDate(request.to),
            request.days,
            request.reason
        ];

        values.forEach(function(value) {
            let cell = document.createElement("td");
            cell.textContent = value;
            row.appendChild(cell);
        });

        // STATUS

        let statusCell = document.createElement("td");
        let statusSpan = document.createElement("span");

        statusSpan.textContent = request.status;
        statusSpan.className = "leave-status " + request.status.toLowerCase();

        statusCell.appendChild(statusSpan);
        row.appendChild(statusCell);

        // ACTION BUTTONS

        let actionCell = document.createElement("td");
        actionCell.className = "leave-actions";

        if (request.status === "Pending") {

            let approveBtn = document.createElement("button");
            approveBtn.textContent = "Approve";
            approveBtn.className = "approve-btn";

            approveBtn.addEventListener("click", function() {
                updateLeaveStatus(request.id, "Approved");
            });

            let rejectBtn = document.createElement("button");
            rejectBtn.textContent = "Reject";
            rejectBtn.className = "reject-btn";

            rejectBtn.addEventListener("click", function() {
                updateLeaveStatus(request.id, "Rejected");
            });

            actionCell.appendChild(approveBtn);
            actionCell.appendChild(rejectBtn);

        } else {
            actionCell.textContent = "Completed";
        }

        row.appendChild(actionCell);
        leaveTable.appendChild(row);
    });
}


// UPDATE LEAVE STATUS

function updateLeaveStatus(requestId, newStatus) {

    let request = leaveRequests.find(function(item) {
        return item.id === requestId;
    });

    if (request !== undefined) {
        request.status = newStatus;

        updateLeaveStats();
        filterLeaveRequests();

        alert("Leave request " + newStatus.toLowerCase() + " successfully!");
    }
}


// UPDATE STATISTICS

function updateLeaveStats() {

    let total = leaveRequests.length;

    let pending = leaveRequests.filter(function(request) {
        return request.status === "Pending";
    }).length;

    let approved = leaveRequests.filter(function(request) {
        return request.status === "Approved";
    }).length;

    let rejected = leaveRequests.filter(function(request) {
        return request.status === "Rejected";
    }).length;

    document.getElementById("totalRequests").textContent = total;
    document.getElementById("pendingRequests").textContent = pending;
    document.getElementById("approvedRequests").textContent = approved;
    document.getElementById("rejectedRequests").textContent = rejected;
}


// SEARCH AND FILTER

function filterLeaveRequests() {

    let searchValue = leaveSearch.value.toLowerCase();
    let selectedStatus = leaveStatusFilter.value;
    let selectedType = leaveTypeFilter.value;

    let filteredRequests = leaveRequests.filter(function(request) {

        let matchesSearch =
            request.employeeName.toLowerCase().includes(searchValue) ||
            request.employeeId.toLowerCase().includes(searchValue) ||
            request.id.toLowerCase().includes(searchValue);

        let matchesStatus =
            selectedStatus === "All" ||
            request.status === selectedStatus;

        let matchesType =
            selectedType === "All" ||
            request.leaveType === selectedType;

        return matchesSearch && matchesStatus && matchesType;
    });

    displayLeaveRequests(filteredRequests);
}


// FILTER EVENTS

leaveSearch.addEventListener("input", filterLeaveRequests);

leaveStatusFilter.addEventListener("change", filterLeaveRequests);

leaveTypeFilter.addEventListener("change", filterLeaveRequests);


// INITIALIZE PAGE

displayLeaveRequests(leaveRequests);
updateLeaveStats();
