
let loginForm = document.getElementById("loginForm");

let email = document.getElementById("email");
let password = document.getElementById("password");

let message = document.getElementById("message");

let toggle = document.getElementById("toggle");
let forgot = document.getElementById("forgot");

let demoButtons = document.querySelectorAll(".demo button");


// PASSWORD VISIBILITY

toggle.addEventListener("click", function() {

    if (password.type === "password") {
        password.type = "text";
    } else {
        password.type = "password";
    }

});


// DEMO ACCOUNT BUTTONS

demoButtons.forEach(function(button) {

    button.addEventListener("click", function() {

        email.value = button.getAttribute("data-email");
        password.value = "Demo@123";

        message.textContent = "";
    });

});


// FORGOT PASSWORD

forgot.addEventListener("click", function(event) {

    event.preventDefault();

    message.textContent = "Please contact your administrator to reset your password.";
});


// LOGIN VALIDATION AND REDIRECTION

loginForm.addEventListener("submit", function(event) {

    event.preventDefault();

    let enteredEmail = email.value.trim().toLowerCase();
    let enteredPassword = password.value;

    if (
        enteredEmail === "aarav@corehr.demo" &&
        enteredPassword === "Demo@123"
    ) {

        window.location.href = "Employee/dashboard.html";

    }

    else if (
        enteredEmail === "rahul@corehr.demo" &&
        enteredPassword === "Demo@123"
    ) {

        window.location.href = "manager/dashboard.html";

    }

    else if (
        enteredEmail === "priya@corehr.demo" &&
        enteredPassword === "Demo@123"
    ) {

        window.location.href = "HR/dashboard.html";

    }

    else {

        message.textContent = "Invalid email or password!";
        message.style.color = "red";

    }

});
