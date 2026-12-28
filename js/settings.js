
// SETTINGS PAGE

let settingsForm = document.getElementById("settingsForm");

let defaultSettings = {
    fullName: "Manager",
    email: "manager@corehr.com",
    phone: "",
    employeeId: "MGR001",
    department: "Management",
    designation: "Department Manager",
    language: "English",
    emailNotifications: true,
    leaveAlerts: true
};

// Load saved settings
function loadSettings() {
    let savedSettings = localStorage.getItem("managerSettings");

    let settings = defaultSettings;

    if (savedSettings !== null) {
        settings = JSON.parse(savedSettings);
    }

    document.getElementById("fullName").value = settings.fullName;
    document.getElementById("email").value = settings.email;
    document.getElementById("phone").value = settings.phone;
    document.getElementById("employeeId").value = settings.employeeId;
    document.getElementById("department").value = settings.department;
    document.getElementById("designation").value = settings.designation;
    document.getElementById("language").value = settings.language;

    document.getElementById("emailNotifications").checked =
        settings.emailNotifications;

    document.getElementById("leaveAlerts").checked =
        settings.leaveAlerts;
}

// Save settings
settingsForm.addEventListener("submit", function(event) {
    event.preventDefault();

    let settings = {
        fullName: document.getElementById("fullName").value,
        email: document.getElementById("email").value,
        phone: document.getElementById("phone").value,
        employeeId: document.getElementById("employeeId").value,
        department: document.getElementById("department").value,
        designation: document.getElementById("designation").value,
        language: document.getElementById("language").value,
        emailNotifications: document.getElementById("emailNotifications").checked,
        leaveAlerts: document.getElementById("leaveAlerts").checked
    };

    localStorage.setItem("managerSettings", JSON.stringify(settings));

    document.getElementById("settingsMessage").textContent =
        "Settings saved successfully!";
});

// Reset settings
settingsForm.addEventListener("reset", function() {
    localStorage.removeItem("managerSettings");

    setTimeout(function() {
        loadSettings();

        document.getElementById("settingsMessage").textContent =
            "Settings reset successfully!";
    }, 0);
});

// Initialize
loadSettings();
