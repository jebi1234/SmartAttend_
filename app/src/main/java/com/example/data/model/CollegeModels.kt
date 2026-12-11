package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String) {
    ADMIN("Admin"),
    STAFF("Staff"),
    STUDENT("Student")
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    ABSENT("Absent"),
    ON_LEAVE("On Leave");

    companion object {
        fun safeValueOf(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: ABSENT
    }
}

enum class MarkedVia(val label: String) {
    MANUAL("Manual"),
    QR("QR Scan"),
    CORRECTION("Correction"),
    BULK("Bulk Mark");

    companion object {
        fun safeValueOf(raw: String?): MarkedVia =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class RequestStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun safeValueOf(raw: String?): RequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class LeaveType(val label: String) {
    MEDICAL("Medical"),
    PERSONAL("Personal"),
    ACADEMIC("Academic / Duty");

    companion object {
        fun safeValueOf(raw: String?): LeaveType =
            entries.firstOrNull { it.name == raw } ?: PERSONAL
    }
}

enum class SubjectType(val label: String) {
    THEORY("Theory"),
    LAB("Laboratory"),
    ELECTIVE("Elective");

    companion object {
        fun safeValueOf(raw: String?): SubjectType =
            entries.firstOrNull { it.name == raw } ?: THEORY
    }
}

enum class AcademicEventType(val label: String) {
    HOLIDAY("Holiday"),
    EXAM("Examination"),
    EVENT("College Event"),
    CANCELLED_CLASS("Cancelled Class");

    companion object {
        fun safeValueOf(raw: String?): AcademicEventType =
            entries.firstOrNull { it.name == raw } ?: EVENT
    }
}

@Keep
@IgnoreExtraProperties
data class CollegeSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val collegeName: String = "Apex Institute of Engineering & Technology",
    val academicYear: String = "2025-2026",
    val minAttendancePercent: Long = 75L,
    val lockWindowHours: Long = 24L,
    val adminUsername: String = "admin",
    val adminPasswordHash: String = "",
    val seeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "collegeName" to collegeName,
        "academicYear" to academicYear,
        "minAttendancePercent" to minAttendancePercent,
        "lockWindowHours" to lockWindowHours,
        "adminUsername" to adminUsername,
        "adminPasswordHash" to adminPasswordHash,
        "seeded" to seeded,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Department(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val code: String = "",
    val headName: String = "",
    val coursesCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "name" to name,
        "code" to code,
        "headName" to headName,
        "coursesCount" to coursesCount,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Subject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectCode: String = "",
    val name: String = "",
    val departmentCode: String = "",
    val semester: Long = 1L,
    val credits: Long = 4L,
    val subjectType: String = SubjectType.THEORY.name,
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val plannedClasses: Long = 45L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "subjectCode" to subjectCode,
        "name" to name,
        "departmentCode" to departmentCode,
        "semester" to semester,
        "credits" to credits,
        "subjectType" to subjectType,
        "assignedStaffId" to assignedStaffId,
        "assignedStaffName" to assignedStaffName,
        "plannedClasses" to plannedClasses,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val staffCode: String = "",
    val fullName: String = "",
    val email: String = "",
    val mobile: String = "",
    val departmentCode: String = "",
    val designation: String = "Assistant Professor",
    val passwordHash: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "staffCode" to staffCode,
        "fullName" to fullName,
        "email" to email,
        "mobile" to mobile,
        "departmentCode" to departmentCode,
        "designation" to designation,
        "passwordHash" to passwordHash,
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rollNumber: String = "",
    val fullName: String = "",
    val email: String = "",
    val mobile: String = "",
    val gender: String = "Female",
    val dateOfBirth: String = "2005-05-15",
    val departmentCode: String = "CSE",
    val course: String = "B.Tech CSE",
    val year: Long = 3L,
    val semester: Long = 5L,
    val section: String = "A",
    val academicYear: String = "2025-2026",
    val admissionDate: String = "2024-08-01",
    val parentName: String = "",
    val parentContact: String = "",
    val address: String = "Campus Hostel",
    val passwordHash: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "rollNumber" to rollNumber,
        "fullName" to fullName,
        "email" to email,
        "mobile" to mobile,
        "gender" to gender,
        "dateOfBirth" to dateOfBirth,
        "departmentCode" to departmentCode,
        "course" to course,
        "year" to year,
        "semester" to semester,
        "section" to section,
        "academicYear" to academicYear,
        "admissionDate" to admissionDate,
        "parentName" to parentName,
        "parentContact" to parentContact,
        "address" to address,
        "passwordHash" to passwordHash,
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AttendanceSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val departmentCode: String = "",
    val semester: Long = 1L,
    val section: String = "A",
    val subjectId: String = "",
    val subjectCode: String = "",
    val subjectName: String = "",
    val staffCode: String = "",
    val staffName: String = "",
    val sessionDate: String = "",
    val periodNumber: Long = 1L,
    val sessionKey: String = "",
    val qrToken: String = "",
    val qrActive: Boolean = false,
    val locked: Boolean = false,
    val cancelled: Boolean = false,
    val presentCount: Long = 0L,
    val absentCount: Long = 0L,
    val leaveCount: Long = 0L,
    val totalStudents: Long = 0L,
    val lastModifiedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "departmentCode" to departmentCode,
        "semester" to semester,
        "section" to section,
        "subjectId" to subjectId,
        "subjectCode" to subjectCode,
        "subjectName" to subjectName,
        "staffCode" to staffCode,
        "staffName" to staffName,
        "sessionDate" to sessionDate,
        "periodNumber" to periodNumber,
        "sessionKey" to sessionKey,
        "qrToken" to qrToken,
        "qrActive" to qrActive,
        "locked" to locked,
        "cancelled" to cancelled,
        "presentCount" to presentCount,
        "absentCount" to absentCount,
        "leaveCount" to leaveCount,
        "totalStudents" to totalStudents,
        "lastModifiedBy" to lastModifiedBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sessionKey: String = "",
    val studentRoll: String = "",
    val studentName: String = "",
    val subjectId: String = "",
    val subjectCode: String = "",
    val subjectName: String = "",
    val departmentCode: String = "",
    val semester: Long = 1L,
    val section: String = "A",
    val sessionDate: String = "",
    val periodNumber: Long = 1L,
    val status: String = AttendanceStatus.PRESENT.name,
    val markedVia: String = MarkedVia.MANUAL.name,
    val markedBy: String = "",
    val remarks: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "sessionId" to sessionId,
            "sessionKey" to sessionKey,
            "studentRoll" to studentRoll,
            "studentName" to studentName,
            "subjectId" to subjectId,
            "subjectCode" to subjectCode,
            "subjectName" to subjectName,
            "departmentCode" to departmentCode,
            "semester" to semester,
            "section" to section,
            "sessionDate" to sessionDate,
            "periodNumber" to periodNumber,
            "status" to status,
            "markedVia" to markedVia,
            "markedBy" to markedBy,
            "remarks" to remarks?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class TimetableSlot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayOfWeek: String = "MON",
    val periodNumber: Long = 1L,
    val timeRange: String = "09:00 - 09:50",
    val departmentCode: String = "CSE",
    val semester: Long = 5L,
    val section: String = "A",
    val subjectCode: String = "",
    val subjectName: String = "",
    val staffCode: String = "",
    val staffName: String = "",
    val roomNumber: String = "B-201",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "dayOfWeek" to dayOfWeek,
        "periodNumber" to periodNumber,
        "timeRange" to timeRange,
        "departmentCode" to departmentCode,
        "semester" to semester,
        "section" to section,
        "subjectCode" to subjectCode,
        "subjectName" to subjectName,
        "staffCode" to staffCode,
        "staffName" to staffName,
        "roomNumber" to roomNumber,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AcademicEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventDate: String = "",
    val title: String = "",
    val eventType: String = AcademicEventType.EVENT.name,
    val departmentCode: String = "ALL",
    val holiday: Boolean = false,
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "eventDate" to eventDate,
        "title" to title,
        "eventType" to eventType,
        "departmentCode" to departmentCode,
        "holiday" to holiday,
        "description" to description,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class LeaveRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentRoll: String = "",
    val studentName: String = "",
    val departmentCode: String = "",
    val semester: Long = 1L,
    val fromDate: String = "",
    val toDate: String = "",
    val reason: String = "",
    val leaveType: String = LeaveType.MEDICAL.name,
    val status: String = RequestStatus.PENDING.name,
    val reviewedBy: String? = null,
    val reviewNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "studentRoll" to studentRoll,
            "studentName" to studentName,
            "departmentCode" to departmentCode,
            "semester" to semester,
            "fromDate" to fromDate,
            "toDate" to toDate,
            "reason" to reason,
            "leaveType" to leaveType,
            "status" to status,
            "reviewedBy" to reviewedBy?.takeIf { it.isNotBlank() },
            "reviewNote" to reviewNote?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class CorrectionRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentRoll: String = "",
    val studentName: String = "",
    val recordId: String = "",
    val subjectCode: String = "",
    val subjectName: String = "",
    val sessionDate: String = "",
    val currentStatus: String = AttendanceStatus.ABSENT.name,
    val requestedStatus: String = AttendanceStatus.PRESENT.name,
    val reason: String = "",
    val status: String = RequestStatus.PENDING.name,
    val reviewedBy: String? = null,
    val reviewNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "studentRoll" to studentRoll,
            "studentName" to studentName,
            "recordId" to recordId,
            "subjectCode" to subjectCode,
            "subjectName" to subjectName,
            "sessionDate" to sessionDate,
            "currentStatus" to currentStatus,
            "requestedStatus" to requestedStatus,
            "reason" to reason,
            "status" to status,
            "reviewedBy" to reviewedBy?.takeIf { it.isNotBlank() },
            "reviewNote" to reviewNote?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetRole: String = "STUDENT",
    val targetCode: String = "ALL",
    val title: String = "",
    val message: String = "",
    val category: String = "SYSTEM",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "targetRole" to targetRole,
        "targetCode" to targetCode,
        "title" to title,
        "message" to message,
        "category" to category,
        "read" to read,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actorRole: String = "ADMIN",
    val actorId: String = "",
    val actorName: String = "",
    val action: String = "",
    val entityType: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "actorRole" to actorRole,
        "actorId" to actorId,
        "actorName" to actorName,
        "action" to action,
        "entityType" to entityType,
        "details" to details,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
