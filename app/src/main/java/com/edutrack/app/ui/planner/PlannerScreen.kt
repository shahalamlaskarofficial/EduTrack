package com.edutrack.app.ui.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edutrack.app.notifications.StudyReminderWorker
import com.edutrack.app.ui.theme.EduBlue
import com.edutrack.app.ui.theme.SuccessGreen
import com.edutrack.app.ui.theme.WarningAmber
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun PlannerScreen(viewModel: PlannerViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showScheduleRevisionDialog by remember { mutableStateOf(false) }
    var preselectedTopicForRevision by remember { mutableStateOf<TopicOptionItem?>(null) }
    var showAddExamDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Segmented Section Bar: Planner | Revision | Countdowns
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PlannerSection.entries.forEach { sec ->
                val selected = state.section == sec
                val badge = when (sec) {
                    PlannerSection.REVISION -> if (state.revisionsDueToday.isNotEmpty()) " (${state.revisionsDueToday.size})" else ""
                    else -> ""
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { viewModel.selectSection(sec) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${sec.label}$badge",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        when (state.section) {
            PlannerSection.PLANNER -> StudyPlannerTab(
                state = state,
                onSelectDate = viewModel::selectDate,
                onShiftWeek = viewModel::shiftWeek,
                onToggleCalendar = viewModel::toggleCalendarMode,
                onTogglePastTasks = viewModel::toggleShowPastTasks,
                onAddTask = { showAddTaskDialog = true },
                onToggleTask = viewModel::toggleTaskCompleted,
                onDeleteTask = viewModel::deleteTask
            )

            PlannerSection.REVISION -> RevisionCentreTab(
                state = state,
                onScheduleNew = {
                    preselectedTopicForRevision = null
                    showScheduleRevisionDialog = true
                },
                onScheduleForTopic = { topicOpt ->
                    preselectedTopicForRevision = topicOpt
                    showScheduleRevisionDialog = true
                },
                onCompleteRevision = viewModel::completeRevision,
                onDeleteRevision = viewModel::deleteRevision
            )

            PlannerSection.EXAMS -> ExamCountdownTab(
                exams = state.examCountdowns,
                onAddExam = { showAddExamDialog = true },
                onDeleteExam = viewModel::deleteExamCountdown
            )
        }
    }

    if (showAddTaskDialog) {
        AddStudyTaskDialog(
            initialEpochDay = state.selectedDateEpochDay,
            topicOptions = state.allTopicOptions,
            onDismiss = { showAddTaskDialog = false },
            onConfirm = { title, notes, linkedTopicId, targetDay, isWeekly, reminderMinutes ->
                viewModel.addStudyTask(
                    title = title,
                    notes = notes,
                    linkedTopicId = linkedTopicId,
                    targetEpochDay = targetDay,
                    isWeeklyGoal = isWeekly,
                    reminderDelayMinutes = reminderMinutes,
                    onTaskInserted = { insertedId ->
                        if (reminderMinutes != null) {
                            StudyReminderWorker.scheduleTaskReminder(
                                context = context,
                                taskId = insertedId,
                                title = title,
                                delayMinutes = reminderMinutes
                            )
                        }
                    }
                )
                showAddTaskDialog = false
            }
        )
    }

    if (showScheduleRevisionDialog) {
        val candidateTopics = if (state.completedTopicsForRevision.isNotEmpty()) {
            state.completedTopicsForRevision
        } else {
            state.allTopicOptions
        }
        ScheduleRevisionDialog(
            topics = candidateTopics,
            preselected = preselectedTopicForRevision,
            hasCompletedTopics = state.completedTopicsForRevision.isNotEmpty(),
            onDismiss = { showScheduleRevisionDialog = false },
            onScheduleFullCycle = { topicId ->
                viewModel.scheduleDefaultSpacedRevisions(topicId)
                showScheduleRevisionDialog = false
            },
            onScheduleCustom = { topicId, days ->
                viewModel.scheduleCustomRevision(topicId, days)
                showScheduleRevisionDialog = false
            }
        )
    }

    if (showAddExamDialog) {
        AddExamCountdownDialog(
            onDismiss = { showAddExamDialog = false },
            onConfirm = { name, epochDay ->
                viewModel.addExamCountdown(name, epochDay)
                showAddExamDialog = false
            }
        )
    }
}

@Composable
private fun StudyPlannerTab(
    state: PlannerUiState,
    onSelectDate: (Long) -> Unit,
    onShiftWeek: (Long) -> Unit,
    onToggleCalendar: (Boolean) -> Unit,
    onTogglePastTasks: () -> Unit,
    onAddTask: () -> Unit,
    onToggleTask: (com.edutrack.app.data.local.StudyTaskEntity) -> Unit,
    onDeleteTask: (com.edutrack.app.data.local.StudyTaskEntity) -> Unit
) {
    val selectedDate = LocalDate.ofEpochDay(state.selectedDateEpochDay)
    val monthFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy") }
    val dayFmt = remember { DateTimeFormatter.ofPattern("dd MMM") }
    val startOfWeek = selectedDate.minusDays((selectedDate.dayOfWeek.value - 1).toLong())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.isCalendarMode,
                        onClick = { onToggleCalendar(true) },
                        label = { Text("Calendar", maxLines = 1, softWrap = false) },
                        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = !state.isCalendarMode,
                        onClick = { onToggleCalendar(false) },
                        label = { Text("List", maxLines = 1, softWrap = false) },
                        leadingIcon = { Icon(Icons.Rounded.ViewList, null, Modifier.size(16.dp)) }
                    )
                }
                Button(
                    onClick = onAddTask,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Task", maxLines = 1, softWrap = false)
                }
            }
        }

        if (state.isCalendarMode) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onShiftWeek(-7) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous Week")
                            }
                            Text(
                                text = selectedDate.format(monthFmt),
                                style = MaterialTheme.typography.titleMedium
                            )
                            IconButton(onClick = { onShiftWeek(7) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Week")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            (0..6).forEach { offset ->
                                val d = startOfWeek.plusDays(offset.toLong())
                                val epoch = d.toEpochDay()
                                val isSelected = epoch == state.selectedDateEpochDay
                                val isToday = epoch == LocalDate.now().toEpochDay()
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                else -> MaterialTheme.colorScheme.surface
                                            }
                                        )
                                        .clickable { onSelectDate(epoch) }
                                        .padding(horizontal = 8.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${d.dayOfMonth}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Missions for ${selectedDate.format(dayFmt)}",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (state.dailyTasksForSelectedDate.isEmpty()) {
                item {
                    SimpleEmptyCard("No study missions scheduled for ${selectedDate.format(dayFmt)}. Tap \"Add Task\" to plan your session.")
                }
            } else {
                items(state.dailyTasksForSelectedDate, key = { "day_${it.task.id}" }) { item ->
                    StudyTaskCard(
                        item = item,
                        showDate = false,
                        onToggle = { onToggleTask(item.task) },
                        onDelete = { onDeleteTask(item.task) }
                    )
                }
            }
        } else {
            item {
                Text("Upcoming Study Missions", style = MaterialTheme.typography.titleMedium)
            }
            if (state.allUpcomingTasks.isEmpty()) {
                item {
                    SimpleEmptyCard("No upcoming missions yet. Add a daily mission linked to any syllabus topic or create a custom task.")
                }
            } else {
                items(state.allUpcomingTasks, key = { "up_${it.task.id}" }) { item ->
                    StudyTaskCard(
                        item = item,
                        showDate = true,
                        onToggle = { onToggleTask(item.task) },
                        onDelete = { onDeleteTask(item.task) }
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("Weekly Goals (${state.weeklyGoals.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (state.weeklyGoals.isEmpty()) {
            item {
                SimpleEmptyCard("No weekly goals yet. Toggle \"Weekly Goal\" when adding a task to track big weekly targets.")
            }
        } else {
            items(state.weeklyGoals, key = { "wk_${it.task.id}" }) { item ->
                StudyTaskCard(
                    item = item,
                    showDate = true,
                    onToggle = { onToggleTask(item.task) },
                    onDelete = { onDeleteTask(item.task) }
                )
            }
        }

        if (state.pastTasks.isNotEmpty()) {
            item {
                TextButton(onClick = onTogglePastTasks) {
                    Icon(Icons.Rounded.History, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.showPastTasks) "Hide Previous Tasks (${state.pastTasks.size})" else "View Previous Tasks (${state.pastTasks.size})")
                }
            }
            if (state.showPastTasks) {
                items(state.pastTasks, key = { "past_${it.task.id}" }) { item ->
                    StudyTaskCard(
                        item = item,
                        showDate = true,
                        onToggle = { onToggleTask(item.task) },
                        onDelete = { onDeleteTask(item.task) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyTaskCard(
    item: TaskDisplayItem,
    showDate: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("dd MMM") }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (item.task.isCompleted) SuccessGreen.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = item.task.isCompleted, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.task.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (item.task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                if (item.linkedTopicLabel != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Link, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = item.linkedTopicLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (item.task.notes.isNotBlank()) {
                    Text(
                        text = item.task.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showDate || item.task.reminderTimeMillis != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showDate) {
                            Text(
                                text = LocalDate.ofEpochDay(item.task.targetEpochDay).format(dateFmt),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.task.reminderTimeMillis != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Alarm, null, Modifier.size(12.dp), tint = WarningAmber)
                                Spacer(Modifier.width(3.dp))
                                Text("Reminder set", style = MaterialTheme.typography.labelMedium, color = WarningAmber)
                            }
                        }
                    }
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete Task", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun RevisionCentreTab(
    state: PlannerUiState,
    onScheduleNew: () -> Unit,
    onScheduleForTopic: (TopicOptionItem) -> Unit,
    onCompleteRevision: (com.edutrack.app.data.local.RevisionScheduleEntity) -> Unit,
    onDeleteRevision: (com.edutrack.app.data.local.RevisionScheduleEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Spaced Repetition", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "1 • 3 • 7 • 14 • 30 day cycles. Revisions never alter syllabus status.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = onScheduleNew,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Schedule", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        item {
            Text("Revision Due Today (${state.revisionsDueToday.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (state.revisionsDueToday.isEmpty()) {
            item { SimpleEmptyCard("All caught up! No revisions due today.") }
        } else {
            items(state.revisionsDueToday, key = { "due_${it.revision.id}" }) { item ->
                RevisionCard(
                    item = item,
                    onComplete = { onCompleteRevision(item.revision) },
                    onDelete = { onDeleteRevision(item.revision) }
                )
            }
        }

        item {
            Text("Upcoming Revisions (${state.upcomingRevisions.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (state.upcomingRevisions.isEmpty()) {
            item { SimpleEmptyCard("No upcoming revisions scheduled. Tap \"Schedule\" to add a 1/3/7/14/30-day cycle for any completed topic.") }
        } else {
            items(state.upcomingRevisions, key = { "uprev_${it.revision.id}" }) { item ->
                RevisionCard(
                    item = item,
                    onComplete = { onCompleteRevision(item.revision) },
                    onDelete = { onDeleteRevision(item.revision) }
                )
            }
        }

        if (state.practiceRequiredTopics.isNotEmpty()) {
            item {
                Text("Needs Additional Practice (${state.practiceRequiredTopics.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(state.practiceRequiredTopics, key = { "prac_${it.topic.id}" }) { opt ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(opt.topic.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${opt.subjectName} • ${opt.chapterTitle}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { onScheduleForTopic(opt) }) {
                            Text("Schedule", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        if (state.completedRevisions.isNotEmpty()) {
            item {
                Text("Completed Revisions (${state.completedRevisions.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(state.completedRevisions.take(15), key = { "done_${it.revision.id}" }) { item ->
                RevisionCard(
                    item = item,
                    onComplete = null,
                    onDelete = { onDeleteRevision(item.revision) }
                )
            }
        }
    }
}

@Composable
private fun RevisionCard(
    item: RevisionDisplayItem,
    onComplete: (() -> Unit)?,
    onDelete: () -> Unit
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("dd MMM yyyy") }
    val statusText = when {
        item.revision.isCompleted -> "Completed • ${item.revision.intervalDays}d cycle"
        item.daysFromToday < 0 -> "Overdue by ${-item.daysFromToday}d"
        item.daysFromToday == 0L -> "Due Today • ${item.revision.intervalDays}d interval"
        else -> "In ${item.daysFromToday}d (${LocalDate.ofEpochDay(item.revision.dueEpochDay).format(dateFmt)})"
    }
    val badgeColor = when {
        item.revision.isCompleted -> SuccessGreen
        item.daysFromToday <= 0 -> WarningAmber
        else -> EduBlue
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.topicTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${item.subjectName} • ${item.chapterTitle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(statusText, style = MaterialTheme.typography.labelMedium, color = badgeColor)
            }
            if (onComplete != null) {
                IconButton(onClick = onComplete) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Complete Revision", tint = SuccessGreen)
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete Revision", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ExamCountdownTab(
    exams: List<ExamCountdownDisplay>,
    onAddExam: () -> Unit,
    onDeleteExam: (com.edutrack.app.data.local.ExamCountdownEntity) -> Unit
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("dd MMM yyyy") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
    ) {
        // Properly aligned header + crisp single-line Add Exam button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Exam Countdowns",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Track boards, entrances & mock tests",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = onAddExam,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Exam", maxLines = 1, softWrap = false)
                }
            }
        }

        if (exams.isEmpty()) {
            item {
                SimpleEmptyCard("No examination dates added yet. Tap \"Add Exam\" to track your board, mock test, or entrance exam countdown.")
            }
        } else {
            items(exams, key = { "ex_${it.entity.id}" }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.entity.examName, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = LocalDate.ofEpochDay(item.entity.examEpochDay).format(dateFmt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = if (item.daysRemaining >= 0) "${item.daysRemaining}" else "0",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (item.daysRemaining >= 0) "days left" else "passed",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteExam(item.entity) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete Exam", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { item.overallPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (item.overallPercent == 100) SuccessGreen else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Syllabus: ${item.overallPercent}%", style = MaterialTheme.typography.bodyMedium)
                            Text("${item.chaptersRemaining} chapters left", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${item.pendingRevisions} revisions", style = MaterialTheme.typography.bodyMedium, color = WarningAmber)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddStudyTaskDialog(
    initialEpochDay: Long,
    topicOptions: List<TopicOptionItem>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long?, Long, Boolean, Long?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var targetEpochDay by remember { mutableStateOf(initialEpochDay) }
    var isWeeklyGoal by remember { mutableStateOf(false) }
    var linkedTopic by remember { mutableStateOf<TopicOptionItem?>(null) }
    var topicSearch by remember { mutableStateOf("") }
    var showTopicPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var enableReminder by remember { mutableStateOf(false) }
    var reminderDelayMin by remember { mutableStateOf("60") }

    val dateFmt = remember { DateTimeFormatter.ofPattern("dd MMM yyyy") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Study Mission") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Mission Title") },
                    placeholder = { Text("e.g., Solve 30 NCERT Physics numericals") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Event, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Date: ${LocalDate.ofEpochDay(targetEpochDay).format(dateFmt)}")
                }
                OutlinedButton(
                    onClick = { showTopicPicker = !showTopicPicker },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Link, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = linkedTopic?.topic?.title ?: "Link Syllabus Topic (Optional)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (showTopicPicker) {
                    OutlinedTextField(
                        value = topicSearch,
                        onValueChange = { topicSearch = it },
                        placeholder = { Text("Filter topics...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val filtered = remember(topicSearch, topicOptions) {
                        if (topicSearch.isBlank()) topicOptions.take(5)
                        else topicOptions.filter {
                            it.topic.title.contains(topicSearch, ignoreCase = true) ||
                                it.chapterTitle.contains(topicSearch, ignoreCase = true)
                        }.take(5)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        filtered.forEach { opt ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        linkedTopic = opt
                                        if (title.isBlank()) title = "Study: ${opt.topic.title}"
                                        showTopicPicker = false
                                    }
                            ) {
                                Text(
                                    text = "${opt.subjectName} • ${opt.topic.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mark as Weekly Goal", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isWeeklyGoal, onCheckedChange = { isWeeklyGoal = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Local Reminder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enableReminder, onCheckedChange = { enableReminder = it })
                }
                if (enableReminder) {
                    OutlinedTextField(
                        value = reminderDelayMin,
                        onValueChange = { reminderDelayMin = it.filter(Char::isDigit) },
                        label = { Text("Remind after (minutes)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val delay = if (enableReminder) reminderDelayMin.toLongOrNull() ?: 60L else null
                    onConfirm(title, notes, linkedTopic?.topic?.id, targetEpochDay, isWeeklyGoal, delay)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        targetEpochDay = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                            .toEpochDay()
                    }
                    showDatePicker = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
private fun ScheduleRevisionDialog(
    topics: List<TopicOptionItem>,
    preselected: TopicOptionItem?,
    hasCompletedTopics: Boolean,
    onDismiss: () -> Unit,
    onScheduleFullCycle: (Long) -> Unit,
    onScheduleCustom: (Long, Int) -> Unit
) {
    var selectedTopic by remember { mutableStateOf(preselected ?: topics.firstOrNull()) }
    var search by remember { mutableStateOf("") }
    var customDays by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Revision") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!hasCompletedTopics) {
                    Text(
                        "Tip: Complete topics in Syllabus to filter completed topics here. Showing all syllabus topics.",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarningAmber
                    )
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search topic to revise...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val matches = remember(search, topics) {
                    if (search.isBlank()) topics.take(4)
                    else topics.filter {
                        it.topic.title.contains(search, ignoreCase = true) ||
                            it.chapterTitle.contains(search, ignoreCase = true)
                    }.take(4)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    matches.forEach { opt ->
                        val active = opt.topic.id == selectedTopic?.topic?.id
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedTopic = opt }
                        ) {
                            Text(
                                text = "${opt.subjectName} • ${opt.topic.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = customDays,
                    onValueChange = { customDays = it.filter(Char::isDigit) },
                    label = { Text("Custom Interval in Days (Optional)") },
                    placeholder = { Text("Leave blank for 1, 3, 7, 14, 30d cycle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedTopic != null,
                onClick = {
                    val tid = selectedTopic!!.topic.id
                    val custom = customDays.toIntOrNull()
                    if (custom != null && custom > 0) {
                        onScheduleCustom(tid, custom)
                    } else {
                        onScheduleFullCycle(tid)
                    }
                }
            ) {
                Text(if (customDays.toIntOrNull() != null) "Add Custom" else "Add 1-3-7-14-30d Cycle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddExamCountdownDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var examEpochDay by remember { mutableStateOf(LocalDate.now().plusDays(60).toEpochDay()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("dd MMM yyyy") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Exam Countdown") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Examination Name") },
                    placeholder = { Text("e.g., NEET UG 2027 or Half-Yearly Exam") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Exam Date: ${LocalDate.ofEpochDay(examEpochDay).format(dateFmt)}")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name, examEpochDay) }
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        examEpochDay = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                            .toEpochDay()
                    }
                    showDatePicker = false
                }) { Text("Set Date") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
private fun SimpleEmptyCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}
