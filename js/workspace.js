
function displayTasks(taskArray) {
    let taskList = document.getElementById("taskList");
    let noTasks = document.getElementById("noTasks");

    taskList.innerHTML = "";

    if (taskArray.length === 0) {
        noTasks.style.display = "block";
        return;
    }

    noTasks.style.display = "none";

    taskArray.forEach(function(task) {
        let item = document.createElement("div");

        item.className = "task-item";

        if (task.status === "Completed") {
            item.classList.add("completed");
        }

        item.innerHTML = `
            <div>
                <h4>${task.title}</h4>
                <p>Due date: ${task.dueDate} | ${task.status}</p>
            </div>

            <div class="task-actions">
                ${task.status === "Pending" ?
                    `<button class="complete-task" data-id="${task.id}">
                        Complete
                    </button>` : ""}
                <button class="delete-task" data-id="${task.id}">
                    Delete
                </button>
            </div>
        `;

        taskList.appendChild(item);
    });
}

function updateTaskStatistics() {
    document.getElementById("totalTasks").textContent = tasks.length;

    document.getElementById("pendingTasks").textContent =
        tasks.filter(function(task) {
            return task.status === "Pending";
        }).length;

    document.getElementById("completedTasks").textContent =
        tasks.filter(function(task) {
            return task.status === "Completed";
        }).length;
}

function filterTasks() {
    let filterValue = document.getElementById("taskFilter").value;

    let filteredTasks = tasks;

    if (filterValue !== "All") {
        filteredTasks = tasks.filter(function(task) {
            return task.status === filterValue;
        });
    }

    displayTasks(filteredTasks);
}

document.getElementById("taskForm").addEventListener("submit", function(event) {
    event.preventDefault();

    let title = document.getElementById("taskInput").value.trim();
    let dueDate = document.getElementById("taskDate").value;

    if (title === "" || dueDate === "") {
        alert("Please enter task details.");
        return;
    }

    let newTask = {
        id: nextTaskId,
        title: title,
        dueDate: dueDate,
        status: "Pending"
    };

    tasks.push(newTask);
    nextTaskId++;

    document.getElementById("taskForm").reset();

    filterTasks();
    updateTaskStatistics();
});

document.getElementById("taskFilter").addEventListener("change", filterTasks);

document.getElementById("taskList").addEventListener("click", function(event) {
    let taskId = Number(event.target.getAttribute("data-id"));

    if (!taskId) {
        return;
    }

    if (event.target.classList.contains("complete-task")) {
        let task = tasks.find(function(item) {
            return item.id === taskId;
        });

        if (task) {
            task.status = "Completed";
        }
    }

    if (event.target.classList.contains("delete-task")) {
        tasks = tasks.filter(function(item) {
            return item.id !== taskId;
        });
    }

    filterTasks();
    updateTaskStatistics();
});

displayTasks(tasks);
updateTaskStatistics();
