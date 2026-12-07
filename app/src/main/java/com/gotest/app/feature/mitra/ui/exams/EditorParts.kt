package com.gotest.app.feature.mitra.ui.exams

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone
import com.gotest.app.feature.ruang.ui.work.ExamImage

/** A part of an editor form as a card: its title, the line under it, then its fields (web `Section`). */
@Composable
fun EditorSection(
    title: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.md) {
        PortalSectionHeader(title = title, text = hint)
        content()
    }
}

/**
 * One picture of a question, an option, or a passage (web ExamImageField): the picture, then Unggah or Ganti gambar,
 * and Hapus gambar.
 */
@Composable
fun EditorImageField(
    image: ImageSlot,
    actions: ImageSlotActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
    ) {
        if (image.path != null && image.url != null) {
            ExamImage(url = image.url, description = image.label, modifier = Modifier.heightIn(max = IMAGE_HEIGHT.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
            val text =
                when {
                    image.uploading -> stringResource(R.string.editor_picture_uploading)
                    image.path != null -> stringResource(R.string.editor_picture_change)
                    else -> image.label
                }
            GotestButton(
                text = text,
                onClick = actions.onPick,
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
                enabled = !image.uploading,
            )
            if (image.path != null && !image.uploading) {
                GotestButton(
                    text = stringResource(R.string.editor_picture_remove),
                    onClick = actions.onRemove,
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Small,
                    contentColor = GotestTheme.colors.statusDanger,
                )
            }
        }
        if (image.path == null && image.hint) Body(stringResource(R.string.editor_picture_hint))
    }
}

/** What [EditorImageField] shows. */
data class ImageSlot(
    val path: String?,
    val url: String?,
    val label: String,
    val uploading: Boolean,
    val hint: Boolean = true,
)

data class ImageSlotActions(
    val onPick: () -> Unit,
    val onRemove: () -> Unit,
)

/** The server's messages for [prefixes] and the fields under them (`content.options` has `content.options.0.text`). */
fun Map<String, String>.under(vararg prefixes: String): List<String> =
    filterKeys { key -> prefixes.any { key == it || key.startsWith("$it.") } }.values.distinct()

/** The messages that belong to no field of the form (web `elsewhere`), such as a full paper or a worked one. */
fun Map<String, String>.elsewhere(fields: List<String>): List<String> =
    filterKeys { key -> fields.none { key == it || key.startsWith("$it.") } }.values.distinct()

/** Batal and the save button at the end of an editor, with what belongs to no field above them. */
@Composable
fun EditorButtons(
    submitText: String,
    state: PortalPageState<*, *>,
    errors: List<String>,
    actions: EditorButtonActions,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
    ) {
        errors.forEach { FieldError(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            GotestButton(
                text = stringResource(R.string.people_cancel),
                onClick = actions.onCancel,
                modifier = Modifier.weight(1f),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
                enabled = !state.busy,
            )
            GotestButton(
                text = if (state.busy) stringResource(R.string.editor_saving) else submitText,
                onClick = actions.onSubmit,
                modifier = Modifier.weight(1f),
                size = GotestButtonSize.Medium,
                enabled = !state.busy && enabled,
            )
        }
    }
}

data class EditorButtonActions(
    val onCancel: () -> Unit,
    val onSubmit: () -> Unit,
)

/** Something the phone does not write: the notice and Buka di gotest.id, nothing else (API-K11 = B). */
@Composable
fun UnsupportedNotice(
    onOpenWeb: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
    ) {
        NoticeBox(text = stringResource(R.string.editor_unsupported), tone = NoticeTone.Info)
        GotestButton(
            text = stringResource(R.string.editor_open_web),
            onClick = onOpenWeb,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
        )
    }
}

/** A picture failed: its sentence once in [snackbar] (web ExamImageField's line), then [onClear]. */
@Composable
fun ImageErrorEffect(
    error: ImageError?,
    snackbar: SnackbarHostState,
    onClear: () -> Unit,
) {
    val resources = LocalResources.current
    val clear by rememberUpdatedState(onClear)
    LaunchedEffect(error) {
        val text =
            when (error) {
                null -> return@LaunchedEffect
                ImageError.Format -> resources.getString(R.string.editor_picture_format)
                ImageError.TooLarge -> resources.getString(R.string.editor_picture_size)
                ImageError.Failed -> resources.getString(R.string.editor_picture_failed)
                is ImageError.Server -> error.text
            }
        clear()
        snackbar.showSnackbar(text)
    }
}

/** The photo picker for one picture; [onPick] gets where it was asked for and the picked file. */
@Composable
fun rememberImagePicker(onPick: (ImageTarget, String) -> Unit): (ImageTarget) -> Unit {
    var target by remember { mutableStateOf<ImageTarget?>(null) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            val asked = target
            target = null
            if (uri != null && asked != null) onPick(asked, uri.toString())
        }
    return { asked ->
        target = asked
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}

private const val IMAGE_HEIGHT = 200
