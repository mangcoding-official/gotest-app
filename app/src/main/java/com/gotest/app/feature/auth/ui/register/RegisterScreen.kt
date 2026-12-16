package com.gotest.app.feature.auth.ui.register

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestPasswordField
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.model.EducationLevel
import com.gotest.app.core.ui.ObserveAsEvents
import com.gotest.app.feature.auth.domain.GuardianChannel
import com.gotest.app.feature.auth.domain.GuardianQuestion
import com.gotest.app.feature.auth.domain.JoinNotice
import com.gotest.app.feature.auth.ui.components.AuthAudience
import com.gotest.app.feature.auth.ui.components.AuthAudienceTabs
import com.gotest.app.feature.auth.ui.components.AuthCopyright
import com.gotest.app.feature.auth.ui.components.AuthFormCard
import com.gotest.app.feature.auth.ui.components.AuthMethodTabs
import com.gotest.app.feature.auth.ui.components.AuthOrDivider
import com.gotest.app.feature.auth.ui.components.AuthSwitchPrompt
import com.gotest.app.feature.auth.ui.components.EducationLevelPicker
import com.gotest.app.feature.auth.ui.components.GuardianFields
import com.gotest.app.feature.auth.ui.components.GuardianFormState
import com.gotest.app.feature.auth.ui.components.InfoProblemView
import com.gotest.app.feature.auth.ui.components.MitraGateActions
import com.gotest.app.feature.auth.ui.components.MitraGateRibbonBar
import com.gotest.app.feature.auth.ui.components.MitraSignUpSection
import com.gotest.app.feature.auth.ui.components.parentMessage
import com.gotest.app.feature.auth.ui.components.registerHeading
import com.gotest.app.feature.auth.ui.components.rememberGoogleIdToken
import com.gotest.app.feature.auth.ui.phone.PhoneCodeForm
import com.gotest.app.feature.auth.ui.phone.PhoneSignInEffect
import com.gotest.app.feature.auth.ui.phone.PhoneSignInUiEvent
import com.gotest.app.feature.auth.ui.phone.PhoneSignInUiState
import com.gotest.app.feature.auth.ui.phone.PhoneSignInViewModel

@Composable
fun RegisterRoute(
    onRegisterSuccess: () -> Unit,
    onSignIn: () -> Unit,
    onBack: () -> Unit,
    onPhoneRegister: (phoneDisplay: String) -> Unit,
    onGoogleRegister: (name: String, email: String) -> Unit,
    onAwaitConsent: () -> Unit,
    modifier: Modifier = Modifier,
    mitraActions: MitraGateActions = MitraGateActions(),
    /** The "Lembaga & Orang Tua" tab: the Jenis choices (T-061, design 10 December). */
    partnerContent: (@Composable () -> Unit)? = null,
    startPartner: Boolean = false,
    viewModel: RegisterViewModel = hiltViewModel(),
    phoneViewModel: PhoneSignInViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val phoneState by phoneViewModel.uiState.collectAsStateWithLifecycle()
    ObserveAsEvents(phoneViewModel.effects) { effect ->
        when (effect) {
            // A number that already has an account signs in directly, as on the web.
            PhoneSignInEffect.SignedIn -> onRegisterSuccess()

            is PhoneSignInEffect.NeedsRegistration -> onPhoneRegister(effect.phoneDisplay)
        }
    }
    ObserveAsEvents(viewModel.effects) { effect ->
        when (effect) {
            RegisterEffect.Registered -> onRegisterSuccess()
            RegisterEffect.AwaitingConsent -> onAwaitConsent()
            is RegisterEffect.GoogleRegister -> onGoogleRegister(effect.name, effect.email)
        }
    }
    val pickGoogleAccount = rememberGoogleIdToken { viewModel.onEvent(RegisterUiEvent.GoogleResult(it)) }
    RegisterScreen(
        uiState = uiState,
        onEvent = { event ->
            if (event ==
                RegisterUiEvent.GoogleSignUp
            ) {
                pickGoogleAccount()
            } else {
                viewModel.onEvent(event)
            }
        },
        onSignIn = onSignIn,
        onBack = onBack,
        modifier = modifier,
        phoneState = phoneState,
        onPhoneEvent = phoneViewModel::onEvent,
        mitraActions = mitraActions,
        partnerContent = partnerContent,
        startPartner = startPartner,
    )
}

@Composable
fun RegisterScreen(
    uiState: RegisterUiState,
    onEvent: (RegisterUiEvent) -> Unit,
    onSignIn: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    phoneState: PhoneSignInUiState = PhoneSignInUiState(),
    onPhoneEvent: (PhoneSignInUiEvent) -> Unit = {},
    mitraActions: MitraGateActions = MitraGateActions(),
    partnerContent: (@Composable () -> Unit)? = null,
    startPartner: Boolean = false,
) {
    val codeStep = uiState.codeStep
    // "Siswa" and "Lembaga & Orang Tua" tabs outside the gate (design 10 December); the gate's own steps have none.
    val showTabs = partnerContent != null && uiState.ribbon == null && codeStep == null
    var audience by rememberSaveable {
        mutableStateOf(if (startPartner) AuthAudience.Partner else AuthAudience.Student)
    }
    val partner = showTabs && audience == AuthAudience.Partner
    val (title, subtitle) =
        if (partner) {
            R.string.gate_types_title to R.string.gate_types_question
        } else {
            uiState.ribbon.registerHeading(codeStep = codeStep != null)
        }
    AuthFormCard(
        title = stringResource(title),
        subtitle = stringResource(subtitle),
        onBack = if (codeStep != null) ({ onEvent(RegisterUiEvent.ChangeEmail) }) else onBack,
        modifier = modifier,
        pinned =
            uiState.ribbon?.let { ribbon ->
                { MitraGateRibbonBar(ribbon = ribbon, onCancel = mitraActions.onCancel) }
            },
    ) {
        if (showTabs) AuthAudienceTabs(selected = audience, onSelect = { audience = it })
        if (partner && partnerContent != null) {
            partnerContent()
            AuthCopyright()
            return@AuthFormCard
        }
        StudentRegister(
            uiState = uiState,
            onEvent = onEvent,
            onSignIn = onSignIn,
            phoneState = phoneState,
            onPhoneEvent = onPhoneEvent,
            // Outside the tabs (no Jenis here) the older ways in stay; inside the gate they are left out.
            mitraActions = mitraActions.takeIf { uiState.ribbon == null && !showTabs },
        )
        TermsNotice()
        AuthCopyright()
    }
}

/** The Siswa side of Daftar: the email or Nomor HP form, or the email code step, with its buttons. */
@Composable
private fun StudentRegister(
    uiState: RegisterUiState,
    onEvent: (RegisterUiEvent) -> Unit,
    onSignIn: () -> Unit,
    phoneState: PhoneSignInUiState,
    onPhoneEvent: (PhoneSignInUiEvent) -> Unit,
    mitraActions: MitraGateActions?,
) {
    val codeStep = uiState.codeStep
    uiState.joinNotice?.let { JoinNoticeBox(it, onDrop = { onEvent(RegisterUiEvent.DropJoinCode) }) }
    // Nomor HP first while WhatsApp codes are available, as on the web.
    var phoneTab by rememberSaveable { mutableStateOf(true) }
    val showPhone = phoneState.isAvailable && phoneTab && codeStep == null
    if (phoneState.isAvailable && codeStep == null) {
        AuthMethodTabs(phoneSelected = phoneTab, onSelectPhone = { phoneTab = it })
    }
    RegisterBody(
        uiState = uiState,
        showPhone = showPhone,
        phoneState = phoneState,
        onEvent = onEvent,
        onPhoneEvent = onPhoneEvent,
    )
    if (codeStep == null) {
        RegisterActions(
            showSubmit = !showPhone && uiState.infoProblem == null,
            showGoogle = uiState.showGoogle,
            isSubmitting = uiState.isSubmitting,
            onEvent = onEvent,
            onSignIn = onSignIn,
        )
        if (mitraActions != null) MitraSignUpSection(actions = mitraActions)
    }
}

/** The email code step, the Nomor HP form, why the page could not load, or the email form. */
@Composable
private fun RegisterBody(
    uiState: RegisterUiState,
    showPhone: Boolean,
    phoneState: PhoneSignInUiState,
    onEvent: (RegisterUiEvent) -> Unit,
    onPhoneEvent: (PhoneSignInUiEvent) -> Unit,
) {
    val codeStep = uiState.codeStep
    val problem = uiState.infoProblem
    when {
        codeStep != null -> {
            RegisterCodeForm(
                step = codeStep,
                isSubmitting = uiState.isSubmitting,
                family = uiState.family,
                onEvent = onEvent,
            )
        }

        showPhone -> {
            PhoneCodeForm(
                uiState = phoneState,
                onEvent = onPhoneEvent,
                submitText = stringResource(R.string.phone_submit_register),
            )
        }

        problem != null -> {
            InfoProblemView(
                problem = problem,
                onRetry = { onEvent(RegisterUiEvent.RetryInfo) },
                family = uiState.family,
            )
        }

        else -> {
            RegisterFields(uiState = uiState, onEvent = onEvent)
        }
    }
}

@Composable
private fun RegisterActions(
    showSubmit: Boolean,
    showGoogle: Boolean,
    isSubmitting: Boolean,
    onEvent: (RegisterUiEvent) -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        if (showSubmit) {
            GotestButton(
                text = stringResource(if (isSubmitting) R.string.auth_processing else R.string.register_submit),
                onClick = { onEvent(RegisterUiEvent.Submit) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting,
            )
        }
        // Design 10 December: Daftar, then Masuk, "Atau", and Google.
        GotestButton(
            text = stringResource(R.string.auth_login_button),
            onClick = onSignIn,
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
        )
        if (showGoogle) {
            AuthOrDivider()
            GotestButton(
                text = stringResource(R.string.register_google),
                onClick = { onEvent(RegisterUiEvent.GoogleSignUp) },
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Plain,
                enabled = !isSubmitting,
            )
        }
    }
}

@Composable
private fun RegisterFields(
    uiState: RegisterUiState,
    onEvent: (RegisterUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val messages = uiState.messages
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        val nameError = messages["name"] ?: uiState.fullNameError?.let { stringResource(it) }
        GotestTextField(
            value = uiState.fullName,
            onValueChange = { onEvent(RegisterUiEvent.FullNameChanged(it)) },
            label = stringResource(R.string.register_name_label),
            placeholder =
                stringResource(
                    if (uiState.ribbon != null) R.string.register_owner_name_hint else R.string.register_name_hint,
                ),
            leadingIcon = GotestIcons.Linear.User,
            supportingText = nameError,
            isError = nameError != null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        val emailError = messages["email"] ?: uiState.emailError?.let { stringResource(it) }
        GotestTextField(
            value = uiState.email,
            onValueChange = { onEvent(RegisterUiEvent.EmailChanged(it)) },
            label = stringResource(R.string.register_email_label),
            placeholder = stringResource(R.string.register_email_hint),
            leadingIcon = GotestIcons.Linear.DirectNotification,
            supportingText = emailError,
            isError = emailError != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )
        val passwordError = messages["password"] ?: uiState.passwordError?.let { stringResource(it) }
        GotestPasswordField(
            value = uiState.password,
            onValueChange = { onEvent(RegisterUiEvent.PasswordChanged(it)) },
            label = stringResource(R.string.register_password_label),
            placeholder = stringResource(R.string.register_password_hint),
            supportingText = passwordError,
            isError = passwordError != null,
        )
        GotestPasswordField(
            value = uiState.confirmation,
            onValueChange = { onEvent(RegisterUiEvent.ConfirmationChanged(it)) },
            label = stringResource(R.string.register_confirm_label),
            placeholder = stringResource(R.string.register_confirm_hint),
            supportingText = uiState.confirmationError?.let { stringResource(it) },
            isError = uiState.confirmationError != null,
        )
        LevelQuestion(uiState = uiState, onEvent = onEvent)
        val question = uiState.guardianQuestion
        if (question != null && uiState.asksGuardian) {
            GuardianFields(question = question, state = uiState.guardian, onChange = {
                onEvent(RegisterUiEvent.GuardianChanged(it))
            })
        }
        if (uiState.emailCode) {
            NoteText(
                stringResource(
                    if (uiState.family) {
                        R.string.register_parent_email_code_note
                    } else {
                        R.string.register_email_code_note
                    },
                ),
            )
        }
        FormNote(uiState)
    }
}

/**
 * Jenjang pendidikan. A parent in the Mitra gate signs up as "Sudah lulus / bekerja" without the question (web,
 * 8 Desember 2026); only the server's refusal of it shows.
 */
@Composable
private fun LevelQuestion(
    uiState: RegisterUiState,
    onEvent: (RegisterUiEvent) -> Unit,
) {
    val message = uiState.messages["education_level"]
    if (uiState.ribbon == null) {
        EducationLevelPicker(
            selected = uiState.level,
            onSelect = { onEvent(RegisterUiEvent.LevelPicked(it)) },
            error = message ?: uiState.levelError?.let { stringResource(it) },
        )
    } else if (message != null) {
        ErrorNote(message)
    }
}

/** The server's text for the whole form, or the app's own when the server could not be reached. */
@Composable
private fun FormNote(uiState: RegisterUiState) {
    val text = uiState.messages["form"] ?: uiState.formError?.let { stringResource(parentMessage(it, uiState.family)) }
    if (text != null) ErrorNote(text)
}

/** "Cek email kamu": the code from the email makes the account (web: Components/Auth/EmailCodeForm.tsx). */
@Composable
private fun RegisterCodeForm(
    step: RegisterCodeStep,
    isSubmitting: Boolean,
    family: Boolean,
    onEvent: (RegisterUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
        NoteText(stringResource(R.string.register_code_sent, step.sentTo))
        GotestTextField(
            value = step.code,
            onValueChange = { onEvent(RegisterUiEvent.CodeChanged(it)) },
            label = stringResource(R.string.register_code_label),
            placeholder = stringResource(R.string.code_hint),
            supportingText = step.codeMessage ?: step.codeErrorRes?.let { stringResource(parentMessage(it, family)) },
            isError = step.codeMessage != null || step.codeErrorRes != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onEvent(RegisterUiEvent.ConfirmCode) }),
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            GotestButton(
                text = stringResource(if (isSubmitting) R.string.auth_processing else R.string.register_code_submit),
                onClick = { onEvent(RegisterUiEvent.ConfirmCode) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting && step.code.length == CODE_LENGTH,
            )
            GotestButton(
                text =
                    if (step.resendInSeconds > 0) {
                        stringResource(R.string.code_resend_in, step.resendInSeconds)
                    } else {
                        stringResource(R.string.code_resend)
                    },
                onClick = { onEvent(RegisterUiEvent.ResendCode) },
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Text,
                enabled = step.resendInSeconds == 0 && !isSubmitting,
            )
            GotestButton(
                text = stringResource(R.string.register_code_change_email),
                onClick = { onEvent(RegisterUiEvent.ChangeEmail) },
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Text,
            )
        }
    }
}

/** "Kamu akan bergabung ke …" when the sign-up came through a Mitra code (Aturan 2.18). */
@Composable
private fun JoinNoticeBox(
    notice: JoinNotice,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GotestCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        containerColor = GotestTheme.colors.bgSubtle,
        contentPadding = PaddingValues(horizontal = GotestTheme.spacing.sm, vertical = GotestTheme.spacing.sm),
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        NoteText(
            if (notice.isClass) {
                stringResource(R.string.register_join_class, notice.label, notice.organization)
            } else {
                stringResource(R.string.register_join_event, notice.organization, notice.label)
            },
        )
        GotestButton(
            text = stringResource(R.string.register_join_drop),
            onClick = onDrop,
            variant = GotestButtonVariant.Text,
        )
    }
}

@Composable
private fun NoteText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = GotestTheme.colors.textSecondary,
    )
}

@Composable
private fun ErrorNote(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = GotestTheme.colors.statusDanger,
    )
}

private const val CODE_LENGTH = 6

@Composable
private fun TermsNotice(modifier: Modifier = Modifier) {
    val link = SpanStyle(color = GotestTheme.colors.textBrandDark)
    val text =
        buildAnnotatedString {
            append(stringResource(R.string.register_terms_prefix))
            append(' ')
            withStyle(link) { append(stringResource(R.string.register_terms_link)) }
            append(' ')
            append(stringResource(R.string.register_terms_and))
            append(' ')
            withStyle(link) { append(stringResource(R.string.register_privacy_link)) }
        }
    Text(
        text = text,
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        color = GotestTheme.colors.textPlaceholder,
        textAlign = TextAlign.Center,
    )
}

private val PreviewQuestion =
    GuardianQuestion(
        age = 18,
        levels = setOf(EducationLevel.Sd, EducationLevel.Smp, EducationLevel.SmaSmk),
        channels = listOf(GuardianChannel.WhatsApp, GuardianChannel.Email),
    )

@Preview(showBackground = true, widthDp = 440, heightDp = 956)
@Composable
private fun RegisterScreenPreview() {
    GotestTheme {
        RegisterScreen(
            uiState = RegisterUiState(emailCode = true, showGoogle = true),
            onEvent = {},
            onSignIn = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 956)
@Composable
private fun RegisterScreenErrorPreview() {
    GotestTheme {
        RegisterScreen(
            uiState =
                RegisterUiState(
                    fullName = "Gilang Permana",
                    email = "gilangpermana@mail.com",
                    messages = mapOf("email" to "Email ini sudah terdaftar. Masuk dengan email kamu."),
                    confirmationError = R.string.auth_error_password_mismatch,
                    levelError = R.string.education_required,
                ),
            onEvent = {},
            onSignIn = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 1400)
@Composable
private fun RegisterScreenGuardianPreview() {
    GotestTheme {
        RegisterScreen(
            uiState =
                RegisterUiState(
                    fullName = "Raka Pratama",
                    email = "raka@contoh.id",
                    level = EducationLevel.Smp,
                    guardianQuestion = PreviewQuestion,
                    guardian =
                        GuardianFormState(
                            adult = false,
                            channel = GuardianChannel.WhatsApp,
                            contactErrorRes = R.string.guardian_phone_required,
                        ),
                    emailCode = true,
                ),
            onEvent = {},
            onSignIn = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 956)
@Composable
private fun RegisterScreenJoinPreview() {
    GotestTheme {
        RegisterScreen(
            uiState =
                RegisterUiState(
                    joinNotice = JoinNotice(isClass = true, organization = "SMA Harapan", label = "XII IPA 1"),
                ),
            onEvent = {},
            onSignIn = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 956)
@Composable
private fun RegisterScreenCodePreview() {
    GotestTheme {
        RegisterScreen(
            uiState =
                RegisterUiState(
                    codeStep = RegisterCodeStep(sentTo = "r***@contoh.id", code = "12", resendInSeconds = 42),
                ),
            onEvent = {},
            onSignIn = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 956)
@Composable
private fun RegisterScreenWrongCodePreview() {
    GotestTheme {
        RegisterScreen(
            uiState =
                RegisterUiState(
                    codeStep =
                        RegisterCodeStep(
                            sentTo = "r***@contoh.id",
                            codeMessage = "Kode salah. Sisa 4 kali percobaan.",
                        ),
                ),
            onEvent = {},
            onSignIn = {},
            onBack = {},
        )
    }
}
