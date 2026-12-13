package com.talhaluxury.talhakhata.data.backup

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.provider.DocumentsContract
import androidx.room.InvalidationTracker
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.data.local.DefaultCategories
import com.talhaluxury.talhakhata.data.local.INSERT_DELIVERY_CATEGORY
import com.talhaluxury.talhakhata.data.local.TalhaKhataDatabase
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Backup is one ZIP file chosen by the user: data.json plus the bill photos.
 *
 * Restore replaces all data and is careful about it:
 * 1. the file is unpacked and every row is validated BEFORE the database is touched;
 * 2. a safety copy of the current data is saved inside the app (see [restoreSafetyCopy]);
 * 3. the database is replaced in one transaction, so a failure changes nothing.
 *
 * Backups made by version 0.2 (plain JSON, no photos) can still be restored.
 */
class BackupManager(
    private val db: TalhaKhataDatabase,
    private val context: Context,
    private val images: ImageStore,
) {
    private val prefs = BackupPrefs(context)
    private val folderLock = Mutex()

    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val json = snapshotJson()
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot write this file")
        writeZip(stream, json)
        prefs.lastBackupAt = System.currentTimeMillis()
    }

    // ---- backup folder, daily backup and sharing -----------------------------------------------

    fun backupFolder(): Uri? = prefs.folderUri?.let { Uri.parse(it) }

    fun lastBackupAt(): Long = prefs.lastBackupAt

    /** A readable name of the chosen folder, for the Settings screen. */
    fun folderLabel(): String? {
        val folder = backupFolder() ?: return null
        return try {
            DocumentsContract.getTreeDocumentId(folder).substringAfter(':').ifBlank { "Phone storage" }
        } catch (e: Exception) {
            "Chosen folder"
        }
    }

    fun chooseFolder(uri: Uri) {
        prefs.folderUri = uri.toString()
    }

    fun stopFolderBackup() {
        prefs.folderUri = null
    }

    /** Writes today's backup into the owner's folder and keeps the newest few. Returns the new file. */
    suspend fun backupToFolder(tree: Uri, day: LocalDate): Uri = folderLock.withLock {
        prefs.dirty = false
        try {
            writeFolderBackup(tree, day)
        } catch (e: Exception) {
            prefs.dirty = true
            throw e
        }
    }

    private suspend fun writeFolderBackup(tree: Uri, day: LocalDate): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
        val name = "$FOLDER_PREFIX$day.zip"
        // A backup made earlier today is replaced.
        listFolderBackups(tree, rootId).filter { it.second == name }.forEach { runCatching { DocumentsContract.deleteDocument(resolver, it.first) } }
        val file = DocumentsContract.createDocument(resolver, parent, "application/zip", name)
            ?: throw IOException("A backup file could not be created in that folder")
        try {
            export(file)
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, file) }
            throw e
        }
        listFolderBackups(tree, rootId).sortedBy { it.second }.dropLast(KEEP_FOLDER_BACKUPS)
            .forEach { runCatching { DocumentsContract.deleteDocument(resolver, it.first) } }
        file
    }

    private fun listFolderBackups(tree: Uri, rootId: String): List<Pair<Uri, String>> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
        val found = ArrayList<Pair<Uri, String>>()
        val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0) ?: continue
                val displayName = cursor.getString(1) ?: continue
                if (displayName.startsWith(FOLDER_PREFIX) && displayName.endsWith(".zip")) {
                    found.add(DocumentsContract.buildDocumentUriUsingTree(tree, id) to displayName)
                }
            }
        }
        return found
    }

    /** Runs once a day when the app starts, if a folder was chosen. Failures stay quiet; the reminder covers them. */
    suspend fun autoBackupIfDue(today: LocalDate) {
        val folder = backupFolder() ?: return
        if (prefs.lastAutoDay == today.toEpochDay()) return
        try {
            backupToFolder(folder, today)
            prefs.lastAutoDay = today.toEpochDay()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Folder removed or permission lost: the owner is warned after seven days without a backup.
        }
    }

    /** Marks the data as changed whenever anything in the database is written. Call once, off the main thread. */
    fun watchChanges() {
        db.invalidationTracker.addObserver(
            object : InvalidationTracker.Observer(WATCHED_TABLES) {
                override fun onInvalidated(tables: Set<String>) {
                    prefs.dirty = true
                }
            },
        )
    }

    /** Called when the app goes to the background: saves a backup in the folder if anything changed. */
    suspend fun backupIfChanged(today: LocalDate) {
        val folder = backupFolder() ?: return
        if (!prefs.dirty) return
        try {
            backupToFolder(folder, today)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The owner is warned after seven days without a backup.
        }
    }

    /** A backup file in the app's cache, ready to be sent with the share sheet. */
    suspend fun exportForSharing(day: LocalDate): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        dir.listFiles().orEmpty().forEach { it.delete() }
        val file = File(dir, "$FOLDER_PREFIX$day.zip")
        val json = snapshotJson()
        file.outputStream().use { writeZip(it, json) }
        prefs.lastBackupAt = System.currentTimeMillis()
        file
    }

    suspend fun restore(uri: Uri) = withContext(Dispatchers.IO) {
        restoreFrom { context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot read this file") }
    }

    /** True when the data from just before an earlier restore is still kept inside the app. */
    fun hasSafetyCopy(): Boolean = safetyFiles().isNotEmpty()

    /** Puts back the data that was in the app just before the last restore. */
    suspend fun restoreSafetyCopy() = withContext(Dispatchers.IO) {
        val file = safetyFiles().lastOrNull() ?: throw IOException("There is no earlier data to go back to")
        restoreFrom { file.inputStream() }
    }

    private suspend fun snapshotJson(): String {
        val tables = JSONObject()
        db.withTransaction {
            val sqlite = db.openHelper.writableDatabase
            TABLES.forEach { tables.put(it, read(sqlite, it)) }
        }
        return JSONObject()
            .put("app", APP_ID)
            .put("version", FORMAT_VERSION)
            .put("tables", tables)
            .toString()
    }

    private fun writeZip(out: OutputStream, json: String) {
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_ENTRY))
            zip.write(json.toByteArray())
            zip.closeEntry()
            images.directory.listFiles().orEmpty().filter { it.isFile }.forEach { file ->
                zip.putNextEntry(ZipEntry(IMAGE_PREFIX + file.name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private suspend fun restoreFrom(openInput: () -> InputStream) {
        val staging = File(context.cacheDir, "restore")
        staging.deleteRecursively()
        staging.mkdirs()
        var changed = false
        try {
            val content = openInput().use { unpack(it, staging) }
            val tables = parse(content)
            BackupValidator.validate(tables)?.let { reason ->
                throw IllegalArgumentException("This backup cannot be restored: $reason")
            }
            makeSafetyCopy()
            apply(tables)
            changed = true

            // The database is restored; now put its photos in place.
            val restored = staging.listFiles().orEmpty().filter { it.isFile }
            restored.forEach { it.copyTo(images.file(it.name), overwrite = true) }
            val keep = restored.map { it.name }.toSet()
            images.directory.listFiles().orEmpty().filter { it.isFile && it.name !in keep }.forEach { it.delete() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (changed) {
                throw IOException("Your records were restored, but the bill photos could not all be copied.", e)
            }
            val reason = e.message?.takeIf { it.isNotBlank() } ?: "The file could not be read"
            throw IOException("$reason. Nothing was changed.", e)
        } finally {
            staging.deleteRecursively()
        }
    }

    // ---- safety copy -------------------------------------------------------------------------

    private val safetyDir: File get() = File(context.filesDir, "safety").apply { mkdirs() }

    private fun safetyFiles(): List<File> =
        safetyDir.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".zip") }.sortedBy { it.name }

    private suspend fun makeSafetyCopy() {
        val json = snapshotJson()
        val file = File(safetyDir, "before-restore-${System.currentTimeMillis()}.zip")
        try {
            file.outputStream().use { writeZip(it, json) }
        } catch (e: Exception) {
            file.delete()
            throw IOException("A safety copy of the current data could not be made", e)
        }
        safetyFiles().dropLast(KEEP_SAFETY_COPIES).forEach { it.delete() }
    }

    // ---- reading a backup --------------------------------------------------------------------

    /** Returns the JSON text and copies any photos into [staging]. */
    private fun unpack(source: InputStream, staging: File): String {
        BufferedInputStream(source).use { input ->
            input.mark(2)
            val isZip = input.read() == 'P'.code && input.read() == 'K'.code
            input.reset()
            if (!isZip) {
                val out = ByteArrayOutputStream()
                input.copyLimited(out, MAX_DATA_BYTES)
                return out.toByteArray().decodeToString()
            }

            var data: String? = null
            var entries = 0
            val zip = ZipInputStream(input)
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > MAX_ENTRIES) throw IOException("This file has too many parts to be a Talha Khata backup")
                if (entry.name == DATA_ENTRY) {
                    val out = ByteArrayOutputStream()
                    zip.copyLimited(out, MAX_DATA_BYTES)
                    data = out.toByteArray().decodeToString()
                } else if (entry.name.startsWith(IMAGE_PREFIX)) {
                    // Only plain photo names are accepted, so a file cannot be written elsewhere.
                    val name = entry.name.removePrefix(IMAGE_PREFIX)
                    if (IMAGE_NAME.matches(name)) {
                        File(staging, name).outputStream().use { zip.copyLimited(it, MAX_IMAGE_BYTES) }
                    }
                }
            }
            return requireNotNull(data) { "This is not a Talha Khata backup" }
        }
    }

    /** Stops a damaged or hostile file from filling the phone's storage. */
    private fun InputStream.copyLimited(out: OutputStream, limit: Long) {
        val buffer = ByteArray(8 * 1024)
        var total = 0L
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            total += count
            if (total > limit) throw IOException("This file is too large to be a Talha Khata backup")
            out.write(buffer, 0, count)
        }
    }

    private fun parse(content: String): Map<String, List<BackupRow>> {
        return try {
            val root = JSONObject(content)
            require(root.optString("app") == APP_ID) { "This is not a Talha Khata backup" }
            require(root.getInt("version") in 1..FORMAT_VERSION) { "This backup is from a newer app version" }
            val tables = root.getJSONObject("tables")
            TABLES.associateWith { name ->
                val array = if (name in NEWER_TABLES) {
                    tables.optJSONArray(name) ?: JSONArray()
                } else {
                    tables.getJSONArray(name)
                }
                List(array.length()) { index ->
                    val row = array.getJSONObject(index)
                    val values = HashMap<String, Any?>()
                    for (key in row.keys()) values[key] = plain(row.get(key))
                    values
                }
            }
        } catch (e: JSONException) {
            throw IllegalArgumentException("This backup file is damaged")
        }
    }

    /** JSON numbers become Long and JSON null becomes null; anything else is left for the validator to refuse. */
    private fun plain(raw: Any?): Any? = when {
        raw == null || raw == JSONObject.NULL -> null
        raw is Int -> raw.toLong()
        else -> raw
    }

    // ---- writing to the database -------------------------------------------------------------

    private suspend fun apply(tables: Map<String, List<BackupRow>>) {
        try {
            db.withTransaction {
                val sqlite = db.openHelper.writableDatabase
                // Children first when deleting, parents first when inserting.
                TABLES.asReversed().forEach { sqlite.execSQL("DELETE FROM $it") }
                TABLES.forEach { write(sqlite, it, tables.getValue(it)) }
                sqlite.execSQL(INSERT_DELIVERY_CATEGORY)
                DefaultCategories.all.filter { it.id in DefaultCategories.systemIds }.forEach { category ->
                    sqlite.execSQL(
                        "INSERT OR IGNORE INTO categories (id, name, type, isDefault, isArchived) VALUES (?, ?, ?, 1, 0)",
                        arrayOf<Any>(category.id, category.name, category.type.name),
                    )
                }
            }
        } catch (e: SQLiteException) {
            throw IllegalArgumentException("The records in this backup do not fit together")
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

    private fun write(sqlite: SupportSQLiteDatabase, table: String, rows: List<BackupRow>) {
        // Only real column names are accepted from the file.
        val columns = sqlite.query("SELECT * FROM $table LIMIT 0").use { it.columnNames.toSet() }
        for (row in rows) {
            val values = ContentValues()
            for ((name, value) in row) {
                require(name in columns) { "This backup file is damaged" }
                when (value) {
                    null -> values.putNull(name)
                    is Long -> values.put(name, value)
                    is String -> values.put(name, value)
                    else -> throw IllegalArgumentException("This backup file is damaged")
                }
            }
            sqlite.insert(table, SQLiteDatabase.CONFLICT_ABORT, values)
        }
    }

    private companion object {
        const val APP_ID = "talha-khata"
        const val FORMAT_VERSION = 4
        const val DATA_ENTRY = "data.json"
        const val IMAGE_PREFIX = "images/"
        val IMAGE_NAME = Regex("[A-Za-z0-9-]+\\.jpg")

        const val MAX_DATA_BYTES = 100L * 1024 * 1024
        const val MAX_IMAGE_BYTES = 30L * 1024 * 1024
        const val MAX_ENTRIES = 50_000
        const val KEEP_SAFETY_COPIES = 3
        const val KEEP_FOLDER_BACKUPS = 14
        val WATCHED_TABLES = arrayOf(
            "categories", "business_settings", "daily_sales", "market_bills", "business_expenses", "cash_movements",
            "suppliers", "purchase_bills", "purchase_items", "supplier_payments", "customers",
            "khata_sales", "khata_sale_items", "customer_payments", "stock_adjustments",
        )
        const val FOLDER_PREFIX = "TalhaKhata-backup-"

        /** Ordered so that referenced tables come before the tables that reference them. */
        val TABLES = listOf(
            "categories",
            "business_settings",
            "daily_sales",
            "market_bills",
            "business_expenses",
            "cash_movements",
            // Added in format 4. Older backups do not have them; they are restored as empty.
            "suppliers",
            "purchase_bills",
            "purchase_items",
            "supplier_payments",
            "customers",
            "khata_sales",
            "khata_sale_items",
            "customer_payments",
            "stock_adjustments",
        )

        val NEWER_TABLES = TABLES.drop(6).toSet()
    }
}
