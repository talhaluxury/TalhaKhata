package com.talhaluxury.talhakhata.data.images

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Bill photos, kept in the app's private storage. The database stores only the file name. */
class ImageStore(private val context: Context) {
    val directory: File get() = File(context.filesDir, "bill_images").apply { mkdirs() }

    fun file(name: String): File = File(directory, name)

    fun delete(name: String) {
        if (name.isNotEmpty()) file(name).delete()
    }

    /** Copies a photo in, upright and reduced in size. Returns the new file name. */
    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        val bitmap = decode(uri) ?: throw IOException("This photo could not be read")
        val name = "${UUID.randomUUID()}.jpg"
        file(name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        name
    }

    /**
     * Makes an upright, reduced copy of a captured or picked photo in the cache, for scanning.
     * Nothing is kept permanently until the user saves the bill and [adopt] is called.
     */
    suspend fun stage(uri: Uri): File = withContext(Dispatchers.IO) {
        val bitmap = decode(uri, STAGE_SIDE) ?: throw IOException("This photo could not be read")
        val folder = File(context.cacheDir, "scans").apply { mkdirs() }
        val staged = File(folder, "staged-${UUID.randomUUID()}.jpg")
        staged.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        staged
    }

    /** Removes scan leftovers (failed or abandoned scans) that are older than a day. */
    fun clearOldScanCache() {
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        File(context.cacheDir, "scans").listFiles().orEmpty()
            .filter { it.isFile && it.lastModified() < cutoff }
            .forEach { it.delete() }
    }

    /** Moves a staged photo into permanent storage. Returns the new file name. */
    suspend fun adopt(staged: File): String = withContext(Dispatchers.IO) {
        val name = "${UUID.randomUUID()}.jpg"
        staged.copyTo(file(name), overwrite = false)
        name
    }

    suspend fun fingerprint(file: File): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun load(name: String, maxSide: Int): Bitmap? = loadFile(file(name), maxSide)

    /** Any image file, for example a staged scan that is not saved yet. */
    suspend fun loadFile(file: File, maxSide: Int): Bitmap? = withContext(Dispatchers.IO) {
        val path = file.takeIf { it.isFile }?.path ?: return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        BitmapFactory.decodeFile(path, sampled(bounds, maxSide))
    }

    private fun sampled(bounds: BitmapFactory.Options, maxSide: Int) = BitmapFactory.Options().apply {
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
        inSampleSize = sample
    }

    private fun open(uri: Uri) = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open photo")

    private fun decode(uri: Uri, maxSide: Int = MAX_SIDE): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        val bitmap = open(uri).use { BitmapFactory.decodeStream(it, null, sampled(bounds, maxSide)) } ?: return null

        val orientation = open(uri).use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private companion object {
        const val MAX_SIDE = 2000

        /** Scans keep more detail than form photos: small print on a long receipt needs it. */
        const val STAGE_SIDE = 3000
    }
}
