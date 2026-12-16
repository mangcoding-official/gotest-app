package com.gotest.app.feature.mitra.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.core.web.rememberWebOpener
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.PortalAppPage
import com.gotest.app.feature.mitra.domain.portalAppPage
import com.gotest.app.feature.mitra.domain.portalWebPath
import com.gotest.app.feature.mitra.ui.PortalPageArgs
import com.gotest.app.feature.mitra.ui.bank.AiRoute
import com.gotest.app.feature.mitra.ui.bank.BankNavigation
import com.gotest.app.feature.mitra.ui.bank.BankQuestionNavigation
import com.gotest.app.feature.mitra.ui.bank.BankQuestionRoute
import com.gotest.app.feature.mitra.ui.bank.BankRoute
import com.gotest.app.feature.mitra.ui.bank.FamilyAiNavigation
import com.gotest.app.feature.mitra.ui.bank.FromExamRoute
import com.gotest.app.feature.mitra.ui.bank.PassagesRoute
import com.gotest.app.feature.mitra.ui.bank.QuestionPickerNavigation
import com.gotest.app.feature.mitra.ui.bank.QuestionPickerRoute
import com.gotest.app.feature.mitra.ui.bank.TopicsRoute
import com.gotest.app.feature.mitra.ui.build.BuilderNavigation
import com.gotest.app.feature.mitra.ui.build.BuilderRoute
import com.gotest.app.feature.mitra.ui.build.CommunityRoute
import com.gotest.app.feature.mitra.ui.build.StatsRoute
import com.gotest.app.navigation.AiKeyDestination
import com.gotest.app.navigation.MitraAiDestination
import com.gotest.app.navigation.MitraAiHistoryDestination
import com.gotest.app.navigation.MitraBankDestination
import com.gotest.app.navigation.MitraBankFromExamDestination
import com.gotest.app.navigation.MitraBankPassagesDestination
import com.gotest.app.navigation.MitraBankPickDestination
import com.gotest.app.navigation.MitraBankQuestionDestination
import com.gotest.app.navigation.MitraBankTopicsDestination
import com.gotest.app.navigation.MitraCommunityDestination
import com.gotest.app.navigation.MitraPackageBuildDestination
import com.gotest.app.navigation.MitraPackageStatsDestination
import com.gotest.app.navigation.MitraPracticeDestination
import com.gotest.app.navigation.MitraPracticePackageDestination
import com.gotest.app.navigation.MitraSessionsDestination
import com.gotest.app.navigation.MitraSettingsDestination
import kotlinx.serialization.json.Json

/**
 * Bank Soal Mitra, Buat dengan AI, and Susun paket in the app (T-059): the list, a question, Naratif, Kategori & Topik,
 * Ambil dari Ujian, the question picker, the builder, Komunitas, and Statistik. A picked passage or the questions
 * picked for the builder come back to the screen under them through its saved state.
 */
fun NavGraphBuilder.mitraBankScreens(navController: NavController) {
    composable<MitraBankDestination> { entry ->
        val route = entry.toRoute<MitraBankDestination>()
        val args = PortalPageArgs(route.code, route.family, route.manager)
        BankRoute(
            navigation =
                BankNavigation(
                    onBack = navController::navigateUp,
                    onOpenQuestion = { id ->
                        navController.navigate(
                            MitraBankQuestionDestination(route.code, route.family, route.manager, id),
                        )
                    },
                    onWrite = {
                        navController.navigate(
                            MitraBankQuestionDestination(route.code, route.family, route.manager),
                        )
                    },
                    onOpenAi = {
                        navController.navigate(MitraAiDestination(route.code, route.family, manager = route.manager))
                    },
                    onOpenAiHistory = { navController.navigate(MitraAiHistoryDestination(route.code, route.family)) },
                    onOpenFromExam = { navController.navigate(MitraBankFromExamDestination(route.code)) },
                    onOpenPassages = {
                        navController.navigate(
                            MitraBankPassagesDestination(route.code, route.manager),
                        )
                    },
                    onOpenTopics = { navController.navigate(MitraBankTopicsDestination(route.code, route.manager)) },
                    onBuild = { tryout, ids -> navController.openBuilder(args, tryout, ids) },
                    onOpenSettings = {
                        navController.navigate(
                            MitraSettingsDestination(route.code, route.family, route.closed),
                        )
                    },
                    onReview = { navController.openPracticeReview(route.code, it, route.manager, route.closed) },
                ),
        )
    }
    composable<MitraBankQuestionDestination> { entry ->
        val openWeb = rememberWebOpener()
        val route = entry.toRoute<MitraBankQuestionDestination>()
        val picked by entry.savedStateHandle.getStateFlow<String?>(PICKED_PASSAGE, null).collectAsStateWithLifecycle()
        BankQuestionRoute(
            navigation =
                BankQuestionNavigation(
                    onBack = navController::navigateUp,
                    onOpenQuestion = { id ->
                        navController.navigate(
                            MitraBankQuestionDestination(route.code, route.family, route.manager, id),
                        ) {
                            popUpTo<MitraBankQuestionDestination> { inclusive = true }
                        }
                    },
                    onPickPassage = {
                        navController.navigate(
                            MitraBankPassagesDestination(route.code, route.manager, pick = true),
                        )
                    },
                    onOpenWeb = { path -> openWeb(portalWebPath(route.code, path)) },
                    onOpenSettings = { navController.navigate(MitraSettingsDestination(route.code, route.family)) },
                    onReview = { ids -> navController.openPracticeReview(route.code, ids, route.manager) },
                ),
            pickedPassage =
                picked?.let {
                    runCatching {
                        PASSAGE_JSON.decodeFromString<PassageChoice>(
                            it,
                        )
                    }.getOrNull()
                },
            onPassageClear = { entry.savedStateHandle[PICKED_PASSAGE] = null },
        )
    }
    mitraPracticeReviewScreen(navController)
    mitraBankToolScreens(navController)
    mitraBuildScreens(navController)
}

/** Naratif, Kategori & Topik, Ambil dari Ujian, Buat dengan AI, and the question picker. */
private fun NavGraphBuilder.mitraBankToolScreens(navController: NavController) {
    composable<MitraBankPassagesDestination> { entry ->
        val openWeb = rememberWebOpener()
        val route = entry.toRoute<MitraBankPassagesDestination>()
        PassagesRoute(
            onBack = navController::navigateUp,
            onPick = { passage ->
                navController.previousBackStackEntry?.savedStateHandle?.set(
                    PICKED_PASSAGE,
                    PASSAGE_JSON.encodeToString(passage),
                )
                navController.navigateUp()
            },
            onOpenWeb = { path -> openWeb(portalWebPath(route.code, path)) },
            onOpenSettings = { navController.navigate(MitraSettingsDestination(route.code)) },
        )
    }
    composable<MitraBankTopicsDestination> { entry ->
        val route = entry.toRoute<MitraBankTopicsDestination>()
        TopicsRoute(
            onBack = navController::navigateUp,
            onOpenSettings = { navController.navigate(MitraSettingsDestination(route.code)) },
        )
    }
    composable<MitraBankFromExamDestination> {
        FromExamRoute(onBack = navController::navigateUp)
    }
    composable<MitraAiDestination> { entry ->
        val route = entry.toRoute<MitraAiDestination>()
        AiRoute(
            onBack = navController::navigateUp,
            onOpenHistory = {
                navController.navigate(MitraAiHistoryDestination(route.code, route.family, route.paperId))
            },
            onOpenAiKeys = { navController.navigate(AiKeyDestination(route.code)) },
            familyNavigation =
                FamilyAiNavigation(
                    onReview = { ids -> navController.openPracticeReview(route.code, ids, route.manager) },
                    onGiveGotest = {
                        navController.navigate(
                            MitraPracticeDestination(
                                route.code,
                                family = true,
                                manager = route.manager,
                                create = true,
                            ),
                        )
                    },
                    onWrite = {
                        navController.navigate(
                            MitraBankQuestionDestination(route.code, family = true, manager = route.manager),
                        )
                    },
                ),
        )
    }
    mitraAiHistoryScreen(navController)
    composable<MitraBankPickDestination> {
        QuestionPickerRoute(
            navigation =
                QuestionPickerNavigation(
                    onBack = navController::navigateUp,
                    onPicked = { ids ->
                        navController.previousBackStackEntry?.savedStateHandle?.set(
                            PICKED_QUESTIONS,
                            ids.joinToString(","),
                        )
                        navController.navigateUp()
                    },
                    onDone = { notice ->
                        notice?.let { navController.previousBackStackEntry?.savedStateHandle?.set(PAPER_NOTICE, it) }
                        navController.navigateUp()
                    },
                ),
        )
    }
}

/** The builder, Komunitas, and Statistik. */
private fun NavGraphBuilder.mitraBuildScreens(navController: NavController) {
    composable<MitraPackageBuildDestination> { entry -> BuilderEntry(navController, entry) }
    composable<MitraCommunityDestination> { entry ->
        val route = entry.toRoute<MitraCommunityDestination>()
        CommunityRoute(
            onDone = { notice ->
                notice?.let { navController.previousBackStackEntry?.savedStateHandle?.set(PAPER_NOTICE, it) }
                navController.navigateUp()
            },
            onBack = navController::navigateUp,
            onOpenQuestion = { id ->
                navController.navigate(MitraBankQuestionDestination(route.code, questionId = id))
            },
        )
    }
    composable<MitraPackageStatsDestination> {
        StatsRoute(onBack = navController::navigateUp)
    }
}

/** The builder of one package, with the questions the picker brought back. */
@Composable
private fun BuilderEntry(
    navController: NavController,
    entry: NavBackStackEntry,
) {
    val route = entry.toRoute<MitraPackageBuildDestination>()
    val handle = entry.savedStateHandle
    val picked by handle.getStateFlow<String?>(PICKED_QUESTIONS, null).collectAsStateWithLifecycle()
    val section = handle.get<Int>(PICK_SECTION) ?: 0
    BuilderRoute(
        navigation =
            BuilderNavigation(
                onBack = navController::navigateUp,
                onPick = { index, exclude, tryout ->
                    handle[PICK_SECTION] = index
                    navController.navigate(
                        MitraBankPickDestination(route.code, whole = tryout, exclude = exclude.joinToString(",")),
                    )
                },
                onWrite = { packageId, index ->
                    navController.navigate(
                        MitraBankQuestionDestination(
                            route.code,
                            route.family,
                            route.manager,
                            packageId = packageId,
                            section = index,
                        ),
                    )
                },
                onPublished = { reply ->
                    val next =
                        if (reply.mode == BuilderPage.MODE_TRYOUT) {
                            MitraSessionsDestination(
                                route.code,
                                route.family,
                                route.manager,
                                schedule = reply.id,
                                closed = route.closed,
                            )
                        } else {
                            MitraPracticePackageDestination(
                                route.code,
                                reply.id,
                                route.family,
                                route.manager,
                                route.closed,
                            )
                        }
                    navController.navigate(next) { popUpTo<MitraPackageBuildDestination> { inclusive = true } }
                    reply.message?.let {
                        navController.currentBackStackEntry?.savedStateHandle?.set(
                            PAPER_NOTICE,
                            it,
                        )
                    }
                },
                onOpenPackage = { id ->
                    navController.navigate(
                        MitraPackageBuildDestination(
                            route.code,
                            route.family,
                            route.manager,
                            packageId = id,
                            closed = route.closed,
                        ),
                    ) { popUpTo<MitraPackageBuildDestination> { inclusive = true } }
                },
            ),
        picked = picked?.let { text -> section to text.split(',').mapNotNull { it.toLongOrNull() } },
        onPickClear = { handle[PICKED_QUESTIONS] = null },
    )
}

/** Susun paket: a new Latihan or Try Out, with the questions chosen in the Bank Soal. */
private fun NavController.openBuilder(
    args: PortalPageArgs,
    tryout: Boolean,
    ids: List<Long> = emptyList(),
) = navigate(
    MitraPackageBuildDestination(
        args.code,
        args.family,
        args.manager,
        tryout = tryout,
        questions = ids.joinToString(","),
        closed = args.closed,
    ),
)

/**
 * Opens [page] when it is one of T-059 (the Bank Soal and its pages, the builder, a package's copy, Komunitas, or
 * Statistik); false for any other page.
 */
internal fun NavController.openBankPage(
    args: PortalPageArgs,
    page: PortalAppPage,
): Boolean {
    val code = args.code
    when (page) {
        PortalAppPage.Bank -> {
            navigate(MitraBankDestination(code, args.family, args.manager, args.closed))
        }

        PortalAppPage.BankWrite -> {
            navigate(MitraBankQuestionDestination(code, args.family, args.manager))
        }

        is PortalAppPage.BankQuestion -> {
            navigate(
                MitraBankQuestionDestination(code, args.family, args.manager, page.id),
            )
        }

        PortalAppPage.BankTopics -> {
            navigate(MitraBankTopicsDestination(code, args.manager))
        }

        PortalAppPage.BankPassages -> {
            navigate(MitraBankPassagesDestination(code, args.manager))
        }

        PortalAppPage.BankAi -> {
            navigate(MitraAiDestination(code, args.family, manager = args.manager))
        }

        PortalAppPage.BankFromExam -> {
            navigate(MitraBankFromExamDestination(code))
        }

        is PortalAppPage.Build -> {
            openBuilder(args, page.tryout)
        }

        is PortalAppPage.Package -> {
            openPackagePart(args, page)
        }

        else -> {
            return false
        }
    }
    return true
}

private fun NavController.openPackagePart(
    args: PortalPageArgs,
    page: PortalAppPage.Package,
) {
    val code = args.code
    val query = page.query
    when (page.part) {
        "salin" -> {
            navigate(
                MitraPackageBuildDestination(code, args.family, args.manager, copyOf = page.id, closed = args.closed),
            )
        }

        "statistik" -> {
            navigate(
                MitraPackageStatsDestination(
                    code,
                    page.id,
                    fromPractice = query["latihan"] == "1",
                    name = query["nama"].orEmpty(),
                ),
            )
        }

        "komunitas" -> {
            navigate(
                MitraCommunityDestination(
                    code,
                    page.id,
                    query["live"] == "1",
                    query["kirim"] == "1",
                    query["tarik"] == "1",
                ),
            )
        }

        else -> {
            val atQuestions = query["langkah"] == "soal"
            navigate(
                MitraPackageBuildDestination(
                    code,
                    args.family,
                    args.manager,
                    packageId = page.id,
                    atQuestions = atQuestions,
                    closed = args.closed,
                ),
            )
        }
    }
}

/** A path of the portal: the app's own screen when it has one, else the page on gotest.id. */
internal fun NavController.openPortalPath(
    args: PortalPageArgs,
    path: String,
    openWeb: (String) -> Unit,
) {
    val page = portalAppPage(path)
    if (page == null || !openAnyPortalPage(args, page)) openWeb(portalWebPath(args.code, path))
}

private val PASSAGE_JSON = Json { ignoreUnknownKeys = true }
private const val PICKED_PASSAGE = "picked_passage"
private const val PICKED_QUESTIONS = "picked_questions"
private const val PICK_SECTION = "pick_section"
