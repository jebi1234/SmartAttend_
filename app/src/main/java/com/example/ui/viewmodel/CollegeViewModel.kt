package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CollegeRepository
import com.example.data.firebase.PasswordHasher
import com.example.data.model.AcademicEvent
import com.example.data.model.AppNotification
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AttendanceStatus
import com.example.data.model.AuditLog
import com.example.data.model.CollegeSettings
import com.example.data.model.CorrectionRequest
import com.example.data.model.Department
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveType
import com.example.data.model.MarkedVia
import com.example.data.model.StaffMember
import com.example.data.model.Student
import com.example.data.model.Subject
import com.example.data.model.TimetableSlot
import com.example.data.model.UserRole
import com.example.util.ImportedStudentRow
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CollegeData(
    val settings: CollegeSettings? = null,
    val departments: List<Department> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val students: List<Student> = emptyList(),
    val sessions: List<AttendanceSession> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val timetable: List<TimetableSlot> = emptyList(),
    val calendar: List<AcademicEvent> = emptyList(),
    val leaveRequests: List<LeaveRequest> = emptyList(),
    val corrections: List<CorrectionRequest> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList()
)

sealed interface PortalSession {
    data object Unselected : PortalSession
    data class Admin(val username: String) : PortalSession
    data class Staff(val staffId: String) : PortalSession
    data class StudentUser(val rollNumber: String) : PortalSession
}

class CollegeViewModel(
    private val repository: CollegeRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _portalSession = MutableStateFlow<PortalSession>(PortalSession.Unselected)
    val portalSession: StateFlow<PortalSession> = _portalSession.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        throw rootError
    }

    private val coreAcademicFlow = combine(
        repository.observeSettings().unwrapFirestoreErrors("settings"),
        repository.observeDepartments().unwrapFirestoreErrors("departments"),
        repository.observeSubjects().unwrapFirestoreErrors("subjects"),
        repository.observeStaff().unwrapFirestoreErrors("staff"),
        repository.observeStudents().unwrapFirestoreErrors("students")
    ) { settings, depts, subjects, staff, students ->
        CollegeData(
            settings = settings,
            departments = depts.sortedBy { it.code },
            subjects = subjects.sortedBy { it.subjectCode },
            staff = staff.sortedBy { it.staffCode },
            students = students.sortedBy { it.rollNumber }
        )
    }

    private val attendanceOpsFlow = combine(
        repository.observeSessions().unwrapFirestoreErrors("sessions"),
        repository.observeAttendance().unwrapFirestoreErrors("attendance"),
        repository.observeTimetable().unwrapFirestoreErrors("timetable"),
        repository.observeCalendar().unwrapFirestoreErrors("calendar")
    ) { sessions, attendance, timetable, calendar ->
        listOf(sessions, attendance, timetable, calendar)
    }

    private val workflowFlow = combine(
        repository.observeLeaveRequests().unwrapFirestoreErrors("leave_requests"),
        repository.observeCorrections().unwrapFirestoreErrors("corrections"),
        repository.observeNotifications().unwrapFirestoreErrors("notifications"),
        repository.observeAuditLogs().unwrapFirestoreErrors("audit_logs")
    ) { leaves, corrections, notifications, logs ->
        listOf(leaves, corrections, notifications, logs)
    }

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<UiState<CollegeData>> = combine(
        coreAcademicFlow,
        attendanceOpsFlow,
        workflowFlow
    ) { core, ops, wf ->
        core.copy(
            sessions = (ops[0] as List<AttendanceSession>).sortedByDescending { it.sessionDate },
            attendance = (ops[1] as List<AttendanceRecord>).sortedByDescending { it.sessionDate },
            timetable = ops[2] as List<TimetableSlot>,
            calendar = (ops[3] as List<AcademicEvent>).sortedBy { it.eventDate },
            leaveRequests = (wf[0] as List<LeaveRequest>).sortedByDescending { it.fromDate },
            corrections = (wf[1] as List<CorrectionRequest>).sortedByDescending { it.sessionDate },
            notifications = (wf[2] as List<AppNotification>).sortedBy { it.read },
            auditLogs = (wf[3] as List<AuditLog>).sortedByDescending { it.createdAt?.seconds ?: 0L }
        )
    }
        .map<CollegeData, UiState<CollegeData>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.e(TAG, "College stream failed for uid=$currentUserId", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load college database"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    init {
        seedIfNeeded()
    }

    fun seedIfNeeded() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.seedInitialCollegeDataIfEmpty()
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to initialize data" }
            _isBusy.value = false
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showMessage(msg: String) {
        _feedbackMessage.value = msg
    }

    fun logoutPortal() {
        _portalSession.value = PortalSession.Unselected
    }

    fun loginToPortal(
        role: UserRole,
        identifier: String,
        password: String,
        data: CollegeData
    ): Result<Unit> {
        val cleanId = identifier.trim()
        if (cleanId.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter both ID and password"))
        }
        return when (role) {
            UserRole.ADMIN -> {
                val settings = data.settings
                    ?: return Result.failure(IllegalStateException("College settings not loaded yet"))
                if (!settings.adminUsername.equals(cleanId, ignoreCase = true) ||
                    !PasswordHasher.verifyPassword(password, settings.adminPasswordHash)
                ) {
                    Result.failure(IllegalArgumentException("Invalid Admin username or password"))
                } else {
                    _portalSession.value = PortalSession.Admin(settings.adminUsername)
                    Result.success(Unit)
                }
            }
            UserRole.STAFF -> {
                val member = data.staff.firstOrNull { it.staffCode.equals(cleanId, ignoreCase = true) }
                    ?: return Result.failure(IllegalArgumentException("Staff ID '$cleanId' not found"))
                if (!member.active) {
                    return Result.failure(IllegalStateException("This staff account is deactivated"))
                }
                if (!PasswordHasher.verifyPassword(password, member.passwordHash)) {
                    Result.failure(IllegalArgumentException("Incorrect staff password"))
                } else {
                    _portalSession.value = PortalSession.Staff(member.staffCode)
                    Result.success(Unit)
                }
            }
            UserRole.STUDENT -> {
                val stu = data.students.firstOrNull { it.rollNumber.equals(cleanId, ignoreCase = true) }
                    ?: return Result.failure(IllegalArgumentException("Roll number '$cleanId' not found"))
                if (!stu.active) {
                    return Result.failure(IllegalStateException("This student account is deactivated"))
                }
                if (!PasswordHasher.verifyPassword(password, stu.passwordHash)) {
                    Result.failure(IllegalArgumentException("Incorrect student password"))
                } else {
                    _portalSession.value = PortalSession.StudentUser(stu.rollNumber)
                    Result.success(Unit)
                }
            }
        }
    }

    fun resetPortalPassword(role: UserRole, identifier: String, newPassword: String, data: CollegeData) {
        viewModelScope.launch {
            val cleanId = identifier.trim()
            val docId = when (role) {
                UserRole.ADMIN -> "config"
                UserRole.STAFF -> data.staff.firstOrNull { it.staffCode.equals(cleanId, ignoreCase = true) }?.id
                UserRole.STUDENT -> data.students.firstOrNull { it.rollNumber.equals(cleanId, ignoreCase = true) }?.id
            }
            if (docId == null) {
                _feedbackMessage.value = "Account '$cleanId' not found for ${role.label}"
                return@launch
            }
            _isBusy.value = true
            repository.resetPortalPassword(role.name, docId, newPassword, cleanId)
                .onSuccess { _feedbackMessage.value = "Password reset successfully for $cleanId" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Password reset failed" }
            _isBusy.value = false
        }
    }

    fun updatePolicy(collegeName: String, academicYear: String, minPct: Long, lockHours: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updatePolicySettings(collegeName, academicYear, minPct, lockHours, "Admin")
                .onSuccess { _feedbackMessage.value = "Institution policy updated ($minPct% min attendance)" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Update failed" }
            _isBusy.value = false
        }
    }

    fun addDepartment(name: String, code: String, headName: String, coursesCount: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addDepartment(name, code, headName, coursesCount)
                .onSuccess { _feedbackMessage.value = "Department $code saved" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save department" }
            _isBusy.value = false
        }
    }

    fun deleteDepartment(dept: Department) {
        viewModelScope.launch {
            repository.deleteDepartment(dept.id, dept.code)
                .onSuccess { _feedbackMessage.value = "Deleted ${dept.code}" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun saveSubject(
        existingId: String?,
        subjectCode: String,
        name: String,
        departmentCode: String,
        semester: Long,
        credits: Long,
        subjectType: String,
        staff: StaffMember,
        plannedClasses: Long
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveSubject(
                existingId, subjectCode, name, departmentCode, semester, credits,
                subjectType, staff.staffCode, staff.fullName, plannedClasses
            )
                .onSuccess { _feedbackMessage.value = "Subject $subjectCode assigned to ${staff.fullName}" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save subject" }
            _isBusy.value = false
        }
    }

    fun deleteSubject(sub: Subject) {
        viewModelScope.launch {
            repository.deleteSubject(sub.id, sub.subjectCode)
                .onSuccess { _feedbackMessage.value = "Subject ${sub.subjectCode} deleted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun saveStaff(
        existingId: String?,
        staffCode: String,
        fullName: String,
        email: String,
        mobile: String,
        departmentCode: String,
        designation: String,
        rawPassword: String?,
        active: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveStaff(existingId, staffCode, fullName, email, mobile, departmentCode, designation, rawPassword, active)
                .onSuccess { _feedbackMessage.value = "Staff $staffCode saved" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save staff" }
            _isBusy.value = false
        }
    }

    fun deleteStaff(staff: StaffMember) {
        viewModelScope.launch {
            repository.deleteStaff(staff.id, staff.staffCode)
                .onSuccess { _feedbackMessage.value = "Staff ${staff.staffCode} removed" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun saveStudent(
        existingId: String?,
        rollNumber: String,
        fullName: String,
        email: String,
        mobile: String,
        gender: String,
        dateOfBirth: String,
        departmentCode: String,
        course: String,
        year: Long,
        semester: Long,
        section: String,
        academicYear: String,
        admissionDate: String,
        parentName: String,
        parentContact: String,
        address: String,
        rawPassword: String?,
        active: Boolean,
        existingStudents: List<Student>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveStudent(
                existingId, rollNumber, fullName, email, mobile, gender, dateOfBirth,
                departmentCode, course, year, semester, section, academicYear, admissionDate,
                parentName, parentContact, address, rawPassword, active, existingStudents
            )
                .onSuccess { _feedbackMessage.value = "Student $rollNumber saved" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save student" }
            _isBusy.value = false
        }
    }

    fun bulkImportStudents(rows: List<ImportedStudentRow>, existingStudents: List<Student>) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.bulkImportStudents(rows, existingStudents)
                .onSuccess { count -> _feedbackMessage.value = "Imported $count new students" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Bulk import failed" }
            _isBusy.value = false
        }
    }

    fun deleteStudent(student: Student) {
        viewModelScope.launch {
            repository.deleteStudent(student.id, student.rollNumber)
                .onSuccess { _feedbackMessage.value = "Student ${student.rollNumber} deleted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun submitAttendance(
        subject: Subject,
        section: String,
        sessionDate: String,
        periodNumber: Long,
        staffCode: String,
        staffName: String,
        studentStatuses: Map<Student, AttendanceStatus>,
        markedVia: MarkedVia,
        data: CollegeData,
        isAdminOverride: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitAttendanceSession(
                subject, section, sessionDate, periodNumber, staffCode, staffName,
                studentStatuses, markedVia, data.sessions, data.attendance, data.calendar, isAdminOverride
            )
                .onSuccess { _feedbackMessage.value = "Attendance saved for ${subject.subjectCode} ($sessionDate P$periodNumber)" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Attendance submission failed" }
            _isBusy.value = false
        }
    }

    fun toggleSessionLock(session: AttendanceSession, lock: Boolean, actorName: String) {
        viewModelScope.launch {
            repository.toggleSessionLock(session, lock, actorName)
                .onSuccess { _feedbackMessage.value = if (lock) "Session locked" else "Session unlocked" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update lock" }
        }
    }

    fun toggleSessionCancelled(session: AttendanceSession, cancelled: Boolean, actorName: String) {
        viewModelScope.launch {
            repository.toggleSessionCancelled(session, cancelled, actorName)
                .onSuccess { _feedbackMessage.value = if (cancelled) "Class marked cancelled (excluded from %)" else "Class restored" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update class" }
        }
    }

    fun toggleQrSession(
        subject: Subject,
        section: String,
        sessionDate: String,
        periodNumber: Long,
        staffCode: String,
        staffName: String,
        studentsInClass: List<Student>,
        data: CollegeData,
        activate: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.startOrStopQrSession(
                subject, section, sessionDate, periodNumber, staffCode, staffName,
                studentsInClass, data.sessions, data.attendance, activate
            )
                .onSuccess { token ->
                    _feedbackMessage.value = if (activate) "QR Live! Code: $token" else "QR session closed"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "QR session error" }
            _isBusy.value = false
        }
    }

    fun studentQrCheckIn(token: String, student: Student, data: CollegeData) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.studentQrCheckIn(token, student, data.sessions, data.attendance)
                .onSuccess { msg -> _feedbackMessage.value = msg }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "QR Check-in failed" }
            _isBusy.value = false
        }
    }

    fun addTimetableSlot(slot: TimetableSlot) {
        viewModelScope.launch {
            repository.addTimetableSlot(slot)
                .onSuccess { _feedbackMessage.value = "Timetable slot added" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to add slot" }
        }
    }

    fun deleteTimetableSlot(slotId: String) {
        viewModelScope.launch {
            repository.deleteTimetableSlot(slotId)
        }
    }

    fun addCalendarEvent(event: AcademicEvent) {
        viewModelScope.launch {
            repository.addCalendarEvent(event)
                .onSuccess { _feedbackMessage.value = "Calendar event added" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to add event" }
        }
    }

    fun deleteCalendarEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteCalendarEvent(eventId)
        }
    }

    fun submitLeaveRequest(student: Student, fromDate: String, toDate: String, leaveType: LeaveType, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitLeaveRequest(student, fromDate, toDate, leaveType, reason)
                .onSuccess { _feedbackMessage.value = "Leave request submitted for review" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Submission failed" }
            _isBusy.value = false
        }
    }

    fun reviewLeaveRequest(leave: LeaveRequest, approved: Boolean, reviewerName: String, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.reviewLeaveRequest(leave, approved, reviewerName, note)
                .onSuccess { _feedbackMessage.value = if (approved) "Leave approved" else "Leave rejected" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Review failed" }
            _isBusy.value = false
        }
    }

    fun submitCorrectionRequest(student: Student, record: AttendanceRecord, requested: AttendanceStatus, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitCorrectionRequest(student, record, requested, reason)
                .onSuccess { _feedbackMessage.value = "Correction request submitted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Submission failed" }
            _isBusy.value = false
        }
    }

    fun reviewCorrectionRequest(corr: CorrectionRequest, approved: Boolean, reviewerName: String, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.reviewCorrectionRequest(corr, approved, reviewerName, note)
                .onSuccess { _feedbackMessage.value = if (approved) "Correction approved & attendance updated" else "Correction rejected" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Review failed" }
            _isBusy.value = false
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notifId)
        }
    }

    fun dispatchShortageAlerts(students: List<Student>, pctMap: Map<String, Double>, minPercent: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.dispatchShortageAndParentAlerts(students, pctMap, minPercent, "Admin")
                .onSuccess { cnt ->
                    _feedbackMessage.value = if (cnt > 0) "Sent $cnt student & parent shortage alerts" else "No students below $minPercent%"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Alert dispatch failed" }
            _isBusy.value = false
        }
    }

    private companion object {
        const val TAG = "CollegeViewModel"
    }
}
