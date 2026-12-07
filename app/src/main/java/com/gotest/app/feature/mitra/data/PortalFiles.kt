package com.gotest.app.feature.mitra.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.RosterUpload
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Where a portal download goes; an interface so the view models run in unit tests. */
interface PortalDownloads {
    /** Saves [file] to Downloads and returns a Uri to share it. */
    suspend fun save(file: PortalFile): Result<Uri>

    /** Puts [file] in the app's cache for the share sheet only, when Downloads cannot take it. */
    suspend fun shareable(file: PortalFile): Result<Uri>
}

/** Reads a picked file (Unggah Daftar, a question's picture); an interface so the view models run in unit tests. */
interface PortalUploads {
    /** The file at [uri], or a failure; [RosterTooLarge] past [maxBytes]. */
    suspend fun read(
        uri: String,
        maxBytes: Long,
    ): Result<RosterUpload>

    /** The type the phone gives the file at [uri] (`image/png`), or null when it does not know. */
    suspend fun type(uri: String): String? = null
}

/** The picked file is over the 2 MB the server takes (API-K10). */
class RosterTooLarge : IOException("Roster file too large")

/**
 * Saves a portal download to Downloads with the pattern of Riwayat's export (API-K10 A: "unduhan disimpan ke folder
 * Unduhan dengan pilihan Bagikan"): Android 10 and later through MediaStore, older phones in the app's own Downloads
 * folder, both without a permission.
 */
@Singleton
class PortalFileSaver
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : PortalDownloads {
        override suspend fun save(file: PortalFile): Result<Uri> =
            withContext(Dispatchers.IO) {
                try {
                    val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    Result.success(if (modern) toMediaStore(file) else toAppFolder(file))
                } catch (error: IOException) {
                    Result.failure(error)
                } catch (error: SecurityException) {
                    Result.failure(error)
                }
            }

        @RequiresApi(Build.VERSION_CODES.Q)
        private fun toMediaStore(file: PortalFile): Uri {
            val resolver = context.contentResolver
            val values =
                ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, file.fileName)
                    put(MediaStore.Downloads.MIME_TYPE, file.mime)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
            val uri =
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException("No Downloads")
            // A half-written, still pending file must not stay in Downloads.
            val written = runCatching { resolver.openOutputStream(uri)?.use { it.write(file.bytes) } }.getOrNull()
            if (written == null) {
                resolver.delete(uri, null, null)
                throw IOException("Could not write $uri")
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri
        }

        override suspend fun shareable(file: PortalFile): Result<Uri> =
            withContext(Dispatchers.IO) {
                try {
                    val folder = File(context.cacheDir, SHARED_FOLDER).apply { mkdirs() }
                    val target = File(folder, file.fileName)
                    target.writeBytes(file.bytes)
                    Result.success(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target))
                } catch (error: IOException) {
                    Result.failure(error)
                } catch (error: IllegalArgumentException) {
                    Result.failure(error)
                }
            }

        private fun toAppFolder(file: PortalFile): Uri {
            val folder = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: throw IOException("No storage")
            val target = File(folder, file.fileName)
            target.writeBytes(file.bytes)
            return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
        }

        private companion object {
            /** cache/shared/ of file_paths.xml. */
            const val SHARED_FOLDER = "shared"
        }
    }

/** Reads a list from the Android file picker with its shown name. */
@Singleton
class PortalUploadReader
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : PortalUploads {
        override suspend fun read(
            uri: String,
            maxBytes: Long,
        ): Result<RosterUpload> =
            withContext(Dispatchers.IO) {
                try {
                    val parsed = uri.toUri()
                    val resolver = context.contentResolver
                    val name = displayName(parsed) ?: "daftar.xlsx"
                    val bytes =
                        resolver.openInputStream(parsed)?.use { input ->
                            // One byte past the limit is enough to know the file is too large.
                            input.readNBytesCompat(maxBytes + 1)
                        } ?: throw IOException("Cannot open $uri")
                    if (bytes.size > maxBytes) throw RosterTooLarge()
                    Result.success(RosterUpload(bytes, name, mimeOf(name)))
                } catch (error: IOException) {
                    Result.failure(error)
                } catch (error: SecurityException) {
                    Result.failure(error)
                }
            }

        override suspend fun type(uri: String): String? =
            withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.getType(uri.toUri())
                } catch (_: SecurityException) {
                    null
                }
            }

        private fun displayName(uri: Uri): String? =
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }

/** The type the server checks with the name (`mimes:xlsx,csv,txt`). */
internal fun mimeOf(fileName: String): String =
    if (fileName.endsWith(".csv", ignoreCase = true)) MIME_CSV else MIME_XLSX

private fun java.io.InputStream.readNBytesCompat(limit: Long): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(BUFFER_SIZE)
    var total = 0L
    while (total < limit) {
        val read = read(buffer, 0, minOf(buffer.size.toLong(), limit - total).toInt())
        if (read < 0) break
        out.write(buffer, 0, read)
        total += read
    }
    return out.toByteArray()
}

private const val BUFFER_SIZE = 8_192
