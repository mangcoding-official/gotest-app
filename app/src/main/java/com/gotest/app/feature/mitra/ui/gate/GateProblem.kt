package com.gotest.app.feature.mitra.ui.gate

import androidx.annotation.StringRes
import com.gotest.app.R
import com.gotest.app.core.network.ApiError
import java.io.IOException

/**
 * A refused or failed request of the gate's forms: the server's message per field (shown under it), and one
 * sentence for the whole form, the server's own or the app's when the server could not be reached.
 */
data class GateProblem(
    val fields: Map<String, String> = emptyMap(),
    val form: String? = null,
    @param:StringRes val formRes: Int? = null,
)

/** [general] are the fields the form has no place for (`type`, `registration`): they read as the form's message. */
internal fun Throwable.gateProblem(general: Set<String> = emptySet()): GateProblem =
    when (this) {
        is IOException -> {
            GateProblem(formRes = R.string.auth_error_offline)
        }

        is ApiError -> {
            val fields = fieldErrors.mapNotNull { (field, texts) -> texts.firstOrNull()?.let { field to it } }.toMap()
            val form = fields.filterKeys { it in general }.values.firstOrNull()
            when {
                fields.isEmpty() -> GateProblem(form = message)
                else -> GateProblem(fields = fields - general, form = form)
            }
        }

        else -> {
            GateProblem(formRes = R.string.auth_error_server)
        }
    }
