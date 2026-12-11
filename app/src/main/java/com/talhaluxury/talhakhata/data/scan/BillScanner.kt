package com.talhaluxury.talhakhata.data.scan

import android.content.Context
import android.graphics.Rect
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.talhaluxury.talhakhata.domain.scan.BillTextParser
import com.talhaluxury.talhakhata.domain.scan.ScannedBill
import java.io.IOException
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** The photo had no readable text at all. */
class NoTextFoundException : IOException("No text found")

/**
 * On-device text recognition (ML Kit, bundled model: works offline from the first launch).
 * Nothing is uploaded. The Latin model reads English and Roman-Urdu print; ML Kit has no
 * Urdu-script model, so Urdu handwriting or print usually has to be typed in at review.
 */
class BillScanner(private val context: Context) {

    suspend fun scan(uri: Uri): ScannedBill {
        val image = withContext(Dispatchers.IO) { InputImage.fromFilePath(context, uri) }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val text = try {
            suspendCancellableCoroutine<Text> { continuation ->
                recognizer.process(image)
                    .addOnSuccessListener { continuation.resume(it) }
                    .addOnFailureListener { continuation.resumeWithException(it) }
            }
        } finally {
            recognizer.close()
        }
        val rows = rowsOf(text)
        if (rows.isEmpty()) throw NoTextFoundException()
        return BillTextParser.parse(rows, LocalDate.now())
    }

    /**
     * The recogniser returns columns separately ("TOTAL" and "2,800" in different blocks),
     * so lines at the same height are joined back into one row.
     */
    private fun rowsOf(text: Text): List<String> {
        val lines = text.textBlocks.flatMap { it.lines }
            .mapNotNull { line -> line.boundingBox?.let { box -> box to line.text } }
            .sortedBy { it.first.centerY() }
        val rows = mutableListOf<MutableList<Pair<Rect, String>>>()
        for (line in lines) {
            val row = rows.lastOrNull()
            val sameHeight = row != null &&
                kotlin.math.abs(line.first.centerY() - row.first().first.centerY()) < line.first.height() * 0.6f
            if (sameHeight) rows.last().add(line) else rows.add(mutableListOf(line))
        }
        return rows.map { row -> row.sortedBy { it.first.left }.joinToString(" ") { it.second } }
    }
}
