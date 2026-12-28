
let profileForm = document.getElementById("profileForm");

let profileName = document.getElementById("profileName");
let profileEmail = document.getElementById("profileEmail");

let leaveNotifications = document.getElementById("leaveNotifications");
let attendanceNotifications = document.getElementById("attendanceNotifications");
let employeeNotifications = document.getElementById("employeeNotifications");

let savePreferencesBtn = document.getElementById("savePreferencesBtn");

let newPassword = document.getElementById("newPassword");
let confirmPassword = document.getElementById("confirmPassword");
let changePasswordBtn = document.getElementById("changePasswordBtn");


// SAVE PROFILE INFORMATION

profileForm.addEventListener("submit", function(event) {
    event.preventDefault();

    let name = profileName.value.trim();
    let email = profileEmail.value.trim();

    if (name === "" || email === "") {
        alert("Please fill all required fields.");
        return;
    }

    alert("Profile information updated successfully!");
});


// SAVE NOTIFICATION PREFERENCES

savePreferencesBtn.addEventListener("click", function() {

    let leaveStatus = leaveNotifications.checked;
    let attendanceStatus = attendanceNotifications.checked;
    let employeeStatus = employeeNotifications.checked;

    console.log("Leave Notifications:", leaveStatus);
    console.log("Attendance Notifications:", attendanceStatus);
    console.log("Employee Notifications:", employeeStatus);

    alert("Notification preferences saved successfully!");
});


// CHANGE PASSWORD

changePasswordBtn.addEventListener("click", function() {

    let password = newPassword.value;
    let confirm = confirmPassword.value;

    if (password === "" || confirm === "") {
        alert("Please enter both password fields.");
        return;
    }

    if (password.length < 8) {
        alert("Password must contain at least 8 characters.");
        return;
    }

    if (password !== confirm) {
        alert("Passwords do not match!");
        return;
    }

    alert("Password validation successful. Connect a backend to securely update your password.");

    newPassword.value = "";
    confirmPassword.value = "";
});
