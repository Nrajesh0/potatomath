package com.example.data.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream

/** Storage Access Framework helpers for backup export and import. */
object BackupFileHelper {

    fun writeBackupToUri(context: Context, uri: Uri, jsonContent: String) {
        val resolver = context.contentResolver
        val outStream = try {
            resolver.openOutputStream(uri, "wt")
        } catch (_: Exception) {
            null
        } ?: resolver.openOutputStream(uri)
            ?: throw IllegalStateException("Could not open destination file for writing.")

        outStream.use { stream ->
            stream.write(jsonContent.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
    }

    fun readBackupFromUri(
        context: Context,
        uri: Uri,
        maxBytes: Int = PotatoMathBackupCodec.MAX_BACKUP_BYTES
    ): Pair<String, String?> {
        val displayName = resolveDisplayName(context, uri)
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Could not open the selected file.")

        val bytes = inputStream.use { stream ->
            val buffer = ByteArray(8 * 1024)
            val output = ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException(
                        "File is too large to be a Potato Math backup (over ${maxBytes / (1024 * 1024)} MB)."
                    )
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
        return String(bytes, Charsets.UTF_8) to displayName
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        } catch (_: Exception) {
            null
        }
    }
}
