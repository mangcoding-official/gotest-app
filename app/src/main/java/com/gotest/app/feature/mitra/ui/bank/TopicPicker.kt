package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBottomSheet
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.TopicPath
import com.gotest.app.feature.mitra.domain.TopicReply
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.DialogHeading
import com.gotest.app.feature.mitra.ui.people.FieldError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The topics made on this screen, and the form of "Buat topik baru" while it saves or with its messages. */
@Immutable
data class TopicMakerState(
    val added: List<TopicPath> = emptyList(),
    val busy: Boolean = false,
    val errors: Map<String, String> = emptyMap(),
) {
    /** The page's topics with those made here (web `setTopics([...current, topic])`). */
    fun with(topics: List<TopicPath>): List<TopicPath> = (topics + added).distinctBy { it.id }
}

/**
 * "Buat topik baru" of the topic field (web TopicField): the path is found or made on the server, then picked. Shared
 * by the Bank Soal list, the question editor, and Buat dengan AI.
 */
class TopicMaker(
    private val scope: CoroutineScope,
    private val create: suspend (category: String, subject: String, topic: String) -> Result<TopicReply>,
) {
    private val mutable = MutableStateFlow(TopicMakerState())
    val state: StateFlow<TopicMakerState> = mutable.asStateFlow()

    fun clearErrors() = mutable.update { it.copy(errors = emptyMap()) }

    /** Saves the path; [onMade] picks it. A refusal stays under its field (`category`, `subject`, `topic`). */
    fun make(
        path: TopicFields,
        onMade: (TopicPath) -> Unit,
    ) {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true, errors = emptyMap()) }
        scope.launch {
            create(path.category.trim(), path.subject.trim(), path.topic.trim())
                .onSuccess { reply ->
                    val topic = reply.topic
                    mutable.update { state -> state.copy(busy = false, added = state.added + listOfNotNull(topic)) }
                    topic?.let(onMade)
                }.onFailure { error ->
                    val api = error as? ApiError
                    val errors =
                        api
                            ?.fieldErrors
                            ?.mapValues { it.value.first() }
                            ?.ifEmpty { null } ?: mapOf(FORM to (api?.message ?: ""))
                    mutable.update { it.copy(busy = false, errors = errors.filterValues { text -> text.isNotEmpty() }) }
                }
        }
    }

    companion object {
        const val FORM = "_form"
    }
}

/** The three names of "Buat topik baru". */
data class TopicFields(
    val category: String = "",
    val subject: String = "",
    val topic: String = "",
)

/** What the topic sheet does. */
data class TopicPickerActions(
    val onPick: (Long?) -> Unit,
    val onCreate: (TopicFields) -> Unit,
    val onDismiss: () -> Unit,
)

/** The Topik row of a form: the chosen path or "Tanpa topik", and Pilih topik. */
@Composable
fun TopicFieldRow(
    topics: List<TopicPath>,
    value: Long?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    /** Null for "Topik"; Buat dengan AI says "Simpan ke topik" (T-063 B4). */
    label: String? = null,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        Text(
            text = label ?: stringResource(R.string.bank_topic),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textPrimary,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = topics.firstOrNull { it.id == value }?.label ?: stringResource(R.string.bank_no_topic),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = if (value == null) GotestTheme.colors.textSecondary else GotestTheme.colors.textPrimary,
            )
            GotestButton(
                text = stringResource(R.string.bank_topic_pick),
                onClick = onOpen,
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
                enabled = enabled,
            )
        }
        hint?.let { Body(it) }
        error?.let { FieldError(it) }
    }
}

/**
 * The topic sheet (web TopicField): search the Mitra's paths, Tanpa topik, or "Buat topik baru" with its kategori,
 * mata pelajaran, and topik.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopicPickerSheet(
    topics: List<TopicPath>,
    selected: Long?,
    maker: TopicMakerState,
    actions: TopicPickerActions,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.bank_topic),
) {
    var search by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    val spacing = GotestTheme.spacing
    GotestBottomSheet(onDismissRequest = { if (!maker.busy) actions.onDismiss() }, modifier = modifier) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .imePadding()
                    .padding(horizontal = spacing.lg)
                    .padding(bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            DialogHeading(title)
            if (creating) {
                TopicCreateForm(search, maker, actions.onCreate) { creating = false }
            } else {
                GotestTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = stringResource(R.string.bank_topic_search),
                    leadingIcon = GotestIcons.Linear.SearchNormal,
                )
                TopicChoice(stringResource(R.string.bank_no_topic), selected == null) { actions.onPick(null) }
                topics
                    .filter { search.isBlank() || it.label.contains(search.trim(), ignoreCase = true) }
                    .forEach { topic -> TopicChoice(topic.label, topic.id == selected) { actions.onPick(topic.id) } }
                GotestButton(
                    text =
                        if (search.isBlank()) {
                            stringResource(R.string.bank_topic_create)
                        } else {
                            stringResource(R.string.bank_topic_create_named, search.trim())
                        },
                    onClick = { creating = true },
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Small,
                )
            }
        }
    }
}

@Composable
private fun TopicChoice(
    label: String,
    chosen: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = GotestTheme.sizes.buttonMedium)
                .clickable(role = Role.RadioButton, onClick = onClick)
                .padding(vertical = GotestTheme.spacing.sm),
        style = MaterialTheme.typography.bodyMedium,
        color = if (chosen) GotestTheme.colors.iconBrand else GotestTheme.colors.textPrimary,
    )
}

/** Kategori › Mapel › Topik of a new path; the typed search starts as the topic's name. */
@Composable
private fun TopicCreateForm(
    typed: String,
    maker: TopicMakerState,
    onCreate: (TopicFields) -> Unit,
    onBack: () -> Unit,
) {
    var category by rememberSaveable { mutableStateOf("") }
    var subject by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf(typed.trim()) }
    Body(stringResource(R.string.bank_topic_create_hint))
    GotestTextField(
        value = category,
        onValueChange = { category = it.take(NAME_MAX) },
        label = stringResource(R.string.bank_topic_category),
        supportingText = maker.errors["category"],
        isError = maker.errors["category"] != null,
    )
    GotestTextField(
        value = subject,
        onValueChange = { subject = it.take(NAME_MAX) },
        label = stringResource(R.string.bank_topic_subject),
        supportingText = maker.errors["subject"],
        isError = maker.errors["subject"] != null,
    )
    GotestTextField(
        value = topic,
        onValueChange = { topic = it.take(NAME_MAX) },
        label = stringResource(R.string.bank_topic),
        supportingText = maker.errors["topic"],
        isError = maker.errors["topic"] != null,
    )
    maker.errors[TopicMaker.FORM]?.let { FieldError(it) }
    Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        GotestButton(
            text = stringResource(R.string.people_cancel),
            onClick = onBack,
            modifier = Modifier.weight(1f),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
            enabled = !maker.busy,
        )
        GotestButton(
            text = if (maker.busy) stringResource(R.string.editor_saving) else stringResource(R.string.bank_topic_save),
            onClick = { onCreate(TopicFields(category, subject, topic)) },
            modifier = Modifier.weight(1f),
            size = GotestButtonSize.Medium,
            enabled = !maker.busy,
        )
    }
}

private const val NAME_MAX = 100
