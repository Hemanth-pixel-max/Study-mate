
package com.example.studymate

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

import android.content.Intent
import java.util.Calendar
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.delay

import androidx.compose.ui.text.font.FontWeight


import androidx.compose.material3.Text
import androidx.compose.ui.tooling.preview.Preview

// ============================================================
// STUDYMATE - SPRINT 4
// SQLite database, task deadlines and WorkManager reminders
// ============================================================

private val Navy = Color(0xFF172C55)
private val Lavender = Color(0xFFE8DFFF)
private val Background = Color(0xFFF5F7FC)
private val Green = Color(0xFF55A987)
private val TextDark = Color(0xFF25334A)
private val TextMuted = Color(0xFF7B8798)
private val White = Color.White

// ============================================================
// DATA MODEL
// ============================================================

data class StudyTask(
    val id: Int = 0,
    val title: String,
    val module: String,
    val sprint: String,
    val completed: Boolean = false,
    val deadline: String = ""
)

private val modules = listOf(
    "Mobile App Development",
    "Artificial Intelligence",
    "Big Data"
)

private val sprints = listOf(
    "Planning and Requirements",
    "UI Design and Preparation",
    "Development and Implementation",
    "Integration and Improvements",
    "Testing and Evaluation"
)

// ============================================================
// SQLITE DATABASE
// ============================================================

class StudyMateDatabase(context: Context) :
    SQLiteOpenHelper(context, "StudyMateDatabase.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE tasks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                module TEXT NOT NULL,
                sprint TEXT NOT NULL,
                completed INTEGER NOT NULL DEFAULT 0,
                deadline TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN deadline TEXT NOT NULL DEFAULT ''")
        }
    }

    fun getTasks(): List<StudyTask> {
        val tasks = mutableListOf<StudyTask>()

        val cursor = readableDatabase.rawQuery(
            "SELECT id, title, module, sprint, completed, deadline FROM tasks ORDER BY id DESC",
            null
        )

        cursor.use {
            while (it.moveToNext()) {
                tasks.add(
                    StudyTask(
                        id = it.getInt(0),
                        title = it.getString(1),
                        module = it.getString(2),
                        sprint = it.getString(3),
                        completed = it.getInt(4) == 1,
                        deadline = it.getString(5) ?: ""
                    )
                )
            }
        }

        return tasks
    }

    fun addTask(task: StudyTask) {
        val values = ContentValues().apply {
            put("title", task.title)
            put("module", task.module)
            put("sprint", task.sprint)
            put("completed", if (task.completed) 1 else 0)
            put("deadline", task.deadline)
        }

        writableDatabase.insert("tasks", null, values)
    }

    fun updateTask(task: StudyTask) {
        val values = ContentValues().apply {
            put("title", task.title)
            put("module", task.module)
            put("sprint", task.sprint)
            put("completed", if (task.completed) 1 else 0)
            put("deadline", task.deadline)
        }

        writableDatabase.update(
            "tasks",
            values,
            "id = ?",
            arrayOf(task.id.toString())
        )
    }

    fun deleteTask(taskId: Int) {
        writableDatabase.delete(
            "tasks",
            "id = ?",
            arrayOf(taskId.toString())
        )
    }
}

// ============================================================
// MAIN ACTIVITY
// ============================================================

class MainActivity : ComponentActivity() {

    private lateinit var database: StudyMateDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        database = StudyMateDatabase(this)

        setContent {
            var showSplash by remember { mutableStateOf(true) }

            LaunchedEffect(Unit) {
                delay(5000)
                showSplash = false
            }

            if (showSplash) {
                StudyMateSplashScreen()
            } else {
                StudyMateApp(database)
            }
        }
    }

    override fun onDestroy() {
        database.close()
        super.onDestroy()
    }
}

// ============================================================
// APP
// ============================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyMateApp(database: StudyMateDatabase) {
    val context = LocalContext.current

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                showStudyTimePicker(context)
            }
        }
    var selectedTab by remember { mutableStateOf(0) }
    var tasks by remember { mutableStateOf(database.getTasks()) }

    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<StudyTask?>(null) }
    var deletingTask by remember { mutableStateOf<StudyTask?>(null) }

    fun refreshTasks() {
        tasks = database.getTasks()
    }

    fun saveTask(task: StudyTask) {
        if (task.id == 0) {
            database.addTask(task)
        } else {
            database.updateTask(task)
        }
        refreshTasks()
    }

    fun toggleTask(task: StudyTask) {
        database.updateTask(task.copy(completed = !task.completed))
        refreshTasks()
    }

    fun deleteTask(task: StudyTask) {
        database.deleteTask(task.id)
        refreshTasks()
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Navy,
            secondary = Lavender,
            background = Background,
            surface = White
        )
    ) {
        Scaffold(
            containerColor = Background,

            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= 33) {
                            if (ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                            ) {
                                showStudyTimePicker(context)
                            } else {
                                notificationPermissionLauncher.launch(
                                    Manifest.permission.POST_NOTIFICATIONS
                                )
                            }
                        } else {
                            showStudyTimePicker(context)
                        }
                    },
                    containerColor = Navy,
                    contentColor = White
                ) {
                    Icon(
                        Icons.Default.Notifications,
                        contentDescription = "Set study reminder"
                    )
                }
            },
            bottomBar = {
                NavigationBar(containerColor = White) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, null) },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Book, null) },
                        label = { Text("Modules") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.CalendarToday, null) },
                        label = { Text("Calendar") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.BarChart, null) },
                        label = { Text("Progress") }
                    )
                }
            }
        ) { padding ->

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when (selectedTab) {

                    0 -> HomeScreen(
                        tasks = tasks,
                        onToggle = { toggleTask(it) },
                        onAdd = {
                            editingTask = null
                            showTaskDialog = true
                        },
                        onEdit = {
                            editingTask = it
                            showTaskDialog = true
                        },
                        onDelete = { deletingTask = it }
                    )

                    1 -> ModulesScreen(
                        tasks = tasks,
                        onToggle = { toggleTask(it) },
                        onAdd = {
                            editingTask = null
                            showTaskDialog = true
                        },
                        onEdit = {
                            editingTask = it
                            showTaskDialog = true
                        },
                        onDelete = { deletingTask = it }
                    )

                    2 -> CalendarScreen(tasks = tasks)

                    3 -> ProgressScreen(tasks = tasks)
                }
            }
        }

        if (showTaskDialog) {
            TaskDialog(
                existingTask = editingTask,
                onDismiss = { showTaskDialog = false },
                onSave = {
                    saveTask(it)
                    showTaskDialog = false
                }
            )
        }

        deletingTask?.let { task ->
            AlertDialog(
                onDismissRequest = { deletingTask = null },
                title = { Text("Delete task?") },
                text = { Text("Are you sure you want to delete '${task.title}'?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            deleteTask(task)
                            deletingTask = null
                        }
                    ) {
                        Text("Delete", color = Color.Red)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletingTask = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

// ============================================================
// HOME SCREEN
// ============================================================

@Composable
fun HomeScreen(
    tasks: List<StudyTask>,
    onToggle: (StudyTask) -> Unit,
    onAdd: () -> Unit,
    onEdit: (StudyTask) -> Unit,
    onDelete: (StudyTask) -> Unit
) {
    val completed = tasks.count { it.completed }
    val pending = tasks.count { !it.completed }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "StudyMate",
                fontSize = 28.sp,
                color = Navy,
                style = MaterialTheme.typography.headlineMedium
            )
            Text("Your personal study planner", color = TextMuted)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Navy),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Welcome back!", color = White, fontSize = 20.sp)
                    Text(
                        "Stay organised and keep moving towards your goals.",
                        color = White
                    )
                    Text("$completed tasks completed", color = White)

                    LinearProgressIndicator(
                        progress = {
                            if (tasks.isEmpty()) 0f
                            else completed.toFloat() / tasks.size
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = Green,
                        trackColor = Color.LightGray
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryCard("Total Tasks", tasks.size.toString(), Modifier.weight(1f))
                SummaryCard("Completed", completed.toString(), Modifier.weight(1f))
                SummaryCard("Pending", pending.toString(), Modifier.weight(1f))
            }
        }

        item {
            Text("My Modules", style = MaterialTheme.typography.titleMedium, color = Navy)
        }

        items(modules) { module ->
            val moduleTasks = tasks.filter { it.module == module }
            val moduleCompleted = moduleTasks.count { it.completed }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = White),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(module, color = Navy, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "$moduleCompleted of ${moduleTasks.size} tasks completed",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                    LinearProgressIndicator(
                        progress = {
                            if (moduleTasks.isEmpty()) 0f
                            else moduleCompleted.toFloat() / moduleTasks.size
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = Green
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("My Tasks", style = MaterialTheme.typography.titleMedium, color = Navy)
                Button(onClick = onAdd) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(" Add Task")
                }
            }
        }

        if (tasks.isEmpty()) {
            item {
                Text("No tasks yet. Tap Add Task to get started.", color = TextMuted)
            }
        }

        items(tasks, key = { it.id }) { task ->
            TaskCard(
                task = task,
                onToggle = { onToggle(task) },
                onEdit = { onEdit(task) },
                onDelete = { onDelete(task) }
            )
        }
    }
}

// ============================================================
// MODULES SCREEN
// ============================================================

@Composable
fun ModulesScreen(
    tasks: List<StudyTask>,
    onToggle: (StudyTask) -> Unit,
    onAdd: () -> Unit,
    onEdit: (StudyTask) -> Unit,
    onDelete: (StudyTask) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("My Modules", fontSize = 26.sp, color = Navy)
        }

        modules.forEach { module ->
            val moduleTasks = tasks.filter { it.module == module }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = White),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(module, color = Navy, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${moduleTasks.count { it.completed }} of ${moduleTasks.size} completed",
                            color = TextMuted
                        )
                    }
                }
            }

            items(moduleTasks, key = { it.id }) { task ->
                TaskCard(
                    task = task,
                    onToggle = { onToggle(task) },
                    onEdit = { onEdit(task) },
                    onDelete = { onDelete(task) }
                )
            }
        }

        item {
            Button(
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(" Add Task")
            }
        }
    }
}

// ============================================================
// TASK CARD
// ============================================================

@Composable
fun TaskCard(
    task: StudyTask,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = task.completed,
                    onCheckedChange = { onToggle() }
                )

                Column(Modifier.weight(1f)) {
                    Text(
                        task.title,
                        color = TextDark,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(task.module, color = TextMuted, fontSize = 12.sp)
                    Text("Sprint: ${task.sprint}", color = TextMuted, fontSize = 11.sp)
                    if (task.deadline.isNotBlank()) {
                        val overdue = !task.completed &&
                                task.deadline < java.time.LocalDate.now().toString()
                        Text(
                            if (overdue) "Overdue: ${task.deadline}" else "Due: ${task.deadline}",
                            color = if (overdue) Color.Red else TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Text(" Edit")
                }

                TextButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = Color.Red
                    )
                    Text(" Delete", color = Color.Red)
                }
            }
        }
    }
}

// ============================================================
// CALENDAR SCREEN
// ============================================================

@Composable
fun CalendarScreen(tasks: List<StudyTask>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Study Calendar", fontSize = 26.sp, color = Navy)
            Text("Tasks organised by coursework sprint", color = TextMuted)
        }

        sprints.forEach { sprint ->
            val sprintTasks = tasks.filter { it.sprint == sprint }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Lavender),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(sprint, color = Navy, style = MaterialTheme.typography.titleSmall)
                        Text("${sprintTasks.size} tasks", color = TextMuted)
                    }
                }
            }

            items(sprintTasks, key = { it.id }) { task ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (task.completed) Icons.Default.CheckCircle
                            else Icons.Default.Schedule,
                            contentDescription = null,
                            tint = if (task.completed) Green else Navy
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(task.title, color = TextDark)
                            Text(task.module, color = TextMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
// PROGRESS SCREEN
// ============================================================

@Composable
fun ProgressScreen(tasks: List<StudyTask>) {
    val completed = tasks.count { it.completed }
    val progress = if (tasks.isEmpty()) 0f else completed.toFloat() / tasks.size

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("My Progress", fontSize = 26.sp, color = Navy)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Navy),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Overall Completion", color = White)
                    Text(
                        "${(progress * 100).toInt()}%",
                        color = White,
                        fontSize = 36.sp
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = Green,
                        trackColor = Color.LightGray
                    )
                    Text("$completed of ${tasks.size} tasks completed", color = White)
                }
            }
        }

        item {
            SummaryCard("Total Tasks", tasks.size.toString(), Modifier.fillMaxWidth())
        }

        item {
            SummaryCard("Completed Tasks", completed.toString(), Modifier.fillMaxWidth())
        }

        item {
            SummaryCard(
                "Remaining Tasks",
                (tasks.size - completed).toString(),
                Modifier.fillMaxWidth()
            )
        }

        item {
            Text("Progress by Module", color = Navy, style = MaterialTheme.typography.titleMedium)
        }

        modules.forEach { module ->
            item {
                val moduleTasks = tasks.filter { it.module == module }
                val moduleCompleted = moduleTasks.count { it.completed }
                val moduleProgress = if (moduleTasks.isEmpty()) 0f
                else moduleCompleted.toFloat() / moduleTasks.size

                Card(
                    colors = CardDefaults.cardColors(containerColor = White),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(module, color = Navy)
                        Text(
                            "$moduleCompleted / ${moduleTasks.size} completed",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                        LinearProgressIndicator(
                            progress = { moduleProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = Green
                        )
                    }
                }
            }
        }
    }
}

// ============================================================
// SUMMARY CARD
// ============================================================

@Composable
fun SummaryCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = TextMuted, fontSize = 12.sp)
            Text(value, color = Navy, fontSize = 24.sp)
        }
    }
}

// ============================================================
// ADD / EDIT TASK DIALOG
// ============================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDialog(
    existingTask: StudyTask?,
    onDismiss: () -> Unit,
    onSave: (StudyTask) -> Unit
) {
    var title by remember { mutableStateOf(existingTask?.title ?: "") }
    var selectedModule by remember {
        mutableStateOf(existingTask?.module ?: modules.first())
    }
    var selectedSprint by remember {
        mutableStateOf(existingTask?.sprint ?: sprints.first())
    }
    var deadline by remember { mutableStateOf(existingTask?.deadline ?: "") }
    val dialogContext = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existingTask == null) "Add Study Task" else "Edit Study Task")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task name") },
                    singleLine = true
                )

                Text("Module", color = Navy)

                modules.forEach { module ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { selectedModule = module },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedModule == module,
                            onClick = { selectedModule = module }
                        )
                        Text(module, fontSize = 13.sp)
                    }
                }

                Text("Sprint", color = Navy)

                sprints.forEach { sprint ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { selectedSprint = sprint },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedSprint == sprint,
                            onClick = { selectedSprint = sprint }
                        )
                        Text(sprint, fontSize = 12.sp)
                    }
                }

                Text("Deadline (optional)", color = Navy)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            val today = Calendar.getInstance()
                            DatePickerDialog(
                                dialogContext,
                                { _, year, month, day ->
                                    deadline = String.format(
                                        java.util.Locale.US,
                                        "%04d-%02d-%02d",
                                        year,
                                        month + 1,
                                        day
                                    )
                                },
                                today.get(Calendar.YEAR),
                                today.get(Calendar.MONTH),
                                today.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }
                    ) {
                        Text(if (deadline.isBlank()) "Pick date" else deadline)
                    }

                    if (deadline.isNotBlank()) {
                        TextButton(onClick = { deadline = "" }) {
                            Text("Clear")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            StudyTask(
                                id = existingTask?.id ?: 0,
                                title = title.trim(),
                                module = selectedModule,
                                sprint = selectedSprint,
                                completed = existingTask?.completed ?: false,
                                deadline = deadline
                            )
                        )
                    }
                },
                enabled = title.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
fun showStudyTimePicker(context: Context) {
    val calendar = Calendar.getInstance()

    TimePickerDialog(
        context,
        { _, hour, minute ->
            scheduleStudyReminder(context, hour, minute)

            android.widget.Toast.makeText(
                context,
                "Study reminder scheduled!",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        },
        calendar.get(Calendar.HOUR_OF_DAY),
        calendar.get(Calendar.MINUTE),
        false
    ).show()
}

fun scheduleStudyReminder(
    context: Context,
    hour: Int,
    minute: Int
) {
    context.getSharedPreferences("StudyMateReminder", Context.MODE_PRIVATE)
        .edit()
        .putInt("reminder_hour", hour)
        .putInt("reminder_minute", minute)
        .apply()

    // Work out how long until the next chosen time
    val now = java.time.LocalDateTime.now()
    var first = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
    if (!first.isAfter(now)) {
        first = first.plusDays(1)
    }
    val delayMillis = java.time.Duration.between(now, first).toMillis()

    // One daily job; scheduling again replaces the old time (no duplicates)
    val request = PeriodicWorkRequestBuilder<StudyReminderWorker>(
        1,
        java.util.concurrent.TimeUnit.DAYS
    )
        .setInitialDelay(delayMillis, java.util.concurrent.TimeUnit.MILLISECONDS)
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "study_reminder",
        ExistingPeriodicWorkPolicy.UPDATE,
        request
    )
}

@Composable
fun StudyMateSplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .background(
                        Lavender,
                        RoundedCornerShape(32.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("📚", fontSize = 52.sp)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "StudyMate",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Navy
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Your personal study planner",
                fontSize = 16.sp,
                color = TextMuted
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Stay organised. Keep progressing.",
                fontSize = 14.sp,
                color = Navy
            )
        }
    }
}
@Preview(showBackground = true, name = "Home Preview")
@Composable
fun HomeScreenPreview() {
    MaterialTheme {
        HomeScreen(
            tasks = listOf(
                StudyTask(
                    id = 1,
                    title = "Complete Kotlin Assignment",
                    module = "Mobile App Development",
                    sprint = "Development and Implementation"
                ),
                StudyTask(
                    id = 2,
                    title = "Study AI Concepts",
                    module = "Artificial Intelligence",
                    sprint = "Planning and Requirements",
                    completed = true
                )
            ),
            onToggle = {},
            onAdd = {},
            onEdit = {},
            onDelete = {}
        )
    }
}

@Preview(showBackground = true, name = "Modules Preview")
@Composable
fun ModulesScreenPreview() {
    MaterialTheme {
        ModulesScreen(
            tasks = emptyList(),
            onToggle = {},
            onAdd = {},
            onEdit = {},
            onDelete = {}
        )
    }
}

@Preview(showBackground = true, name = "Calendar Preview")
@Composable
fun CalendarScreenPreview() {
    MaterialTheme {
        CalendarScreen(
            tasks = emptyList()
        )
    }
}

@Preview(showBackground = true, name = "Progress Preview")
@Composable
fun ProgressScreenPreview() {
    MaterialTheme {
        ProgressScreen(
            tasks = listOf(
                StudyTask(
                    id = 1,
                    title = "Complete Kotlin Assignment",
                    module = "Mobile App Development",
                    sprint = "Development and Implementation",
                    completed = true
                ),
                StudyTask(
                    id = 2,
                    title = "Study AI Concepts",
                    module = "Artificial Intelligence",
                    sprint = "Planning and Requirements",
                    completed = false
                )
            ))
    }
}

@Preview(showBackground = true, name = "Splash Preview")
@Composable
fun StudyMateSplashPreview() {
    StudyMateSplashScreen()
}