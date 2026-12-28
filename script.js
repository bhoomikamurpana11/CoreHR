const password = document.getElementById("password");
const email = document.getElementById("email");
const message = document.getElementById("message");

// Show / Hide Password

document.getElementById("toggle").onclick = function() {

  password.type =
    password.type === "password" ? "text" : "password";

};

// Demo Account Selection

document.querySelectorAll(".demo button").forEach(button => {

  button.onclick = function() {

    email.value = this.dataset.email;
    password.value = "Demo@123";

    message.textContent = "Demo details filled!";

  };

});

// Forgot Password

document.getElementById("forgot").onclick = function(event) {

  event.preventDefault();

  message.textContent =
    "Connect your password reset functionality here.";

};

// Login Form

document.getElementById("loginForm").onsubmit = function(event) {

  event.preventDefault();

  message.textContent =
    "Login UI ready! Connect your backend authentication API.";

};