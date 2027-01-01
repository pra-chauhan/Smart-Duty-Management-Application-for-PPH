package com.example.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.DutyAllocationEntity
import com.example.data.DutyRegisterEntity
import com.example.data.OvertimeEntryEntity
import com.example.domain.DutySummaryCounts
import com.example.domain.DutyTimeUtils
import com.example.domain.RegisterStatus
import com.example.domain.ShiftType
import java.io.File
import java.io.FileOutputStream

object DutyPdfGenerator {
    private const val PAGE_WIDTH = 595   // A4 width in PostScript points
    private const val PAGE_HEIGHT = 842  // A4 height in PostScript points
    private const val MARGIN = 26f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2f) // 543f
    private const val BOTTOM_SAFE_Y = 775f

    // Column widths summing to 543f
    private val COL_WIDTHS = floatArrayOf(34f, 76f, 148f, 82f, 97f, 106f)

    private val COLOR_NAVY = Color.rgb(20, 54, 93)
    private val COLOR_NAVY_LIGHT = Color.rgb(230, 239, 248)
    private val COLOR_GREEN = Color.rgb(27, 122, 67)
    private val COLOR_GREEN_BG = Color.rgb(226, 244, 234)
    private val COLOR_AMBER = Color.rgb(180, 83, 9)
    private val COLOR_AMBER_BG = Color.rgb(254, 243, 199)
    private val COLOR_INDIGO = Color.rgb(55, 48, 163)
    private val COLOR_REST_BG = Color.rgb(226, 232, 240)
    private val COLOR_ROW_ALT = Color.rgb(248, 250, 252)
    private val COLOR_BORDER = Color.rgb(203, 213, 225)
    private val COLOR_TEXT_DARK = Color.rgb(15, 23, 42)
    private val COLOR_TEXT_MUTED = Color.rgb(71, 85, 105)
    private val COLOR_UNASSIGNED_BG = Color.rgb(254, 226, 226)
    private val COLOR_UNASSIGNED_TEXT = Color.rgb(153, 27, 27)

    fun generateDutyPdf(
        context: Context,
        dateIso: String,
        register: DutyRegisterEntity?,
        allocations: List<DutyAllocationEntity>,
        overtimeEntries: List<OvertimeEntryEntity>,
        summary: DutySummaryCounts,
    ): File {
        val outputDir = File(context.cacheDir, "duty_sheets").apply { mkdirs() }
        val outputFile = File(outputDir, "Duty_Register_$dateIso.pdf")

        val pdf = PdfDocument()
        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        val status = RegisterStatus.fromCode(register?.status ?: RegisterStatus.DRAFT.code)
        var y = drawPageHeader(canvas, dateIso, status, summary, isContinuation = false)

        // --- REGULAR DUTY SECTION ---
        y = drawSectionTitle(canvas, y, "REGULAR DUTY ALLOCATION", COLOR_NAVY)
        y = drawTableHeader(
            canvas,
            y,
            listOf("Sr.", "Designation", "Employee Name", "Start Time", "End Time", "Location / Status"),
            COLOR_NAVY,
        )

        val sortedAllocations = allocations.sortedWith(compareBy({ it.serialNumber }, { it.id }))
        sortedAllocations.forEachIndexed { index, allocation ->
            if (y + 24f > BOTTOM_SAFE_Y) {
                drawFooter(canvas, pageNumber, status, register?.publishedAt)
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawPageHeader(canvas, dateIso, status, summary, isContinuation = true)
                y = drawSectionTitle(canvas, y, "REGULAR DUTY ALLOCATION (CONT.)", COLOR_NAVY)
                y = drawTableHeader(
                    canvas,
                    y,
                    listOf("Sr.", "Designation", "Employee Name", "Start Time", "End Time", "Location / Status"),
                    COLOR_NAVY,
                )
            }

            val shift = ShiftType.fromCode(allocation.shiftCode)
            val rowBg = when {
                shift == ShiftType.REST -> COLOR_REST_BG
                shift == ShiftType.UNASSIGNED -> COLOR_UNASSIGNED_BG
                index % 2 == 1 -> COLOR_ROW_ALT
                else -> Color.WHITE
            }
            val startText = when (shift) {
                ShiftType.REST -> "REST"
                ShiftType.UNASSIGNED -> "—"
                else -> shift.startDisplay
            }
            val endText = when (shift) {
                ShiftType.REST -> "REST"
                ShiftType.UNASSIGNED -> "—"
                ShiftType.SHIFT_3 -> "${shift.endDisplay} (+1)"
                else -> shift.endDisplay
            }
            val locationText = when (shift) {
                ShiftType.REST -> "REST"
                ShiftType.UNASSIGNED -> "Not Assigned"
                else -> allocation.location.ifBlank { "Location Missing" }
            }
            val statusColor = when (shift) {
                ShiftType.REST -> COLOR_TEXT_MUTED
                ShiftType.UNASSIGNED -> COLOR_UNASSIGNED_TEXT
                ShiftType.SHIFT_1 -> COLOR_GREEN
                ShiftType.SHIFT_2 -> COLOR_AMBER
                ShiftType.SHIFT_3 -> COLOR_INDIGO
            }

            y = drawTableRow(
                canvas = canvas,
                y = y,
                rowHeight = 23f,
                bgColor = rowBg,
                cells = listOf(
                    String.format("%02d", allocation.serialNumber),
                    allocation.designation,
                    allocation.employeeName,
                    startText,
                    endText,
                    locationText,
                ),
                lastColColor = statusColor,
                boldLastCol = shift == ShiftType.REST || shift == ShiftType.UNASSIGNED || allocation.location.isNotBlank(),
            )
        }

        y += 18f

        // --- OVERTIME SECTION ---
        if (y + 68f > BOTTOM_SAFE_Y) {
            drawFooter(canvas, pageNumber, status, register?.publishedAt)
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = drawPageHeader(canvas, dateIso, status, summary, isContinuation = true)
        }

        y = drawSectionTitle(canvas, y, "OVERTIME (OT) DUTY", COLOR_AMBER)
        y = drawTableHeader(
            canvas,
            y,
            listOf("Sr.", "Designation", "Employee Name", "OT Start", "OT End", "OT Location"),
            COLOR_AMBER,
        )

        if (overtimeEntries.isEmpty()) {
            val rect = RectF(MARGIN, y, MARGIN + CONTENT_WIDTH, y + 26f)
            canvas.drawRect(rect, fillPaint(Color.WHITE))
            canvas.drawRect(rect, strokePaint(COLOR_BORDER, 0.8f))
            val textPaint = textPaint(10f, COLOR_TEXT_MUTED, bold = false, align = Paint.Align.CENTER)
            canvas.drawText("No overtime (OT) duty assigned for this date.", PAGE_WIDTH / 2f, y + 16.5f, textPaint)
            y += 26f
        } else {
            overtimeEntries.forEachIndexed { index, ot ->
                if (y + 24f > BOTTOM_SAFE_Y) {
                    drawFooter(canvas, pageNumber, status, register?.publishedAt)
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = drawPageHeader(canvas, dateIso, status, summary, isContinuation = true)
                    y = drawSectionTitle(canvas, y, "OVERTIME (OT) DUTY (CONT.)", COLOR_AMBER)
                    y = drawTableHeader(
                        canvas,
                        y,
                        listOf("Sr.", "Designation", "Employee Name", "OT Start", "OT End", "OT Location"),
                        COLOR_AMBER,
                    )
                }

                val startText = DutyTimeUtils.formatMinutes12Hour(ot.startMinutes)
                val endText = DutyTimeUtils.formatMinutes12Hour(ot.endMinutes) + if (ot.extendsNextDay) " (+1)" else ""
                val bg = if (index % 2 == 0) COLOR_AMBER_BG else Color.WHITE
                y = drawTableRow(
                    canvas = canvas,
                    y = y,
                    rowHeight = 23f,
                    bgColor = bg,
                    cells = listOf(
                        String.format("%02d", index + 1),
                        ot.designation,
                        ot.employeeName,
                        startText,
                        endText,
                        ot.location,
                    ),
                    lastColColor = COLOR_AMBER,
                    boldLastCol = true,
                )
            }
        }

        drawFooter(canvas, pageNumber, status, register?.publishedAt)
        pdf.finishPage(page)

        FileOutputStream(outputFile).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        return outputFile
    }

    private fun drawPageHeader(
        canvas: Canvas,
        dateIso: String,
        status: RegisterStatus,
        summary: DutySummaryCounts,
        isContinuation: Boolean,
    ): Float {
        var y = MARGIN
        val headerHeight = if (isContinuation) 46f else 64f
        val headerRect = RectF(MARGIN, y, MARGIN + CONTENT_WIDTH, y + headerHeight)
        canvas.drawRoundRect(headerRect, 6f, 6f, fillPaint(COLOR_NAVY))

        canvas.drawText(
            "DAILY DUTY REGISTER",
            MARGIN + 14f,
            y + (if (isContinuation) 22f else 28f),
            textPaint(if (isContinuation) 14f else 18f, Color.WHITE, bold = true),
        )
        canvas.drawText(
            "Date: ${DutyTimeUtils.formatLongDisplayDate(dateIso)}",
            MARGIN + 14f,
            y + (if (isContinuation) 37f else 48f),
            textPaint(10.5f, COLOR_NAVY_LIGHT, bold = false),
        )

        // Status pill on right
        val pillWidth = 84f
        val pillHeight = 22f
        val pillLeft = MARGIN + CONTENT_WIDTH - pillWidth - 14f
        val pillTop = y + (headerHeight - pillHeight) / 2f
        val pillBg = if (status == RegisterStatus.PUBLISHED) COLOR_GREEN_BG else COLOR_AMBER_BG
        val pillFg = if (status == RegisterStatus.PUBLISHED) COLOR_GREEN else COLOR_AMBER
        canvas.drawRoundRect(RectF(pillLeft, pillTop, pillLeft + pillWidth, pillTop + pillHeight), 11f, 11f, fillPaint(pillBg))
        canvas.drawText(
            status.label.uppercase(),
            pillLeft + pillWidth / 2f,
            pillTop + 14.5f,
            textPaint(9.5f, pillFg, bold = true, align = Paint.Align.CENTER),
        )

        y += headerHeight + 10f

        if (!isContinuation) {
            val summaryRect = RectF(MARGIN, y, MARGIN + CONTENT_WIDTH, y + 26f)
            canvas.drawRoundRect(summaryRect, 4f, 4f, fillPaint(COLOR_NAVY_LIGHT))
            canvas.drawRoundRect(summaryRect, 4f, 4f, strokePaint(COLOR_BORDER, 0.9f))
            val summaryText =
                "Total: ${summary.totalEmployees}   |   Shift 1: ${summary.shift1Count}   |   " +
                    "Shift 2: ${summary.shift2Count}   |   Shift 3: ${summary.shift3Count}   |   " +
                    "REST: ${summary.restCount}   |   OT: ${summary.otCount}"
            canvas.drawText(
                summaryText,
                PAGE_WIDTH / 2f,
                y + 16.5f,
                textPaint(9.5f, COLOR_NAVY, bold = true, align = Paint.Align.CENTER),
            )
            y += 38f
        } else {
            y += 6f
        }
        return y
    }

    private fun drawSectionTitle(canvas: Canvas, y: Float, title: String, accentColor: Int): Float {
        canvas.drawRect(RectF(MARGIN, y, MARGIN + 4f, y + 14f), fillPaint(accentColor))
        canvas.drawText(title, MARGIN + 10f, y + 11.5f, textPaint(10.5f, accentColor, bold = true))
        return y + 19f
    }

    private fun drawTableHeader(
        canvas: Canvas,
        y: Float,
        headers: List<String>,
        bgColor: Int,
    ): Float {
        val height = 22f
        val rowRect = RectF(MARGIN, y, MARGIN + CONTENT_WIDTH, y + height)
        canvas.drawRect(rowRect, fillPaint(bgColor))
        var x = MARGIN
        headers.forEachIndexed { i, title ->
            val w = COL_WIDTHS[i]
            val align = if (i == 0) Paint.Align.CENTER else Paint.Align.LEFT
            val tx = if (i == 0) x + w / 2f else x + 6f
            canvas.drawText(title, tx, y + 14.5f, textPaint(9f, Color.WHITE, bold = true, align = align))
            if (i > 0) {
                canvas.drawLine(x, y, x, y + height, strokePaint(Color.argb(65, 255, 255, 255), 0.7f))
            }
            x += w
        }
        return y + height
    }

    private fun drawTableRow(
        canvas: Canvas,
        y: Float,
        rowHeight: Float,
        bgColor: Int,
        cells: List<String>,
        lastColColor: Int,
        boldLastCol: Boolean,
    ): Float {
        val rowRect = RectF(MARGIN, y, MARGIN + CONTENT_WIDTH, y + rowHeight)
        canvas.drawRect(rowRect, fillPaint(bgColor))
        canvas.drawRect(rowRect, strokePaint(COLOR_BORDER, 0.7f))

        var x = MARGIN
        cells.forEachIndexed { i, raw ->
            val w = COL_WIDTHS[i]
            val text = fitText(raw, w - 10f, 9.2f, bold = (i == 2 || (i == 5 && boldLastCol)))
            val color = if (i == 5) lastColColor else if (i == 0) COLOR_TEXT_MUTED else COLOR_TEXT_DARK
            val bold = i == 2 || (i == 5 && boldLastCol)
            val align = if (i == 0) Paint.Align.CENTER else Paint.Align.LEFT
            val tx = if (i == 0) x + w / 2f else x + 6f
            canvas.drawText(text, tx, y + 15f, textPaint(9.2f, color, bold = bold, align = align))
            if (i > 0) {
                canvas.drawLine(x, y, x, y + rowHeight, strokePaint(COLOR_BORDER, 0.6f))
            }
            x += w
        }
        return y + rowHeight
    }

    private fun drawFooter(
        canvas: Canvas,
        pageNumber: Int,
        status: RegisterStatus,
        publishedAt: Long?,
    ) {
        val footerTop = 784f
        canvas.drawLine(MARGIN, footerTop, MARGIN + CONTENT_WIDTH, footerTop, strokePaint(COLOR_BORDER, 0.9f))
        canvas.drawText(
            "Shift 1: 07:00 AM–02:00 PM   •   Shift 2: 02:00 PM–10:00 PM   •   Shift 3: 10:00 PM–07:00 AM (Next Day)",
            PAGE_WIDTH / 2f,
            footerTop + 14f,
            textPaint(8f, COLOR_TEXT_MUTED, bold = false, align = Paint.Align.CENTER),
        )
        canvas.drawText(
            "Supervisor Sign: _______________________",
            MARGIN,
            footerTop + 36f,
            textPaint(9f, COLOR_TEXT_DARK, bold = true),
        )
        val ts = publishedAt?.let { DutyTimeUtils.formatTimestamp(it) }
            ?: DutyTimeUtils.formatTimestamp(System.currentTimeMillis())
        canvas.drawText(
            "${status.label} • $ts • Page $pageNumber",
            MARGIN + CONTENT_WIDTH,
            footerTop + 36f,
            textPaint(8f, COLOR_TEXT_MUTED, bold = false, align = Paint.Align.RIGHT),
        )
    }

    private fun fitText(text: String, maxWidth: Float, size: Float, bold: Boolean): String {
        val p = textPaint(size, COLOR_TEXT_DARK, bold = bold)
        if (p.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 3 && p.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private fun strokePaint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
    }

    private fun textPaint(
        size: Float,
        color: Int,
        bold: Boolean,
        align: Paint.Align = Paint.Align.LEFT,
    ) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
        textAlign = align
    }
}
