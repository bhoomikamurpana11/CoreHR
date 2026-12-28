
let currentDate = new Date();

function displayCalendar() {
    let year = currentDate.getFullYear();
    let month = currentDate.getMonth();

    let firstDay = new Date(year, month, 1).getDay();
    let totalDays = new Date(year, month + 1, 0).getDate();

    let monthName = currentDate.toLocaleString("default", {
        month: "long"
    });

    document.getElementById("calendarMonth").textContent =
        monthName + " " + year;

    let calendarDates = document.getElementById("calendarDates");
    calendarDates.innerHTML = "";

    for (let i = 0; i < firstDay; i++) {
        let empty = document.createElement("div");
        empty.className = "calendar-date empty";
        calendarDates.appendChild(empty);
    }

    let today = new Date();

    for (let day = 1; day <= totalDays; day++) {
        let date = year + "-" +
            String(month + 1).padStart(2, "0") + "-" +
            String(day).padStart(2, "0");

        let dateBox = document.createElement("div");
        dateBox.className = "calendar-date";

        if (
            day === today.getDate() &&
            month === today.getMonth() &&
            year === today.getFullYear()
        ) {
            dateBox.classList.add("today");
        }

        dateBox.innerHTML = `<span class="date-number">${day}</span>`;

        let events = calendarEvents.filter(function(event) {
            return event.date === date;
        });

        events.forEach(function(event) {
            let eventElement = document.createElement("span");

            eventElement.className =
                "calendar-event " + event.type;

            eventElement.textContent = event.title;

            dateBox.appendChild(eventElement);
        });

        calendarDates.appendChild(dateBox);
    }
}

function displayUpcomingActivities() {
    let container = document.getElementById("upcomingActivities");
    let emptyMessage = document.getElementById("noActivities");

    let searchValue = document.getElementById("calendarSearch")
        .value.toLowerCase();

    let today = new Date();
    today.setHours(0, 0, 0, 0);

    let upcoming = calendarEvents.filter(function(event) {
        let eventDate = new Date(event.date + "T00:00:00");

        let matchesSearch =
            event.employee.toLowerCase().includes(searchValue) ||
            event.title.toLowerCase().includes(searchValue);

        return eventDate >= today && matchesSearch;
    });

    upcoming.sort(function(a, b) {
        return new Date(a.date) - new Date(b.date);
    });

    container.innerHTML = "";

    if (upcoming.length === 0) {
        emptyMessage.style.display = "block";
        return;
    }

    emptyMessage.style.display = "none";

    upcoming.forEach(function(event) {
        let item = document.createElement("div");
        item.className = "activity-item";

        item.innerHTML = `
            <div>
                <h4>${event.title}</h4>
                <p>${event.employee} • ${event.type}</p>
            </div>
            <span class="activity-date">${event.date}</span>
        `;

        container.appendChild(item);
    });
}

function updateCalendarStatistics() {
    let today = new Date();
    today.setHours(0, 0, 0, 0);

    let todayString =
        today.getFullYear() + "-" +
        String(today.getMonth() + 1).padStart(2, "0") + "-" +
        String(today.getDate()).padStart(2, "0");

    let todayLeaves = calendarEvents.filter(function(event) {
        return event.date === todayString &&
            event.type === "leave" &&
            event.status === "Approved";
    });

    let upcomingLeaves = calendarEvents.filter(function(event) {
        return new Date(event.date + "T00:00:00") > today &&
            event.type === "leave" &&
            event.status === "Approved";
    });

    document.getElementById("todayLeaves").textContent =
        todayLeaves.length;

    document.getElementById("upcomingLeaves").textContent =
        upcomingLeaves.length;

    document.getElementById("totalEvents").textContent =
        calendarEvents.length;
}

document.getElementById("prevMonth").addEventListener("click", function() {
    currentDate.setMonth(currentDate.getMonth() - 1);
    displayCalendar();
});

document.getElementById("nextMonth").addEventListener("click", function() {
    currentDate.setMonth(currentDate.getMonth() + 1);
    displayCalendar();
});

document.getElementById("todayButton").addEventListener("click", function() {
    currentDate = new Date();
    displayCalendar();
});

document.getElementById("calendarSearch").addEventListener("input", function() {
    displayUpcomingActivities();
});

displayCalendar();
displayUpcomingActivities();
updateCalendarStatistics();
