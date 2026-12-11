package com.example.ui.staff

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceStatus
import com.example.data.model.MarkedVia
import com.example.data.model.StaffMember
import com.example.data.model.Student
import com.example.domain.AttendanceCalculator
import com.example.ui.components.AttendanceBarChart
import com.example.ui.components.ChartBarItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.TimetableSlotCard
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.TealSecondary
import com.example.ui.viewmodel.CollegeData
import com.example.ui.viewmodel.CollegeViewModel
import com.example.util.QrCodeGenerator
import com.example.util.ReportExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffPortalScreen(
    staff: StaffMember,
    data: CollegeData,
    viewModel: CollegeViewModel,
    onLogoutPortal: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val assignedSubjects = remember(data.subjects, staff.staffCode) {
        data.subjects.filter { it.assignedStaffId == staff.staffCode }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Staff Portal", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${staff.fullName} (${staff.staffCode}) • ${staff.departmentCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                actions = {
                    IconButton(onClick = onLogoutPortal, modifier = Modifier.testTag("staff_logout_button")) {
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
                    icon = { Icon(Icons.Default.FactCheck, contentDescription = null) },
                    label = { Text("Mark") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.QrCode2, contentDescription = null) },
                    label = { Text("Live QR") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Assessment, contentDescription = null) },
                    label = { Text("Reports") }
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
                0 -> StaffDashboardTab(staff, assignedSubjects, data)
                1 -> StaffMarkAttendanceTab(staff, assignedSubjects, data, viewModel)
                2 -> StaffQrSessionTab(staff, assignedSubjects, data, viewModel)
                3 -> StaffReportsTab(staff, assignedSubjects, data, viewModel)
            }
        }
    }
}

@Composable
private fun StaffDashboardTab(
    staff: StaffMember,
    assignedSubjects: List<com.example.data.model.Subject>,
    data: CollegeData
) {
    val validRecords = remember(data.attendance, data.sessions, data.calendar) {
        AttendanceCalculator.filterValidRecords(data.attendance, data.sessions, data.calendar)
    }
    val minPct = (data.settings?.minAttendancePercent ?: 75L).toInt()
    val assignedCodes = assignedSubjects.map { it.subjectCode }.toSet()
    val mySessions = data.sessions.filter { it.subjectCode in assignedCodes }
    val todayDate = "2026-12-11"
    val todayCompleted = mySessions.count { it.sessionDate == todayDate }
    val todayPlanned = data.timetable.count { it.staffCode == staff.staffCode }.coerceAtLeast(1)
    val myStudents = data.students.filter { stu ->
        stu.active && assignedSubjects.any { it.departmentCode == stu.departmentCode && it.semester == stu.semester }
    }

    val subjectCharts = assignedSubjects.map { sub ->
        val subRecs = validRecords.filter { it.subjectCode == sub.subjectCode }
        val present = subRecs.count { it.status == AttendanceStatus.PRESENT.name }
        val pct = if (subRecs.isEmpty()) 0.0 else (present.toDouble() / subRecs.size) * 100.0
        ChartBarItem(label = sub.subjectCode, percentage = pct, subtitle = "${subRecs.size} marks")
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiMetricCard(
                    title = "Assigned Subjects",
                    value = assignedSubjects.size.toString(),
                    subtitle = "${myStudents.size} enrolled students",
                    icon = Icons.Default.Book,
                    accentColor = CobaltPrimary,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Sessions Marked",
                    value = mySessions.size.toString(),
                    subtitle = "Today: $todayCompleted / $todayPlanned classes",
                    icon = Icons.Default.CheckCircle,
                    accentColor = EmeraldPresent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Subject-Wise Attendance Statistics", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    AttendanceBarChart(items = subjectCharts, minThreshold = minPct)
                }
            }
        }

        item { Text("Your Assigned Subjects", style = MaterialTheme.typography.titleMedium) }
        if (assignedSubjects.isEmpty()) {
            item { EmptyStateCard("No subjects assigned", "Ask Admin to assign subjects to ${staff.staffCode}.") }
        } else {
            items(assignedSubjects, key = { it.id.ifBlank { it.subjectCode } }) { sub ->
                val subSessions = mySessions.count { it.subjectCode == sub.subjectCode && !it.cancelled }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${sub.subjectCode} • ${sub.name}", style = MaterialTheme.typography.titleMedium)
                                StatusBadge(sub.subjectType)
                            }
                            Text(
                                "${sub.departmentCode} Sem ${sub.semester} • Conducted: $subSessions / ${sub.plannedClasses} planned",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffMarkAttendanceTab(
    staff: StaffMember,
    assignedSubjects: List<com.example.data.model.Subject>,
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    var selectedSubject by remember(assignedSubjects) { mutableStateOf(assignedSubjects.firstOrNull()) }
    var section by remember { mutableStateOf("A") }
    var sessionDate by remember { mutableStateOf("2026-12-11") }
    var periodNumber by remember { mutableStateOf("1") }

    val subject = selectedSubject
    val classStudents = remember(data.students, subject, section) {
        if (subject == null) emptyList()
        else data.students.filter {
            it.active &&
                it.departmentCode == subject.departmentCode &&
                it.semester == subject.semester &&
                it.section.equals(section.trim(), ignoreCase = true)
        }
    }

    val statusMap = remember { mutableStateMapOf<String, AttendanceStatus>() }
    val sessionKey = remember(subject, sessionDate, periodNumber, section) {
        if (subject == null) "" else "${subject.subjectCode}_${sessionDate}_P${periodNumber.toLongOrNull() ?: 1L}_${section.trim().uppercase()}"
    }
    val existingSession = remember(data.sessions, sessionKey) {
        data.sessions.firstOrNull { it.sessionKey == sessionKey }
    }

    LaunchedEffect(classStudents, sessionKey, data.attendance) {
        statusMap.clear()
        val existingForSession = data.attendance.filter { it.sessionKey == sessionKey }
        classStudents.forEach { stu ->
            val prev = existingForSession.firstOrNull { it.studentRoll == stu.rollNumber }
            statusMap[stu.rollNumber] = if (prev != null) {
                AttendanceStatus.safeValueOf(prev.status)
            } else {
                AttendanceStatus.PRESENT
            }
        }
    }

    val isHoliday = remember(data.calendar, sessionDate, subject) {
        data.calendar.any {
            it.holiday && it.eventDate == sessionDate &&
                (it.departmentCode == "ALL" || it.departmentCode == subject?.departmentCode)
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Class Session Selector", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        assignedSubjects.forEach { sub ->
                            FilterChip(
                                selected = selectedSubject?.subjectCode == sub.subjectCode,
                                onClick = { selectedSubject = sub },
                                label = { Text("${sub.subjectCode} (Sem ${sub.semester})") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sessionDate,
                            onValueChange = { sessionDate = it },
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = periodNumber,
                            onValueChange = { periodNumber = it },
                            label = { Text("Period") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                        OutlinedTextField(
                            value = section,
                            onValueChange = { section = it },
                            label = { Text("Sec") },
                            singleLine = true,
                            modifier = Modifier.weight(0.6f)
                        )
                    }

                    if (isHoliday) {
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                            Text("Selected date is an Academic Holiday — attendance disabled.", color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp))
                        }
                    } else if (existingSession != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusBadge(if (existingSession.locked) "LOCKED" else "EXISTING SESSION")
                            Text(
                                if (existingSession.locked) "Locked by Admin (read-only)" else "Editing saved session",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { classStudents.forEach { statusMap[it.rollNumber] = AttendanceStatus.PRESENT } },
                            modifier = Modifier.weight(1f)
                        ) { Text("All Present") }
                        OutlinedButton(
                            onClick = { classStudents.forEach { statusMap[it.rollNumber] = AttendanceStatus.ABSENT } },
                            modifier = Modifier.weight(1f)
                        ) { Text("All Absent") }
                        OutlinedButton(
                            onClick = { classStudents.forEach { statusMap[it.rollNumber] = AttendanceStatus.ON_LEAVE } },
                            modifier = Modifier.weight(1f)
                        ) { Text("All Leave") }
                    }
                }
            }
        }

        if (subject == null || classStudents.isEmpty()) {
            item { EmptyStateCard("No registered students", "No active students found for this subject/section.") }
        } else {
            items(classStudents, key = { it.rollNumber }) { stu ->
                val currentStatus = statusMap[stu.rollNumber] ?: AttendanceStatus.PRESENT
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(stu.fullName, style = MaterialTheme.typography.titleMedium)
                                Text(stu.rollNumber, style = MaterialTheme.typography.labelMedium, color = CobaltPrimary)
                            }
                            StatusBadge(currentStatus.name)
                        }
                        Spacer(Modifier.height(8.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            AttendanceStatus.entries.forEachIndexed { idx, st ->
                                SegmentedButton(
                                    selected = currentStatus == st,
                                    onClick = { statusMap[stu.rollNumber] = st },
                                    shape = SegmentedButtonDefaults.itemShape(idx, AttendanceStatus.entries.size),
                                    enabled = !(existingSession?.locked ?: false)
                                ) {
                                    Text(st.label, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            item {
                val payload = classStudents.associateWith { statusMap[it.rollNumber] ?: AttendanceStatus.PRESENT }
                Button(
                    onClick = {
                        viewModel.submitAttendance(
                            subject = subject,
                            section = section,
                            sessionDate = sessionDate,
                            periodNumber = periodNumber.toLongOrNull()?.coerceIn(1L, 10L) ?: 1L,
                            staffCode = staff.staffCode,
                            staffName = staff.fullName,
                            studentStatuses = payload,
                            markedVia = MarkedVia.MANUAL,
                            data = data,
                            isAdminOverride = false
                        )
                    },
                    enabled = !isHoliday && !(existingSession?.locked ?: false),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("staff_submit_attendance_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (existingSession == null) "Submit Attendance" else "Update Attendance")
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffQrSessionTab(
    staff: StaffMember,
    assignedSubjects: List<com.example.data.model.Subject>,
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    var selectedSubject by remember(assignedSubjects) { mutableStateOf(assignedSubjects.firstOrNull()) }
    var section by remember { mutableStateOf("A") }
    var sessionDate by remember { mutableStateOf("2026-12-11") }
    var periodNumber by remember { mutableStateOf("2") }

    val subject = selectedSubject
    val sessionKey = if (subject == null) "" else "${subject.subjectCode}_${sessionDate}_P${periodNumber.toLongOrNull() ?: 2L}_${section.trim().uppercase()}"
    val activeSession = data.sessions.firstOrNull { it.sessionKey == sessionKey && it.qrActive }
    val classStudents = remember(data.students, subject, section) {
        if (subject == null) emptyList()
        else data.students.filter {
            it.active && it.departmentCode == subject.departmentCode && it.semester == subject.semester && it.section.equals(section.trim(), ignoreCase = true)
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("QR Code Classroom Attendance", style = MaterialTheme.typography.titleLarge)
                    Text("Students scan or enter the live session code from the Student Portal to check in automatically.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        assignedSubjects.forEach { sub ->
                            FilterChip(
                                selected = selectedSubject?.subjectCode == sub.subjectCode,
                                onClick = { selectedSubject = sub },
                                label = { Text(sub.subjectCode) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = sessionDate, onValueChange = { sessionDate = it }, label = { Text("Date") }, singleLine = true, modifier = Modifier.weight(1.4f))
                        OutlinedTextField(value = periodNumber, onValueChange = { periodNumber = it }, label = { Text("Period") }, singleLine = true, modifier = Modifier.weight(0.7f))
                        OutlinedTextField(value = section, onValueChange = { section = it }, label = { Text("Sec") }, singleLine = true, modifier = Modifier.weight(0.6f))
                    }
                    if (subject != null) {
                        if (activeSession == null) {
                            Button(
                                onClick = {
                                    viewModel.toggleQrSession(
                                        subject, section, sessionDate,
                                        periodNumber.toLongOrNull()?.coerceIn(1L, 10L) ?: 2L,
                                        staff.staffCode, staff.fullName, classStudents, data, true
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("start_qr_session_btn")
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Generate Live QR Session")
                            }
                        } else {
                            Button(
                                onClick = {
                                    viewModel.toggleQrSession(
                                        subject, section, sessionDate,
                                        periodNumber.toLongOrNull()?.coerceIn(1L, 10L) ?: 2L,
                                        staff.staffCode, staff.fullName, classStudents, data, false
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAbsent),
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Text("Close QR Session")
                            }
                        }
                    }
                }
            }
        }

        if (activeSession != null) {
            item {
                val qrPayload = "SMARTATTEND|${activeSession.id}|${activeSession.qrToken}|${activeSession.subjectCode}"
                val bitmap = remember(qrPayload) { QrCodeGenerator.generateQrBitmap(qrPayload, 512) }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusBadge("LIVE QR ACTIVE")
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Live QR Code for ${activeSession.subjectCode}",
                                modifier = Modifier.size(220.dp)
                            )
                        }
                        Text(
                            text = "Code: ${activeSession.qrToken}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = CobaltPrimary
                        )
                        Text(
                            text = "${activeSession.subjectCode} • Present: ${activeSession.presentCount} / ${activeSession.totalStudents}",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffReportsTab(
    staff: StaffMember,
    assignedSubjects: List<com.example.data.model.Subject>,
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    val context = LocalContext.current
    var rangeMode by remember { mutableStateOf("MONTHLY") }
    val assignedCodes = assignedSubjects.map { it.subjectCode }.toSet()
    val validRecords = remember(data.attendance, data.sessions, data.calendar, assignedCodes, rangeMode) {
        val base = AttendanceCalculator.filterValidRecords(data.attendance, data.sessions, data.calendar)
            .filter { it.subjectCode in assignedCodes }
        when (rangeMode) {
            "DAILY" -> base.filter { it.sessionDate == "2026-12-11" || it.sessionDate == "2026-12-10" }
            "WEEKLY" -> base.filter { it.sessionDate >= "2026-12-05" }
            else -> base
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Attendance Reports (${staff.fullName})", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (k, label) ->
                            FilterChip(selected = rangeMode == k, onClick = { rangeMode = k }, label = { Text(label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportCsvAndShare(context, "staff_${staff.staffCode}", validRecords, "${staff.fullName} Report")
                                    .onSuccess { viewModel.showMessage("CSV exported: ${it.name}") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportPdfAndShare(
                                    context,
                                    "staff_${staff.staffCode}",
                                    data.settings?.collegeName ?: "SmartAttend",
                                    "Staff Attendance Report ($rangeMode)",
                                    "${staff.fullName} (${staff.staffCode}) • ${staff.departmentCode}",
                                    listOf("Subjects: ${assignedCodes.joinToString()}", "Records Included: ${validRecords.size}"),
                                    validRecords
                                ).onSuccess { viewModel.showMessage("PDF exported: ${it.name}") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export PDF")
                        }
                    }
                }
            }
        }

        item { Text("Your Teaching Timetable", style = MaterialTheme.typography.titleMedium) }
        val mySlots = data.timetable.filter { it.staffCode == staff.staffCode }
        if (mySlots.isEmpty()) {
            item { EmptyStateCard("No timetable slots", "No classes scheduled yet for ${staff.staffCode}.") }
        } else {
            items(mySlots, key = { it.id.ifBlank { "${it.dayOfWeek}_${it.periodNumber}" } }) { slot ->
                TimetableSlotCard(slot)
            }
        }

        item { Text("Recent Records (${validRecords.size})", style = MaterialTheme.typography.titleMedium) }
        items(validRecords.take(20), key = { it.id.ifBlank { "${it.sessionKey}_${it.studentRoll}" } }) { rec ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${rec.studentName} (${rec.studentRoll})", style = MaterialTheme.typography.titleMedium)
                        Text("${rec.subjectCode} • ${rec.sessionDate} P${rec.periodNumber} • via ${rec.markedVia}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusBadge(rec.status)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
