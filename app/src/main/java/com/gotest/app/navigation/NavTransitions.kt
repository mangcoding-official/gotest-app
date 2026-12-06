package com.gotest.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

/**
 * Page transitions: a new page slides in from the right over the old one, which moves a third of
 * the way left; Kembali plays it backwards (push, chosen by Deni on 2 December). Switching between
 * the bottom bar tabs is a short fade, since tabs sit side by side rather than on top of each other.
 */
private const val PUSH_MILLIS = 300
private const val TAB_FADE_MILLIS = 150
private const val BEHIND_DIVISOR = 3

private typealias Scope = AnimatedContentTransitionScope<NavBackStackEntry>

private fun NavDestination.isTabRoot(): Boolean = TopLevelDestination.entries.any { hasRoute(it.routeClass) }

private fun Scope.isTabSwitch(): Boolean = initialState.destination.isTabRoot() && targetState.destination.isTabRoot()

private fun <T> push() = tween<T>(PUSH_MILLIS, easing = FastOutSlowInEasing)

internal fun Scope.gotestEnter(): EnterTransition =
    if (isTabSwitch()) {
        fadeIn(tween(TAB_FADE_MILLIS))
    } else {
        slideInHorizontally(push()) { width -> width }
    }

internal fun Scope.gotestExit(): ExitTransition =
    if (isTabSwitch()) {
        fadeOut(tween(TAB_FADE_MILLIS))
    } else {
        slideOutHorizontally(push()) { width -> -width / BEHIND_DIVISOR }
    }

internal fun Scope.gotestPopEnter(): EnterTransition =
    if (isTabSwitch()) {
        fadeIn(tween(TAB_FADE_MILLIS))
    } else {
        slideInHorizontally(push()) { width -> -width / BEHIND_DIVISOR }
    }

internal fun Scope.gotestPopExit(): ExitTransition =
    if (isTabSwitch()) {
        fadeOut(tween(TAB_FADE_MILLIS))
    } else {
        slideOutHorizontally(push()) { width -> width }
    }
