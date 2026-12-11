package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AcademicEvent
import com.example.data.model.AcademicEventType
import com.example.data.model.RequestStatus
import com.example.data.model.TimetableSlot
import com.example.domain.AttendanceCalculator
import com.example.ui.components.AcademicEventCard
import com.example.ui.components.AttendanceBarChart
import com.example.ui.components.ChartBarItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.NotificationCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.TimetableSlotCard
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.TealSecondary
import com.example.ui.viewmodel.CollegeData
import com.example.ui.viewmodel.CollegeViewModel
import com.example.util.ReportExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPortalScreen(
    adminUsername: String,
    data: CollegeData,
    viewModel: CollegeViewModel,
    onLogoutPortal: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val pendingLeaves = data.leaveRequests.count { it.status == RequestStatus.PENDING.name }
    val pendingCorr = data.corrections.count { it.status == RequestStatus.PENDING.name }
    val pendingTotal = pendingLeaves + pendingCorr

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Admin Portal", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${data.settings?.collegeName ?: "SmartAttend"} • $adminUsername",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                actions = {
                    IconButton(
                        onClick = onLogoutPortal,
                        modifier = Modifier.testTag("admin_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Switch portal")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                    label = { Text("Overview") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Groups, contentDescription = null) },
                    label = { Text("Students") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Business, contentDescription = null) },
                    label = { Text("Faculty") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.FactCheck, contentDescription = null) },
                    label = { Text(if (pendingTotal > 0) "Approvals ($pendingTotal)" else "Approvals") }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                    label = { Text("Ops & Logs") }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            when (selectedTab) {
                0 -> AdminOverviewTab(data, viewModel)
                1 -> AdminStudentsTab(data, viewModel)
                2 -> AdminAcademicsAndStaffTab(data, viewModel)
                3 -> AdminApprovalsAndSessionsTab(data, viewModel)
                4 -> AdminScheduleAndAuditTab(data, viewModel)
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    val context = LocalContext.current
    val validRecords = remember(data.attendance, data.sessions, data.calendar) {
        AttendanceCalculator.filterValidRecords(data.attendance, data.sessions, data.calendar)
    }
    val minPct = (data.settings?.minAttendancePercent ?: 75L).toInt()
    val overall = remember(validRecords, minPct) {
        AttendanceCalculator.computeSummary(validRecords, minPct)
    }
    val deptStats = remember(data.departments, data.students, validRecords) {
        AttendanceCalculator.computeDepartmentStats(data.departments, data.students, validRecords)
    }

    var showPolicyDialog by remember { mutableStateOf(false) }

    val studentPctMap = remember(data.students, validRecords, minPct) {
        data.students.associate { stu ->
            val recs = validRecords.filter { it.studentRoll == stu.rollNumber }
            stu.rollNumber to AttendanceCalculator.computeSummary(recs, minPct).percentage
        }
    }
    val shortageCount = studentPctMap.values.count { it < minPct }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiMetricCard(
                    title = "Total Students",
                    value = data.students.size.toString(),
                    subtitle = "${data.students.count { it.active }} active enrolled",
                    icon = Icons.Default.Groups,
                    accentColor = CobaltPrimary,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Staff & Depts",
                    value = "${data.staff.size} / ${data.departments.size}",
                    subtitle = "${data.subjects.size} subjects mapped",
                    icon = Icons.Default.Badge,
                    accentColor = TealSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiMetricCard(
                    title = "Overall Attendance",
                    value = "${String.format("%.1f", overall.percentage)}%",
                    subtitle = "${overall.presentClasses}/${overall.conductedClasses} present",
                    icon = Icons.Default.Assessment,
                    accentColor = if (overall.percentage >= minPct) EmeraldPresent else CrimsonAbsent,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Shortage Alerts",
                    value = shortageCount.toString(),
                    subtitle = "Below $minPct% threshold",
                    icon = Icons.Default.NotificationsActive,
                    accentColor = if (shortageCount == 0) EmeraldPresent else AmberTertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Department-Wise Attendance", style = MaterialTheme.typography.titleMedium)
                            Text("Dashed line indicates $minPct% minimum requirement", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    AttendanceBarChart(
                        items = deptStats.map {
                            ChartBarItem(
                                label = it.department.code,
                                percentage = it.percentage,
                                subtitle = "${it.studentCount} students"
                            )
                        },
                        minThreshold = minPct
                    )
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Institution Controls & Reports", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { showPolicyDialog = true },
                            modifier = Modifier.weight(1f).testTag("admin_policy_btn")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Policy ($minPct%)")
                        }
                        OutlinedButton(
                            onClick = { viewModel.dispatchShortageAlerts(data.students, studentPctMap, minPct) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Notify Shortage")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportCsvAndShare(
                                    context,
                                    "college_attendance",
                                    validRecords,
                                    "${data.settings?.collegeName ?: "SmartAttend"} College Attendance Report"
                                ).onSuccess { viewModel.showMessage("CSV exported: ${it.name}") }
                                    .onFailure { viewModel.showMessage("Export error: ${it.localizedMessage}") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Excel CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportPdfAndShare(
                                    context = context,
                                    fileNamePrefix = "college_attendance",
                                    collegeName = data.settings?.collegeName ?: "SmartAttend",
                                    reportTitle = "College-Wide Attendance Report",
                                    subtitle = "Academic Year ${data.settings?.academicYear ?: "2025-2026"} • Min Threshold: $minPct%",
                                    summaryLines = listOf(
                                        "Total Students: ${data.students.size} | Staff: ${data.staff.size} | Departments: ${data.departments.size}",
                                        "Overall Attendance: ${String.format("%.1f", overall.percentage)}% (${overall.presentClasses}/${overall.conductedClasses})",
                                        "Students Below Threshold: $shortageCount"
                                    ),
                                    records = validRecords
                                ).onSuccess { viewModel.showMessage("PDF exported: ${it.name}") }
                                    .onFailure { viewModel.showMessage("Export error: ${it.localizedMessage}") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF Report")
                        }
                    }
                }
            }
        }

        item { Text("Recent Activity", style = MaterialTheme.typography.titleMedium) }
        items(data.auditLogs.take(5), key = { it.id.ifBlank { "${it.action}_${it.details.hashCode()}" } }) { log ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(log.action, style = MaterialTheme.typography.labelMedium, color = CobaltPrimary)
                        StatusBadge(log.actorRole)
                    }
                    Text(log.details, style = MaterialTheme.typography.bodyMedium)
                    Text("By ${log.actorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showPolicyDialog) {
        var collegeName by remember { mutableStateOf(data.settings?.collegeName ?: "Apex Institute of Engineering & Technology") }
        var academicYear by remember { mutableStateOf(data.settings?.academicYear ?: "2025-2026") }
        var minSlider by remember { mutableFloatStateOf((data.settings?.minAttendancePercent ?: 75L).toFloat()) }
        var lockHours by remember { mutableStateOf((data.settings?.lockWindowHours ?: 24L).toString()) }
        AlertDialog(
            onDismissRequest = { showPolicyDialog = false },
            title = { Text("Attendance Policy Configuration") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = collegeName, onValueChange = { collegeName = it }, label = { Text("Institution Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = academicYear, onValueChange = { academicYear = it }, label = { Text("Academic Year") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Minimum Required Attendance: ${minSlider.toInt()}%", style = MaterialTheme.typography.titleMedium)
                    Slider(value = minSlider, onValueChange = { minSlider = it }, valueRange = 50f..95f, steps = 8)
                    OutlinedTextField(value = lockHours, onValueChange = { lockHours = it }, label = { Text("Auto-Lock Window (Hours)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updatePolicy(collegeName, academicYear, minSlider.toLong(), lockHours.toLongOrNull() ?: 24L)
                    showPolicyDialog = false
                }) { Text("Save Policy") }
            },
            dismissButton = { TextButton(onClick = { showPolicyDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminApprovalsAndSessionsTab(
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Attendance Correction Requests (${data.corrections.size})", style = MaterialTheme.typography.titleLarge) }
        if (data.corrections.isEmpty()) {
            item { EmptyStateCard("No correction requests", "Student correction requests will appear here.") }
        } else {
            items(data.corrections, key = { it.id.ifBlank { "${it.studentRoll}_${it.sessionDate}" } }) { corr ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${corr.studentName} (${corr.studentRoll})", style = MaterialTheme.typography.titleMedium)
                            StatusBadge(corr.status)
                        }
                        Text("${corr.subjectCode} • ${corr.sessionDate} • ${corr.currentStatus} -> ${corr.requestedStatus}", style = MaterialTheme.typography.labelMedium, color = CobaltPrimary)
                        Text(corr.reason, style = MaterialTheme.typography.bodyMedium)
                        if (corr.status == RequestStatus.PENDING.name) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.reviewCorrectionRequest(corr, true, "Admin", "Verified & approved") },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.reviewCorrectionRequest(corr, false, "Admin", "Declined after verification") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reject")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Leave Applications (${data.leaveRequests.size})", style = MaterialTheme.typography.titleLarge)
        }
        if (data.leaveRequests.isEmpty()) {
            item { EmptyStateCard("No leave requests", "Student leave requests will appear here.") }
        } else {
            items(data.leaveRequests, key = { it.id.ifBlank { "${it.studentRoll}_${it.fromDate}" } }) { leave ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${leave.studentName} (${leave.studentRoll})", style = MaterialTheme.typography.titleMedium)
                            StatusBadge(leave.status)
                        }
                        Text("${leave.leaveType} • ${leave.fromDate} to ${leave.toDate}", style = MaterialTheme.typography.labelMedium, color = CobaltPrimary)
                        Text(leave.reason, style = MaterialTheme.typography.bodyMedium)
                        if (leave.status == RequestStatus.PENDING.name) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.reviewLeaveRequest(leave, true, "Admin", "Leave sanctioned") },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Approve") }
                                OutlinedButton(
                                    onClick = { viewModel.reviewLeaveRequest(leave, false, "Admin", "Insufficient proof") },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Reject") }
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Attendance Sessions & Locking (${data.sessions.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(data.sessions, key = { it.id.ifBlank { it.sessionKey } }) { sess ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${sess.subjectCode} • ${sess.sessionDate} P${sess.periodNumber}", style = MaterialTheme.typography.titleMedium)
                            if (sess.locked) StatusBadge("LOCKED")
                            if (sess.cancelled) StatusBadge("CANCELLED")
                        }
                        Text("${sess.departmentCode} Sem ${sess.semester} Sec ${sess.section} • ${sess.staffName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("P: ${sess.presentCount} | A: ${sess.absentCount} | L: ${sess.leaveCount}", style = MaterialTheme.typography.labelMedium, color = CobaltPrimary)
                    }
                    IconButton(onClick = { viewModel.toggleSessionLock(sess, !sess.locked, "Admin") }) {
                        Icon(
                            imageVector = if (sess.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = "Toggle session lock",
                            tint = if (sess.locked) CrimsonAbsent else EmeraldPresent
                        )
                    }
                    IconButton(onClick = { viewModel.toggleSessionCancelled(sess, !sess.cancelled, "Admin") }) {
                        Icon(
                            imageVector = Icons.Default.Cancel,
                            contentDescription = "Toggle class cancelled",
                            tint = if (sess.cancelled) CrimsonAbsent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AdminScheduleAndAuditTab(
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    var showTimetableDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Timetable (${data.timetable.size})", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(onClick = { showTimetableDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Slot")
                }
            }
        }
        items(data.timetable, key = { it.id.ifBlank { "${it.dayOfWeek}_${it.periodNumber}_${it.subjectCode}" } }) { slot ->
            TimetableSlotCard(slot, canDelete = true, onDelete = { viewModel.deleteTimetableSlot(slot.id) })
        }

        item {
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Academic Calendar & Holidays (${data.calendar.size})", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(onClick = { showEventDialog = true }) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Event")
                }
            }
        }
        items(data.calendar, key = { it.id.ifBlank { "${it.eventDate}_${it.title}" } }) { ev ->
            AcademicEventCard(ev, canDelete = true, onDelete = { viewModel.deleteCalendarEvent(ev.id) })
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Notifications (${data.notifications.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(data.notifications, key = { it.id.ifBlank { it.title + it.targetCode } }) { notif ->
            NotificationCard(notif, onMarkRead = { viewModel.markNotificationRead(notif.id) })
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Immutable Audit Logs (${data.auditLogs.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(data.auditLogs, key = { it.id.ifBlank { "${it.action}_${it.details.hashCode()}" } }) { log ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, style = MaterialTheme.typography.labelMedium, color = CobaltPrimary)
                        StatusBadge(log.actorRole)
                    }
                    Text(log.details, style = MaterialTheme.typography.bodyMedium)
                    Text("${log.entityType} • ${log.actorName} (${log.actorId})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showTimetableDialog) {
        var day by remember { mutableStateOf("MON") }
        var period by remember { mutableStateOf("3") }
        var timeRange by remember { mutableStateOf("11:00 - 11:50") }
        var room by remember { mutableStateOf("CS-205") }
        var selectedSub by remember { mutableStateOf(data.subjects.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { showTimetableDialog = false },
            title = { Text("Add Timetable Slot") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("MON", "TUE", "WED", "THU", "FRI").forEach { d ->
                            FilterChip(selected = day == d, onClick = { day = d }, label = { Text(d) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = period, onValueChange = { period = it }, label = { Text("Period") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = timeRange, onValueChange = { timeRange = it }, label = { Text("Time") }, singleLine = true, modifier = Modifier.weight(2f))
                    }
                    OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Room") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    data.subjects.take(4).forEach { sub ->
                        FilterChip(selected = selectedSub?.id == sub.id, onClick = { selectedSub = sub }, label = { Text("${sub.subjectCode} - ${sub.name}") })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val sub = selectedSub
                    if (sub != null) {
                        viewModel.addTimetableSlot(
                            TimetableSlot(
                                dayOfWeek = day,
                                periodNumber = period.toLongOrNull()?.coerceIn(1L, 8L) ?: 1L,
                                timeRange = timeRange,
                                departmentCode = sub.departmentCode,
                                semester = sub.semester,
                                section = "A",
                                subjectCode = sub.subjectCode,
                                subjectName = sub.name,
                                staffCode = sub.assignedStaffId,
                                staffName = sub.assignedStaffName,
                                roomNumber = room
                            )
                        )
                        showTimetableDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showTimetableDialog = false }) { Text("Cancel") } }
        )
    }

    if (showEventDialog) {
        var date by remember { mutableStateOf("2026-12-20") }
        var title by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(AcademicEventType.HOLIDAY.name) }
        var holiday by remember { mutableStateOf(true) }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEventDialog = false },
            title = { Text("Add Calendar Event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AcademicEventType.HOLIDAY, AcademicEventType.EXAM, AcademicEventType.EVENT).forEach { t ->
                            FilterChip(selected = type == t.name, onClick = { type = t.name; holiday = t == AcademicEventType.HOLIDAY }, label = { Text(t.label) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Exclude from attendance (Holiday)")
                        Switch(checked = holiday, onCheckedChange = { holiday = it })
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        viewModel.addCalendarEvent(
                            AcademicEvent(
                                eventDate = date,
                                title = title,
                                eventType = type,
                                departmentCode = "ALL",
                                holiday = holiday,
                                description = desc
                            )
                        )
                        showEventDialog = false
                    }
                }) { Text("Save Event") }
            },
            dismissButton = { TextButton(onClick = { showEventDialog = false }) { Text("Cancel") } }
        )
    }
}
