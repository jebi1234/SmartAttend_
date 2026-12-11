package com.example.domain

import com.example.data.model.AcademicEvent
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AttendanceStatus
import com.example.data.model.Department
import com.example.data.model.Student
import com.example.data.model.Subject
import kotlin.math.ceil
import kotlin.math.max

data class SubjectAttendanceSummary(
    val subject: Subject,
    val conductedClasses: Int,
    val presentClasses: Int,
    val absentClasses: Int,
    val leaveClasses: Int,
    val percentage: Double,
    val minRequiredPercent: Int,
    val shortagePercent: Double,
    val classesNeededForEligibility: Int,
    val eligible: Boolean
)

data class DepartmentAttendanceStat(
    val department: Department,
    val studentCount: Int,
    val totalMarked: Int,
    val presentCount: Int,
    val percentage: Double
)

data class OverallAttendanceSummary(
    val conductedClasses: Int,
    val presentClasses: Int,
    val absentClasses: Int,
    val leaveClasses: Int,
    val percentage: Double,
    val minRequiredPercent: Int,
    val shortagePercent: Double,
    val classesNeededForEligibility: Int,
    val eligible: Boolean
)

object AttendanceCalculator {

    /**
     * Excludes records belonging to cancelled sessions or calendar holidays.
     */
    fun filterValidRecords(
        records: List<AttendanceRecord>,
        sessions: List<AttendanceSession>,
        events: List<AcademicEvent>
    ): List<AttendanceRecord> {
        val cancelledSessionIds = sessions.filter { it.cancelled }.map { it.id }.toSet()
        val cancelledKeys = sessions.filter { it.cancelled }.map { it.sessionKey }.toSet()
        val holidayDates = events.filter { it.holiday }.map { it.eventDate to it.departmentCode }
        return records.filter { record ->
            val isCancelled = record.sessionId in cancelledSessionIds || record.sessionKey in cancelledKeys
            val isHoliday = holidayDates.any { (date, dept) ->
                date == record.sessionDate && (dept == "ALL" || dept == record.departmentCode)
            }
            !isCancelled && !isHoliday
        }
    }

    /**
     * Formula: Attendance Percentage = (Present Classes / Total Conducted Classes) * 100
     * Additional classes needed: solve (present + x) / (total + x) >= minRatio => x = ceil((minRatio * total - present) / (1 - minRatio))
     */
    fun computeSummary(
        records: List<AttendanceRecord>,
        minRequiredPercent: Int
    ): OverallAttendanceSummary {
        val total = records.size
        val present = records.count { it.status == AttendanceStatus.PRESENT.name }
        val leave = records.count { it.status == AttendanceStatus.ON_LEAVE.name }
        val absent = records.count { it.status == AttendanceStatus.ABSENT.name }
        val pct = if (total == 0) 100.0 else (present.toDouble() / total.toDouble()) * 100.0
        val shortage = if (total == 0) 0.0 else max(0.0, minRequiredPercent - pct)
        val needed = if (total == 0 || pct >= minRequiredPercent) {
            0
        } else {
            val threshold = minRequiredPercent / 100.0
            if (threshold >= 1.0) 0 else max(0, ceil((threshold * total - present) / (1.0 - threshold)).toInt())
        }
        return OverallAttendanceSummary(
            conductedClasses = total,
            presentClasses = present,
            absentClasses = absent,
            leaveClasses = leave,
            percentage = pct,
            minRequiredPercent = minRequiredPercent,
            shortagePercent = shortage,
            classesNeededForEligibility = needed,
            eligible = total == 0 || pct >= minRequiredPercent
        )
    }

    fun computeStudentSubjectSummaries(
        studentRoll: String,
        subjects: List<Subject>,
        validRecords: List<AttendanceRecord>,
        minRequiredPercent: Int
    ): List<SubjectAttendanceSummary> {
        val studentRecords = validRecords.filter { it.studentRoll == studentRoll }
        return subjects.map { subject ->
            val subRecords = studentRecords.filter {
                it.subjectCode == subject.subjectCode || it.subjectId == subject.id
            }
            val overall = computeSummary(subRecords, minRequiredPercent)
            SubjectAttendanceSummary(
                subject = subject,
                conductedClasses = overall.conductedClasses,
                presentClasses = overall.presentClasses,
                absentClasses = overall.absentClasses,
                leaveClasses = overall.leaveClasses,
                percentage = overall.percentage,
                minRequiredPercent = minRequiredPercent,
                shortagePercent = overall.shortagePercent,
                classesNeededForEligibility = overall.classesNeededForEligibility,
                eligible = overall.eligible
            )
        }
    }

    fun computeDepartmentStats(
        departments: List<Department>,
        students: List<Student>,
        validRecords: List<AttendanceRecord>
    ): List<DepartmentAttendanceStat> {
        return departments.map { dept ->
            val deptStudents = students.filter { it.departmentCode == dept.code && it.active }
            val deptRecords = validRecords.filter { it.departmentCode == dept.code }
            val present = deptRecords.count { it.status == AttendanceStatus.PRESENT.name }
            val pct = if (deptRecords.isEmpty()) 0.0 else (present.toDouble() / deptRecords.size) * 100.0
            DepartmentAttendanceStat(
                department = dept,
                studentCount = deptStudents.size,
                totalMarked = deptRecords.size,
                presentCount = present,
                percentage = pct
            )
        }
    }
}
