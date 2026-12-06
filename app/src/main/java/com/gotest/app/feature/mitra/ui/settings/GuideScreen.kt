package com.gotest.app.feature.mitra.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.GuideBlock
import com.gotest.app.feature.mitra.domain.GuideContent
import com.gotest.app.feature.mitra.domain.GuideContext
import com.gotest.app.feature.mitra.domain.GuideSection
import com.gotest.app.feature.mitra.domain.GuideWords
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.wibDate
import com.gotest.app.feature.mitra.ui.portalWords
import kotlinx.coroutines.launch

/** Where Panduan leads: back, a page it explains on gotest.id, and Bantuan. */
data class GuideNavigation(
    val onBack: () -> Unit,
    /** A path under `/mitra/{code}`, such as `latihan`. */
    val onOpenWeb: (path: String) -> Unit,
    val onOpenHelp: () -> Unit,
)

@Composable
fun GuideRoute(
    navigation: GuideNavigation,
    modifier: Modifier = Modifier,
    viewModel: GuideViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    GuideScreen(
        state = state,
        words = portalWords(viewModel.family),
        spec = GuideSpec(viewModel.family, viewModel.neverHadPlan, viewModel.anchor),
        navigation = navigation,
        frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** What the guide is opened with: the Mitra's kind, whether it never had a plan, and the section to show first. */
data class GuideSpec(
    val family: Boolean,
    val neverHadPlan: Boolean,
    val anchor: String?,
)

/**
 * Panduan in one column: the contents as pills that scroll to their section, then every section as a card, and the
 * Mitra's name and code at the end. [GuideSpec.anchor] is scrolled to once the sections are laid out.
 */
@Composable
fun GuideScreen(
    state: PortalPageState<GuideData, GuideDialog>,
    words: PortalWords,
    spec: GuideSpec,
    navigation: GuideNavigation,
    frame: PortalFrameActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
) {
    val context = state.page?.let { guideContext(it, words, spec) }
    val offsets = remember { mutableStateMapOf<String, Int>() }
    val scope = rememberCoroutineScope()
    var anchored by rememberSaveable { mutableStateOf(spec.anchor == null) }
    val anchorOffset = spec.anchor?.let { offsets[it] }
    LaunchedEffect(anchorOffset) {
        if (!anchored && anchorOffset != null) {
            scrollState.animateScrollTo(anchorOffset)
            anchored = true
        }
    }
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_guide),
        state = state,
        actions = frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = context?.let { GuideContent.subtitle(it) },
        scrollState = scrollState,
    ) {
        val guide = context ?: return@PortalPageFrame
        val sections = GuideContent.sections(guide)
        Contents(sections) { id -> offsets[id]?.let { scope.launch { scrollState.animateScrollTo(it) } } }
        sections.forEach { section ->
            SectionCard(
                section = section,
                navigation = navigation,
                modifier = Modifier.onGloballyPositioned { offsets[section.id] = it.positionInParent().y.toInt() },
            )
        }
        Body(GuideContent.footer(guide))
    }
}

private fun guideContext(
    data: GuideData,
    words: PortalWords,
    spec: GuideSpec,
): GuideContext =
    GuideContext(
        page = data.page,
        words = GuideWords(words.student, words.studentCap, words.teacher, words.teacherCap),
        family = spec.family,
        neverHadPlan = spec.neverHadPlan,
        features = data.member.features,
        bankOpen = data.member.exams,
        date = ::wibDate,
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Contents(
    sections: List<GuideSection>,
    onSelect: (String) -> Unit,
) {
    val description = stringResource(R.string.guide_contents)
    FlowRow(
        modifier = Modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
    ) {
        sections.forEach { section ->
            GotestFilterPill(text = section.title, selected = false, onClick = { onSelect(section.id) })
        }
    }
}

@Composable
private fun SectionCard(
    section: GuideSection,
    navigation: GuideNavigation,
    modifier: Modifier = Modifier,
) {
    SettingsCard(title = section.title, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            section.blocks.forEach { block -> Block(block, navigation) }
        }
    }
}

@Composable
private fun Block(
    block: GuideBlock,
    navigation: GuideNavigation,
) {
    when (block) {
        is GuideBlock.Text -> {
            GuideText(block.text)
        }

        is GuideBlock.Steps -> {
            Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
                block.items.forEachIndexed { index, item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
                        GuideText(if (block.ordered) "${index + 1}." else "•")
                        val text =
                            buildAnnotatedString {
                                item.lead?.let {
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(it) }
                                    if (!item.text.startsWith(":")) append(" ")
                                }
                                append(item.text)
                            }
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = GotestTheme.colors.textSecondary,
                        )
                    }
                }
            }
        }

        is GuideBlock.WebLink -> {
            GuideLink(block.label) { navigation.onOpenWeb(block.path) }
        }

        is GuideBlock.HelpLink -> {
            GuideLink(block.label, navigation.onOpenHelp)
        }
    }
}

@Composable
private fun GuideLink(
    label: String,
    onClick: () -> Unit,
) {
    GotestButton(
        text = label,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        variant = GotestButtonVariant.Plain,
        size = GotestButtonSize.Small,
    )
}

@Composable
private fun GuideText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = GotestTheme.colors.textSecondary)
}
