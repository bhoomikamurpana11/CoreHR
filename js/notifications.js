
let notifications = [
    {
        id: 1,
        title: "New Leave Request",
        message: "Aarav Shah has submitted a Casual Leave request.",
        category: "Leave",
        date: "2026-12-28",
        read: false
    },
    {
        id: 2,
        title: "Leave Approved",
        message: "Neha Kapoor's Sick Leave request was approved.",
        category: "Leave",
        date: "2026-12-27",
        read: false
    },
    {
        id: 3,
        title: "Team Meeting",
        message: "A team meeting is scheduled for January 12.",
        category: "Team",
        date: "2026-12-26",
        read: true
    },
    {
        id: 4,
        title: "System Update",
        message: "CoreHR workspace has been updated successfully.",
        category: "System",
        date: "2026-12-25",
        read: true
    }
];

function displayNotifications() {
    let list = document.getElementById("notificationList");
    let noNotifications = document.getElementById("noNotifications");

    let statusFilter = document.getElementById("notificationFilter").value;
    let categoryFilter = document.getElementById("categoryFilter").value;

    let filtered = notifications.filter(function(item) {
        let matchesStatus =
            statusFilter === "All" ||
            (statusFilter === "Read" && item.read) ||
            (statusFilter === "Unread" && !item.read);

        let matchesCategory =
            categoryFilter === "All" ||
            item.category === categoryFilter;

        return matchesStatus && matchesCategory;
    });

    list.innerHTML = "";

    if (filtered.length === 0) {
        noNotifications.style.display = "block";
        return;
    }

    noNotifications.style.display = "none";

    filtered.forEach(function(item) {
        let notification = document.createElement("div");

        notification.className = "notification-item";

        if (!item.read) {
            notification.classList.add("unread");
        }

        notification.innerHTML = `
            <div class="notification-content">
                <h4>${item.title}</h4>
                <p>${item.message}</p>
                <small>${item.category} | ${item.date}</small>
            </div>

            <div class="notification-actions">
                ${!item.read ?
                    `<button class="read-btn" data-id="${item.id}">
                        Mark Read
                    </button>` : ""}
                <button class="delete-btn" data-id="${item.id}">
                    Delete
                </button>
            </div>
        `;

        list.appendChild(notification);
    });
}

function updateNotificationStatistics() {
    document.getElementById("totalNotifications").textContent =
        notifications.length;

    document.getElementById("unreadNotifications").textContent =
        notifications.filter(function(item) {
            return !item.read;
        }).length;

    document.getElementById("readNotifications").textContent =
        notifications.filter(function(item) {
            return item.read;
        }).length;
}

document.getElementById("notificationFilter")
    .addEventListener("change", displayNotifications);

document.getElementById("categoryFilter")
    .addEventListener("change", displayNotifications);

document.getElementById("markAllRead").addEventListener("click", function() {
    notifications.forEach(function(item) {
        item.read = true;
    });

    displayNotifications();
    updateNotificationStatistics();
});

document.getElementById("notificationList").addEventListener("click", function(event) {
    let id = Number(event.target.getAttribute("data-id"));

    if (!id) {
        return;
    }

    if (event.target.classList.contains("read-btn")) {
        let item = notifications.find(function(notification) {
            return notification.id === id;
        });

        if (item) {
            item.read = true;
        }
    }

    if (event.target.classList.contains("delete-btn")) {
        notifications = notifications.filter(function(item) {
            return item.id !== id;
        });
    }

    displayNotifications();
    updateNotificationStatistics();
});

displayNotifications();
updateNotificationStatistics();
