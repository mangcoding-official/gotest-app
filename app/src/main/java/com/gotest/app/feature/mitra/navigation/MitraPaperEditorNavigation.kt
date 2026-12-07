package com.gotest.app.feature.mitra.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.feature.home.navigation.webAddress
import com.gotest.app.feature.mitra.domain.portalWebPath
import com.gotest.app.feature.mitra.ui.exams.GroupEditorRoute
import com.gotest.app.feature.mitra.ui.exams.KeyEditorRoute
import com.gotest.app.feature.mitra.ui.exams.PaperEditorNavigation
import com.gotest.app.feature.mitra.ui.exams.PaperEditorTarget
import com.gotest.app.feature.mitra.ui.exams.QuestionEditorRoute
import com.gotest.app.navigation.MitraPaperGroupDestination
import com.gotest.app.navigation.MitraPaperKeyDestination
import com.gotest.app.navigation.MitraPaperQuestionDestination

/**
 * The editors of an Ujian paper or a quiz (T-058 A4-4b): Tambah/Ubah Soal, Tambah/Ubah Naratif, and Perbaiki kunci.
 * Done, they go back to the page they came from, which loads again; Perbaiki kunci leaves its sentence there.
 */
fun NavGraphBuilder.mitraPaperEditorScreens(navController: NavController) {
    composable<MitraPaperQuestionDestination> { entry ->
        val route = entry.toRoute<MitraPaperQuestionDestination>()
        QuestionEditorRoute(navigation = editorNavigation(navController, route.code))
    }
    composable<MitraPaperGroupDestination> { entry ->
        val route = entry.toRoute<MitraPaperGroupDestination>()
        GroupEditorRoute(navigation = editorNavigation(navController, route.code))
    }
    composable<MitraPaperKeyDestination> { entry ->
        val route = entry.toRoute<MitraPaperKeyDestination>()
        KeyEditorRoute(navigation = editorNavigation(navController, route.code))
    }
}

@Composable
private fun editorNavigation(
    navController: NavController,
    code: String,
): PaperEditorNavigation {
    val uriHandler = LocalUriHandler.current
    return PaperEditorNavigation(
        onBack = navController::navigateUp,
        onDone = { notice ->
            notice?.let { navController.previousBackStackEntry?.savedStateHandle?.set(PAPER_NOTICE, it) }
            navController.navigateUp()
        },
        onOpenWeb = { path -> uriHandler.openUri(webAddress(portalWebPath(code, path))) },
    )
}

/** Where an editor of a paper or quiz is: the Mitra, the paper, and for a quiz its plan and task. */
internal data class PaperPlace(
    val code: String,
    val paperId: Long,
    val family: Boolean,
    val planId: Long = 0,
    val taskId: Long = 0,
)

/** Opens the editor [target] of the paper at [place]. */
internal fun NavController.openPaperEditor(
    place: PaperPlace,
    target: PaperEditorTarget,
) {
    val code = place.code
    val paperId = place.paperId
    val family = place.family
    val planId = place.planId
    val taskId = place.taskId
    when (target) {
        is PaperEditorTarget.Question -> {
            navigate(
                MitraPaperQuestionDestination(
                    code = code,
                    paperId = paperId,
                    family = family,
                    questionId = target.id ?: 0,
                    groupId = target.groupId ?: 0,
                    planId = planId,
                    taskId = taskId,
                ),
            )
        }

        is PaperEditorTarget.Group -> {
            navigate(MitraPaperGroupDestination(code, paperId, family, target.id ?: 0, planId, taskId))
        }

        is PaperEditorTarget.Key -> {
            navigate(MitraPaperKeyDestination(code, paperId, target.questionId, target.number, family, planId, taskId))
        }
    }
}

/** The sentence an editor left for the page under it, and how that page clears it once shown. */
@Composable
internal fun paperNotice(entry: NavBackStackEntry): Pair<String?, () -> Unit> {
    val notice by entry.savedStateHandle.getStateFlow<String?>(PAPER_NOTICE, null).collectAsStateWithLifecycle()
    return notice to { entry.savedStateHandle[PAPER_NOTICE] = null }
}

private const val PAPER_NOTICE = "paper_notice"
