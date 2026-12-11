package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.AttendanceRecord
import com.example.data.model.Student
import com.example.data.model.AttendanceStatus
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportedStudentRow(
    val rollNumber: String,
    val fullName: String,
    val email: String,
    val mobile: String,
    val gender: String,
    val departmentCode: String,
    val course: String,
    val year: Long,
    val semester: Long,
    val section: String,
    val parentName: String,
    val parentContact: String
)

object ReportExporter {

    private fun reportsDir(context: Context): File {
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun exportCsvAndShare(
        context: Context,
        fileNamePrefix: String,
        records: List<AttendanceRecord>,
        title: String
    ): Result<File> = runCatching {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(reportsDir(context), "${fileNamePrefix}_$timestamp.csv")
        val sb = StringBuilder()
        sb.appendLine("# $title")
        sb.appendLine("Date,Period,Subject Code,Subject Name,Department,Semester,Section,Roll Number,Student Name,Status,Marked Via,Marked By")
        for (r in records.sortedByDescending { it.sessionDate }) {
            sb.appendLine(
                listOf(
                    r.sessionDate,
                    "P${r.periodNumber}",
                    r.subjectCode,
                    escapeCsv(r.subjectName),
                    r.departmentCode,
                    r.semester.toString(),
                    r.section,
                    r.studentRoll,
                    escapeCsv(r.studentName),
                    r.status,
                    r.markedVia,
                    escapeCsv(r.markedBy)
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        shareFile(context, file, "text/csv", "Share Attendance CSV Report")
        file
    }

    fun exportPdfAndShare(
        context: Context,
        fileNamePrefix: String,
        collegeName: String,
        reportTitle: String,
        subtitle: String,
        summaryLines: List<String>,
        records: List<AttendanceRecord>
    ): Result<File> = runCatching {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(reportsDir(context), "${fileNamePrefix}_$timestamp.pdf")

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        val headerPaint = Paint().apply {
            color = Color.parseColor("#0F2942")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 10.5f
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#1D5FD6")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        var y = 44f
        canvas.drawText(collegeName, 36f, y, headerPaint)
        y += 18f
        canvas.drawText(reportTitle, 36f, y, sectionPaint)
        y += 15f
        canvas.drawText(subtitle, 36f, y, subPaint)
        y += 14f
        canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
        y += 18f

        for (line in summaryLines) {
            canvas.drawText(line, 36f, y, bodyPaint)
            y += 14f
        }
        y += 10f
        canvas.drawText("Attendance Records (${records.size})", 36f, y, sectionPaint)
        y += 16f

        canvas.drawText("Date", 36f, y, bodyPaint)
        canvas.drawText("Subject", 104f, y, bodyPaint)
        canvas.drawText("Roll No", 174f, y, bodyPaint)
        canvas.drawText("Student", 252f, y, bodyPaint)
        canvas.drawText("Status", 412f, y, bodyPaint)
        canvas.drawText("Method", 488f, y, bodyPaint)
        y += 6f
        canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
        y += 14f

        for (r in records.sortedByDescending { it.sessionDate }) {
            if (y > pageHeight - 48) {
                pdf.finishPage(page)
                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = 44f
            }
            val statusColor = when (r.status) {
                AttendanceStatus.PRESENT.name -> Color.parseColor("#0F9D6B")
                AttendanceStatus.ON_LEAVE.name -> Color.parseColor("#D97706")
                else -> Color.parseColor("#DC2626")
            }
            val rowStatusPaint = Paint(bodyPaint).apply { color = statusColor }
            canvas.drawText(r.sessionDate, 36f, y, bodyPaint)
            canvas.drawText("${r.subjectCode} P${r.periodNumber}", 104f, y, bodyPaint)
            canvas.drawText(r.studentRoll.take(12), 174f, y, bodyPaint)
            canvas.drawText(r.studentName.take(24), 252f, y, bodyPaint)
            canvas.drawText(r.status, 412f, y, rowStatusPaint)
            canvas.drawText(r.markedVia, 488f, y, subPaint)
            y += 15f
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()

        shareFile(context, file, "application/pdf", "Share Attendance PDF Report")
        file
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    fun parseStudentCsv(rawCsv: String): List<ImportedStudentRow> {
        val lines = rawCsv.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        if (lines.isEmpty()) return emptyList()
        val startIndex = if (lines.first().lowercase().contains("roll")) 1 else 0
        val parsed = mutableListOf<ImportedStudentRow>()
        for (i in startIndex until lines.size) {
            val cols = lines[i].split(",").map { it.trim().trim('"') }
            if (cols.size < 4) continue
            val roll = cols.getOrElse(0) { "" }
            val name = cols.getOrElse(1) { "" }
            if (roll.length < 2 || name.length < 2) continue
            parsed.add(
                ImportedStudentRow(
                    rollNumber = roll.uppercase(),
                    fullName = name,
                    email = cols.getOrElse(2) { "${roll.lowercase()}@college.edu" }.ifBlank { "${roll.lowercase()}@college.edu" },
                    mobile = cols.getOrElse(3) { "9876543210" }.ifBlank { "9876543210" },
                    gender = cols.getOrElse(4) { "Female" }.ifBlank { "Female" },
                    departmentCode = cols.getOrElse(5) { "CSE" }.uppercase().ifBlank { "CSE" },
                    course = cols.getOrElse(6) { "B.Tech" }.ifBlank { "B.Tech" },
                    year = cols.getOrNull(7)?.toLongOrNull()?.coerceIn(1L, 6L) ?: 3L,
                    semester = cols.getOrNull(8)?.toLongOrNull()?.coerceIn(1L, 8L) ?: 5L,
                    section = cols.getOrElse(9) { "A" }.uppercase().ifBlank { "A" },
                    parentName = cols.getOrElse(10) { "Guardian of $name" }.ifBlank { "Guardian of $name" },
                    parentContact = cols.getOrElse(11) { "9876500000" }.ifBlank { "9876500000" }
                )
            )
        }
        return parsed
    }

    fun sampleBulkCsvTemplate(): String = """
        rollNumber,fullName,email,mobile,gender,departmentCode,course,year,semester,section,parentName,parentContact
        CS2024011,Neha Chawla,neha.c@apex.edu,9811122233,Female,CSE,B.Tech CSE,3,5,A,Suresh Chawla,9811100011
        CS2024012,Arjun Menon,arjun.m@apex.edu,9811122244,Male,CSE,B.Tech CSE,3,5,A,Deepa Menon,9811100022
    """.trimIndent()
}
