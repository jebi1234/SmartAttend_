package com.example.ui.student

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
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.LeaveType
import com.example.data.model.Student
import com.example.domain.AttendanceCalculator
import com.example.ui.components.AcademicEventCard
import com.example.ui.components.AttendanceProgressRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NotificationCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.TimetableSlotCard
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.viewmodel.CollegeData
import com.example.ui.viewmodel.CollegeViewModel
import com.example.util.ReportExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentPortalScreen(
    student: Student,
    data: CollegeData,
    viewModel: CollegeViewModel,
    onLogoutPortal: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val minPct = (data.settings?.minAttendancePercent ?: 75L).toInt()

    val validRecords = remember(data.attendance, data.sessions, data.calendar, student.rollNumber) {
        AttendanceCalculator.filterValidRecords(data.attendance, data.sessions, data.calendar)
            .filter { it.studentRoll == student.rollNumber }
    }
    val mySubjects = remember(data.subjects, student) {
        data.subjects.filter { it.departmentCode == student.departmentCode && it.semester == student.semester }
    }
    val overall = remember(validRecords, minPct) {
        AttendanceCalculator.computeSummary(validRecords, minPct)
    }
    val subjectSummaries = remember(student.rollNumber, mySubjects, validRecords, minPct) {
        AttendanceCalculator.computeStudentSubjectSummaries(student.rollNumber, mySubjects, validRecords, minPct)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(student.fullName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${student.rollNumber} • ${student.departmentCode} Sem ${student.semester} Sec ${student.section}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                actions = {
                    IconButton(onClick = onLogoutPortal, modifier = Modifier.testTag("student_logout_button")) {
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
                    label = { Text("Dashboard") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text("QR & History") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.EditCalendar, contentDescription = null) },
                    label = { Text("Requests") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text("Profile") }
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
                0 -> StudentDashboardTab(student, overall, subjectSummaries, minPct, data, viewModel)
                1 -> StudentQrAndHistoryTab(student, validRecords, data, viewModel)
                2 -> StudentRequestsTab(student, data, viewModel)
                3 -> StudentProfileAndExportTab(student, overall, validRecords, data, viewModel)
            }
        }
    }
}

@Composable
private fun StudentDashboardTab(
    student: Student,
    overall: com.example.domain.OverallAttendanceSummary,
    subjectSummaries: List<com.example.domain.SubjectAttendanceSummary>,
    minPct: Int,
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    val myNotifications = data.notifications.filter {
        it.targetCode == student.rollNumber || (it.targetRole == "STUDENT" && it.targetCode == "ALL")
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AttendanceProgressRing(percentage = overall.percentage, minThreshold = minPct, sizeDp = 104)
                    Spacer(Modifier.width(18.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Overall Attendance", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Present: ${overall.presentClasses} | Absent: ${overall.absentClasses} | Leave: ${overall.leaveClasses}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text("Total Conducted: ${overall.conductedClasses} classes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        StatusBadge(if (overall.eligible) "ELIGIBLE" else "SHORTAGE")
                    }
                }
            }
        }

        if (!overall.eligible) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "Attendance Shortage (${String.format("%.1f", overall.shortagePercent)}% below $minPct%)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                "Attend ${overall.classesNeededForEligibility} consecutive classes to regain $minPct% eligibility.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        item { Text("Subject-Wise Breakdown", style = MaterialTheme.typography.titleMedium) }
        items(subjectSummaries, key = { it.subject.subjectCode }) { sum ->
            val barColor = when {
                sum.percentage >= minPct -> EmeraldPresent
                sum.percentage >= (minPct - 10) -> AmberTertiary
                else -> CrimsonAbsent
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sum.subject.subjectCode} • ${sum.subject.name}", style = MaterialTheme.typography.titleMedium)
                            Text("Staff: ${sum.subject.assignedStaffName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "${String.format("%.1f", sum.percentage)}%",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = barColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (sum.percentage.toFloat() / 100f).coerceIn(0f, 1f) },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "P: ${sum.presentClasses} / ${sum.conductedClasses} • A: ${sum.absentClasses}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!sum.eligible) {
                            Text(
                                "Need +${sum.classesNeededForEligibility} classes",
                                style = MaterialTheme.typography.labelMedium,
                                color = CrimsonAbsent
                            )
                        }
                    }
                }
            }
        }

        if (myNotifications.isNotEmpty()) {
            item { Text("Alerts & Notifications", style = MaterialTheme.typography.titleMedium) }
            items(myNotifications, key = { it.id.ifBlank { it.title } }) { notif ->
                NotificationCard(notif, onMarkRead = { viewModel.markNotificationRead(notif.id) })
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StudentQrAndHistoryTab(
    student: Student,
    validRecords: List<AttendanceRecord>,
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    var qrTokenInput by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf("") }
    var correctionTarget by remember { mutableStateOf<AttendanceRecord?>(null) }

    val activeLiveQrSessions = data.sessions.filter {
        it.qrActive && !it.locked && !it.cancelled &&
            it.departmentCode == student.departmentCode && it.semester == student.semester
    }

    val filteredRecords = remember(validRecords, dateFilter) {
        if (dateFilter.isBlank()) validRecords else validRecords.filter { it.sessionDate.contains(dateFilter.trim()) }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = CobaltPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("QR Attendance Check-In", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = qrTokenInput,
                        onValueChange = { qrTokenInput = it },
                        label = { Text("Enter 6-char QR Code from Staff Screen") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("student_qr_input")
                    )
                    Button(
                        onClick = {
                            if (qrTokenInput.isNotBlank()) {
                                viewModel.studentQrCheckIn(qrTokenInput, student, data)
                                qrTokenInput = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("student_qr_checkin_btn")
                    ) {
                        Text("Mark Me Present")
                    }
                    if (activeLiveQrSessions.isNotEmpty()) {
                        Text("Live Sessions Available Now:", style = MaterialTheme.typography.labelMedium, color = EmeraldPresent)
                        activeLiveQrSessions.forEach { sess ->
                            OutlinedButton(
                                onClick = { viewModel.studentQrCheckIn(sess.qrToken, student, data) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Quick Check-In: ${sess.subjectCode} (${sess.qrToken})")
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = dateFilter,
                onValueChange = { dateFilter = it },
                label = { Text("Filter History by Date (e.g. 2026-12-10)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filteredRecords.isEmpty()) {
            item { EmptyStateCard("No attendance records", "Attendance history matching your filter will appear here.") }
        } else {
            items(filteredRecords, key = { it.id.ifBlank { "${it.sessionKey}_${it.studentRoll}" } }) { rec ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${rec.subjectCode} • ${rec.subjectName}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, false))
                                StatusBadge(rec.status)
                            }
                            Text("${rec.sessionDate} • Period ${rec.periodNumber} • via ${rec.markedVia}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (rec.status != AttendanceStatus.PRESENT.name) {
                            TextButton(onClick = { correctionTarget = rec }) {
                                Text("Correct")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (correctionTarget != null) {
        val target = correctionTarget!!
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { correctionTarget = null },
            title = { Text("Request Attendance Correction") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.subjectCode} (${target.sessionDate}) • Currently: ${target.status} -> Request: PRESENT")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason / Proof") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (reason.trim().length >= 3) {
                        viewModel.submitCorrectionRequest(student, target, AttendanceStatus.PRESENT, reason)
                        correctionTarget = null
                    }
                }) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { correctionTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StudentRequestsTab(
    student: Student,
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    var showLeaveDialog by remember { mutableStateOf(false) }
    val myLeaves = data.leaveRequests.filter { it.studentRoll == student.rollNumber }
    val myCorrections = data.corrections.filter { it.studentRoll == student.rollNumber }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Button(
                onClick = { showLeaveDialog = true },
                modifier = Modifier.fillMaxWidth().testTag("student_apply_leave_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Apply for Leave")
            }
        }

        item { Text("My Leave Applications (${myLeaves.size})", style = MaterialTheme.typography.titleMedium) }
        if (myLeaves.isEmpty()) {
            item { EmptyStateCard("No leave requests", "Submit medical, personal, or academic leave applications here.") }
        } else {
            items(myLeaves, key = { it.id.ifBlank { "${it.fromDate}_${it.leaveType}" } }) { lv ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${lv.leaveType} (${lv.fromDate} – ${lv.toDate})", style = MaterialTheme.typography.titleMedium)
                            StatusBadge(lv.status)
                        }
                        Text(lv.reason, style = MaterialTheme.typography.bodyMedium)
                        if (!lv.reviewNote.isNullOrBlank()) {
                            Text("Note: ${lv.reviewNote}", style = MaterialTheme.typography.labelSmall, color = CobaltPrimary)
                        }
                    }
                }
            }
        }

        item { Text("My Correction Requests (${myCorrections.size})", style = MaterialTheme.typography.titleMedium) }
        if (myCorrections.isEmpty()) {
            item { EmptyStateCard("No correction requests", "You can request attendance corrections from the QR & History tab.") }
        } else {
            items(myCorrections, key = { it.id.ifBlank { "${it.subjectCode}_${it.sessionDate}" } }) { cr ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${cr.subjectCode} • ${cr.sessionDate}", style = MaterialTheme.typography.titleMedium)
                            StatusBadge(cr.status)
                        }
                        Text("${cr.currentStatus} -> ${cr.requestedStatus}", style = MaterialTheme.typography.labelMedium, color = CobaltPrimary)
                        Text(cr.reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showLeaveDialog) {
        var fromDate by remember { mutableStateOf("2026-12-16") }
        var toDate by remember { mutableStateOf("2026-12-17") }
        var leaveType by remember { mutableStateOf(LeaveType.MEDICAL) }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("Submit Leave Application") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LeaveType.entries.forEach { t ->
                            FilterChip(selected = leaveType == t, onClick = { leaveType = t }, label = { Text(t.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = fromDate, onValueChange = { fromDate = it }, label = { Text("From") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = toDate, onValueChange = { toDate = it }, label = { Text("To") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (reason.trim().length >= 3) {
                        viewModel.submitLeaveRequest(student, fromDate, toDate, leaveType, reason)
                        showLeaveDialog = false
                    }
                }) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { showLeaveDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StudentProfileAndExportTab(
    student: Student,
    overall: com.example.domain.OverallAttendanceSummary,
    validRecords: List<AttendanceRecord>,
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    val context = LocalContext.current
    val myTimetable = data.timetable.filter {
        it.departmentCode == student.departmentCode && it.semester == student.semester && it.section == student.section
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Student Profile", style = MaterialTheme.typography.titleLarge)
                    Text("${student.fullName} (${student.rollNumber})", style = MaterialTheme.typography.titleMedium, color = CobaltPrimary)
                    Text("${student.course} • Dept ${student.departmentCode} • Year ${student.year}, Sem ${student.semester} Sec ${student.section}", style = MaterialTheme.typography.bodyMedium)
                    Text("Email: ${student.email} | Mobile: ${student.mobile}", style = MaterialTheme.typography.bodyMedium)
                    Text("Guardian: ${student.parentName} (${student.parentContact})", style = MaterialTheme.typography.bodyMedium)
                    Text("Address: ${student.address}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportCsvAndShare(context, "student_${student.rollNumber}", validRecords, "${student.fullName} Attendance")
                                    .onSuccess { viewModel.showMessage("CSV ready: ${it.name}") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("CSV Report")
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportPdfAndShare(
                                    context,
                                    "student_${student.rollNumber}",
                                    data.settings?.collegeName ?: "SmartAttend",
                                    "Student Personal Attendance Report",
                                    "${student.fullName} (${student.rollNumber}) • ${student.departmentCode} Sem ${student.semester}",
                                    listOf(
                                        "Overall: ${String.format("%.1f", overall.percentage)}% (${overall.presentClasses}/${overall.conductedClasses})",
                                        "Status: ${if (overall.eligible) "ELIGIBLE" else "SHORTAGE — Need +${overall.classesNeededForEligibility} classes"}"
                                    ),
                                    validRecords
                                ).onSuccess { viewModel.showMessage("PDF ready: ${it.name}") }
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

        item { Text("Class Timetable", style = MaterialTheme.typography.titleMedium) }
        items(myTimetable, key = { it.id.ifBlank { "${it.dayOfWeek}_${it.periodNumber}" } }) { slot ->
            TimetableSlotCard(slot)
        }

        item { Text("Academic Calendar & Holidays", style = MaterialTheme.typography.titleMedium) }
        items(data.calendar, key = { it.id.ifBlank { "${it.eventDate}_${it.title}" } }) { ev ->
            AcademicEventCard(ev)
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
