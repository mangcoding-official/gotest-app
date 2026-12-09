package com.gotest.app.feature.mitra.ui.exams

import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.PortalUploads
import com.gotest.app.feature.mitra.data.RosterTooLarge
import com.gotest.app.feature.mitra.domain.RosterUpload

/** A picture that cannot be sent, with why (web ExamImageField). */
class ImageProblem(
    val kind: ImageError,
) : Exception()

/**
 * The picked picture at [uri], checked as the web checks it before uploading: JPG, PNG, or WebP up to 2 MB. A refusal
 * is an [ImageProblem]; the Ujian editor and the Bank Soal share it.
 */
suspend fun PortalUploads.image(uri: String): Result<RosterUpload> =
    read(uri, MAX_IMAGE_BYTES).fold(
        onSuccess = { file ->
            val type = type(uri) ?: typeOf(file.fileName)
            val extension = IMAGE_TYPES[type]
            val name = if (file.fileName.contains('.')) file.fileName else "gambar.$extension"
            if (extension == null) {
                Result.failure(ImageProblem(ImageError.Format))
            } else {
                Result.success(RosterUpload(file.bytes, name, type))
            }
        },
        onFailure = { error ->
            Result.failure(ImageProblem(if (error is RosterTooLarge) ImageError.TooLarge else ImageError.Failed))
        },
    )

/** Why an upload failed: the server's sentence (422 `image`), or the editor's own. */
fun imageError(error: Throwable): ImageError =
    when (error) {
        is ImageProblem -> error.kind
        is ApiError -> ImageError.Server(error.fieldError("image") ?: error.message)
        else -> ImageError.Failed
    }

private const val MAX_IMAGE_BYTES = 2L * 1024 * 1024
private val IMAGE_TYPES = mapOf("image/jpeg" to "jpg", "image/png" to "png", "image/webp" to "webp")

private fun typeOf(name: String): String =
    when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> ""
    }
