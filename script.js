
const accounts = {
    employee: {
        name: "Aarav Shah",
        email: "aarav@nexta.example",
        password: "aarav123",
        role: "Employee"
    },

    manager: {
        name: "Rahul Mehta",
        email: "rahul@nexta.example",
        password: "rahul123",
        role: "Manager"
    },

    hr: {
        name: "Priya Sharma",
        email: "priya@nexta.example",
        password: "priya123",
        role: "HR"
    }
};

// Fill demo account details
document.querySelectorAll(".demo-card").forEach(card => {
    card.addEventListener("click", () => {
        const role = card.dataset.role;
        const account = accounts[role];

        document.getElementById("email").value = account.email;
        document.getElementById("password").value = account.password;
    });
});

// Show / Hide password
const togglePassword = document.getElementById("togglePassword");
const passwordInput = document.getElementById("password");

togglePassword.addEventListener("click", () => {
    const isHidden = passwordInput.type === "password";

    passwordInput.type = isHidden ? "text" : "password";
    togglePassword.textContent = isHidden ? "◎" : "◉";
    togglePassword.setAttribute(
        "aria-label",
        isHidden ? "Hide password" : "Show password"
    );
});

// Login validation
document.getElementById("loginForm").addEventListener("submit", event => {
    event.preventDefault();

    const email = document.getElementById("email").value.trim();
    const password = passwordInput.value;

    const account = Object.values(accounts).find(user =>
        user.email === email && user.password === password
    );

    if (account) {
        alert(`Welcome ${account.name}!\nRole: ${account.role}`);
    } else {
        alert("Invalid email or password. Please try again.");
    }
});

// Forgot password demo
document.getElementById("forgotPassword").addEventListener("click", event => {
    event.preventDefault();
    alert("Please contact your HR administrator to reset your password.");
});
