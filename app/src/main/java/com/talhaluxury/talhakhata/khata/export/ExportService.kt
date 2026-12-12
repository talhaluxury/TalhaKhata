package com.talhaluxury.talhakhata.khata.export

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ExportFormat(val title: String, val mime: String, val extension: String) {
    PDF("PDF", "application/pdf", "pdf"),
    EXCEL("Excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx"),
    CSV("CSV", "text/csv", "csv"),
}

/** A file that was really written. Nothing of this type exists unless the bytes reached the chosen location. */
data class SavedFile(val uri: Uri, val format: ExportFormat, val name: String, val bytes: Int)

class ExportService(private val context: Context) {
    fun build(format: ExportFormat, businessName: String, tables: List<ReportTable>): ByteArray = when (format) {
        ExportFormat.PDF -> PdfExporter.render(businessName, tables)
        ExportFormat.EXCEL -> XlsxWriter.write(tables)
        ExportFormat.CSV -> {
            // CSV holds one table. Several tables are joined one after another with a blank line between.
            val parts = tables.map { CsvWriter.write(it) }
            if (parts.size == 1) {
                parts[0]
            } else {
                val bom = 3
                val joined = java.io.ByteArrayOutputStream()
                parts.forEachIndexed { i, bytes ->
                    if (i == 0) joined.write(bytes) else {
                        joined.write("\r\n".toByteArray())
                        joined.write(bytes, bom, bytes.size - bom)
                    }
                }
                joined.toByteArray()
            }
        }
    }

    /** Writes the file where the user chose and checks that it really has the content. */
    suspend fun save(uri: Uri, bytes: ByteArray, format: ExportFormat, name: String): SavedFile = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("This location cannot be written")
        stream.use {
            it.write(bytes)
            it.flush()
        }
        val size = context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
        // Some storage apps report 0 or -1 for the size; only a file that is clearly too short is an error.
        if (size > 0 && size < bytes.size.toLong()) throw IOException("The file was not saved completely")
        SavedFile(uri, format, name, bytes.size)
    }

    fun open(file: SavedFile): String? = launch(
        Intent(Intent.ACTION_VIEW).setDataAndType(file.uri, file.format.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        "No app on this phone can open ${file.format.title} files.",
    )

    fun share(file: SavedFile): String? {
        val send = Intent(Intent.ACTION_SEND).setType(file.format.mime)
            .putExtra(Intent.EXTRA_STREAM, file.uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return launch(Intent.createChooser(send, "Share ${file.name}"), "Sharing is not available.")
    }

    fun print(file: SavedFile, activity: Context): String? {
        if (file.format != ExportFormat.PDF) return "Printing works with PDF files. Save a PDF to print."
        return try {
            val manager = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
            manager.print(file.name, PdfPrintAdapter(context, file), null)
            null
        } catch (e: Exception) {
            "Printing is not available on this phone."
        }
    }

    /** Returns an error message, or null when the other app was started. */
    private fun launch(intent: Intent, missing: String): String? = try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        null
    } catch (e: ActivityNotFoundException) {
        missing
    } catch (e: SecurityException) {
        "This file could not be opened. Please save it again."
    }
}

private class PdfPrintAdapter(private val context: Context, private val file: SavedFile) : PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(file.name)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        try {
            val input = context.contentResolver.openInputStream(file.uri) ?: throw IOException("Cannot read the file")
            input.use { source ->
                FileOutputStream(destination.fileDescriptor).use { target -> source.copyTo(target) }
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(e.message)
        }
    }
}
