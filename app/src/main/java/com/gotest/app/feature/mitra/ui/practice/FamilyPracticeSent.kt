package com.gotest.app.feature.mitra.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.PracticeDraft
import com.gotest.app.feature.mitra.domain.PracticeLevel
import com.gotest.app.feature.mitra.domain.PracticeTimer
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyDetail
import com.gotest.app.feature.mitra.ui.family.FamilySuccessScreen
import com.gotest.app.feature.mitra.ui.people.rememberPortalSharing

/** "Latihan terkirim ke Raka" (T-071 D3): what was sent, then Selesai or a message to the child. */
@Composable
internal fun FamilyPracticeSent(
    sent: PracticeDialog.Sent,
    children: List<FamilyChild>,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDone)
    val sharing = rememberPortalSharing()
    val child = children.singleOrNull()?.name
    val message = sentMessage(sent, child)
    val draft = sent.draft
    FamilySuccessScreen(
        title =
            child?.let { stringResource(R.string.family_practice_sent_one, it) }
                ?: stringResource(R.string.family_practice_sent_all),
        message =
            child?.let { stringResource(R.string.family_practice_sent_text_one, it) }
                ?: stringResource(R.string.family_practice_sent_text_all),
        details =
            listOf(
                FamilyDetail(stringResource(R.string.family_practice_sent_name), draft.name),
                FamilyDetail(stringResource(R.string.family_practice_sent_content), contentText(draft)),
                FamilyDetail(stringResource(R.string.family_practice_sent_time), timeText(draft)),
            ),
        primary = FamilyAction(stringResource(R.string.family_practice_done), onDone),
        modifier = modifier,
        secondary = FamilyAction(stringResource(R.string.family_practice_share), { sharing.share(message) }),
    )
}

/** The message for the child: the Latihan, and how to sign in when the server sent it. A PIN is never in it. */
@Composable
private fun sentMessage(
    sent: PracticeDialog.Sent,
    child: String?,
): String {
    val name = sent.draft.name
    val news =
        child?.let { stringResource(R.string.family_practice_message_one, it, name) }
            ?: stringResource(R.string.family_practice_message_all, name)
    val login =
        sent.childLogin?.let { stringResource(R.string.family_practice_message_login, it.url, it.familyCode) }
    return listOfNotNull(news, login).joinToString("\n\n")
}

/** "10 soal · Campur": one level when every pelajaran has the same. */
@Composable
private fun contentText(draft: PracticeDraft): String {
    val level =
        draft.rules
            .map { it.difficulty }
            .distinct()
            .singleOrNull()
            .orEmpty()
    return stringResource(
        R.string.family_practice_summary,
        stringResource(R.string.content_questions, draft.total),
        levelText(level),
    )
}

/** Mudah, Sedang, Sulit, or Campur for every level. */
@Composable
internal fun levelText(level: String): String =
    stringResource(
        when (level) {
            PracticeLevel.EASY -> R.string.practice_level_easy
            PracticeLevel.MEDIUM -> R.string.practice_level_medium
            PracticeLevel.HARD -> R.string.practice_level_hard
            else -> R.string.family_practice_level_mixed
        },
    )

/** "Tanpa batas waktu", "30 menit", or "90 detik per soal"; the kind of limit while its number is empty. */
@Composable
internal fun timeText(draft: PracticeDraft): String {
    val minutes = draft.durationMinutes.trim().toIntOrNull()
    val seconds = draft.perQuestionSeconds.trim().toIntOrNull()
    return when (draft.timerMode) {
        PracticeTimer.PACKAGE -> {
            minutes?.let { stringResource(R.string.practice_timer_minutes, it) }
                ?: stringResource(R.string.practice_timer_package)
        }

        PracticeTimer.PER_QUESTION -> {
            seconds?.let { stringResource(R.string.practice_timer_seconds, it) }
                ?: stringResource(R.string.practice_timer_per_question)
        }

        else -> {
            stringResource(R.string.practice_timer_none)
        }
    }
}
