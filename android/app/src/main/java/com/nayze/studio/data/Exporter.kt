package com.nayze.studio.data

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Mengemas folder dist hasil build menjadi ZIP di Download/Nayze. */
object Exporter {
    fun exportDist(context: Context, project: Project): String {
        val dist = File(context.filesDir, "projects/${project.name}/dist")
        require(dist.isDirectory) { "Belum ada hasil build. Tekan Build project dulu." }
        val files = dist.walkTopDown().filter { it.isFile }.toList()
        require(files.isNotEmpty()) { "Folder dist kosong. Build ulang project." }

        val name = "${project.name}-dist.zip"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/Nayze")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Tidak bisa membuat file di Download")
        try {
            val out = resolver.openOutputStream(uri) ?: error("Tidak bisa menulis file")
            ZipOutputStream(out).use { zip ->
                files.forEach { f ->
                    zip.putNextEntry(ZipEntry(f.relativeTo(dist).invariantSeparatorsPath))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return "Download/Nayze/$name (${files.size} file)"
    }
}
