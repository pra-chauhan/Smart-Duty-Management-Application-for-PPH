package com.example.pdf

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.domain.DutySummaryCounts
import com.example.domain.DutyTimeUtils
import java.io.File

object DutyShareUtils {
    private const val WHATSAPP_PACKAGE = "com.whatsapp"
    private const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"

    fun getPdfUri(context: Context, pdfFile: File): Uri {
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, pdfFile)
    }

    fun buildShareCaption(dateIso: String, summary: DutySummaryCounts): String {
        val dateText = DutyTimeUtils.formatShortDisplayDate(dateIso)
        return buildString {
            append("Daily Duty Register – $dateText\n")
            append("Shift 1: ${summary.shift1Count} | Shift 2: ${summary.shift2Count} | Shift 3: ${summary.shift3Count} | REST: ${summary.restCount}")
            if (summary.otCount > 0) {
                append(" | OT: ${summary.otCount}")
            }
            append("\nPlease see the attached PDF duty sheet.")
        }
    }

    fun shareOnWhatsApp(
        context: Context,
        pdfFile: File,
        dateIso: String,
        summary: DutySummaryCounts,
    ) {
        val uri = getPdfUri(context, pdfFile)
        val caption = buildShareCaption(dateIso, summary)
        val whatsappPkg = findInstalledWhatsAppPackage(context)

        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            putExtra(Intent.EXTRA_SUBJECT, "Daily Duty Register - ${DutyTimeUtils.formatShortDisplayDate(dateIso)}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (whatsappPkg != null) {
            baseIntent.setPackage(whatsappPkg)
            try {
                context.startActivity(baseIntent)
                return
            } catch (_: ActivityNotFoundException) {
                // Fall through to generic share sheet
            }
        }

        // Graceful fallback if WhatsApp is not installed on device
        Toast.makeText(
            context,
            "WhatsApp not found — opening share menu instead",
            Toast.LENGTH_SHORT,
        ).show()
        sharePdfGeneric(context, pdfFile, dateIso, summary)
    }

    fun sharePdfGeneric(
        context: Context,
        pdfFile: File,
        dateIso: String,
        summary: DutySummaryCounts,
    ) {
        val uri = getPdfUri(context, pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, buildShareCaption(dateIso, summary))
            putExtra(Intent.EXTRA_SUBJECT, "Daily Duty Register - ${DutyTimeUtils.formatShortDisplayDate(dateIso)}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Duty Register PDF").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app available to share PDF", Toast.LENGTH_SHORT).show()
        }
    }

    fun openPdf(context: Context, pdfFile: File) {
        val uri = getPdfUri(context, pdfFile)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(viewIntent, "Open Duty Sheet PDF"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No PDF viewer installed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun findInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        for (pkg in listOf(WHATSAPP_PACKAGE, WHATSAPP_BUSINESS_PACKAGE)) {
            try {
                pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
                return pkg
            } catch (_: PackageManager.NameNotFoundException) {
                // try next
            }
        }
        return null
    }
}
