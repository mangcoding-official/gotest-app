package com.gotest.app.feature.mitra.ui.family

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.FamilyChild

/** Who gets a Latihan of a keluarga: "Untuk Raka · SD", or every child: the server gives a Latihan to all of them. */
@Composable
fun FamilyTarget(
    children: List<FamilyChild>,
    modifier: Modifier = Modifier,
) {
    Text(
        text =
            children.singleOrNull()?.let { stringResource(R.string.family_target_one, childLabel(it)) }
                ?: stringResource(R.string.family_target_every),
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        color = GotestTheme.colors.textPrimary,
    )
}

/** "Berikan ke Raka", or "Berikan ke semua anak" when the Latihan reaches more than one child. */
@Composable
fun giveLabel(children: List<FamilyChild>): String =
    children.singleOrNull()?.let { stringResource(R.string.family_target_give_one, it.name) }
        ?: stringResource(R.string.family_target_give_all)
