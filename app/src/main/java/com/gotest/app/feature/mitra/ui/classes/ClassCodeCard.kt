package com.gotest.app.feature.mitra.ui.classes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ClassCode
import com.gotest.app.feature.mitra.domain.ClassPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.PortalItemActions
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.people.rememberPortalSharing

/**
 * The fixed class code (web ClassCodeSection, T-008): anyone who holds it joins this class. The pengelola turns it
 * on, makes a new one, or turns it off; a pengajar of the class copies and shares it. Not shown in a keluarga.
 */
@Composable
internal fun ClassCodeCard(
    page: ClassPage,
    classCode: ClassCode,
    words: PortalWords,
    busy: Boolean,
    actions: ClassActions,
) {
    val sharing = rememberPortalSharing()
    val code = classCode.code
    val url = classCode.url
    var copied by remember(url) { mutableStateOf(false) }
    val className = page.organizationClass.name
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        PortalSectionHeader(title = stringResource(R.string.code_title))
        when {
            code != null && url != null -> {
                Text(
                    text = code,
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Monospace,
                    color = GotestTheme.colors.textPrimary,
                )
                Body(url)
                Body(stringResource(R.string.code_text, className))
                val message = stringResource(R.string.code_share_message, className, page.organization.name, url, code)
                val buttons =
                    buildList {
                        add(
                            CardAction(
                                stringResource(
                                    if (copied) R.string.people_copied else R.string.code_copy_link,
                                ),
                                {
                                    sharing.copy(url)
                                    copied = true
                                },
                            ),
                        )
                        add(CardAction(stringResource(R.string.people_share), { sharing.share(message) }))
                        if (classCode.canManage) {
                            add(
                                CardAction(
                                    stringResource(R.string.code_renew),
                                    { actions.onOpen(ClassDialog.RenewCode) },
                                ),
                            )
                            add(
                                CardAction(
                                    stringResource(R.string.code_off),
                                    { actions.onOpen(ClassDialog.CodeOff) },
                                    danger = true,
                                ),
                            )
                        }
                    }
                PortalItemActions(buttons)
            }

            classCode.canManage -> {
                Body(stringResource(R.string.code_off_text, words.studentCap))
                GotestButton(
                    text = stringResource(if (busy) R.string.code_turning_on else R.string.code_turn_on),
                    onClick = actions.onEnableCode,
                    size = GotestButtonSize.Medium,
                    enabled = !busy,
                )
            }

            else -> {
                Body(stringResource(R.string.code_waiting))
            }
        }
    }
}
