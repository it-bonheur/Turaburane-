package com.example.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Copyright
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.SavedAccount
import com.example.ui.components.UserAvatar
import com.example.ui.theme.HeartRed
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import java.util.Calendar

@Composable
fun AuthScreen(
    savedAccounts: List<SavedAccount> = emptyList(),
    targetAuth: FirebaseAuth = Firebase.auth,
    forceLoginForm: Boolean = false,
    initialIdentifier: String = "",
    initialInfoMessage: String? = null,
    onSelectSavedAccount: ((SavedAccount) -> Boolean)? = null,
    onCancel: (() -> Unit)? = null,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    if (onCancel != null) {
        BackHandler(onBack = onCancel)
    }

    var showPasswordForm by remember(savedAccounts.isEmpty(), forceLoginForm) {
        mutableStateOf(savedAccounts.isEmpty() || forceLoginForm)
    }
    var identifier by remember(initialIdentifier) { mutableStateOf(initialIdentifier) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var identifierError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var bannerError by remember { mutableStateOf<String?>(null) }
    var modalError by remember { mutableStateOf<AuthErrorUi?>(null) }

    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var resetFeedback by remember { mutableStateOf<String?>(null) }
    var resetError by remember { mutableStateOf<String?>(null) }
    var isResetSending by remember { mutableStateOf(false) }

    LaunchedEffect(forceLoginForm) {
        if (savedAccounts.isEmpty() && !forceLoginForm) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope,
                targetAuth = targetAuth
            )
        }
    }

    val googleSignInAction: () -> Unit = {
        if (!isLoading && !isGoogleLoading) {
            bannerError = null
            identifierError = null
            passwordError = null
            isGoogleLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isGoogleLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isGoogleLoading = false
                    bannerError = msg
                },
                scope = scope,
                onAuthCancelled = { isGoogleLoading = false },
                targetAuth = targetAuth
            )
        }
    }

    val googleSignUpOrSwitchAction: () -> Unit = {
        if (!isLoading && !isGoogleLoading) {
            bannerError = null
            identifierError = null
            passwordError = null
            isGoogleLoading = true
            switchOrAddGoogleAccount(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onSwitched = {
                    isGoogleLoading = false
                    onAuthSuccess()
                },
                onError = { msg ->
                    isGoogleLoading = false
                    bannerError = msg
                },
                onCancelled = { isGoogleLoading = false },
                targetAuth = targetAuth
            )
        }
    }

    val passwordRequiredText = stringResource(R.string.auth_password_required)
    val submitPasswordLogin: () -> Unit = {
        if (!isLoading && !isGoogleLoading) {
            focusManager.clearFocus()
            identifierError = null
            passwordError = null
            bannerError = null
            if (password.isBlank()) {
                passwordError = passwordRequiredText
                bannerError = passwordRequiredText
            } else {
                isLoading = true
                signInWithIdentifierAndPassword(
                    context = context,
                    identifierRaw = identifier,
                    password = password,
                    savedAccounts = savedAccounts,
                    scope = scope,
                    onSuccess = {
                        isLoading = false
                        onAuthSuccess()
                    },
                    onError = { err ->
                        isLoading = false
                        identifierError = err.identifierError
                        passwordError = err.passwordError
                        bannerError = err.message
                        if (err.identifierError == null && err.passwordError == null) {
                            modalError = err
                        } else if (err.suggestGoogle && identifier.isNotBlank() && password.isNotBlank()) {
                            modalError = err
                        }
                    },
                    targetAuth = targetAuth
                )
            }
        }
    }

    val primaryAccount = savedAccounts.firstOrNull()
    val scheme = MaterialTheme.colorScheme
    val accentPrimary = scheme.onBackground
    val accentOnPrimary = scheme.background
    val accentLink = scheme.onBackground
    val bgColor = scheme.background
    val fieldBg = scheme.surfaceVariant.copy(alpha = 0.6f)
    val fieldBorder = scheme.outline
    val subtleDivider = scheme.outlineVariant
    val mutedText = scheme.onSurfaceVariant
    val busy = isLoading || isGoogleLoading

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .imePadding()
    ) {
        if (onCancel != null) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 6.dp, top = 6.dp)
                    .testTag("auth_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = accentPrimary
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .widthIn(max = 460.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_turaburane_logo),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(if (!showPasswordForm && primaryAccount != null) 62.dp else 76.dp)
                )

                Spacer(modifier = Modifier.height(28.dp))

                if (!showPasswordForm && primaryAccount != null) {
                    // Instagram returning-account quick-access view
                    UserAvatar(
                        avatarData = primaryAccount.avatarData,
                        username = primaryAccount.username.ifBlank { primaryAccount.displayName },
                        size = 104.dp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = primaryAccount.username.ifBlank {
                            primaryAccount.displayName.ifBlank { "Account" }
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = accentPrimary,
                        maxLines = 1
                    )
                    if (primaryAccount.email.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = primaryAccount.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedText,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    if (initialInfoMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = fieldBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = initialInfoMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    if (bannerError != null) {
                        AuthErrorBanner(message = bannerError.orEmpty())
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Button(
                        onClick = {
                            if (onSelectSavedAccount?.invoke(primaryAccount) == true) return@Button
                            googleSignUpOrSwitchAction()
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentPrimary,
                            contentColor = accentOnPrimary,
                            disabledContainerColor = accentPrimary.copy(alpha = 0.55f),
                            disabledContentColor = accentOnPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isGoogleLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = accentOnPrimary,
                                strokeWidth = 2.4.dp
                            )
                        } else {
                            val name = primaryAccount.username.ifBlank {
                                primaryAccount.displayName.ifBlank { "account" }
                            }
                            Text(
                                text = stringResource(R.string.auth_continue_as, name),
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.auth_log_into_another),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = accentPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = !busy) {
                                bannerError = null
                                identifierError = null
                                passwordError = null
                                showPasswordForm = true
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag("use_another_account_button")
                    )

                    if (savedAccounts.size > 1) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = stringResource(R.string.auth_other_accounts),
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedText,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(savedAccounts.drop(1), key = { it.uid }) { acc ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(fieldBg)
                                        .clickable(enabled = !busy) {
                                            if (onSelectSavedAccount?.invoke(acc) != true) {
                                                googleSignUpOrSwitchAction()
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    UserAvatar(
                                        avatarData = acc.avatarData,
                                        username = acc.username.ifBlank { acc.displayName },
                                        size = 42.dp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = acc.username.ifBlank { acc.displayName.ifBlank { "Account" } },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Instagram Username/Email + Password Sign-In Form
                    if (savedAccounts.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.auth_use_saved_account),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentLink,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !busy) {
                                    bannerError = null
                                    identifierError = null
                                    passwordError = null
                                    showPasswordForm = false
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (initialInfoMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = fieldBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = initialInfoMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    if (bannerError != null) {
                        AuthErrorBanner(message = bannerError.orEmpty())
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    OutlinedTextField(
                        value = identifier,
                        onValueChange = {
                            identifier = it
                            if (identifierError != null) identifierError = null
                            if (bannerError != null) bannerError = null
                        },
                        placeholder = {
                            Text(stringResource(R.string.auth_username_or_email), color = mutedText)
                        },
                        singleLine = true,
                        isError = identifierError != null,
                        supportingText = identifierError?.let { msg ->
                            { Text(msg, color = HeartRed) }
                        },
                        trailingIcon = {
                            if (identifier.isNotEmpty()) {
                                IconButton(onClick = { identifier = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = mutedText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = accentPrimary,
                            unfocusedTextColor = accentPrimary,
                            focusedContainerColor = fieldBg,
                            unfocusedContainerColor = fieldBg,
                            focusedBorderColor = accentPrimary.copy(alpha = 0.65f),
                            unfocusedBorderColor = fieldBorder,
                            errorBorderColor = HeartRed,
                            errorContainerColor = fieldBg,
                            cursorColor = accentPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_identifier_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            if (passwordError != null) passwordError = null
                            if (bannerError != null) bannerError = null
                        },
                        placeholder = {
                            Text("${stringResource(R.string.auth_password)} *", color = mutedText)
                        },
                        singleLine = true,
                        isError = passwordError != null,
                        supportingText = passwordError?.let { msg ->
                            { Text(msg, color = HeartRed) }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff
                                    else Icons.Rounded.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    tint = mutedText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitPasswordLogin() }),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = accentPrimary,
                            unfocusedTextColor = accentPrimary,
                            focusedContainerColor = fieldBg,
                            unfocusedContainerColor = fieldBg,
                            focusedBorderColor = accentPrimary.copy(alpha = 0.65f),
                            unfocusedBorderColor = fieldBorder,
                            errorBorderColor = HeartRed,
                            errorContainerColor = fieldBg,
                            cursorColor = accentPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_password_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = submitPasswordLogin,
                        enabled = !busy,
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentPrimary,
                            contentColor = accentOnPrimary,
                            disabledContainerColor = accentPrimary.copy(alpha = 0.55f),
                            disabledContentColor = accentOnPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_login_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = accentOnPrimary,
                                strokeWidth = 2.4.dp
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.auth_log_in),
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.auth_forgot_password),
                        style = MaterialTheme.typography.labelMedium,
                        color = accentPrimary.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !busy) {
                                resetEmail = if (identifier.contains("@")) identifier.trim() else ""
                                resetFeedback = null
                                resetError = null
                                showResetDialog = true
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("auth_forgot_password_button")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(0.8.dp)
                                .background(subtleDivider)
                        )
                        Text(
                            text = stringResource(R.string.auth_or),
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp,
                            color = mutedText,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(0.8.dp)
                                .background(subtleDivider)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Continue with Google (existing real Credential Manager logic)
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, fieldBorder.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .clickable(enabled = !busy, onClick = googleSignInAction)
                            .testTag("google_sign_in_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (isGoogleLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = Color(0xFF141418),
                                    strokeWidth = 2.4.dp
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_google_logo),
                                    contentDescription = "Google",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.sign_in_google),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF141418),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Dynamic Copyright Footer
            val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Copyright,
                    contentDescription = "Copyright",
                    tint = mutedText.copy(alpha = 0.8f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${stringResource(R.string.app_name)} $currentYear",
                    style = MaterialTheme.typography.labelMedium,
                    color = mutedText.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }

    // Instagram-style centered error modal
    modalError?.let { err ->
        AlertDialog(
            onDismissRequest = { modalError = null },
            containerColor = scheme.surface,
            titleContentColor = scheme.onSurface,
            textContentColor = scheme.onSurfaceVariant,
            title = {
                Text(
                    text = err.title,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    text = err.message,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = if (err.suggestGoogle) {
                {
                    TextButton(onClick = {
                        modalError = null
                        googleSignInAction()
                    }) {
                        Text(stringResource(R.string.sign_in_google), color = accentLink, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else null,
            confirmButton = {
                TextButton(onClick = { modalError = null }) {
                    Text(stringResource(R.string.auth_try_again), color = accentPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Password reset dialog
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = scheme.surface,
            titleContentColor = scheme.onSurface,
            textContentColor = scheme.onSurfaceVariant,
            title = { Text(stringResource(R.string.auth_reset_password), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.auth_reset_password_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedText
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = {
                            resetEmail = it
                            resetError = null
                            resetFeedback = null
                        },
                        placeholder = { Text(stringResource(R.string.auth_email_address), color = mutedText) },
                        singleLine = true,
                        isError = resetError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = accentPrimary,
                            unfocusedTextColor = accentPrimary,
                            focusedBorderColor = accentPrimary,
                            unfocusedBorderColor = fieldBorder,
                            errorBorderColor = HeartRed
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (resetError != null) {
                        Text(resetError.orEmpty(), color = HeartRed, style = MaterialTheme.typography.labelSmall)
                    }
                    if (resetFeedback != null) {
                        Text(resetFeedback.orEmpty(), color = Color(0xFF16A34A), style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.close), color = mutedText)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isResetSending,
                    onClick = {
                        isResetSending = true
                        resetError = null
                        resetFeedback = null
                        sendPasswordReset(
                            emailRaw = resetEmail,
                            scope = scope,
                            onSent = { msg ->
                                isResetSending = false
                                resetFeedback = msg
                            },
                            onError = { msg ->
                                isResetSending = false
                                resetError = msg
                            },
                            targetAuth = targetAuth
                        )
                    }
                ) {
                    Text(
                        text = if (isResetSending) stringResource(R.string.auth_sending) else stringResource(R.string.auth_send_link),
                        color = accentLink,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    Surface(
        color = HeartRed.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HeartRed.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_error_banner")
    ) {
        Text(
            text = message,
            color = HeartRed,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
