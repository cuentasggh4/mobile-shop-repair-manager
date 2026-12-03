package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.database.AppDatabase
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Full local backup in a single .zip (database, photos, settings) so the data can be moved
 * to another install of the app (for example after a package-name change).
 */
object BackupFile {
    private const val DB_NAME = "mobile_repair_shop.db"
    private const val MARKER = "backup_marker.txt"

    private fun roots(context: Context): List<Pair<String, File>> {
        val data = context.applicationContext.filesDir.parentFile ?: return emptyList()
        return listOf(
            "databases" to File(data, "databases"),
            "shared_prefs" to File(data, "shared_prefs"),
            "files" to context.applicationContext.filesDir
        )
    }

    private fun shouldInclude(rel: String): Boolean {
        if (rel.startsWith("databases/")) return rel.substringAfter("databases/").startsWith(DB_NAME)
        if (rel.startsWith("shared_prefs/")) return rel.endsWith(".xml")
        if (rel.startsWith("files/")) {
            // DataStore preferences and job photos; skip downloaded APKs and caches
            return rel.startsWith("files/datastore/") || rel.startsWith("files/job_photos/")
        }
        return false
    }

    fun export(context: Context, target: Uri): Result<Int> = runCatching {
        // Flush the write-ahead log into the main database file
        runCatching {
            AppDatabase.getInstance(context).openHelper.writableDatabase
                .query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        }
        var count = 0
        val out = context.contentResolver.openOutputStream(target) ?: error("No output stream")
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MARKER))
            zip.write("reparacion-de-celulares-backup".toByteArray())
            zip.closeEntry()
            for ((prefix, dir) in roots(context)) {
                if (!dir.exists()) continue
                dir.walkTopDown().filter { it.isFile }.forEach { f ->
                    val rel = prefix + "/" + f.relativeTo(dir).path.replace(File.separatorChar, '/')
                    if (!shouldInclude(rel)) return@forEach
                    zip.putNextEntry(ZipEntry(rel))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    count++
                }
            }
        }
        count
    }

    /** Replaces local data with the backup. The caller must restart the process afterwards. */
    fun import(context: Context, source: Uri): Result<Int> = runCatching {
        val rootMap = roots(context).toMap()
        // Stage into a temp dir first so a bad file never leaves a half-restored install
        val stage = File(context.cacheDir, "restore_stage").also { it.deleteRecursively(); it.mkdirs() }
        var hasMarker = false
        var count = 0
        val input = context.contentResolver.openInputStream(source) ?: error("No input stream")
        ZipInputStream(input.buffered()).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                val name = e.name
                if (name == MARKER) hasMarker = true
                else if (!e.isDirectory && !name.contains("..") && shouldInclude(name)) {
                    val dest = File(stage, name)
                    dest.parentFile?.mkdirs()
                    dest.outputStream().use { zip.copyTo(it) }
                    count++
                }
                zip.closeEntry()
                e = zip.nextEntry
            }
        }
        require(hasMarker && File(stage, "databases/$DB_NAME").exists()) { "Invalid backup" }

        runCatching { AppDatabase.getInstance(context).close() }
        for ((prefix, dir) in rootMap) {
            val src = File(stage, prefix)
            if (!src.exists()) continue
            when (prefix) {
                "databases" -> listOf(DB_NAME, "$DB_NAME-wal", "$DB_NAME-shm").forEach { File(dir, it).delete() }
                "files" -> {
                    File(dir, "job_photos").deleteRecursively()
                    File(dir, "datastore").deleteRecursively()
                }
                "shared_prefs" -> src.listFiles()?.forEach { File(dir, it.name).delete() }
            }
            src.copyRecursively(dir, overwrite = true)
        }
        stage.deleteRecursively()
        count
    }
}
