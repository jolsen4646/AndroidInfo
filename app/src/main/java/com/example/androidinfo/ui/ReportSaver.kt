package com.example.androidinfo.ui

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.guarded
import java.io.IOException

/**
 * Writes the report to a file other apps can reach. No storage permission is involved: from
 * Android 10 an app may add its own files to Download, and before that the user picks the place in
 * a screen of Android's own, which hands over access to that one file.
 *
 * The file name holds the device name, so neither it nor an error's message is ever logged.
 */
object ReportSaver {
    const val MIME_TYPE = "application/json"

    /** Whether [saveToDownloads] works here; if not, the user has to choose a file for [saveTo]. */
    val savesToDownloads: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Returns where the file is, such as "Download/report.json", or null if it could not be saved. */
    @RequiresApi(Build.VERSION_CODES.Q)
    fun saveToDownloads(context: Context, fileName: String, json: String): String? {
        val resolver = context.contentResolver
        var file: Uri? = null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, MIME_TYPE)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                // Hidden from other apps until it is complete.
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: throw IOException("No file was created")
            file = uri
            write(context, uri, json)
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            logSaved(json)
            // Android changes the name if there is already a file called that.
            val name = guarded {
                resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
            }
            "${Environment.DIRECTORY_DOWNLOADS}/${name ?: fileName}"
        } catch (e: Exception) {
            logFailed(e)
            file?.let { guarded { resolver.delete(it, null, null) } }
            null
        }
    }

    /** Writes to the [file] the user chose. Returns whether it worked. */
    fun saveTo(context: Context, file: Uri, json: String): Boolean = try {
        write(context, file, json)
        logSaved(json)
        true
    } catch (e: Exception) {
        logFailed(e)
        // Android created it empty when the user chose it.
        guarded { DocumentsContract.deleteDocument(context.contentResolver, file) }
        false
    }

    private fun write(context: Context, file: Uri, json: String) {
        val stream = context.contentResolver.openOutputStream(file) ?: throw IOException("The file cannot be opened")
        stream.use { it.write(json.toByteArray()) }
    }

    private fun logSaved(json: String) = AppLog.info("Report saved: ${json.length} characters")

    private fun logFailed(e: Exception) = AppLog.warn("Report not saved: ${e.javaClass.simpleName}")
}
