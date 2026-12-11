package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AcademicEvent
import com.example.data.model.AcademicEventType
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
import com.example.data.model.RequestStatus
import com.example.data.model.StaffMember
import com.example.data.model.Student
import com.example.data.model.Subject
import com.example.data.model.SubjectType
import com.example.data.model.TimetableSlot
import com.example.util.ImportedStudentRow
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CollegeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeCollection(collectionName: String): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$collectionName"
        emitAll(
            userRoot(uid).collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(): Flow<CollegeSettings?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/settings/config"
        emitAll(
            userRoot(uid).collection("settings").document("config")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CollegeSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDepartments(): Flow<List<Department>> = observeCollection("departments")
    fun observeSubjects(): Flow<List<Subject>> = observeCollection("subjects")
    fun observeStaff(): Flow<List<StaffMember>> = observeCollection("staff")
    fun observeStudents(): Flow<List<Student>> = observeCollection("students")
    fun observeSessions(): Flow<List<AttendanceSession>> = observeCollection("sessions")
    fun observeAttendance(): Flow<List<AttendanceRecord>> = observeCollection("attendance")
    fun observeTimetable(): Flow<List<TimetableSlot>> = observeCollection("timetable")
    fun observeCalendar(): Flow<List<AcademicEvent>> = observeCollection("calendar")
    fun observeLeaveRequests(): Flow<List<LeaveRequest>> = observeCollection("leave_requests")
    fun observeCorrections(): Flow<List<CorrectionRequest>> = observeCollection("corrections")
    fun observeNotifications(): Flow<List<AppNotification>> = observeCollection("notifications")
    fun observeAuditLogs(): Flow<List<AuditLog>> = observeCollection("audit_logs")

    suspend fun seedInitialCollegeDataIfEmpty(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/config"
        return try {
            val uid = requireUserId()
            val root = userRoot(uid)
            val configRef = root.collection("settings").document("config")
            path = configRef.path
            val existing = configRef.get().await()
            if (existing.exists() && existing.getBoolean("seeded") == true) {
                return Result.success(Unit)
            }

            val batch = db.batch()
            val adminHash = PasswordHasher.hashPassword("Admin@123")
            val staffHash = PasswordHasher.hashPassword("Staff@123")
            val studentHash = PasswordHasher.hashPassword("Student@123")

            batch.set(
                configRef,
                CollegeSettings(
                    userId = uid,
                    collegeName = "Apex Institute of Engineering & Technology",
                    academicYear = "2025-2026",
                    minAttendancePercent = 75L,
                    lockWindowHours = 24L,
                    adminUsername = "admin",
                    adminPasswordHash = adminHash,
                    seeded = true
                ).toCreateMap()
            )

            // Departments
            val depts = listOf(
                "dept_cse" to Department(userId = uid, name = "Computer Science & Engineering", code = "CSE", headName = "Dr. Kavita Rao", coursesCount = 2L),
                "dept_ece" to Department(userId = uid, name = "Electronics & Communication", code = "ECE", headName = "Dr. Vikram Menon", coursesCount = 2L),
                "dept_me" to Department(userId = uid, name = "Mechanical Engineering", code = "ME", headName = "Dr. Rajesh Nair", coursesCount = 1L)
            )
            depts.forEach { (id, d) -> batch.set(root.collection("departments").document(id), d.toCreateMap()) }

            // Staff
            val staffList = listOf(
                "staff_101" to StaffMember(userId = uid, staffCode = "STF-101", fullName = "Prof. Ananya Sharma", email = "ananya.sharma@apex.edu", mobile = "9820011223", departmentCode = "CSE", designation = "Associate Professor", passwordHash = staffHash, active = true),
                "staff_102" to StaffMember(userId = uid, staffCode = "STF-102", fullName = "Dr. Rohan Deshmukh", email = "rohan.d@apex.edu", mobile = "9820011224", departmentCode = "CSE", designation = "Professor", passwordHash = staffHash, active = true),
                "staff_103" to StaffMember(userId = uid, staffCode = "STF-103", fullName = "Prof. Meera Iyer", email = "meera.iyer@apex.edu", mobile = "9820011225", departmentCode = "ECE", designation = "Assistant Professor", passwordHash = staffHash, active = true)
            )
            staffList.forEach { (id, s) -> batch.set(root.collection("staff").document(id), s.toCreateMap()) }

            // Subjects
            val subjects = listOf(
                "sub_cs501" to Subject(userId = uid, subjectCode = "CS501", name = "Data Structures & Algorithms", departmentCode = "CSE", semester = 5L, credits = 4L, subjectType = SubjectType.THEORY.name, assignedStaffId = "STF-101", assignedStaffName = "Prof. Ananya Sharma", plannedClasses = 45L),
                "sub_cs502" to Subject(userId = uid, subjectCode = "CS502", name = "Database Management Systems", departmentCode = "CSE", semester = 5L, credits = 4L, subjectType = SubjectType.THEORY.name, assignedStaffId = "STF-101", assignedStaffName = "Prof. Ananya Sharma", plannedClasses = 42L),
                "sub_cs503" to Subject(userId = uid, subjectCode = "CS503", name = "Operating Systems Lab", departmentCode = "CSE", semester = 5L, credits = 2L, subjectType = SubjectType.LAB.name, assignedStaffId = "STF-102", assignedStaffName = "Dr. Rohan Deshmukh", plannedClasses = 30L),
                "sub_cs504" to Subject(userId = uid, subjectCode = "CS504", name = "Computer Networks", departmentCode = "CSE", semester = 5L, credits = 3L, subjectType = SubjectType.THEORY.name, assignedStaffId = "STF-102", assignedStaffName = "Dr. Rohan Deshmukh", plannedClasses = 40L),
                "sub_ec501" to Subject(userId = uid, subjectCode = "EC501", name = "Digital Signal Processing", departmentCode = "ECE", semester = 5L, credits = 4L, subjectType = SubjectType.THEORY.name, assignedStaffId = "STF-103", assignedStaffName = "Prof. Meera Iyer", plannedClasses = 45L),
                "sub_ec502" to Subject(userId = uid, subjectCode = "EC502", name = "Embedded Systems", departmentCode = "ECE", semester = 5L, credits = 3L, subjectType = SubjectType.ELECTIVE.name, assignedStaffId = "STF-103", assignedStaffName = "Prof. Meera Iyer", plannedClasses = 38L)
            )
            subjects.forEach { (id, sub) -> batch.set(root.collection("subjects").document(id), sub.toCreateMap()) }

            // Students (8 CSE + 4 ECE)
            val students = listOf(
                "stu_cs01" to Student(userId = uid, rollNumber = "CS2024001", fullName = "Aarav Patel", email = "aarav.patel@apex.edu", mobile = "9876541001", gender = "Male", dateOfBirth = "2005-03-14", departmentCode = "CSE", course = "B.Tech CSE", year = 3L, semester = 5L, section = "A", academicYear = "2025-2026", admissionDate = "2024-08-01", parentName = "Ramesh Patel", parentContact = "9876501001", address = "Block B, Campus Hostel", passwordHash = studentHash, active = true),
                "stu_cs02" to Student(userId = uid, rollNumber = "CS2024002", fullName = "Diya Kulkarni", email = "diya.k@apex.edu", mobile = "9876541002", gender = "Female", dateOfBirth = "2005-07-22", departmentCode = "CSE", course = "B.Tech CSE", year = 3L, semester = 5L, section = "A", academicYear = "2025-2026", admissionDate = "2024-08-01", parentName = "Sunita Kulkarni", parentContact = "9876501002", address = "14 Lakeview Road", passwordHash = studentHash, active = true),
                "stu_cs03" to Student(userId = uid, rollNumber = "CS2024003", fullName = "Kabir Verma", email = "kabir.v@apex.edu", mobile = "9876541003", gender = "Male", dateOfBirth = "2005-01-09", departmentCode = "CSE", course = "B.Tech CSE", year = 3L, semester = 5L, section = "A", academicYear = "2025-2026", admissionDate = "2024-08-01", parentName = "Sanjay Verma", parentContact = "9876501003", address = "22 MG Avenue", passwordHash = studentHash, active = true),
                "stu_cs04" to Student(userId = uid, rollNumber = "CS2024004", fullName = "Sneha Reddy", email = "sneha.r@apex.edu", mobile = "9876541004", gender = "Female", dateOfBirth = "2005-11-02", departmentCode = "CSE", course = "B.Tech CSE", year = 3L, semester = 5L, section = "A", academicYear = "2025-2026", admissionDate = "2024-08-01", parentName = "Prakash Reddy", parentContact = "9876501004", address = "Girls Hostel Wing 2", passwordHash = studentHash, active = true),
                "stu_cs05" to Student(userId = uid, rollNumber = "CS2024005", fullName = "Ishaan Gupta", email = "ishaan.g@apex.edu", mobile = "9876541005", gender = "Male", dateOfBirth = "2005-09-18", departmentCode = "CSE", course = "B.Tech CSE", year = 3L, semester = 5L, section = "A", academicYear = "2025-2026", admissionDate = "2024-08-01", parentName = "Alok Gupta", parentContact = "9876501005", address = "7 Park Street", passwordHash = studentHash, active = true),
                "stu_cs06" to Student(userId = uid, rollNumber = "CS2024006", fullName = "Riya Chatterjee", email = "riya.c@apex.edu", mobile = "9876541006", gender = "Female", dateOfBirth = "2005-04-27", departmentCode = "CSE", course = "B.Tech CSE", year = 3L, semester = 5L, section = "A", academicYear = "2025-2026", admissionDate = "2024-08-01", parentName = "Subhash Chatterjee", parentContact = "9876501006", address = "Girls Hostel Wing 1", passwordHash = studentHash, active = true),
                "stu_ec01" to Student(userId = uid, rollNumber = "EC2024001", fullName = "Vivaan Joshi", email = "vivaan.j@apex.edu", mobile = "9876542001", gender = "Male", dateOfBirth = "2005-06-12", departmentCode = "ECE", course = "B.Tech ECE", year = 3L, semester = 5L, section = "A", academicYear = "2025-2026", admissionDate = "2024-08-01", parentName = "Mahesh Joshi", parentContact = "9876502001", address = "Block A Hostel", passwordHash = studentHash, active = true),
                "stu_ec02" to Student(userId = uid, rollNumber = "EC2024002", fullName = "Tanya Malhotra", email = "tanya.m@apex.edu", mobile = "9876542002", gender = "Female", dateOfBirth = "2005-08-30", departmentCode = "ECE", course = "B.Tech ECE", year = 3L, semester = 5L, section = "A", academicYear = "2025-2026", admissionDate = "2024-08-01", parentName = "Neha Malhotra", parentContact = "9876502002", address = "9 Sunrise Enclave", passwordHash = studentHash, active = true),
                "stu_ec03" to Student(userId = uid, rollNumber = "EC2024003", fullName = "Aditya Nair", email = "aditya.n@apex.edu", mobile = "9876542003", gender = "Male", dateOfBirth = "2005-12-05", departmentCode = "ECE", course = "B.Tech ECE", year = 3L, semester = 5L, section = "A", academicYear = "2025-2026", admissionDate = "2024-08-01", parentName = "Suresh Nair", parentContact = "9876502003", address = "Block C Hostel", passwordHash = studentHash, active = true)
            )
            students.forEach { (id, stu) -> batch.set(root.collection("students").document(id), stu.toCreateMap()) }

            // Historical Sessions + Attendance Records
            val cseStudents = students.filter { it.second.departmentCode == "CSE" }.map { it.second }
            val sessionSpecs = listOf(
                Triple("sess_1", "sub_cs501", "2026-12-07") to listOf("PRESENT", "PRESENT", "ABSENT", "PRESENT", "PRESENT", "PRESENT"),
                Triple("sess_2", "sub_cs501", "2026-12-08") to listOf("PRESENT", "PRESENT", "ABSENT", "PRESENT", "ON_LEAVE", "PRESENT"),
                Triple("sess_3", "sub_cs501", "2026-12-09") to listOf("PRESENT", "PRESENT", "ABSENT", "PRESENT", "PRESENT", "PRESENT"),
                Triple("sess_4", "sub_cs502", "2026-12-08") to listOf("ABSENT", "PRESENT", "ABSENT", "PRESENT", "PRESENT", "PRESENT"),
                Triple("sess_5", "sub_cs502", "2026-12-09") to listOf("ABSENT", "PRESENT", "PRESENT", "PRESENT", "PRESENT", "ABSENT"),
                Triple("sess_6", "sub_cs502", "2026-12-10") to listOf("PRESENT", "PRESENT", "ABSENT", "PRESENT", "PRESENT", "PRESENT"),
                Triple("sess_7", "sub_cs503", "2026-12-09") to listOf("PRESENT", "PRESENT", "PRESENT", "PRESENT", "ABSENT", "PRESENT"),
                Triple("sess_8", "sub_cs504", "2026-12-10") to listOf("PRESENT", "PRESENT", "ABSENT", "ON_LEAVE", "PRESENT", "PRESENT")
            )

            sessionSpecs.forEachIndexed { idx, (meta, statuses) ->
                val (sessId, subDocId, date) = meta
                val subject = subjects.first { it.first == subDocId }.second
                val period = ((idx % 4) + 1).toLong()
                val sessionKey = "${subject.subjectCode}_${date}_P${period}_A"
                val presentCnt = statuses.count { it == "PRESENT" }.toLong()
                val absentCnt = statuses.count { it == "ABSENT" }.toLong()
                val leaveCnt = statuses.count { it == "ON_LEAVE" }.toLong()

                batch.set(
                    root.collection("sessions").document(sessId),
                    AttendanceSession(
                        userId = uid,
                        departmentCode = subject.departmentCode,
                        semester = subject.semester,
                        section = "A",
                        subjectId = subDocId,
                        subjectCode = subject.subjectCode,
                        subjectName = subject.name,
                        staffCode = subject.assignedStaffId,
                        staffName = subject.assignedStaffName,
                        sessionDate = date,
                        periodNumber = period,
                        sessionKey = sessionKey,
                        qrToken = "",
                        qrActive = false,
                        locked = idx < 4,
                        cancelled = false,
                        presentCount = presentCnt,
                        absentCount = absentCnt,
                        leaveCount = leaveCnt,
                        totalStudents = cseStudents.size.toLong(),
                        lastModifiedBy = subject.assignedStaffName
                    ).toCreateMap()
                )

                cseStudents.forEachIndexed { sIdx, student ->
                    val recId = "${sessId}_${student.rollNumber}"
                    val st = statuses.getOrElse(sIdx) { "PRESENT" }
                    batch.set(
                        root.collection("attendance").document(recId),
                        AttendanceRecord(
                            userId = uid,
                            sessionId = sessId,
                            sessionKey = sessionKey,
                            studentRoll = student.rollNumber,
                            studentName = student.fullName,
                            subjectId = subDocId,
                            subjectCode = subject.subjectCode,
                            subjectName = subject.name,
                            departmentCode = subject.departmentCode,
                            semester = subject.semester,
                            section = "A",
                            sessionDate = date,
                            periodNumber = period,
                            status = st,
                            markedVia = MarkedVia.MANUAL.name,
                            markedBy = subject.assignedStaffName
                        ).toCreateMap()
                    )
                }
            }

            // ECE session
            val eceStudents = students.filter { it.second.departmentCode == "ECE" }.map { it.second }
            val ecSub = subjects.first { it.first == "sub_ec501" }.second
            batch.set(
                root.collection("sessions").document("sess_ec1"),
                AttendanceSession(
                    userId = uid,
                    departmentCode = "ECE",
                    semester = 5L,
                    section = "A",
                    subjectId = "sub_ec501",
                    subjectCode = ecSub.subjectCode,
                    subjectName = ecSub.name,
                    staffCode = ecSub.assignedStaffId,
                    staffName = ecSub.assignedStaffName,
                    sessionDate = "2026-12-10",
                    periodNumber = 1L,
                    sessionKey = "EC501_2026-12-10_P1_A",
                    qrToken = "",
                    qrActive = false,
                    locked = false,
                    cancelled = false,
                    presentCount = 2L,
                    absentCount = 1L,
                    leaveCount = 0L,
                    totalStudents = eceStudents.size.toLong(),
                    lastModifiedBy = ecSub.assignedStaffName
                ).toCreateMap()
            )
            eceStudents.forEachIndexed { i, stu ->
                batch.set(
                    root.collection("attendance").document("sess_ec1_${stu.rollNumber}"),
                    AttendanceRecord(
                        userId = uid,
                        sessionId = "sess_ec1",
                        sessionKey = "EC501_2026-12-10_P1_A",
                        studentRoll = stu.rollNumber,
                        studentName = stu.fullName,
                        subjectId = "sub_ec501",
                        subjectCode = ecSub.subjectCode,
                        subjectName = ecSub.name,
                        departmentCode = "ECE",
                        semester = 5L,
                        section = "A",
                        sessionDate = "2026-12-10",
                        periodNumber = 1L,
                        status = if (i == 2) "ABSENT" else "PRESENT",
                        markedVia = MarkedVia.MANUAL.name,
                        markedBy = ecSub.assignedStaffName
                    ).toCreateMap()
                )
            }

            // Timetable
            val slots = listOf(
                "tt_1" to TimetableSlot(userId = uid, dayOfWeek = "MON", periodNumber = 1L, timeRange = "09:00 - 09:50", departmentCode = "CSE", semester = 5L, section = "A", subjectCode = "CS501", subjectName = "Data Structures & Algorithms", staffCode = "STF-101", staffName = "Prof. Ananya Sharma", roomNumber = "CS-201"),
                "tt_2" to TimetableSlot(userId = uid, dayOfWeek = "MON", periodNumber = 2L, timeRange = "10:00 - 10:50", departmentCode = "CSE", semester = 5L, section = "A", subjectCode = "CS502", subjectName = "Database Management Systems", staffCode = "STF-101", staffName = "Prof. Ananya Sharma", roomNumber = "CS-201"),
                "tt_3" to TimetableSlot(userId = uid, dayOfWeek = "TUE", periodNumber = 1L, timeRange = "09:00 - 10:40", departmentCode = "CSE", semester = 5L, section = "A", subjectCode = "CS503", subjectName = "Operating Systems Lab", staffCode = "STF-102", staffName = "Dr. Rohan Deshmukh", roomNumber = "LAB-02"),
                "tt_4" to TimetableSlot(userId = uid, dayOfWeek = "WED", periodNumber = 3L, timeRange = "11:00 - 11:50", departmentCode = "CSE", semester = 5L, section = "A", subjectCode = "CS504", subjectName = "Computer Networks", staffCode = "STF-102", staffName = "Dr. Rohan Deshmukh", roomNumber = "CS-204"),
                "tt_5" to TimetableSlot(userId = uid, dayOfWeek = "THU", periodNumber = 1L, timeRange = "09:00 - 09:50", departmentCode = "ECE", semester = 5L, section = "A", subjectCode = "EC501", subjectName = "Digital Signal Processing", staffCode = "STF-103", staffName = "Prof. Meera Iyer", roomNumber = "EC-105"),
                "tt_6" to TimetableSlot(userId = uid, dayOfWeek = "FRI", periodNumber = 2L, timeRange = "10:00 - 10:50", departmentCode = "CSE", semester = 5L, section = "A", subjectCode = "CS501", subjectName = "Data Structures & Algorithms", staffCode = "STF-101", staffName = "Prof. Ananya Sharma", roomNumber = "CS-201")
            )
            slots.forEach { (id, tt) -> batch.set(root.collection("timetable").document(id), tt.toCreateMap()) }

            // Academic Calendar
            val events = listOf(
                "cal_1" to AcademicEvent(userId = uid, eventDate = "2026-12-14", title = "Annual Technical Symposium", eventType = AcademicEventType.EVENT.name, departmentCode = "ALL", holiday = false, description = "Department project showcase in Main Auditorium"),
                "cal_2" to AcademicEvent(userId = uid, eventDate = "2026-12-18", title = "Internal Assessment II", eventType = AcademicEventType.EXAM.name, departmentCode = "ALL", holiday = false, description = "Mid-semester theory evaluations"),
                "cal_3" to AcademicEvent(userId = uid, eventDate = "2026-12-25", title = "Winter Break Holiday", eventType = AcademicEventType.HOLIDAY.name, departmentCode = "ALL", holiday = true, description = "Official institutional holiday — excluded from attendance")
            )
            events.forEach { (id, ev) -> batch.set(root.collection("calendar").document(id), ev.toCreateMap()) }

            // Leave & Correction Requests
            batch.set(
                root.collection("leave_requests").document("leave_1"),
                LeaveRequest(
                    userId = uid,
                    studentRoll = "CS2024001",
                    studentName = "Aarav Patel",
                    departmentCode = "CSE",
                    semester = 5L,
                    fromDate = "2026-12-15",
                    toDate = "2026-12-16",
                    reason = "Attending Inter-University Hackathon Finals with faculty endorsement.",
                    leaveType = LeaveType.ACADEMIC.name,
                    status = RequestStatus.PENDING.name
                ).toCreateMap()
            )
            batch.set(
                root.collection("corrections").document("corr_1"),
                CorrectionRequest(
                    userId = uid,
                    studentRoll = "CS2024001",
                    studentName = "Aarav Patel",
                    recordId = "sess_4_CS2024001",
                    subjectCode = "CS502",
                    subjectName = "Database Management Systems",
                    sessionDate = "2026-12-08",
                    currentStatus = AttendanceStatus.ABSENT.name,
                    requestedStatus = AttendanceStatus.PRESENT.name,
                    reason = "Was present at lab verification counter during roll call; biometric log confirms.",
                    status = RequestStatus.PENDING.name
                ).toCreateMap()
            )

            // Notifications
            batch.set(
                root.collection("notifications").document("notif_1"),
                AppNotification(
                    userId = uid,
                    targetRole = "STUDENT",
                    targetCode = "CS2024001",
                    title = "Attendance Shortage Warning: CS502",
                    message = "Your Database Management Systems attendance is 33.3% (below 75%). Attend next 5 consecutive classes to regain eligibility.",
                    category = "SHORTAGE",
                    read = false
                ).toCreateMap()
            )
            batch.set(
                root.collection("notifications").document("notif_2"),
                AppNotification(
                    userId = uid,
                    targetRole = "PARENT",
                    targetCode = "CS2024003",
                    title = "Parent Alert: Kabir Verma (CS2024003)",
                    message = "Parent contact 9876501003 notified: Overall attendance dropped to 25.0%, below the 75% institutional requirement.",
                    category = "PARENT_ALERT",
                    read = false
                ).toCreateMap()
            )
            batch.set(
                root.collection("notifications").document("notif_3"),
                AppNotification(
                    userId = uid,
                    targetRole = "ADMIN",
                    targetCode = "ALL",
                    title = "2 Pending Student Requests",
                    message = "1 academic leave application and 1 attendance correction request await administrative review.",
                    category = "SYSTEM",
                    read = false
                ).toCreateMap()
            )

            // Initial Audit Log
            batch.set(
                root.collection("audit_logs").document("audit_init"),
                AuditLog(
                    userId = uid,
                    actorRole = "ADMIN",
                    actorId = "admin",
                    actorName = "System Administrator",
                    action = "INITIALIZE_INSTITUTION",
                    entityType = "SETTINGS",
                    details = "Seeded Apex Institute academic year 2025-2026 with 3 departments, 6 subjects, 3 staff, and 9 students."
                ).toCreateMap()
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun writeAuditLog(
        uid: String,
        actorRole: String,
        actorId: String,
        actorName: String,
        action: String,
        entityType: String,
        details: String
    ) {
        val logRef = userRoot(uid).collection("audit_logs").document()
        val entry = AuditLog(
            userId = uid,
            actorRole = actorRole,
            actorId = actorId.take(40).ifBlank { "system" },
            actorName = actorName.take(80).ifBlank { "System" },
            action = action.take(80),
            entityType = entityType.take(40),
            details = details.take(400)
        )
        logRef.set(entry.toCreateMap()).await()
    }

    // --- SETTINGS & POLICY ---
    suspend fun updatePolicySettings(
        collegeName: String,
        academicYear: String,
        minAttendancePercent: Long,
        lockWindowHours: Long,
        actorName: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/settings/config"
        return try {
            val uid = requireUserId()
            require(collegeName.trim().length in 2..120) { "College name must be 2–120 characters" }
            require(minAttendancePercent in 50L..95L) { "Minimum attendance must be 50%–95%" }
            require(lockWindowHours in 1L..168L) { "Lock window must be 1–168 hours" }
            val ref = userRoot(uid).collection("settings").document("config")
            docPath = ref.path
            ref.update(
                mapOf(
                    "collegeName" to collegeName.trim(),
                    "academicYear" to academicYear.trim(),
                    "minAttendancePercent" to minAttendancePercent,
                    "lockWindowHours" to lockWindowHours,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(uid, "ADMIN", "admin", actorName, "UPDATE_POLICY", "SETTINGS", "Updated min attendance to $minAttendancePercent%, lock window ${lockWindowHours}h")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetPortalPassword(
        role: String,
        docId: String,
        newPassword: String,
        actorName: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            require(newPassword.length >= 6) { "Password must be at least 6 characters" }
            val hashed = PasswordHasher.hashPassword(newPassword)
            when (role) {
                "ADMIN" -> {
                    val ref = userRoot(uid).collection("settings").document("config")
                    docPath = ref.path
                    ref.update(mapOf("adminPasswordHash" to hashed, "updatedAt" to FieldValue.serverTimestamp())).await()
                }
                "STAFF" -> {
                    val ref = userRoot(uid).collection("staff").document(docId)
                    docPath = ref.path
                    ref.update(mapOf("passwordHash" to hashed, "updatedAt" to FieldValue.serverTimestamp())).await()
                }
                "STUDENT" -> {
                    val ref = userRoot(uid).collection("students").document(docId)
                    docPath = ref.path
                    ref.update(mapOf("passwordHash" to hashed, "updatedAt" to FieldValue.serverTimestamp())).await()
                }
            }
            writeAuditLog(uid, role, docId, actorName, "PASSWORD_RESET", role, "Password updated securely via salted hash")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- DEPARTMENTS ---
    suspend fun addDepartment(name: String, code: String, headName: String, coursesCount: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/departments"
        return try {
            val uid = requireUserId()
            val cleanCode = code.trim().uppercase()
            require(name.trim().length in 2..80) { "Department name must be 2–80 characters" }
            require(cleanCode.length in 2..16) { "Department code must be 2–16 characters" }
            require(headName.trim().length in 2..60) { "Head name must be 2–60 characters" }
            val docId = "dept_${cleanCode.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
            val ref = userRoot(uid).collection("departments").document(docId)
            docPath = ref.path
            val dept = Department(userId = uid, name = name.trim(), code = cleanCode, headName = headName.trim(), coursesCount = coursesCount.coerceIn(0, 100))
            ref.set(dept.toCreateMap()).await()
            writeAuditLog(uid, "ADMIN", "admin", "Admin", "CREATE_DEPARTMENT", "DEPARTMENT", "Added $cleanCode - ${dept.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDepartment(deptId: String, code: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/departments/$deptId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("departments").document(deptId)
            docPath = ref.path
            ref.delete().await()
            writeAuditLog(uid, "ADMIN", "admin", "Admin", "DELETE_DEPARTMENT", "DEPARTMENT", "Deleted department $code")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- SUBJECTS ---
    suspend fun saveSubject(
        existingId: String?,
        subjectCode: String,
        name: String,
        departmentCode: String,
        semester: Long,
        credits: Long,
        subjectType: String,
        assignedStaffId: String,
        assignedStaffName: String,
        plannedClasses: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/subjects"
        return try {
            val uid = requireUserId()
            val cleanCode = subjectCode.trim().uppercase()
            require(cleanCode.length in 2..20) { "Subject code must be 2–20 characters" }
            require(name.trim().length in 2..100) { "Subject name must be 2–100 characters" }
            val ref = if (existingId.isNullOrBlank()) {
                userRoot(uid).collection("subjects").document("sub_${cleanCode.lowercase().replace(Regex("[^a-z0-9]"), "_")}")
            } else {
                userRoot(uid).collection("subjects").document(existingId)
            }
            docPath = ref.path
            if (existingId.isNullOrBlank()) {
                val sub = Subject(
                    userId = uid,
                    subjectCode = cleanCode,
                    name = name.trim(),
                    departmentCode = departmentCode.trim().uppercase(),
                    semester = semester.coerceIn(1L, 8L),
                    credits = credits.coerceIn(1L, 10L),
                    subjectType = subjectType,
                    assignedStaffId = assignedStaffId,
                    assignedStaffName = assignedStaffName,
                    plannedClasses = plannedClasses.coerceIn(1L, 200L)
                )
                ref.set(sub.toCreateMap()).await()
                writeAuditLog(uid, "ADMIN", "admin", "Admin", "CREATE_SUBJECT", "SUBJECT", "Created $cleanCode (${sub.name}) assigned to $assignedStaffName")
            } else {
                ref.update(
                    mapOf(
                        "subjectCode" to cleanCode,
                        "name" to name.trim(),
                        "departmentCode" to departmentCode.trim().uppercase(),
                        "semester" to semester.coerceIn(1L, 8L),
                        "credits" to credits.coerceIn(1L, 10L),
                        "subjectType" to subjectType,
                        "assignedStaffId" to assignedStaffId,
                        "assignedStaffName" to assignedStaffName,
                        "plannedClasses" to plannedClasses.coerceIn(1L, 200L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                writeAuditLog(uid, "ADMIN", "admin", "Admin", "UPDATE_SUBJECT", "SUBJECT", "Updated $cleanCode assigned to $assignedStaffName")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(subjectId: String, subjectCode: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/subjects/$subjectId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("subjects").document(subjectId)
            docPath = ref.path
            ref.delete().await()
            writeAuditLog(uid, "ADMIN", "admin", "Admin", "DELETE_SUBJECT", "SUBJECT", "Deleted subject $subjectCode")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- STAFF ---
    suspend fun saveStaff(
        existingId: String?,
        staffCode: String,
        fullName: String,
        email: String,
        mobile: String,
        departmentCode: String,
        designation: String,
        rawPassword: String?,
        active: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/staff"
        return try {
            val uid = requireUserId()
            val cleanCode = staffCode.trim().uppercase()
            require(cleanCode.length in 2..30) { "Staff ID must be 2–30 characters" }
            require(fullName.trim().length in 2..80) { "Full name must be 2–80 characters" }
            val ref = if (existingId.isNullOrBlank()) {
                userRoot(uid).collection("staff").document("staff_${cleanCode.lowercase().replace(Regex("[^a-z0-9]"), "_")}")
            } else {
                userRoot(uid).collection("staff").document(existingId)
            }
            docPath = ref.path
            if (existingId.isNullOrBlank()) {
                val pwd = rawPassword?.takeIf { it.length >= 6 } ?: "Staff@123"
                val member = StaffMember(
                    userId = uid,
                    staffCode = cleanCode,
                    fullName = fullName.trim(),
                    email = email.trim(),
                    mobile = mobile.trim(),
                    departmentCode = departmentCode.trim().uppercase(),
                    designation = designation.trim().ifBlank { "Assistant Professor" },
                    passwordHash = PasswordHasher.hashPassword(pwd),
                    active = active
                )
                ref.set(member.toCreateMap()).await()
                writeAuditLog(uid, "ADMIN", "admin", "Admin", "CREATE_STAFF", "STAFF", "Added staff $cleanCode (${member.fullName})")
            } else {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to fullName.trim(),
                    "email" to email.trim(),
                    "mobile" to mobile.trim(),
                    "departmentCode" to departmentCode.trim().uppercase(),
                    "designation" to designation.trim().ifBlank { "Assistant Professor" },
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!rawPassword.isNullOrBlank() && rawPassword.length >= 6) {
                    updates["passwordHash"] = PasswordHasher.hashPassword(rawPassword)
                }
                ref.update(updates).await()
                writeAuditLog(uid, "ADMIN", "admin", "Admin", "UPDATE_STAFF", "STAFF", "Updated staff $cleanCode (active=$active)")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStaff(staffDocId: String, staffCode: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/staff/$staffDocId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("staff").document(staffDocId)
            docPath = ref.path
            ref.delete().await()
            writeAuditLog(uid, "ADMIN", "admin", "Admin", "DELETE_STAFF", "STAFF", "Deleted staff $staffCode")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- STUDENTS ---
    suspend fun saveStudent(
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
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/students"
        return try {
            val uid = requireUserId()
            val cleanRoll = rollNumber.trim().uppercase()
            require(cleanRoll.length in 2..30) { "Roll number must be 2–30 characters" }
            require(fullName.trim().length in 2..80) { "Student name must be 2–80 characters" }

            if (existingId.isNullOrBlank()) {
                val duplicate = existingStudents.any {
                    it.rollNumber.equals(cleanRoll, ignoreCase = true) ||
                        it.email.equals(email.trim(), ignoreCase = true)
                }
                require(!duplicate) { "Duplicate roll number or email detected ($cleanRoll)" }
            }

            val ref = if (existingId.isNullOrBlank()) {
                userRoot(uid).collection("students").document("stu_${cleanRoll.lowercase().replace(Regex("[^a-z0-9]"), "_")}")
            } else {
                userRoot(uid).collection("students").document(existingId)
            }
            docPath = ref.path

            if (existingId.isNullOrBlank()) {
                val pwd = rawPassword?.takeIf { it.length >= 6 } ?: "Student@123"
                val student = Student(
                    userId = uid,
                    rollNumber = cleanRoll,
                    fullName = fullName.trim(),
                    email = email.trim(),
                    mobile = mobile.trim(),
                    gender = gender.trim().ifBlank { "Female" },
                    dateOfBirth = dateOfBirth.trim().ifBlank { "2005-01-01" },
                    departmentCode = departmentCode.trim().uppercase(),
                    course = course.trim().ifBlank { "B.Tech" },
                    year = year.coerceIn(1L, 6L),
                    semester = semester.coerceIn(1L, 8L),
                    section = section.trim().uppercase().ifBlank { "A" },
                    academicYear = academicYear.trim().ifBlank { "2025-2026" },
                    admissionDate = admissionDate.trim().ifBlank { "2024-08-01" },
                    parentName = parentName.trim().ifBlank { "Parent" },
                    parentContact = parentContact.trim().ifBlank { mobile.trim() },
                    address = address.trim().ifBlank { "Campus" },
                    passwordHash = PasswordHasher.hashPassword(pwd),
                    active = active
                )
                ref.set(student.toCreateMap()).await()
                writeAuditLog(uid, "ADMIN", "admin", "Admin", "CREATE_STUDENT", "STUDENT", "Registered $cleanRoll (${student.fullName})")
            } else {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to fullName.trim(),
                    "email" to email.trim(),
                    "mobile" to mobile.trim(),
                    "gender" to gender.trim().ifBlank { "Female" },
                    "dateOfBirth" to dateOfBirth.trim().ifBlank { "2005-01-01" },
                    "departmentCode" to departmentCode.trim().uppercase(),
                    "course" to course.trim().ifBlank { "B.Tech" },
                    "year" to year.coerceIn(1L, 6L),
                    "semester" to semester.coerceIn(1L, 8L),
                    "section" to section.trim().uppercase().ifBlank { "A" },
                    "academicYear" to academicYear.trim().ifBlank { "2025-2026" },
                    "admissionDate" to admissionDate.trim().ifBlank { "2024-08-01" },
                    "parentName" to parentName.trim().ifBlank { "Parent" },
                    "parentContact" to parentContact.trim().ifBlank { mobile.trim() },
                    "address" to address.trim().ifBlank { "Campus" },
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!rawPassword.isNullOrBlank() && rawPassword.length >= 6) {
                    updates["passwordHash"] = PasswordHasher.hashPassword(rawPassword)
                }
                ref.update(updates).await()
                writeAuditLog(uid, "ADMIN", "admin", "Admin", "UPDATE_STUDENT", "STUDENT", "Updated $cleanRoll (active=$active)")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bulkImportStudents(rows: List<ImportedStudentRow>, existingStudents: List<Student>): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/students"
        return try {
            val uid = requireUserId()
            val existingRolls = existingStudents.map { it.rollNumber.uppercase() }.toMutableSet()
            val batch = db.batch()
            val defaultHash = PasswordHasher.hashPassword("Student@123")
            var imported = 0
            for (row in rows) {
                val roll = row.rollNumber.uppercase()
                if (roll in existingRolls) continue
                existingRolls.add(roll)
                val docId = "stu_${roll.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
                val ref = userRoot(uid).collection("students").document(docId)
                docPath = ref.path
                val student = Student(
                    userId = uid,
                    rollNumber = roll,
                    fullName = row.fullName,
                    email = row.email,
                    mobile = row.mobile,
                    gender = row.gender,
                    departmentCode = row.departmentCode,
                    course = row.course,
                    year = row.year,
                    semester = row.semester,
                    section = row.section,
                    parentName = row.parentName,
                    parentContact = row.parentContact,
                    passwordHash = defaultHash,
                    active = true
                )
                batch.set(ref, student.toCreateMap())
                imported++
            }
            if (imported > 0) {
                batch.commit().await()
                writeAuditLog(uid, "ADMIN", "admin", "Admin", "BULK_IMPORT_STUDENTS", "STUDENT", "Imported $imported students via CSV")
            }
            Result.success(imported)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(studentDocId: String, rollNumber: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/students/$studentDocId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("students").document(studentDocId)
            docPath = ref.path
            ref.delete().await()
            writeAuditLog(uid, "ADMIN", "admin", "Admin", "DELETE_STUDENT", "STUDENT", "Deleted student $rollNumber")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ATTENDANCE SUBMISSION, LOCKING & QR ---
    suspend fun submitAttendanceSession(
        subject: Subject,
        section: String,
        sessionDate: String,
        periodNumber: Long,
        staffCode: String,
        staffName: String,
        studentStatuses: Map<Student, AttendanceStatus>,
        markedVia: MarkedVia,
        existingSessions: List<AttendanceSession>,
        existingRecords: List<AttendanceRecord>,
        calendarEvents: List<AcademicEvent>,
        isAdminOverride: Boolean
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/sessions"
        return try {
            val uid = requireUserId()
            val isHoliday = calendarEvents.any {
                it.holiday && it.eventDate == sessionDate &&
                    (it.departmentCode == "ALL" || it.departmentCode == subject.departmentCode)
            }
            require(!isHoliday) { "Selected date $sessionDate is marked as an official Holiday." }

            if (!isAdminOverride && subject.assignedStaffId != staffCode) {
                throw IllegalStateException("Only assigned staff (${subject.assignedStaffName}) or Admin may mark attendance for ${subject.subjectCode}.")
            }

            val cleanSection = section.trim().uppercase()
            val sessionKey = "${subject.subjectCode}_${sessionDate}_P${periodNumber}_$cleanSection"
            val existingSession = existingSessions.firstOrNull { it.sessionKey == sessionKey }
            if (existingSession != null && existingSession.locked && !isAdminOverride) {
                throw IllegalStateException("Attendance session $sessionKey is locked. Admin authorization required to edit.")
            }

            val sessionId = existingSession?.id?.takeIf { it.isNotBlank() }
                ?: "sess_${sessionKey.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
            val sessionRef = userRoot(uid).collection("sessions").document(sessionId)
            docPath = sessionRef.path

            val presentCount = studentStatuses.values.count { it == AttendanceStatus.PRESENT }.toLong()
            val absentCount = studentStatuses.values.count { it == AttendanceStatus.ABSENT }.toLong()
            val leaveCount = studentStatuses.values.count { it == AttendanceStatus.ON_LEAVE }.toLong()

            val batch = db.batch()
            if (existingSession == null) {
                val newSession = AttendanceSession(
                    userId = uid,
                    departmentCode = subject.departmentCode,
                    semester = subject.semester,
                    section = cleanSection,
                    subjectId = subject.id,
                    subjectCode = subject.subjectCode,
                    subjectName = subject.name,
                    staffCode = staffCode,
                    staffName = staffName,
                    sessionDate = sessionDate,
                    periodNumber = periodNumber,
                    sessionKey = sessionKey,
                    qrToken = "",
                    qrActive = false,
                    locked = false,
                    cancelled = false,
                    presentCount = presentCount,
                    absentCount = absentCount,
                    leaveCount = leaveCount,
                    totalStudents = studentStatuses.size.toLong(),
                    lastModifiedBy = staffName
                )
                batch.set(sessionRef, newSession.toCreateMap())
            } else {
                batch.update(
                    sessionRef,
                    mapOf(
                        "presentCount" to presentCount,
                        "absentCount" to absentCount,
                        "leaveCount" to leaveCount,
                        "totalStudents" to studentStatuses.size.toLong(),
                        "lastModifiedBy" to staffName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            studentStatuses.forEach { (student, status) ->
                val existingRec = existingRecords.firstOrNull {
                    it.sessionKey == sessionKey && it.studentRoll == student.rollNumber
                }
                val recId = existingRec?.id?.takeIf { it.isNotBlank() }
                    ?: "${sessionId}_${student.rollNumber.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
                val recRef = userRoot(uid).collection("attendance").document(recId)
                if (existingRec == null) {
                    val rec = AttendanceRecord(
                        userId = uid,
                        sessionId = sessionId,
                        sessionKey = sessionKey,
                        studentRoll = student.rollNumber,
                        studentName = student.fullName,
                        subjectId = subject.id,
                        subjectCode = subject.subjectCode,
                        subjectName = subject.name,
                        departmentCode = subject.departmentCode,
                        semester = subject.semester,
                        section = cleanSection,
                        sessionDate = sessionDate,
                        periodNumber = periodNumber,
                        status = status.name,
                        markedVia = markedVia.name,
                        markedBy = staffName
                    )
                    batch.set(recRef, rec.toCreateMap())
                } else {
                    batch.update(
                        recRef,
                        mapOf(
                            "status" to status.name,
                            "markedVia" to markedVia.name,
                            "markedBy" to staffName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            writeAuditLog(
                uid,
                if (isAdminOverride) "ADMIN" else "STAFF",
                staffCode,
                staffName,
                if (existingSession == null) "SUBMIT_ATTENDANCE" else "UPDATE_ATTENDANCE",
                "SESSION",
                "$sessionKey: P=$presentCount, A=$absentCount, L=$leaveCount"
            )
            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSessionLock(session: AttendanceSession, lock: Boolean, actorName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/sessions/${session.id}"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("sessions").document(session.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "locked" to lock,
                    "lastModifiedBy" to actorName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(uid, "ADMIN", "admin", actorName, if (lock) "LOCK_SESSION" else "UNLOCK_SESSION", "SESSION", "${session.sessionKey} locked=$lock")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSessionCancelled(session: AttendanceSession, cancelled: Boolean, actorName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/sessions/${session.id}"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("sessions").document(session.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "cancelled" to cancelled,
                    "lastModifiedBy" to actorName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(uid, "ADMIN", "admin", actorName, if (cancelled) "CANCEL_CLASS" else "RESTORE_CLASS", "SESSION", "${session.sessionKey} cancelled=$cancelled")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startOrStopQrSession(
        subject: Subject,
        section: String,
        sessionDate: String,
        periodNumber: Long,
        staffCode: String,
        staffName: String,
        studentsInClass: List<Student>,
        existingSessions: List<AttendanceSession>,
        existingRecords: List<AttendanceRecord>,
        activate: Boolean
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/sessions"
        return try {
            val uid = requireUserId()
            val cleanSection = section.trim().uppercase()
            val sessionKey = "${subject.subjectCode}_${sessionDate}_P${periodNumber}_$cleanSection"
            val existing = existingSessions.firstOrNull { it.sessionKey == sessionKey }
            val sessionId = existing?.id?.takeIf { it.isNotBlank() }
                ?: "sess_${sessionKey.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
            val sessionRef = userRoot(uid).collection("sessions").document(sessionId)
            docPath = sessionRef.path

            val token = if (activate) UUID.randomUUID().toString().take(6).uppercase() else ""
            if (existing == null && activate) {
                val batch = db.batch()
                val newSession = AttendanceSession(
                    userId = uid,
                    departmentCode = subject.departmentCode,
                    semester = subject.semester,
                    section = cleanSection,
                    subjectId = subject.id,
                    subjectCode = subject.subjectCode,
                    subjectName = subject.name,
                    staffCode = staffCode,
                    staffName = staffName,
                    sessionDate = sessionDate,
                    periodNumber = periodNumber,
                    sessionKey = sessionKey,
                    qrToken = token,
                    qrActive = true,
                    locked = false,
                    cancelled = false,
                    presentCount = 0L,
                    absentCount = studentsInClass.size.toLong(),
                    leaveCount = 0L,
                    totalStudents = studentsInClass.size.toLong(),
                    lastModifiedBy = staffName
                )
                batch.set(sessionRef, newSession.toCreateMap())
                studentsInClass.forEach { stu ->
                    val recId = "${sessionId}_${stu.rollNumber.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
                    val recRef = userRoot(uid).collection("attendance").document(recId)
                    batch.set(
                        recRef,
                        AttendanceRecord(
                            userId = uid,
                            sessionId = sessionId,
                            sessionKey = sessionKey,
                            studentRoll = stu.rollNumber,
                            studentName = stu.fullName,
                            subjectId = subject.id,
                            subjectCode = subject.subjectCode,
                            subjectName = subject.name,
                            departmentCode = subject.departmentCode,
                            semester = subject.semester,
                            section = cleanSection,
                            sessionDate = sessionDate,
                            periodNumber = periodNumber,
                            status = AttendanceStatus.ABSENT.name,
                            markedVia = MarkedVia.QR.name,
                            markedBy = staffName
                        ).toCreateMap()
                    )
                }
                batch.commit().await()
            } else {
                sessionRef.update(
                    mapOf(
                        "qrToken" to token,
                        "qrActive" to activate,
                        "lastModifiedBy" to staffName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            writeAuditLog(uid, "STAFF", staffCode, staffName, if (activate) "START_QR_SESSION" else "STOP_QR_SESSION", "SESSION", "$sessionKey token=$token")
            Result.success(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun studentQrCheckIn(
        tokenInput: String,
        student: Student,
        sessions: List<AttendanceSession>,
        records: List<AttendanceRecord>
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/attendance"
        return try {
            val uid = requireUserId()
            val cleanToken = tokenInput.trim().uppercase().let { raw ->
                if (raw.startsWith("SMARTATTEND|")) raw.split("|").getOrNull(2) ?: raw else raw
            }
            val session = sessions.firstOrNull { it.qrActive && !it.locked && !it.cancelled && it.qrToken.equals(cleanToken, ignoreCase = true) }
                ?: throw IllegalArgumentException("Invalid or expired QR attendance token.")

            require(session.departmentCode == student.departmentCode && session.semester == student.semester) {
                "This QR session is for ${session.departmentCode} Sem ${session.semester}, not your class."
            }

            val existingRec = records.firstOrNull {
                it.sessionKey == session.sessionKey && it.studentRoll == student.rollNumber
            }
            val recId = existingRec?.id?.takeIf { it.isNotBlank() }
                ?: "${session.id}_${student.rollNumber.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
            val recRef = userRoot(uid).collection("attendance").document(recId)
            docPath = recRef.path

            val batch = db.batch()
            if (existingRec == null) {
                batch.set(
                    recRef,
                    AttendanceRecord(
                        userId = uid,
                        sessionId = session.id,
                        sessionKey = session.sessionKey,
                        studentRoll = student.rollNumber,
                        studentName = student.fullName,
                        subjectId = session.subjectId,
                        subjectCode = session.subjectCode,
                        subjectName = session.subjectName,
                        departmentCode = session.departmentCode,
                        semester = session.semester,
                        section = session.section,
                        sessionDate = session.sessionDate,
                        periodNumber = session.periodNumber,
                        status = AttendanceStatus.PRESENT.name,
                        markedVia = MarkedVia.QR.name,
                        markedBy = "QR Self Check-In"
                    ).toCreateMap()
                )
            } else {
                batch.update(
                    recRef,
                    mapOf(
                        "status" to AttendanceStatus.PRESENT.name,
                        "markedVia" to MarkedVia.QR.name,
                        "markedBy" to "QR Self Check-In",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (existingRec == null || existingRec.status != AttendanceStatus.PRESENT.name) {
                val sessRef = userRoot(uid).collection("sessions").document(session.id)
                val newPresent = session.presentCount + 1
                val newAbsent = (session.absentCount - if (existingRec?.status == AttendanceStatus.ABSENT.name) 1 else 0).coerceAtLeast(0)
                batch.update(
                    sessRef,
                    mapOf(
                        "presentCount" to newPresent,
                        "absentCount" to newAbsent,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            writeAuditLog(uid, "STUDENT", student.rollNumber, student.fullName, "QR_CHECK_IN", "ATTENDANCE", "Checked in to ${session.subjectCode} (${session.sessionDate})")
            Result.success("Marked PRESENT for ${session.subjectCode} (${session.subjectName})")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- TIMETABLE & CALENDAR ---
    suspend fun addTimetableSlot(slot: TimetableSlot): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/timetable"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("timetable").document()
            docPath = ref.path
            ref.set(slot.copy(userId = uid).toCreateMap()).await()
            writeAuditLog(uid, "ADMIN", "admin", "Admin", "ADD_TIMETABLE_SLOT", "TIMETABLE", "${slot.dayOfWeek} P${slot.periodNumber}: ${slot.subjectCode}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTimetableSlot(slotId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/timetable/$slotId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("timetable").document(slotId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCalendarEvent(event: AcademicEvent): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/calendar"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("calendar").document()
            docPath = ref.path
            ref.set(event.copy(userId = uid).toCreateMap()).await()
            writeAuditLog(uid, "ADMIN", "admin", "Admin", "ADD_CALENDAR_EVENT", "CALENDAR", "${event.eventDate}: ${event.title} (holiday=${event.holiday})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCalendarEvent(eventId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/calendar/$eventId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("calendar").document(eventId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- LEAVE & CORRECTION REQUESTS ---
    suspend fun submitLeaveRequest(
        student: Student,
        fromDate: String,
        toDate: String,
        leaveType: LeaveType,
        reason: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/leave_requests"
        return try {
            val uid = requireUserId()
            require(reason.trim().length in 3..300) { "Reason must be 3–300 characters" }
            val ref = userRoot(uid).collection("leave_requests").document()
            docPath = ref.path
            val req = LeaveRequest(
                userId = uid,
                studentRoll = student.rollNumber,
                studentName = student.fullName,
                departmentCode = student.departmentCode,
                semester = student.semester,
                fromDate = fromDate.trim(),
                toDate = toDate.trim(),
                reason = reason.trim(),
                leaveType = leaveType.name,
                status = RequestStatus.PENDING.name
            )
            ref.set(req.toCreateMap()).await()
            writeAuditLog(uid, "STUDENT", student.rollNumber, student.fullName, "SUBMIT_LEAVE", "LEAVE", "${leaveType.name} $fromDate to $toDate")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reviewLeaveRequest(
        leave: LeaveRequest,
        approved: Boolean,
        reviewerName: String,
        reviewNote: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/leave_requests/${leave.id}"
        return try {
            val uid = requireUserId()
            val status = if (approved) RequestStatus.APPROVED.name else RequestStatus.REJECTED.name
            val ref = userRoot(uid).collection("leave_requests").document(leave.id)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "reviewedBy" to reviewerName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (reviewNote.isNotBlank()) updates["reviewNote"] = reviewNote.trim().take(200)
            ref.update(updates).await()

            val notifRef = userRoot(uid).collection("notifications").document()
            notifRef.set(
                AppNotification(
                    userId = uid,
                    targetRole = "STUDENT",
                    targetCode = leave.studentRoll,
                    title = "Leave Request $status",
                    message = "Your ${leave.leaveType} leave (${leave.fromDate} – ${leave.toDate}) was $status by $reviewerName.",
                    category = "LEAVE",
                    read = false
                ).toCreateMap()
            ).await()

            writeAuditLog(uid, "ADMIN", "admin", reviewerName, "REVIEW_LEAVE", "LEAVE", "${leave.studentRoll} -> $status")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitCorrectionRequest(
        student: Student,
        record: AttendanceRecord,
        requestedStatus: AttendanceStatus,
        reason: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/corrections"
        return try {
            val uid = requireUserId()
            require(reason.trim().length in 3..300) { "Justification must be 3–300 characters" }
            val ref = userRoot(uid).collection("corrections").document()
            docPath = ref.path
            val req = CorrectionRequest(
                userId = uid,
                studentRoll = student.rollNumber,
                studentName = student.fullName,
                recordId = record.id,
                subjectCode = record.subjectCode,
                subjectName = record.subjectName,
                sessionDate = record.sessionDate,
                currentStatus = record.status,
                requestedStatus = requestedStatus.name,
                reason = reason.trim(),
                status = RequestStatus.PENDING.name
            )
            ref.set(req.toCreateMap()).await()
            writeAuditLog(uid, "STUDENT", student.rollNumber, student.fullName, "SUBMIT_CORRECTION", "CORRECTION", "${record.subjectCode} ${record.sessionDate}: ${record.status} -> ${requestedStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reviewCorrectionRequest(
        correction: CorrectionRequest,
        approved: Boolean,
        reviewerName: String,
        reviewNote: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/corrections/${correction.id}"
        return try {
            val uid = requireUserId()
            val status = if (approved) RequestStatus.APPROVED.name else RequestStatus.REJECTED.name
            val corrRef = userRoot(uid).collection("corrections").document(correction.id)
            docPath = corrRef.path

            val batch = db.batch()
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "reviewedBy" to reviewerName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (reviewNote.isNotBlank()) updates["reviewNote"] = reviewNote.trim().take(200)
            batch.update(corrRef, updates)

            if (approved && correction.recordId.isNotBlank()) {
                val recRef = userRoot(uid).collection("attendance").document(correction.recordId)
                val recSnap = recRef.get().await()
                if (recSnap.exists()) {
                    batch.update(
                        recRef,
                        mapOf(
                            "status" to correction.requestedStatus,
                            "markedVia" to MarkedVia.CORRECTION.name,
                            "markedBy" to "$reviewerName (Approved)",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            val notifRef = userRoot(uid).collection("notifications").document()
            batch.set(
                notifRef,
                AppNotification(
                    userId = uid,
                    targetRole = "STUDENT",
                    targetCode = correction.studentRoll,
                    title = "Attendance Correction $status",
                    message = "${correction.subjectCode} (${correction.sessionDate}) request was $status by $reviewerName.",
                    category = "CORRECTION",
                    read = false
                ).toCreateMap()
            )

            batch.commit().await()
            writeAuditLog(uid, "ADMIN", "admin", reviewerName, "REVIEW_CORRECTION", "CORRECTION", "${correction.studentRoll} ${correction.subjectCode} -> $status")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---
    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/notifications/$notifId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("notifications").document(notifId)
            docPath = ref.path
            ref.update(mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun dispatchShortageAndParentAlerts(
        students: List<Student>,
        shortageMap: Map<String, Double>,
        minPercent: Int,
        actorName: String
    ): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/notifications"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            var count = 0
            for (stu in students) {
                val pct = shortageMap[stu.rollNumber] ?: continue
                if (pct < minPercent) {
                    val stuNotif = userRoot(uid).collection("notifications").document()
                    docPath = stuNotif.path
                    batch.set(
                        stuNotif,
                        AppNotification(
                            userId = uid,
                            targetRole = "STUDENT",
                            targetCode = stu.rollNumber,
                            title = "Low Attendance Alert (${String.format("%.1f", pct)}%)",
                            message = "Your overall attendance is below $minPercent%. Please attend upcoming classes regularly.",
                            category = "SHORTAGE",
                            read = false
                        ).toCreateMap()
                    )
                    val parentNotif = userRoot(uid).collection("notifications").document()
                    batch.set(
                        parentNotif,
                        AppNotification(
                            userId = uid,
                            targetRole = "PARENT",
                            targetCode = stu.rollNumber,
                            title = "Parent SMS/Alert: ${stu.fullName} (${stu.rollNumber})",
                            message = "Guardian ${stu.parentName} (${stu.parentContact}) notified of ${String.format("%.1f", pct)}% attendance.",
                            category = "PARENT_ALERT",
                            read = false
                        ).toCreateMap()
                    )
                    count += 2
                }
            }
            if (count > 0) {
                batch.commit().await()
                writeAuditLog(uid, "ADMIN", "admin", actorName, "DISPATCH_SHORTAGE_ALERTS", "NOTIFICATION", "Dispatched $count student & parent shortage alerts")
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
