package com.talhaluxury.talhakhata.data.backup

import android.content.Context

/** Small settings for backups: the folder the owner chose, and when the last backup was made. */
class BackupPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("backup", Context.MODE_PRIVATE)

    var folderUri: String?
        get() = prefs.getString("folder", null)
        set(value) {
            val editor = prefs.edit()
            if (value == null) editor.remove("folder") else editor.putString("folder", value)
            editor.apply()
        }

    /** Milliseconds of the last backup that was fully written (file, folder or shared). 0 = never. */
    var lastBackupAt: Long
        get() = prefs.getLong("last", 0L)
        set(value) {
            prefs.edit().putLong("last", value).apply()
        }

    /** True when records changed after the last backup to the folder. */
    var dirty: Boolean
        get() = prefs.getBoolean("dirty", false)
        set(value) {
            prefs.edit().putBoolean("dirty", value).apply()
        }

    /** Epoch day of the last automatic folder backup, so it runs once a day. */
    var lastAutoDay: Long
        get() = prefs.getLong("autoDay", -1L)
        set(value) {
            prefs.edit().putLong("autoDay", value).apply()
        }
}
