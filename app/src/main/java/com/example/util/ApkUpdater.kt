package com.example.util

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import java.io.File

/**
 * Downloads the update APK inside the app and opens the Android installer when it finishes,
 * instead of leaving the download to the browser (which could stay stuck at 100 percent).
 */
object ApkUpdater {

    private const val FILE_NAME = "update.apk"

    fun downloadAndInstall(context: Context, url: String) {
        val app = context.applicationContext

        // Android needs a one-time permission to let this app start installations.
        if (!app.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(app, LanguageManager.getString(app, R.string.v2_upd_allow), Toast.LENGTH_LONG).show()
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${app.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { app.startActivity(settings) }
            return
        }

        val dir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir
        val target = File(dir, FILE_NAME)
        if (target.exists()) target.delete()

        val manager = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(url.trim()))
            .setTitle(LanguageManager.getString(app, R.string.app_name))
            .setDescription(LanguageManager.getString(app, R.string.v2_upd_downloading))
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationUri(Uri.fromFile(target))
        val id = try {
            manager.enqueue(request)
        } catch (e: Exception) {
            Toast.makeText(app, LanguageManager.getString(app, R.string.v2_upd_failed), Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(app, LanguageManager.getString(app, R.string.v2_upd_downloading), Toast.LENGTH_SHORT).show()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != id) return
                runCatching { app.unregisterReceiver(this) }
                if (isSuccessful(manager, id) && target.exists() && target.length() > 0L) {
                    install(app, target)
                } else {
                    Toast.makeText(app, LanguageManager.getString(app, R.string.v2_upd_failed), Toast.LENGTH_LONG).show()
                }
            }
        }
        ContextCompat.registerReceiver(
            app,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    private fun isSuccessful(manager: DownloadManager, id: Long): Boolean {
        manager.query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (c.moveToFirst()) {
                val col = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
                return col >= 0 && c.getInt(col) == DownloadManager.STATUS_SUCCESSFUL
            }
        }
        return false
    }

    private fun install(app: Context, file: File) {
        try {
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(app, LanguageManager.getString(app, R.string.v2_upd_failed), Toast.LENGTH_LONG).show()
        }
    }
}
