package com.frame.app.platform.filter

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.frame.app.domain.model.CubeParseResult
import com.frame.app.domain.model.CubeParser
import com.frame.app.domain.model.CustomLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Result of importing a `.cube` file. [message] is safe to show the user. */
sealed interface ImportResult {
    data class Ok(val look: CustomLook) : ImportResult
    data class Error(val message: String) : ImportResult
}

/**
 * Keeps imported `.cube` looks in the app's private storage (`files/looks`),
 * so they survive restarts and need no storage permission. The user picks the
 * file with the system file picker; we copy it in, so it keeps working even if
 * the original is moved or deleted.
 */
class CustomLookStore(context: Context) {

    private val appContext = context.applicationContext
    private val dir: File get() = File(appContext.filesDir, "looks").apply { mkdirs() }

    /** All imported looks, oldest first. Files that no longer parse are skipped. */
    suspend fun loadAll(): List<CustomLook> = withContext(Dispatchers.IO) {
        dir.listFiles { f -> f.isFile && f.extension.equals("cube", ignoreCase = true) }
            .orEmpty()
            .sortedBy { it.lastModified() }
            .mapNotNull { file ->
                val result = runCatching { CubeParser.parse(file.readText()) }.getOrNull()
                (result as? CubeParseResult.Ok)?.let {
                    CustomLook(file.nameWithoutExtension, displayName(it.lut.title, file.nameWithoutExtension), it.lut)
                }
            }
    }

    suspend fun import(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        if ((dir.listFiles()?.size ?: 0) >= MAX_LOOKS) {
            return@withContext ImportResult.Error("You have $MAX_LOOKS looks already. Remove one to add another.")
        }
        val fileName = queryName(uri) ?: "Look"
        if (!fileName.endsWith(".cube", ignoreCase = true)) {
            return@withContext ImportResult.Error("Pick a .cube file. Siyot reads 3D LUTs in the .cube format.")
        }

        val bytes = runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = input.readNBytesCompat(MAX_BYTES + 1)
                if (buffer.size > MAX_BYTES) null else buffer
            }
        }.getOrNull() ?: return@withContext ImportResult.Error(
            "That file couldn't be read, or it's larger than ${MAX_BYTES / 1_000_000} MB."
        )

        val text = bytes.toString(Charsets.UTF_8)
        when (val parsed = CubeParser.parse(text)) {
            is CubeParseResult.Error -> ImportResult.Error(parsed.message)
            is CubeParseResult.Ok -> {
                val base = fileName.substringBeforeLast('.')
                val id = uniqueId(sanitize(base))
                File(dir, "$id.cube").writeText(text)
                ImportResult.Ok(CustomLook(id, displayName(parsed.lut.title, base), parsed.lut))
            }
        }
    }

    suspend fun delete(look: CustomLook) = withContext(Dispatchers.IO) {
        File(dir, "${look.id}.cube").delete()
    }

    private fun queryName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    private fun uniqueId(base: String): String {
        var id = base
        var n = 2
        while (File(dir, "$id.cube").exists()) id = "$base-${n++}"
        return id
    }

    companion object {
        const val MAX_LOOKS = 20

        /** A 65-point .cube is about 7 MB of text. */
        const val MAX_BYTES = 12_000_000

        private const val MAX_NAME = 24

        /** A safe file name: letters, digits, dash and underscore only. */
        fun sanitize(name: String): String =
            name.replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').take(40).ifBlank { "look" }

        /** The chip label: the LUT's TITLE if it has one, otherwise the file name. */
        fun displayName(title: String?, fileBase: String): String {
            val raw = title?.takeIf { it.isNotBlank() } ?: fileBase.replace('_', ' ').replace('-', ' ')
            val clean = raw.trim().ifBlank { "Imported look" }
            return if (clean.length > MAX_NAME) clean.take(MAX_NAME - 1).trimEnd() + "…" else clean
        }
    }
}

/** InputStream.readNBytes is API 33+; this reads at most [limit] bytes on any version. */
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val chunk = ByteArray(64 * 1024)
    var total = 0
    while (total < limit) {
        val read = read(chunk, 0, minOf(chunk.size, limit - total))
        if (read < 0) break
        out.write(chunk, 0, read)
        total += read
    }
    return out.toByteArray()
}
