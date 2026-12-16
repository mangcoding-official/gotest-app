package com.gotest.app.feature.mitra.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.GuideFamily
import com.gotest.app.feature.mitra.domain.GuideSection
import com.gotest.app.feature.mitra.domain.GuideTopic
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState

/**
 * Panduan of a keluarga (T-071 D11): a search field, then six topics that open to their sections, each of which opens
 * to its text. The section of [anchor] starts open and is scrolled to once.
 */
@Composable
fun FamilyGuideScreen(
    state: PortalPageState<GuideData, GuideDialog>,
    words: PortalWords,
    anchor: String?,
    navigation: GuideNavigation,
    frame: PortalFrameActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    var anchorOffset by remember { mutableStateOf<Int?>(null) }
    var anchored by rememberSaveable { mutableStateOf(anchor == null) }
    LaunchedEffect(anchorOffset) {
        val offset = anchorOffset
        if (!anchored && offset != null) {
            scrollState.animateScrollTo(offset)
            anchored = true
        }
    }
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_guide),
        state = state,
        actions = frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = stringResource(R.string.guide_family_subtitle),
        scrollState = scrollState,
    ) { data ->
        val topics = remember(data, words) { GuideFamily.topics(guideContext(data, words)) }
        GuideTopics(
            topics = topics,
            anchor = anchor,
            navigation = navigation,
            onAnchorPlace = { anchorOffset = it },
        )
    }
}

@Composable
private fun ColumnScope.GuideTopics(
    topics: List<GuideTopic>,
    anchor: String?,
    navigation: GuideNavigation,
    onAnchorPlace: (Int) -> Unit,
) {
    val anchorTopic = GuideFamily.topicOf(topics, anchor)
    var query by rememberSaveable { mutableStateOf("") }
    var openTopic by rememberSaveable { mutableStateOf(anchorTopic) }
    var openSection by rememberSaveable { mutableStateOf(anchor) }
    val searching = query.isNotBlank()
    val shown = if (searching) GuideFamily.search(topics, query) else topics
    GotestTextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = stringResource(R.string.guide_family_search),
        leadingIcon = GotestIcons.Linear.SearchNormal,
    )
    shown.forEach { topic ->
        val place =
            if (topic.id == anchorTopic) {
                Modifier.onGloballyPositioned { onAnchorPlace(it.positionInParent().y.toInt()) }
            } else {
                Modifier
            }
        TopicCard(
            topic = topic,
            // Every topic with a match is open while searching.
            open = searching || openTopic == topic.id,
            openSection = openSection,
            onToggle = { openTopic = topic.id.takeIf { it != openTopic } },
            onToggleSection = { id -> openSection = id.takeIf { it != openSection } },
            navigation = navigation,
            modifier = place,
        )
    }
    if (shown.isEmpty()) {
        Body(stringResource(R.string.guide_family_no_match, query.trim()))
        GuideLink(stringResource(R.string.guide_family_help), navigation.onOpenHelp)
    }
}

@Composable
private fun TopicCard(
    topic: GuideTopic,
    open: Boolean,
    openSection: String?,
    onToggle: () -> Unit,
    onToggleSection: (String) -> Unit,
    navigation: GuideNavigation,
    modifier: Modifier = Modifier,
) {
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        OpenRow(topic.title, open, MaterialTheme.typography.titleSmall, onToggle)
        if (open) {
            topic.sections.forEach { section ->
                HorizontalDivider(color = GotestTheme.colors.borderSubtle)
                SectionPart(
                    section = section,
                    open = openSection == section.id,
                    onToggle = { onToggleSection(section.id) },
                    navigation = navigation,
                )
            }
        }
    }
}

@Composable
private fun SectionPart(
    section: GuideSection,
    open: Boolean,
    onToggle: () -> Unit,
    navigation: GuideNavigation,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        OpenRow(section.title, open, MaterialTheme.typography.bodyMedium, onToggle)
        if (open) section.blocks.forEach { block -> Block(block, navigation) }
    }
}

/** A row that opens and closes what is under it. */
@Composable
private fun OpenRow(
    title: String,
    open: Boolean,
    style: TextStyle,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val openState = stringResource(if (open) R.string.guide_family_open else R.string.guide_family_closed)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = GotestTheme.sizes.minTouchTarget)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = openState },
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = style,
            color = GotestTheme.colors.textPrimary,
        )
        Icon(
            painter = painterResource(GotestIcons.Linear.ChevronDown),
            contentDescription = null,
            modifier = Modifier.size(GotestTheme.sizes.iconSm).rotate(if (open) HALF_TURN else 0f),
            tint = GotestTheme.colors.iconDefault,
        )
    }
}

private const val HALF_TURN = 180f
