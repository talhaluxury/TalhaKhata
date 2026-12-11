package com.talhaluxury.talhakhata.data.backup

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.data.local.INSERT_DELIVERY_CATEGORY
import com.talhaluxury.talhakhata.data.local.TalhaKhataDatabase
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Backup is one ZIP file chosen by the user: data.json plus the bill photos.
 * Restore replaces all data and is all-or-nothing: a bad file changes nothing.
 * Backups made by version 0.2 (plain JSON, no photos) can still be restored.
 */
class BackupManager(
    private val db: TalhaKhataDatabase,
    private val context: Context,
    private val images: ImageStore,
) {
    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val tables = JSONObject()
        db.withTransaction {
            val sqlite = db.openHelper.writableDatabase
            TABLES.forEach { tables.put(it, read(sqlite, it)) }
        }
        val root = JSONObject()
            .put("app", APP_ID)
            .put("version", FORMAT_VERSION)
            .put("tables", tables)
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot write this file")
        ZipOutputStream(stream.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_ENTRY))
            zip.write(root.toString().toByteArray())
            zip.closeEntry()
            images.directory.listFiles().orEmpty().filter { it.isFile }.forEach { file ->
                zip.putNextEntry(ZipEntry(IMAGE_PREFIX + file.name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    suspend fun restore(uri: Uri) = withContext(Dispatchers.IO) {
        val staging = File(context.cacheDir, "restore")
        staging.deleteRecursively()
        staging.mkdirs()
        try {
            val content = unpack(uri, staging)
            apply(content)
            // The database is restored; now put its photos in place.
            val restored = staging.listFiles().orEmpty()
            images.directory.listFiles().orEmpty().forEach { it.delete() }
            restored.forEach { it.copyTo(images.file(it.name), overwrite = true) }
        } finally {
            staging.deleteRecursively()
        }
    }

    /** Returns the JSON text and copies any photos into [staging]. */
    private fun unpack(uri: Uri, staging: File): String {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot read this file")
        BufferedInputStream(stream).use { input ->
            input.mark(2)
            val isZip = input.read() == 'P'.code && input.read() == 'K'.code
            input.reset()
            if (!isZip) return input.readBytes().decodeToString()

            var data: String? = null
            val zip = ZipInputStream(input)
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == DATA_ENTRY) {
                    data = zip.readBytes().decodeToString()
                } else {
                    // Only plain photo names are accepted, so a file cannot be written elsewhere.
                    val name = entry.name.removePrefix(IMAGE_PREFIX)
                    if (entry.name.startsWith(IMAGE_PREFIX) && IMAGE_NAME.matches(name)) {
                        File(staging, name).outputStream().use { zip.copyTo(it) }
                    }
                }
            }
            return requireNotNull(data) { "This is not a Talha Khata backup" }
        }
    }

    private suspend fun apply(content: String) {
        try {
            val root = JSONObject(content)
            require(root.optString("app") == APP_ID) { "This is not a Talha Khata backup" }
            require(root.getInt("version") in 1..FORMAT_VERSION) { "This backup is from a newer app version" }
            val tables = root.getJSONObject("tables")

            db.withTransaction {
                val sqlite = db.openHelper.writableDatabase
                // Children first when deleting, parents first when inserting.
                TABLES.asReversed().forEach { sqlite.execSQL("DELETE FROM $it") }
                TABLES.forEach { write(sqlite, it, tables.getJSONArray(it)) }
                sqlite.execSQL(INSERT_DELIVERY_CATEGORY)
            }
        } catch (e: JSONException) {
            throw IllegalArgumentException("This backup file is damaged")
        }
    }

    private fun read(sqlite: SupportSQLiteDatabase, table: String): JSONArray {
        val rows = JSONArray()
        sqlite.query("SELECT * FROM $table").use { cursor ->
            while (cursor.moveToNext()) {
                val row = JSONObject()
                for (i in 0 until cursor.columnCount) {
                    val value: Any = when (cursor.getType(i)) {
                        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                        Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                        else -> cursor.getString(i)
                    }
                    row.put(cursor.getColumnName(i), value)
                }
                rows.put(row)
            }
        }
        return rows
    }

    private fun write(sqlite: SupportSQLiteDatabase, table: String, rows: JSONArray) {
        // Only real column names are accepted from the file.
        val columns = sqlite.query("SELECT * FROM $table LIMIT 0").use { it.columnNames.toSet() }
        for (index in 0 until rows.length()) {
            val row = rows.getJSONObject(index)
            val values = ContentValues()
            for (name in row.keys()) {
                require(name in columns) { "This backup file is damaged" }
                when {
                    row.isNull(name) -> values.putNull(name)
                    row.get(name) is Number -> values.put(name, row.getLong(name))
                    else -> values.put(name, row.getString(name))
                }
            }
            sqlite.insert(table, SQLiteDatabase.CONFLICT_ABORT, values)
        }
    }

    private companion object {
        const val APP_ID = "talha-khata"
        const val FORMAT_VERSION = 3
        const val DATA_ENTRY = "data.json"
        const val IMAGE_PREFIX = "images/"
        val IMAGE_NAME = Regex("[A-Za-z0-9-]+\\.jpg")

        /** Ordered so that referenced tables come before the tables that reference them. */
        val TABLES = listOf(
            "categories",
            "business_settings",
            "daily_sales",
            "market_bills",
            "business_expenses",
            "cash_movements",
        )
    }
}
