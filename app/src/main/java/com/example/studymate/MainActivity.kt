package com.example.studymate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// ---------------- COLORS ----------------

private val Navy = Color(0xFF273469)
private val Lavender = Color(0xFFECEBFF)
private val PaleBlue = Color(0xFFEAF3FF)
private val Background = Color(0xFFF7F8FC)
private val TextDark = Color(0xFF20243A)
private val Green = Color(0xFF269B72)
private val Orange = Color(0xFFD58A32)

// ---------------- DATA ----------------

data class Module(
    val name: String,
    val shortName: String,
    val day: String,
    val colour: Color
)

data class StudyTask(
    val id: Int,
    val title: String,
    val completed: Boolean = false
)

private val modules = listOf(
    Module("Mobile App Development", "MAD", "Monday", Navy),
    Module("Artificial Intelligence", "AI", "Tuesday", Color(0xFF7952A5)),
    Module("Big Data", "BD", "Thursday", Color(0xFF237A65))
)

private val sprintNames = listOf(
    "Planning and Requirements",
    "UI Design and Preparation",
    "Development and Implementation",
    "Integration and Improvements",
    "Testing and Evaluation"
)

private fun sprintKey(module: Module, sprint: Int) =
    "${module.shortName}-$sprint"

// ---------------- MAIN ACTIVITY ----------------

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                StudyMateApp()
            }
        }
    }
}

// ---------------- APP ----------------

@Composable
fun StudyMateApp() {

    var currentTab by remember { mutableStateOf("Home") }
    var selectedModule by remember { mutableStateOf<Module?>(null) }
    var selectedSprint by remember { mutableIntStateOf(1) }

    val taskLists = remember {
        mutableStateMapOf<String, MutableList<StudyTask>>().apply {
            modules.forEach { module ->
                for (sprint in 1..5) {
                    put(
                        sprintKey(module, sprint),
                        mutableStateListOf(
                            StudyTask(1, "Define sprint objectives"),
                            StudyTask(2, "Complete planned activities"),
                            StudyTask(3, "Test and review the work"),
                            StudyTask(4, "Prepare progress update")
                        )
                    )
                }
            }
        }
    }

    var nextTaskId by remember { mutableIntStateOf(5) }
    var showAddTask by remember { mutableStateOf(false) }
    var newTaskName by remember { mutableStateOf("") }

    val allTasks = taskLists.values.flatten()
    val completedTasks = allTasks.count { it.completed }
    val totalTasks = allTasks.size

    val progress = if (totalTasks == 0) 0f
    else completedTasks.toFloat() / totalTasks

    val selectedKey = selectedModule?.let {
        sprintKey(it, selectedSprint)
    }

    Scaffold(
        containerColor = Background,
        bottomBar = {
            NavigationBar(
                containerColor = Color.White
            ) {
                listOf("Home", "Modules", "Calendar", "Progress")
                    .forEach { tab ->

                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = {
                                currentTab = tab
                                selectedModule = null
                            },
                            icon = {
                                Text(
                                    when (tab) {
                                        "Home" -> "⌂"
                                        "Modules" -> "▤"
                                        "Calendar" -> "▦"
                                        else -> "◔"
                                    },
                                    fontSize = 22.sp
                                )
                            },
                            label = {
                                Text(tab, fontSize = 11.sp)
                            }
                        )
                    }
            }
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {

            when (currentTab) {

                "Home" -> HomeScreen(
                    completed = completedTasks,
                    total = totalTasks,
                    progress = progress,
                    onModules = {
                        currentTab = "Modules"
                    }
                )

                "Modules" -> {

                    if (selectedModule == null) {

                        ModulesScreen(
                            taskLists = taskLists,
                            onSelect = {
                                selectedModule = it
                                selectedSprint = 1
                            }
                        )

                    } else {

                        val module = selectedModule!!
                        val currentTasks = taskLists[selectedKey]
                            ?: mutableListOf()

                        SprintScreen(
                            module = module,
                            selectedSprint = selectedSprint,
                            tasks = currentTasks,

                            onBack = {
                                selectedModule = null
                            },

                            onSelectSprint = {
                                selectedSprint = it
                            },

                            onAddTask = {
                                showAddTask = true
                            },

                            onToggleTask = { task ->

                                val index = currentTasks.indexOfFirst {
                                    it.id == task.id
                                }

                                if (index >= 0) {
                                    currentTasks[index] =
                                        task.copy(
                                            completed = !task.completed
                                        )
                                }
                            }
                        )
                    }
                }

                "Calendar" -> CalendarScreen()

                "Progress" -> ProgressScreen(
                    completed = completedTasks,
                    total = totalTasks,
                    progress = progress,
                    taskLists = taskLists
                )
            }
        }
    }

    // ADD TASK DIALOG

    if (showAddTask && selectedModule != null) {

        AlertDialog(
            onDismissRequest = {
                showAddTask = false
                newTaskName = ""
            },

            title = {
                Text("Add a new task")
            },

            text = {
                OutlinedTextField(
                    value = newTaskName,
                    onValueChange = {
                        newTaskName = it
                    },
                    label = {
                        Text("Task name")
                    },
                    singleLine = true
                )
            },

            confirmButton = {
                TextButton(
                    onClick = {

                        val title = newTaskName.trim()

                        if (title.isNotEmpty() && selectedKey != null) {

                            taskLists[selectedKey]?.add(
                                StudyTask(
                                    nextTaskId++,
                                    title
                                )
                            )
                        }

                        newTaskName = ""
                        showAddTask = false
                    }
                ) {
                    Text("Add")
                }
            },

            dismissButton = {
                TextButton(
                    onClick = {
                        showAddTask = false
                        newTaskName = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ---------------- TITLE ----------------

@Composable
fun ScreenTitle(
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier.padding(bottom = 20.dp)
    ) {
        Text(
            title,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Navy
        )

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            subtitle,
            fontSize = 13.sp,
            color = Color.Gray
        )
    }
}

// ---------------- DASHBOARD ----------------

@Composable
fun HomeScreen(
    completed: Int,
    total: Int,
    progress: Float,
    onModules: () -> Unit
) {

    val today = LocalDate.now()
    val semesterStart = LocalDate.of(2026, 10, 15)
    val deadline = LocalDate.of(2027, 1, 12)

    val week = if (today.isBefore(semesterStart)) {
        0
    } else {
        (ChronoUnit.DAYS.between(
            semesterStart,
            today
        ) / 7).toInt() + 1
    }

    val daysLeft = ChronoUnit.DAYS.between(today, deadline)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {

        ScreenTitle(
            "StudyMate",
            "Your semester. Your sprints. Your success."
        )

        // SEMESTER CARD

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = Navy
            )
        ) {
            Column(
                modifier = Modifier.padding(22.dp)
            ) {

                Text(
                    "MASTER'S – SEMESTER 2",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    if (week == 0) "Semester not started"
                    else "Academic Week $week",
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text(
                    today.toString(),
                    color = Color.White.copy(alpha = 0.8f)
                )

                Text(
                    "Semester started: 15 October 2026",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // PROGRESS CARD

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = Lavender
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {

                Text(
                    "Your Semester Progress",
                    color = Navy,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    "$completed of $total tasks completed",
                    color = Navy
                )

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp),
                    color = Navy,
                    trackColor = Color.White
                )

                Text(
                    "${(progress * 100).toInt()}% completed",
                    color = Navy,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // TASKS

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = PaleBlue
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                Text(
                    if (completed == total && total > 0)
                        "Great work!"
                    else
                        "Tasks waiting for you",
                    fontWeight = FontWeight.Bold,
                    color = Navy
                )

                Text(
                    if (completed == total && total > 0)
                        "You have completed all your current tasks."
                    else
                        "You have ${total - completed} unfinished tasks. Keep making progress.",
                    color = TextDark
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            "Your Modules",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TextDark
        )

        Spacer(modifier = Modifier.height(10.dp))

        modules.forEach { module ->

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clickable { onModules() },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {

                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                module.colour.copy(alpha = 0.12f),
                                RoundedCornerShape(13.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            module.shortName,
                            fontWeight = FontWeight.Bold,
                            color = module.colour
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            module.name,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )

                        Text(
                            "${module.day} – Class and lab",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )

                        Text(
                            "5 coursework sprints",
                            fontSize = 12.sp,
                            color = Navy
                        )
                    }

                    Text(
                        "›",
                        fontSize = 26.sp,
                        color = Navy
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // DEADLINE CARD

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = PaleBlue
            ),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {

                Text(
                    "MAD Submission Deadline",
                    fontWeight = FontWeight.Bold,
                    color = Navy
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    "12 January 2027 – 4:00 PM",
                    color = TextDark
                )

                Text(
                    when {
                        daysLeft > 0 -> "$daysLeft days remaining"
                        daysLeft == 0L -> "Submission date is today"
                        else -> "Submission date has passed"
                    },
                    fontWeight = FontWeight.Bold,
                    color = Orange
                )
            }
        }

        Spacer(modifier = Modifier.height(15.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Lavender
            ),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    "Professor Progress Updates",
                    fontWeight = FontWeight.Bold,
                    color = Navy
                )

                Text(
                    "Prepare your progress for your module's lab during Weeks 7–12.",
                    color = TextDark,
                    fontSize = 13.sp
                )
            }
        }
    }
}

// ---------------- MODULES ----------------

@Composable
fun ModulesScreen(
    taskLists: Map<String, List<StudyTask>>,
    onSelect: (Module) -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {

        ScreenTitle(
            "My Modules",
            "Select a module to view its five coursework sprints."
        )

        modules.forEach { module ->

            val moduleTasks = (1..5).flatMap { sprint ->
                taskLists[sprintKey(module, sprint)]
                    ?: emptyList()
            }

            val moduleCompleted = moduleTasks.count {
                it.completed
            }

            val moduleProgress = if (moduleTasks.isEmpty()) 0f
            else moduleCompleted.toFloat() / moduleTasks.size

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 15.dp)
                    .clickable {
                        onSelect(module)
                    },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {

                Column(
                    modifier = Modifier.padding(18.dp)
                ) {

                    Text(
                        module.shortName,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = module.colour
                    )

                    Text(
                        module.name,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )

                    Text(
                        "${module.day} class and lab",
                        color = Color.Gray,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "$moduleCompleted of ${moduleTasks.size} tasks completed",
                        color = Navy,
                        fontSize = 13.sp
                    )

                    LinearProgressIndicator(
                        progress = moduleProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp),
                        color = module.colour,
                        trackColor = Lavender
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "COURSEWORK SPRINTS",
                        color = Navy,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..5).forEach { sprint ->

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        module.colour.copy(alpha = 0.12f),
                                        RoundedCornerShape(9.dp)
                                    )
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "S$sprint",
                                    color = module.colour,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        "Tap to manage sprints →",
                        color = Navy,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

// ---------------- SPRINT CHECKLIST ----------------

@Composable
fun SprintScreen(
    module: Module,
    selectedSprint: Int,
    tasks: List<StudyTask>,
    onBack: () -> Unit,
    onSelectSprint: (Int) -> Unit,
    onAddTask: () -> Unit,
    onToggleTask: (StudyTask) -> Unit
) {

    val completed = tasks.count { it.completed }

    val progress = if (tasks.isEmpty()) 0f
    else completed.toFloat() / tasks.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {

        Text(
            "‹ Back to Modules",
            color = Navy,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable {
                onBack()
            }
        )

        Spacer(modifier = Modifier.height(15.dp))

        ScreenTitle(
            module.name,
            "Manage your coursework sprints."
        )

        Text(
            "SELECT SPRINT",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = Color.Gray
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (1..5).forEach { number ->

                Button(
                    onClick = {
                        onSelectSprint(number)
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(5.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedSprint == number)
                            Navy else Lavender,
                        contentColor = if (selectedSprint == number)
                            Color.White else Navy
                    )
                ) {
                    Text("S$number")
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // SPRINT CARD

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = Lavender
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {

                Text(
                    "Sprint $selectedSprint",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Navy
                )

                Text(
                    sprintNames[selectedSprint - 1],
                    color = TextDark
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "$completed of ${tasks.size} tasks completed",
                    color = Navy
                )

                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = Navy,
                    trackColor = Color.White
                )

                Text(
                    "${(progress * 100).toInt()}% complete",
                    color = Navy,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // CHECKLIST

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                "Sprint Checklist",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )

            TextButton(
                onClick = onAddTask
            ) {
                Text("+ Add Task")
            }
        }

        tasks.forEach { task ->

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 9.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Checkbox(
                        checked = task.completed,
                        onCheckedChange = {
                            onToggleTask(task)
                        }
                    )

                    Text(
                        task.title,
                        color = if (task.completed)
                            Color.Gray else TextDark,
                        modifier = Modifier.weight(1f),
                        fontSize = 14.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(15.dp))

        if (tasks.isNotEmpty() && completed == tasks.size) {

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFE3F5EC)
                )
            ) {
                Text(
                    "All checklist tasks completed!",
                    color = Green,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(15.dp)
                )
            }

        } else {

            Text(
                "Keep going! Complete your remaining tasks.",
                color = Navy,
                fontSize = 13.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            "Sprint Review",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextDark
        )

        Text(
            "Review your completed work and prepare your progress update.",
            fontSize = 13.sp,
            color = Color.Gray
        )
    }
}

// ---------------- CALENDAR ----------------

@Composable
fun CalendarScreen() {

    val schedule = listOf(
        "Monday" to "Mobile App Development – Class and lab",
        "Tuesday" to "Artificial Intelligence – Class and lab",
        "Wednesday" to "Available for study",
        "Thursday" to "Big Data – Class and lab",
        "Friday" to "Available for study",
        "Saturday" to "Part-time work",
        "Sunday" to "Part-time work"
    )

    val today = LocalDate.now()
    val start = LocalDate.of(2026, 10, 15)

    val week = if (today.isBefore(start)) 0
    else (ChronoUnit.DAYS.between(start, today) / 7).toInt() + 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {

        ScreenTitle(
            "Academic Calendar",
            "Your Semester 2 weekly schedule."
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Navy
            ),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {

                Text(
                    "SEMESTER 2",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )

                Text(
                    if (week == 0) "Semester not started"
                    else "Academic Week $week",
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "Started 15 October 2026",
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }

        Spacer(modifier = Modifier.height(15.dp))

        Text(
            "Weekly Schedule",
            fontWeight = FontWeight.Bold,
            fontSize = 19.sp,
            color = TextDark
        )

        Spacer(modifier = Modifier.height(10.dp))

        schedule.forEach { (day, activity) ->

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 9.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(15.dp)
                ) {

                    Text(
                        day,
                        fontWeight = FontWeight.Bold,
                        color = Navy
                    )

                    Text(
                        activity,
                        color = TextDark,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // HOLIDAYS

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Lavender
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(17.dp)
            ) {

                Text(
                    "December Holidays",
                    fontWeight = FontWeight.Bold,
                    color = Navy
                )

                Text(
                    "21 December 2026 – 3 January 2027",
                    color = TextDark
                )

                Text(
                    "Normal class and lab reminders are paused during this period.",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        }

        Spacer(modifier = Modifier.height(15.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = PaleBlue
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(17.dp)
            ) {

                Text(
                    "Professor Progress Updates",
                    fontWeight = FontWeight.Bold,
                    color = Navy
                )

                Text(
                    "Weeks 7–12: prepare your progress for your normal subject lab day.",
                    color = TextDark
                )
            }
        }
    }
}

// ---------------- PROGRESS ----------------

@Composable
fun ProgressScreen(
    completed: Int,
    total: Int,
    progress: Float,
    taskLists: Map<String, List<StudyTask>>
) {

    val pending = total - completed

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {

        ScreenTitle(
            "My Progress",
            "Track your Semester 2 academic activity."
        )

        // OVERALL PROGRESS

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Lavender
            ),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Text(
                    "${(progress * 100).toInt()}%",
                    fontSize = 42.sp,
                    color = Navy,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "Overall checklist completion",
                    color = TextDark
                )

                Spacer(modifier = Modifier.height(14.dp))

                LinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp),
                    color = Navy,
                    trackColor = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // STATISTICS

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            StatisticCard(
                "Completed",
                completed.toString(),
                Green,
                Modifier.weight(1f)
            )

            StatisticCard(
                "Pending",
                pending.toString(),
                Orange,
                Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(25.dp))

        Text(
            "Module Progress",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = TextDark
        )

        Spacer(modifier = Modifier.height(10.dp))

        // INDIVIDUAL MODULE PROGRESS

        modules.forEach { module ->

            val moduleTasks = (1..5).flatMap { sprint ->
                taskLists[sprintKey(module, sprint)]
                    ?: emptyList()
            }

            val moduleCompleted = moduleTasks.count {
                it.completed
            }

            val moduleProgress = if (moduleTasks.isEmpty()) 0f
            else moduleCompleted.toFloat() / moduleTasks.size

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                shape = RoundedCornerShape(15.dp)
            ) {
                Column(
                    modifier = Modifier.padding(15.dp)
                ) {

                    Text(
                        module.shortName,
                        fontWeight = FontWeight.Bold,
                        color = module.colour,
                        fontSize = 18.sp
                    )

                    Text(
                        "$moduleCompleted of ${moduleTasks.size} tasks completed",
                        fontSize = 13.sp,
                        color = TextDark
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    LinearProgressIndicator(
                        progress = moduleProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp),
                        color = module.colour,
                        trackColor = Lavender
                    )

                    Text(
                        "${(moduleProgress * 100).toInt()}%",
                        fontSize = 12.sp,
                        color = module.colour,
                        modifier = Modifier.padding(top = 5.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(15.dp))

        Text(
            "Your Academic Goals",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = TextDark
        )

        Spacer(modifier = Modifier.height(10.dp))

        listOf(
            "Complete five MAD sprints",
            "Complete five AI sprints",
            "Complete five Big Data sprints",
            "Prepare weekly lab progress updates",
            "Submit MAD assignment by 12 January 2027"
        ).forEach { goal ->

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 9.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Text(
                    "•  $goal",
                    modifier = Modifier.padding(15.dp),
                    color = TextDark
                )
            }
        }
    }
}

// ---------------- STATISTIC CARD ----------------

@Composable
fun StatisticCard(
    title: String,
    number: String,
    colour: Color,
    modifier: Modifier = Modifier
) {

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = colour.copy(alpha = 0.12f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Text(
                number,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                color = colour
            )

            Text(
                title,
                fontSize = 13.sp,
                color = TextDark
            )
        }
    }
}