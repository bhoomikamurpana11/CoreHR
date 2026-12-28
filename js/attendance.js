
// GET HTML ELEMENTS

let attendanceTable = document.getElementById("attendanceTable");

let attendanceSearch = document.getElementById("attendanceSearch");
let attendanceFilter = document.getElementById("attendanceFilter");
let attendanceDate = document.getElementById("attendanceDate");

let noAttendance = document.getElementById("noAttendance");


// SET TODAY'S DATE

let today = new Date();
let year = today.getFullYear();
let month = String(today.getMonth() + 1).padStart(2, "0");
let day = String(today.getDate()).padStart(2, "0");

attendanceDate.value = year + "-" + month + "-" + day;


// DISPLAY ATTENDANCE

function displayAttendance(list) {

    attendanceTable.innerHTML = "";

    if (list.length === 0) {
        noAttendance.style.display = "block";
        return;
    }

    noAttendance.style.display = "none";

    list.forEach(function(record) {

        let row = document.createElement("tr");

        let values = [
            record.employeeId,
            record.employeeName,
            record.department,
            record.checkIn,
            record.checkOut
        ];

        values.forEach(function(value) {
            let cell = document.createElement("td");
            cell.textContent = value;
            row.appendChild(cell);
        });

        // STATUS

        let statusCell = document.createElement("td");
        let statusSpan = document.createElement("span");

        statusSpan.textContent = record.status;
        statusSpan.className = "attendance-status " +
            record.status.toLowerCase().replace(" ", "-");

        statusCell.appendChild(statusSpan);
        row.appendChild(statusCell);

        // ACTION

        let actionCell = document.createElement("td");

        let actionBtn = document.createElement("button");
        actionBtn.className = "attendance-action";
        actionBtn.textContent = "Change Status";

        actionBtn.addEventListener("click", function() {

            let newStatus = prompt(
                "Enter status: Present, Absent or On Leave",
                record.status
            );

            if (
                newStatus === "Present" ||
                newStatus === "Absent" ||
                newStatus === "On Leave"
            ) {
                record.status = newStatus;

                if (newStatus === "Absent" || newStatus === "On Leave") {
                    record.checkIn = "--";
                    record.checkOut = "--";
                }

                updateAttendanceStats();
                filterAttendance();

            } else if (newStatus !== null) {
                alert("Please enter a valid status.");
            }

        });

        actionCell.appendChild(actionBtn);
        row.appendChild(actionCell);

        attendanceTable.appendChild(row);

    });
}


// UPDATE STATISTICS

function updateAttendanceStats() {

    let total = attendanceRecords.length;

    let present = attendanceRecords.filter(function(record) {
        return record.status === "Present";
    }).length;

    let absent = attendanceRecords.filter(function(record) {
        return record.status === "Absent";
    }).length;

    let onLeave = attendanceRecords.filter(function(record) {
        return record.status === "On Leave";
    }).length;

    document.getElementById("totalAttendanceEmployees").textContent = total;
    document.getElementById("presentCount").textContent = present;
    document.getElementById("absentCount").textContent = absent;
    document.getElementById("onLeaveCount").textContent = onLeave;
}


// SEARCH AND FILTER

function filterAttendance() {

    let searchValue = attendanceSearch.value.toLowerCase();
    let selectedStatus = attendanceFilter.value;

    let filteredRecords = attendanceRecords.filter(function(record) {

        let matchesSearch =
            record.employeeName.toLowerCase().includes(searchValue) ||
            record.employeeId.toLowerCase().includes(searchValue);

        let matchesStatus =
            selectedStatus === "All" ||
            record.status === selectedStatus;

        return matchesSearch && matchesStatus;

    });

    displayAttendance(filteredRecords);
}


// FILTER EVENTS

attendanceSearch.addEventListener("input", filterAttendance);

attendanceFilter.addEventListener("change", filterAttendance);


// INITIALIZE PAGE

displayAttendance(attendanceRecords);
updateAttendanceStats();
