package io.github.jnbp.watchmixer.data

import android.app.backup.FullBackupDataOutput
import android.content.Context
import androidx.core.content.edit

/** What concerns only this phone and stays out of the backup. */
class DeviceNotes(context: Context) {
    private val preferences = context.getSharedPreferences("device", Context.MODE_PRIVATE)

    var guideSeen: Boolean
        get() = preferences.getBoolean("guideSeen", false)
        set(value) = preferences.edit { putBoolean("guideSeen", value) }

    /** Whether all ready-made watches are shown in "black" or in the "colors" below, or null for their own ones. */
    var trial: String?
        get() = preferences.getString("trial", null)
        set(value) = preferences.edit { putString("trial", value) }

    /** The id of the set of colours that was chosen last for it. */
    var trialColors: String?
        get() = preferences.getString("trialColors", null)
        set(value) = preferences.edit { putString("trialColors", value) }

    /** The look that was sent or chosen last, and which "Automatic" shows since then, by its id. */
    var nowLook: Long?
        get() = preferences.getLong("nowLook", 0).takeIf { it != 0L }
        set(value) = preferences.edit { putLong("nowLook", value ?: 0) }

    /** The watch the user has picked among several, by the id of its connection. */
    var watch: String?
        get() = preferences.getString("watch", null)
        set(value) = preferences.edit { putString("watch", value) }

    /** Rises for a watch whenever a certain look is to be seen there. See FaceSpec.round. */
    fun round(watch: String): Int = preferences.getInt("round $watch", 0)
    fun nextRound(watch: String) = preferences.edit { putInt("round $watch", round(watch) + 1) }

    /** How often new colours could not be sent in a row. */
    var colorTries: Int
        get() = preferences.getInt("colorTries", 0)
        set(value) = preferences.edit { putInt("colorTries", value) }

    /** The colours of the phone in the watch face that was sent last. */
    var sentColors: String?
        get() = preferences.getString("sentColors", null)
        set(value) = preferences.edit { putString("sentColors", value) }

    /** What is on its way to the watch, until it answers. See FaceSender.contents. */
    var pendingContents: String?
        get() = preferences.getString("pendingContents", null)
        set(value) = preferences.edit { putString("pendingContents", value) }

    /** The watch it is on its way to. */
    var pendingWatch: String?
        get() = preferences.getString("pendingWatch", null)
        set(value) = preferences.edit { putString("pendingWatch", value) }

    /** What was in the last watch face that the watch has installed. */
    var sentContents: String?
        get() = preferences.getString("sentContents", null)
        set(value) = preferences.edit { putString("sentContents", value) }

    /** When Android last collected the data for the backup, or null. */
    var backupTime: Long?
        get() = preferences.getLong("backupTime", 0).takeIf { it > 0 }
        // Android ends the process right after the backup, so this cannot wait.
        set(value) = preferences.edit(commit = true) { putLong("backupTime", value ?: 0) }
}

/**
 * Leaves the backup to Android and its rules in backup_rules.xml, and only notes the time. Android tells
 * no app whether the backup is on or has arrived at Google.
 */
class BackupAgent : android.app.backup.BackupAgent() {
    override fun onBackup(oldState: android.os.ParcelFileDescriptor?, data: android.app.backup.BackupDataOutput?, newState: android.os.ParcelFileDescriptor?) = Unit

    override fun onRestore(data: android.app.backup.BackupDataInput?, appVersionCode: Int, newState: android.os.ParcelFileDescriptor?) = Unit

    override fun onFullBackup(data: FullBackupDataOutput) {
        super.onFullBackup(data)
        // The same way leads to a new phone next to this one, which is no backup.
        if (data.transportFlags and FLAG_DEVICE_TO_DEVICE_TRANSFER == 0) DeviceNotes(this).backupTime = System.currentTimeMillis()
    }
}
