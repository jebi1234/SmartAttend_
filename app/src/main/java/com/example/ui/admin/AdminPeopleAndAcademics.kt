package com.example.ui.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Department
import com.example.data.model.StaffMember
import com.example.data.model.Student
import com.example.data.model.Subject
import com.example.data.model.SubjectType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.viewmodel.CollegeData
import com.example.ui.viewmodel.CollegeViewModel
import com.example.util.ReportExporter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminStudentsTab(
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedDept by remember { mutableStateOf("ALL") }
    var selectedSem by remember { mutableStateOf("ALL") }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var showAddStudentDialog by remember { mutableStateOf(false) }
    var showBulkImportDialog by remember { mutableStateOf(false) }

    val filtered = remember(data.students, searchQuery, selectedDept, selectedSem) {
        data.students.filter { stu ->
            val matchesQuery = searchQuery.isBlank() ||
                stu.rollNumber.contains(searchQuery, ignoreCase = true) ||
                stu.fullName.contains(searchQuery, ignoreCase = true) ||
                stu.email.contains(searchQuery, ignoreCase = true)
            val matchesDept = selectedDept == "ALL" || stu.departmentCode == selectedDept
            val matchesSem = selectedSem == "ALL" || stu.semester.toString() == selectedSem
            matchesQuery && matchesDept && matchesSem
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { editingStudent = null; showAddStudentDialog = true },
                    modifier = Modifier.weight(1f).testTag("admin_add_student_btn")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Register Student")
                }
                OutlinedButton(
                    onClick = { showBulkImportDialog = true },
                    modifier = Modifier.weight(1f).testTag("admin_bulk_import_btn")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bulk CSV")
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search by roll number, name, or email") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("student_search_input")
            )
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = selectedDept == "ALL",
                    onClick = { selectedDept = "ALL" },
                    label = { Text("All Depts") }
                )
                data.departments.forEach { dept ->
                    FilterChip(
                        selected = selectedDept == dept.code,
                        onClick = { selectedDept = dept.code },
                        label = { Text(dept.code) }
                    )
                }
                listOf("ALL", "3", "5").forEach { sem ->
                    FilterChip(
                        selected = selectedSem == sem,
                        onClick = { selectedSem = sem },
                        label = { Text(if (sem == "ALL") "All Sems" else "Sem $sem") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No matching students",
                    subtitle = "Adjust filters or register a new student."
                )
            }
        } else {
            items(filtered, key = { it.id.ifBlank { it.rollNumber } }) { stu ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(1.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(stu.fullName, style = MaterialTheme.typography.titleMedium)
                                StatusBadge(if (stu.active) "ACTIVE" else "INACTIVE")
                            }
                            Text(
                                "${stu.rollNumber} • ${stu.departmentCode} Sem ${stu.semester} Sec ${stu.section}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "${stu.email} • Parent: ${stu.parentContact}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { editingStudent = stu; showAddStudentDialog = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit student")
                        }
                        IconButton(onClick = { viewModel.deleteStudent(stu) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete student", tint = CrimsonAbsent)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddStudentDialog) {
        StudentFormDialog(
            existing = editingStudent,
            departments = data.departments,
            existingStudents = data.students,
            academicYearDefault = data.settings?.academicYear ?: "2025-2026",
            onDismiss = { showAddStudentDialog = false },
            onSave = { roll, name, email, mobile, gender, dob, dept, course, yr, sem, sec, ay, adm, pName, pContact, addr, pwd, active ->
                viewModel.saveStudent(
                    editingStudent?.id, roll, name, email, mobile, gender, dob,
                    dept, course, yr, sem, sec, ay, adm, pName, pContact, addr, pwd, active, data.students
                )
                showAddStudentDialog = false
            }
        )
    }

    if (showBulkImportDialog) {
        var csvText by remember { mutableStateOf(ReportExporter.sampleBulkCsvTemplate()) }
        val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.onSuccess { text ->
                    if (!text.isNullOrBlank()) csvText = text
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showBulkImportDialog = false },
            title = { Text("Bulk Student CSV Import") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Pick a .csv file or edit the CSV template below. Duplicate roll numbers are skipped automatically.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(onClick = { filePicker.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values")) }) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Load CSV File")
                    }
                    OutlinedTextField(
                        value = csvText,
                        onValueChange = { csvText = it },
                        label = { Text("CSV Content") },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val rows = ReportExporter.parseStudentCsv(csvText)
                    if (rows.isEmpty()) {
                        viewModel.showMessage("No valid student rows found in CSV")
                    } else {
                        viewModel.bulkImportStudents(rows, data.students)
                        showBulkImportDialog = false
                    }
                }) { Text("Import Students") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkImportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentFormDialog(
    existing: Student?,
    departments: List<Department>,
    existingStudents: List<Student>,
    academicYearDefault: String,
    onDismiss: () -> Unit,
    onSave: (
        roll: String, name: String, email: String, mobile: String, gender: String, dob: String,
        dept: String, course: String, yr: Long, sem: Long, sec: String, ay: String, adm: String,
        pName: String, pContact: String, addr: String, pwd: String?, active: Boolean
    ) -> Unit
) {
    val defaultDept = existing?.departmentCode ?: departments.firstOrNull()?.code ?: "CSE"
    var roll by remember { mutableStateOf(existing?.rollNumber ?: "") }
    var name by remember { mutableStateOf(existing?.fullName ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var mobile by remember { mutableStateOf(existing?.mobile ?: "") }
    var gender by remember { mutableStateOf(existing?.gender ?: "Female") }
    var dob by remember { mutableStateOf(existing?.dateOfBirth ?: "2005-05-15") }
    var dept by remember { mutableStateOf(defaultDept) }
    var course by remember { mutableStateOf(existing?.course ?: "B.Tech $defaultDept") }
    var year by remember { mutableStateOf((existing?.year ?: 3L).toString()) }
    var semester by remember { mutableStateOf((existing?.semester ?: 5L).toString()) }
    var section by remember { mutableStateOf(existing?.section ?: "A") }
    var academicYear by remember { mutableStateOf(existing?.academicYear ?: academicYearDefault) }
    var admissionDate by remember { mutableStateOf(existing?.admissionDate ?: "2024-08-01") }
    var parentName by remember { mutableStateOf(existing?.parentName ?: "") }
    var parentContact by remember { mutableStateOf(existing?.parentContact ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "Campus Hostel") }
    var password by remember { mutableStateOf(if (existing == null) "Student@123" else "") }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var deptExpanded by remember { mutableStateOf(false) }

    fun generateRoll() {
        val prefix = "${dept.uppercase()}2024"
        val nextNum = (existingStudents.count { it.rollNumber.startsWith(prefix) } + 1)
            .toString()
            .padStart(3, '0')
        roll = "$prefix$nextNum"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Register Student" else "Edit Student (${existing.rollNumber})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = roll,
                        onValueChange = { roll = it },
                        enabled = existing == null,
                        label = { Text("Roll Number *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (existing == null) {
                        IconButton(onClick = ::generateRoll) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = "Auto-generate roll number")
                        }
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                ExposedDropdownMenuBox(expanded = deptExpanded, onExpandedChange = { deptExpanded = it }) {
                    OutlinedTextField(
                        value = dept,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Department") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = deptExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = deptExpanded, onDismissRequest = { deptExpanded = false }) {
                        departments.forEach { d ->
                            DropdownMenuItem(
                                text = { Text("${d.code} — ${d.name}") },
                                onClick = {
                                    dept = d.code
                                    course = "B.Tech ${d.code}"
                                    deptExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = course, onValueChange = { course = it }, label = { Text("Course") }, singleLine = true, modifier = Modifier.weight(1.4f))
                    OutlinedTextField(value = section, onValueChange = { section = it }, label = { Text("Sec") }, singleLine = true, modifier = Modifier.weight(0.6f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = semester, onValueChange = { semester = it }, label = { Text("Sem") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = gender, onValueChange = { gender = it }, label = { Text("Gender") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = dob, onValueChange = { dob = it }, label = { Text("DOB") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = admissionDate, onValueChange = { admissionDate = it }, label = { Text("Admitted") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = academicYear, onValueChange = { academicYear = it }, label = { Text("Academic Year") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = parentName, onValueChange = { parentName = it }, label = { Text("Parent Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = parentContact, onValueChange = { parentContact = it }, label = { Text("Parent Contact") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (existing == null) "Portal Password" else "New Password (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Account Active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (roll.isNotBlank() && name.isNotBlank()) {
                        onSave(
                            roll, name, email.ifBlank { "${roll.lowercase()}@apex.edu" },
                            mobile.ifBlank { "9876543210" }, gender, dob, dept, course,
                            year.toLongOrNull() ?: 3L, semester.toLongOrNull() ?: 5L,
                            section, academicYear, admissionDate,
                            parentName.ifBlank { "Guardian" }, parentContact.ifBlank { mobile.ifBlank { "9876500000" } },
                            address, password.takeIf { it.isNotBlank() }, active
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AdminAcademicsAndStaffTab(
    data: CollegeData,
    viewModel: CollegeViewModel
) {
    var showDeptDialog by remember { mutableStateOf(false) }
    var showStaffDialog by remember { mutableStateOf(false) }
    var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<Subject?>(null) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Departments
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Departments (${data.departments.size})", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(onClick = { showDeptDialog = true }) {
                    Icon(Icons.Default.Business, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Dept")
                }
            }
        }
        items(data.departments, key = { it.id.ifBlank { it.code } }) { dept ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${dept.code} — ${dept.name}", style = MaterialTheme.typography.titleMedium)
                        Text("HOD: ${dept.headName} • ${dept.coursesCount} Courses", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { viewModel.deleteDepartment(dept) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete department", tint = CrimsonAbsent)
                    }
                }
            }
        }

        // Staff
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Staff Accounts (${data.staff.size})", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { editingStaff = null; showStaffDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Staff")
                }
            }
        }
        items(data.staff, key = { it.id.ifBlank { it.staffCode } }) { member ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(member.fullName, style = MaterialTheme.typography.titleMedium)
                            StatusBadge(if (member.active) "ACTIVE" else "INACTIVE")
                        }
                        Text("${member.staffCode} • ${member.departmentCode} • ${member.designation}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text("${member.email} • ${member.mobile}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { editingStaff = member; showStaffDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit staff")
                    }
                    IconButton(onClick = { viewModel.deleteStaff(member) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete staff", tint = CrimsonAbsent)
                    }
                }
            }
        }

        // Subjects
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Subjects & Staff Allocation (${data.subjects.size})", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { editingSubject = null; showSubjectDialog = true }) {
                    Icon(Icons.Default.Book, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Subject")
                }
            }
        }
        items(data.subjects, key = { it.id.ifBlank { it.subjectCode } }) { sub ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${sub.subjectCode}: ${sub.name}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, false))
                            StatusBadge(sub.subjectType)
                        }
                        Text("${sub.departmentCode} Sem ${sub.semester} • ${sub.credits} Credits • Planned: ${sub.plannedClasses} classes", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Assigned: ${sub.assignedStaffName} (${sub.assignedStaffId})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { editingSubject = sub; showSubjectDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit subject")
                    }
                    IconButton(onClick = { viewModel.deleteSubject(sub) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete subject", tint = CrimsonAbsent)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showDeptDialog) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var hod by remember { mutableStateOf("") }
        var courses by remember { mutableStateOf("2") }
        AlertDialog(
            onDismissRequest = { showDeptDialog = false },
            title = { Text("Add Department") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code (e.g. IT)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Department Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hod, onValueChange = { hod = it }, label = { Text("Head of Department") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = courses, onValueChange = { courses = it }, label = { Text("Courses Count") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addDepartment(name, code, hod, courses.toLongOrNull() ?: 1L)
                    showDeptDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showDeptDialog = false }) { Text("Cancel") } }
        )
    }

    if (showStaffDialog) {
        var code by remember { mutableStateOf(editingStaff?.staffCode ?: "STF-${104 + data.staff.size}") }
        var name by remember { mutableStateOf(editingStaff?.fullName ?: "") }
        var email by remember { mutableStateOf(editingStaff?.email ?: "") }
        var mobile by remember { mutableStateOf(editingStaff?.mobile ?: "") }
        var dept by remember { mutableStateOf(editingStaff?.departmentCode ?: (data.departments.firstOrNull()?.code ?: "CSE")) }
        var desig by remember { mutableStateOf(editingStaff?.designation ?: "Assistant Professor") }
        var pwd by remember { mutableStateOf(if (editingStaff == null) "Staff@123" else "") }
        var active by remember { mutableStateOf(editingStaff?.active ?: true) }
        AlertDialog(
            onDismissRequest = { showStaffDialog = false },
            title = { Text(if (editingStaff == null) "Add Staff Member" else "Edit Staff (${editingStaff?.staffCode})") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, enabled = editingStaff == null, label = { Text("Staff ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dept, onValueChange = { dept = it }, label = { Text("Department Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desig, onValueChange = { desig = it }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = pwd, onValueChange = { pwd = it }, label = { Text(if (editingStaff == null) "Password" else "New Password (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Account Active")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveStaff(editingStaff?.id, code, name, email, mobile, dept, desig, pwd.takeIf { it.isNotBlank() }, active)
                    showStaffDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showStaffDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSubjectDialog) {
        var code by remember { mutableStateOf(editingSubject?.subjectCode ?: "") }
        var name by remember { mutableStateOf(editingSubject?.name ?: "") }
        var dept by remember { mutableStateOf(editingSubject?.departmentCode ?: (data.departments.firstOrNull()?.code ?: "CSE")) }
        var sem by remember { mutableStateOf((editingSubject?.semester ?: 5L).toString()) }
        var credits by remember { mutableStateOf((editingSubject?.credits ?: 4L).toString()) }
        var subType by remember { mutableStateOf(editingSubject?.subjectType ?: SubjectType.THEORY.name) }
        var planned by remember { mutableStateOf((editingSubject?.plannedClasses ?: 45L).toString()) }
        var selectedStaff by remember {
            mutableStateOf(
                data.staff.firstOrNull { it.staffCode == editingSubject?.assignedStaffId } ?: data.staff.firstOrNull()
            )
        }
        AlertDialog(
            onDismissRequest = { showSubjectDialog = false },
            title = { Text(if (editingSubject == null) "Add Subject" else "Edit ${editingSubject?.subjectCode}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Subject Code (e.g. CS505)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Subject Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = dept, onValueChange = { dept = it }, label = { Text("Dept") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sem, onValueChange = { sem = it }, label = { Text("Sem") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = credits, onValueChange = { credits = it }, label = { Text("Credits") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = planned, onValueChange = { planned = it }, label = { Text("Planned") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Type", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubjectType.entries.forEach { t ->
                            FilterChip(selected = subType == t.name, onClick = { subType = t.name }, label = { Text(t.label) })
                        }
                    }
                    Text("Assign Staff", style = MaterialTheme.typography.labelLarge)
                    data.staff.forEach { st ->
                        FilterChip(
                            selected = selectedStaff?.staffCode == st.staffCode,
                            onClick = { selectedStaff = st },
                            label = { Text("${st.fullName} (${st.staffCode})") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val staffMember = selectedStaff
                    if (staffMember != null && code.isNotBlank() && name.isNotBlank()) {
                        viewModel.saveSubject(
                            editingSubject?.id, code, name, dept,
                            sem.toLongOrNull() ?: 5L, credits.toLongOrNull() ?: 4L,
                            subType, staffMember, planned.toLongOrNull() ?: 45L
                        )
                        showSubjectDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSubjectDialog = false }) { Text("Cancel") } }
        )
    }
}
