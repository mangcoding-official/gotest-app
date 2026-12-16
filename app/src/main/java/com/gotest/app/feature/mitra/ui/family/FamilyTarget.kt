package com.gotest.app.feature.mitra.ui.family

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.FamilyChild

/**
 * Who gets a Latihan of a keluarga. One child: "Untuk Raka · SD". More: "Semua anak", since the server gives a Latihan
 * to every child; the pill of each child shows but does not choose yet.
 *
 * STATIS T-071: menunggu BE (`student_ids` di `POST latihan`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamilyTarget(
    children: List<FamilyChild>,
    modifier: Modifier = Modifier,
) {
    val only = children.singleOrNull()
    if (only != null) {
        Text(
            text = stringResource(R.string.family_target_one, childLabel(only)),
            modifier = modifier,
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        return
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        Text(
            text = stringResource(R.string.family_target_title),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textPrimary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
        ) {
            GotestFilterPill(text = stringResource(R.string.family_target_all), selected = true, onClick = {})
            children.forEach { GotestFilterPill(text = childLabel(it), selected = false, onClick = {}) }
        }
    }
}

/** "Berikan ke Raka", or "Berikan ke semua anak" when the Latihan reaches more than one child. */
@Composable
fun giveLabel(children: List<FamilyChild>): String =
    children.singleOrNull()?.let { stringResource(R.string.family_target_give_one, it.name) }
        ?: stringResource(R.string.family_target_give_all)
