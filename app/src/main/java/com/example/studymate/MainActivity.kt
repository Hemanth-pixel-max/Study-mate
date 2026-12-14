
package com.example.studymate

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.ContextCompat

import android.content.Intent
import java.util.Calendar
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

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

// Review notes and professor feedback for one coursework sprint
data class SprintNote(
    val sprint: String,
    val review: String = "",
    val feedback: String = ""
)

// Ideas the user can tap when adding a task
private val suggestedTasks = mapOf(
    "Planning and Requirements" to listOf(
        "Write the project requirements",
        "Plan the main screens",
        "Set up Trello and Git"
    ),
    "UI Design and Preparation" to listOf(
        "Design the app screens",
        "Choose colours and fonts",
        "Plan the navigation"
    ),
    "Development and Implementation" to listOf(
        "Build the main screens",
        "Add database storage",
        "Connect the features together"
    ),
    "Integration and Improvements" to listOf(
        "Fix bugs found in testing",
        "Improve the user interface",
        "Add extra features"
    ),
    "Testing and Evaluation" to listOf(
        "Test all screens",
        "Record screen demos",
        "Write the final documentation"
    )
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
    SQLiteOpenHelper(context, "StudyMateDatabase.db", null, 3) {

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

        db.execSQL(
            """
            CREATE TABLE sprint_notes (
                sprint TEXT PRIMARY KEY,
                review TEXT NOT NULL DEFAULT '',
                feedback TEXT NOT NULL DEFAULT ''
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
        if (oldVersion < 3) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS sprint_notes (" +
                        "sprint TEXT PRIMARY KEY, " +
                        "review TEXT NOT NULL DEFAULT '', " +
                        "feedback TEXT NOT NULL DEFAULT '')"
            )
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

    fun getAllNotes(): Map<String, SprintNote> {
        val notes = mutableMapOf<String, SprintNote>()

        val cursor = readableDatabase.rawQuery(
            "SELECT sprint, review, feedback FROM sprint_notes",
            null
        )

        cursor.use {
            while (it.moveToNext()) {
                notes[it.getString(0)] = SprintNote(
                    sprint = it.getString(0),
                    review = it.getString(1),
                    feedback = it.getString(2)
                )
            }
        }

        return notes
    }

    fun saveNote(note: SprintNote) {
        val values = ContentValues().apply {
            put("sprint", note.sprint)
            put("review", note.review)
            put("feedback", note.feedback)
        }

        writableDatabase.insertWithOnConflict(
            "sprint_notes",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }
}

// ============================================================
// MAIN ACTIVITY
// ============================================================

class MainActivity : FragmentActivity() {

    private lateinit var database: StudyMateDatabase

    // Fingerprint, face or the phone PIN / pattern are all accepted
    private val authenticators =
        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        database = StudyMateDatabase(this)

        val securityPrefs = getSharedPreferences("StudyMateSecurity", MODE_PRIVATE)

        setContent {
            var showSplash by rememberSaveable { mutableStateOf(true) }
            var lockEnabled by remember {
                mutableStateOf(securityPrefs.getBoolean("lock_enabled", false))
            }
            var unlocked by rememberSaveable { mutableStateOf(!lockEnabled) }

            LaunchedEffect(Unit) {
                delay(2500)
                showSplash = false
            }

            // Ask for the fingerprint / PIN once the splash screen is finished
            LaunchedEffect(showSplash) {
                if (!showSplash && !unlocked) {
                    askForUnlock { unlocked = true }
                }
            }

            if (showSplash) {
                StudyMateSplashScreen()
            } else if (!unlocked) {
                LockScreen(onUnlock = { askForUnlock { unlocked = true } })
            } else {
                StudyMateApp(
                    database = database,
                    lockEnabled = lockEnabled,
                    onLockChange = { wanted ->
                        if (!wanted) {
                            lockEnabled = false
                            securityPrefs.edit().putBoolean("lock_enabled", false).apply()
                        } else if (canUseLock()) {
                            lockEnabled = true
                            securityPrefs.edit().putBoolean("lock_enabled", true).apply()
                        } else {
                            android.widget.Toast.makeText(
                                this@MainActivity,
                                "Set up a screen lock on your phone first",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )
            }
        }
    }

    private fun canUseLock(): Boolean {
        val result = BiometricManager.from(this).canAuthenticate(authenticators)
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun askForUnlock(onSuccess: () -> Unit) {
        // If the phone no longer has a screen lock, do not lock the user out
        if (!canUseLock()) {
            onSuccess()
            return
        }

        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    onSuccess()
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock StudyMate")
            .setSubtitle("Confirm it is you to open your study tasks")
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(info)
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
fun StudyMateApp(
    database: StudyMateDatabase,
    lockEnabled: Boolean = false,
    onLockChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                showStudyTimePicker(context)
            }
        }
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var tasks by remember { mutableStateOf(database.getTasks()) }

    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<StudyTask?>(null) }
    var deletingTask by remember { mutableStateOf<StudyTask?>(null) }
    var openTaskId by rememberSaveable { mutableStateOf<Int?>(null) }
    var notes by remember { mutableStateOf(database.getAllNotes()) }
    var notesSprint by remember { mutableStateOf<String?>(null) }

    // Study tip from the web (the last tip is saved for offline use)
    var tip by remember { mutableStateOf(savedStudyTip(context)) }

    LaunchedEffect(Unit) {
        val freshTip = withContext(Dispatchers.IO) { fetchStudyTip(context) }
        if (freshTip != null) {
            tip = freshTip
        }
    }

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
        if (openTaskId == task.id) {
            openTaskId = null
        }
        refreshTasks()
    }

    fun saveNote(note: SprintNote) {
        database.saveNote(note)
        notes = database.getAllNotes()
    }

    // The phone back button closes the task details screen
    BackHandler(enabled = openTaskId != null) {
        openTaskId = null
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
                    .padding(padding),
                contentAlignment = Alignment.TopCenter
            ) {
              Box(modifier = Modifier.fillMaxHeight().widthIn(max = 700.dp)) {
                val openTask = tasks.find { it.id == openTaskId }

                if (openTask != null) {
                    TaskDetailScreen(
                        task = openTask,
                        note = notes[openTask.sprint],
                        onBack = { openTaskId = null },
                        onToggle = { toggleTask(openTask) },
                        onEdit = {
                            editingTask = openTask
                            showTaskDialog = true
                        },
                        onDelete = { deletingTask = openTask }
                    )
                } else when (selectedTab) {

                    0 -> HomeScreen(
                        tasks = tasks,
                        tip = tip,
                        lockEnabled = lockEnabled,
                        onLockChange = onLockChange,
                        onToggle = { toggleTask(it) },
                        onAdd = {
                            editingTask = null
                            showTaskDialog = true
                        },
                        onEdit = {
                            editingTask = it
                            showTaskDialog = true
                        },
                        onDelete = { deletingTask = it },
                        onOpen = { openTaskId = it.id }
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
                        onDelete = { deletingTask = it },
                        onOpen = { openTaskId = it.id }
                    )

                    2 -> CalendarScreen(
                        tasks = tasks,
                        notes = notes,
                        onEditNotes = { notesSprint = it },
                        onOpenTask = { openTaskId = it.id }
                    )

                    3 -> ProgressScreen(tasks = tasks)

                    else -> {}
                }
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

        notesSprint?.let { sprintName ->
            SprintNotesDialog(
                sprint = sprintName,
                existing = notes[sprintName],
                onDismiss = { notesSprint = null },
                onSave = {
                    saveNote(it)
                    notesSprint = null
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
    onDelete: (StudyTask) -> Unit,
    onOpen: (StudyTask) -> Unit = {},
    tip: String = "",
    lockEnabled: Boolean = false,
    onLockChange: (Boolean) -> Unit = {}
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Lavender),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "Study tip of the day",
                        color = Navy,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(tip, color = TextDark, fontSize = 13.sp)
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = White),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("App lock", color = Navy, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Ask for fingerprint or phone PIN when the app opens",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                    Switch(checked = lockEnabled, onCheckedChange = onLockChange)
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
                onDelete = { onDelete(task) },
                onOpen = { onOpen(task) }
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
    onDelete: (StudyTask) -> Unit,
    onOpen: (StudyTask) -> Unit = {}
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
                    onDelete = { onDelete(task) },
                    onOpen = { onOpen(task) }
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
    onDelete: () -> Unit,
    onOpen: () -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onOpen() },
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
fun CalendarScreen(
    tasks: List<StudyTask>,
    notes: Map<String, SprintNote> = emptyMap(),
    onEditNotes: (String) -> Unit = {},
    onOpenTask: (StudyTask) -> Unit = {}
) {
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
                        val sprintDone = sprintTasks.count { it.completed }
                        val sprintPercent =
                            if (sprintTasks.isEmpty()) 0
                            else sprintDone * 100 / sprintTasks.size

                        Text(
                            "$sprintDone of ${sprintTasks.size} tasks completed ($sprintPercent%)",
                            color = TextMuted
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { sprintPercent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = Green
                        )

                        val note = notes[sprint]
                        if (note != null && note.review.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Review: ${note.review}", color = TextDark, fontSize = 12.sp)
                        }
                        if (note != null && note.feedback.isNotBlank()) {
                            Text(
                                "Professor feedback: ${note.feedback}",
                                color = TextDark,
                                fontSize = 12.sp
                            )
                        }

                        TextButton(onClick = { onEditNotes(sprint) }) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Text(" Review notes & feedback")
                        }
                    }
                }
            }

            items(sprintTasks, key = { it.id }) { task ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenTask(task) },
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
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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

                if (existingTask == null) {
                    val ideas = suggestedTasks[selectedSprint] ?: emptyList()

                    if (ideas.isNotEmpty()) {
                        Text("Suggested tasks (tap to use)", color = Navy)

                        ideas.forEach { idea ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { title = idea },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Text(" $idea", fontSize = 13.sp)
                            }
                        }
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

// ============================================================
// TASK DETAILS SCREEN
// ============================================================

@Composable
fun TaskDetailScreen(
    task: StudyTask,
    note: SprintNote?,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("< Back")
        }

        Text("Task Details", fontSize = 26.sp, color = Navy)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = White),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    task.title,
                    color = TextDark,
                    style = MaterialTheme.typography.titleMedium
                )
                Text("Module: ${task.module}", color = TextMuted)
                Text("Sprint: ${task.sprint}", color = TextMuted)
                Text(
                    if (task.completed) "Status: Completed" else "Status: Not completed",
                    color = if (task.completed) Green else Navy
                )
                Text(
                    if (task.deadline.isBlank()) "Deadline: none" else "Deadline: ${task.deadline}",
                    color = TextMuted
                )
            }
        }

        if (note != null && (note.review.isNotBlank() || note.feedback.isNotBlank())) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Lavender),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Notes for this sprint", color = Navy, style = MaterialTheme.typography.titleSmall)
                    if (note.review.isNotBlank()) {
                        Text("Review: ${note.review}", color = TextDark, fontSize = 13.sp)
                    }
                    if (note.feedback.isNotBlank()) {
                        Text("Professor feedback: ${note.feedback}", color = TextDark, fontSize = 13.sp)
                    }
                }
            }
        }

        Button(onClick = onToggle, modifier = Modifier.fillMaxWidth()) {
            Text(if (task.completed) "Mark as not completed" else "Mark as completed")
        }

        OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
            Text("Edit task")
        }

        OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
            Text("Delete task", color = Color.Red)
        }
    }
}

// ============================================================
// SPRINT NOTES DIALOG (review notes + professor feedback)
// ============================================================

@Composable
fun SprintNotesDialog(
    sprint: String,
    existing: SprintNote?,
    onDismiss: () -> Unit,
    onSave: (SprintNote) -> Unit
) {
    var review by remember { mutableStateOf(existing?.review ?: "") }
    var feedback by remember { mutableStateOf(existing?.feedback ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(sprint) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = review,
                    onValueChange = { review = it },
                    label = { Text("Sprint review notes") }
                )
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { feedback = it },
                    label = { Text("Professor feedback") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(SprintNote(sprint, review.trim(), feedback.trim())) }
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

// ============================================================
// WEB SERVICE: study tip of the day
// Uses HTTPS only and sends no personal information.
// ============================================================

const val DEFAULT_TIP = "Plan your week and take one small step today."

fun savedStudyTip(context: Context): String {
    val prefs = context.getSharedPreferences("StudyMateTips", Context.MODE_PRIVATE)
    return prefs.getString("saved_tip", DEFAULT_TIP) ?: DEFAULT_TIP
}

// Call this on a background thread. Returns null if there is no internet.
fun fetchStudyTip(context: Context): String? {
    return try {
        val url = java.net.URL("https://dummyjson.com/quotes/random")
        val connection = url.openConnection() as java.net.HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 5000
        connection.readTimeout = 5000

        val text = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()

        val json = org.json.JSONObject(text)
        val tip = "\"" + json.getString("quote") + "\" - " + json.getString("author")

        // Save it so the tip is still there when offline
        context.getSharedPreferences("StudyMateTips", Context.MODE_PRIVATE)
            .edit()
            .putString("saved_tip", tip)
            .apply()

        tip
    } catch (e: Exception) {
        null
    }
}

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("StudyMate is locked", fontSize = 22.sp, color = Navy)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onUnlock) {
                Text("Unlock")
            }
        }
    }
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