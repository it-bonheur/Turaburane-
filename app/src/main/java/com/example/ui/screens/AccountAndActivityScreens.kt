package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.currentUserHasPassword
import com.example.data.ActiveSession
import com.example.data.AppSettings
import com.example.data.LikedPostEntry
import com.example.data.MediaUtils
import com.example.data.Post
import com.example.data.UserCommentEntry
import com.example.data.UserProfile
import com.example.data.WatchedHistoryItem
import com.example.auth.setOrUpdateAccountPassword
import com.example.ui.components.TuraburaneEmptyState
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.HeartRed
import com.example.ui.theme.VerifiedBlue

@Composable
fun ManageAccountScreen(
    currentProfile: UserProfile,
    onBack: () -> Unit,
    onOpenPersonalDetails: () -> Unit,
    onOpenPasswordAndSecurity: () -> Unit,
    onOpenVerificationBadge: () -> Unit,
    onDeleteAccount: ((onResult: (Boolean, String?) -> Unit) -> Unit)? = null
) {
    BackHandler { onBack() }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        OverlayTopBar(
            title = stringResource(R.string.settings_manage_account),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        avatarData = currentProfile.avatarData,
                        username = currentProfile.username,
                        size = 54.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = currentProfile.displayName.ifBlank { currentProfile.username },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (currentProfile.isVerified) {
                                Spacer(modifier = Modifier.width(4.dp))
                                VerifiedBadge(size = 16.dp)
                            }
                        }
                        Text(
                            text = "@${currentProfile.username}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ManageAccountMenuRow(
                        icon = Icons.Outlined.AccountCircle,
                        title = stringResource(R.string.settings_personal_details),
                        subtitle = "Profile photo, name, username, bio, and website",
                        testTag = "manage_account_personal_details",
                        onClick = onOpenPersonalDetails
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                        thickness = 0.5.dp
                    )
                    ManageAccountMenuRow(
                        icon = Icons.Outlined.Shield,
                        title = stringResource(R.string.settings_password_security),
                        subtitle = "Password and where you're logged in",
                        testTag = "manage_account_password_security",
                        onClick = onOpenPasswordAndSecurity
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                        thickness = 0.5.dp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenVerificationBadge)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("manage_account_verification_badge"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VerifiedBadge(size = 24.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.badge_sub_title),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (currentProfile.isVerified) stringResource(R.string.badge_sub_active_tag)
                                else "Claim your verified badge",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (currentProfile.isVerified) VerifiedBlue
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (onDeleteAccount != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = HeartRed.copy(alpha = 0.06f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, HeartRed.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isDeleting) {
                                deleteError = null
                                showDeleteConfirm = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("manage_account_delete_account"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteForever,
                            contentDescription = null,
                            tint = HeartRed,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.delete_account_title),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = HeartRed
                            )
                            Text(
                                text = stringResource(R.string.delete_account_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isDeleting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = HeartRed,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = HeartRed
                            )
                        }
                    }
                }
            }

            deleteError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = HeartRed,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }

    if (showDeleteConfirm && onDeleteAccount != null) {
        AlertDialog(
            onDismissRequest = { if (!isDeleting) showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_account_confirm_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = if (isDeleting) stringResource(R.string.delete_account_deleting)
                    else stringResource(R.string.delete_account_confirm_body)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        isDeleting = true
                        deleteError = null
                        onDeleteAccount { success, errorMsg ->
                            isDeleting = false
                            if (success) {
                                showDeleteConfirm = false
                            } else {
                                showDeleteConfirm = false
                                deleteError = errorMsg
                            }
                        }
                    },
                    enabled = !isDeleting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HeartRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(stringResource(R.string.delete_account_confirm_button), fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    enabled = !isDeleting
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ManageAccountMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun PasswordAndSecurityScreen(
    currentProfile: UserProfile,
    settings: AppSettings,
    sessions: List<ActiveSession>,
    currentSessionId: String,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onRemoveSession: (String) -> Unit,
    onSignOutCurrentDevice: () -> Unit
) {
    BackHandler { onBack() }
    val scope = rememberCoroutineScope()

    var hasPasswordLinked by remember { mutableStateOf(currentUserHasPassword()) }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showCurrentPwd by remember { mutableStateOf(false) }
    var showNewPwd by remember { mutableStateOf(false) }
    var showConfirmPwd by remember { mutableStateOf(false) }
    var isUpdatingPassword by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var passwordSuccess by remember { mutableStateOf<String?>(null) }

    val deviceLabel = remember {
        val mfg = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = Build.MODEL
        if (model.startsWith(mfg, ignoreCase = true)) model else "$mfg $model"
    }
    val otherSessions = remember(sessions, currentSessionId) {
        sessions.filter { it.sessionId != currentSessionId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        OverlayTopBar(
            title = stringResource(R.string.security_title),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Password section
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (hasPasswordLinked) stringResource(R.string.profile_change_password)
                            else stringResource(R.string.profile_set_password),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (hasPasswordLinked) stringResource(R.string.profile_password_linked_hint)
                        else stringResource(R.string.profile_password_set_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (hasPasswordLinked) {
                        OutlinedTextField(
                            value = currentPassword,
                            onValueChange = {
                                currentPassword = it
                                passwordError = null
                                passwordSuccess = null
                            },
                            label = { Text(stringResource(R.string.profile_current_password)) },
                            singleLine = true,
                            visualTransformation = if (showCurrentPwd) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showCurrentPwd = !showCurrentPwd }) {
                                    Icon(
                                        imageVector = if (showCurrentPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showCurrentPwd) "Hide password" else "Show password"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("security_current_password")
                        )
                    }

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            passwordError = null
                            passwordSuccess = null
                        },
                        label = { Text(stringResource(R.string.profile_new_password)) },
                        singleLine = true,
                        visualTransformation = if (showNewPwd) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showNewPwd = !showNewPwd }) {
                                Icon(
                                    imageVector = if (showNewPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showNewPwd) "Hide password" else "Show password"
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_new_password")
                    )

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            passwordError = null
                            passwordSuccess = null
                        },
                        label = { Text(stringResource(R.string.profile_confirm_password)) },
                        singleLine = true,
                        visualTransformation = if (showConfirmPwd) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showConfirmPwd = !showConfirmPwd }) {
                                Icon(
                                    imageVector = if (showConfirmPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showConfirmPwd) "Hide password" else "Show password"
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_confirm_password")
                    )

                    passwordError?.let {
                        Text(text = it, style = MaterialTheme.typography.bodySmall, color = HeartRed)
                    }
                    passwordSuccess?.let {
                        Text(text = it, style = MaterialTheme.typography.bodySmall, color = Color(0xFF16A34A))
                    }

                    val pwdSavedMsg = stringResource(R.string.profile_password_saved)
                    val pwdUpdatedMsg = stringResource(R.string.profile_password_updated)
                    val pwdMinMsg = stringResource(R.string.profile_password_min_length)
                    val pwdMismatchMsg = stringResource(R.string.profile_password_mismatch)
                    val pwdCurReqMsg = stringResource(R.string.profile_password_current_required)

                    Button(
                        onClick = {
                            passwordError = null
                            passwordSuccess = null
                            when {
                                hasPasswordLinked && currentPassword.isBlank() -> passwordError = pwdCurReqMsg
                                newPassword.length < 6 -> passwordError = pwdMinMsg
                                newPassword != confirmPassword -> passwordError = pwdMismatchMsg
                                else -> {
                                    isUpdatingPassword = true
                                    setOrUpdateAccountPassword(
                                        currentPassword = currentPassword,
                                        newPassword = newPassword,
                                        confirmPassword = confirmPassword,
                                        scope = scope,
                                        onSuccess = { wasLinked ->
                                            isUpdatingPassword = false
                                            hasPasswordLinked = true
                                            currentPassword = ""
                                            newPassword = ""
                                            confirmPassword = ""
                                            passwordSuccess = if (wasLinked) pwdSavedMsg else pwdUpdatedMsg
                                        },
                                        onError = { msg ->
                                            isUpdatingPassword = false
                                            passwordError = msg
                                        }
                                    )
                                }
                            }
                        },
                        enabled = !isUpdatingPassword,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_save_password_button")
                    ) {
                        if (isUpdatingPassword) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.background,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (hasPasswordLinked) stringResource(R.string.profile_update_password)
                                else stringResource(R.string.profile_set_password),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Private account switch (lives exclusively in Password & security)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    .testTag("security_private_account_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateSettings { it.copy(privateAccount = !it.privateAccount) } }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_private_account),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.settings_private_account_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.privateAccount,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(privateAccount = checked) } }
                    )
                }
            }

            // Screen privacy switch
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateSettings { it.copy(blockScreenshots = !it.blockScreenshots) } }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Screenshot,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.security_screen_privacy),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.security_screen_privacy_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.blockScreenshots,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(blockScreenshots = checked) } }
                    )
                }
            }

            // Where you're logged in
            Text(
                text = stringResource(R.string.security_where_logged_in),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Smartphone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$deviceLabel · Android ${Build.VERSION.RELEASE}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${stringResource(R.string.security_this_device)} · ${stringResource(R.string.security_active_now, currentProfile.username)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF16A34A)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOutCurrentDevice,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("security_sign_out_this_device")
                    ) {
                        Text(
                            text = stringResource(R.string.security_sign_out_device),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.security_other_devices),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )

            if (otherSessions.isEmpty()) {
                Text(
                    text = stringResource(R.string.security_no_other_devices),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                otherSessions.forEach { session ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Smartphone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.deviceName.ifBlank { "Device" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = session.osVersion.ifBlank { "Turaburane session" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { onRemoveSession(session.sessionId) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.security_remove_session),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun YourActivityScreen(
    allPosts: List<Post>,
    watchedHistory: List<WatchedHistoryItem>,
    likedEntries: List<LikedPostEntry>,
    commentEntries: List<UserCommentEntry>,
    reupPostIds: Set<String>,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onPostClick: (String) -> Unit
) {
    BackHandler { onBack() }
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    val postById = remember(allPosts) { allPosts.associateBy { it.id } }

    val watchedPosts = remember(watchedHistory, postById) {
        watchedHistory
            .mapNotNull { entry -> postById[entry.postId] }
            .filter { it.mediaType == "reel" || it.mediaType == "video" }
    }
    val likedPosts = remember(likedEntries, postById) {
        likedEntries.mapNotNull { entry -> postById[entry.postId] }
    }
    val reuppedPosts = remember(allPosts, reupPostIds) {
        allPosts.filter { reupPostIds.contains(it.id) }
    }

    val tabs = listOf(
        stringResource(R.string.activity_watched_history),
        stringResource(R.string.activity_liked),
        stringResource(R.string.activity_comment),
        stringResource(R.string.activity_reup)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        OverlayTopBar(
            title = stringResource(R.string.settings_your_activity),
            onBack = onBack
        )
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    height = 2.dp,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    modifier = Modifier.testTag("activity_tab_$idx"),
                    text = {
                        Text(
                            text = label,
                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

        when (selectedTab) {
            0 -> ActivityMediaGrid(
                posts = watchedPosts,
                emptyIcon = Icons.Outlined.History,
                emptyTitle = stringResource(R.string.activity_watched_history),
                emptyBody = stringResource(R.string.activity_empty_watched),
                showPlayBadge = true,
                onPostClick = onPostClick
            )
            1 -> ActivityMediaGrid(
                posts = likedPosts,
                emptyIcon = Icons.Outlined.FavoriteBorder,
                emptyTitle = stringResource(R.string.activity_liked),
                emptyBody = stringResource(R.string.activity_empty_liked),
                onPostClick = onPostClick
            )
            2 -> {
                if (commentEntries.isEmpty()) {
                    TuraburaneEmptyState(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = stringResource(R.string.activity_comment),
                        body = stringResource(R.string.activity_empty_comments)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(commentEntries, key = { it.commentId.ifBlank { it.id } }) { item ->
                            val post = postById[item.postId]
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { if (item.postId.isNotBlank()) onPostClick(item.postId) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (post != null && post.mediaData.isNotBlank()) {
                                        TuraburaneImage(
                                            mediaData = post.mediaData,
                                            contentDescription = post.caption,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (post != null) {
                                            Text(
                                                text = "On @${post.authorUsername}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> ActivityMediaGrid(
                posts = reuppedPosts,
                emptyIcon = Icons.Rounded.Repeat,
                emptyTitle = stringResource(R.string.activity_reup),
                emptyBody = stringResource(R.string.activity_empty_reups),
                onPostClick = onPostClick
            )
        }
    }
}

@Composable
private fun ActivityMediaGrid(
    posts: List<Post>,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptyBody: String,
    showPlayBadge: Boolean = false,
    onPostClick: (String) -> Unit
) {
    if (posts.isEmpty()) {
        TuraburaneEmptyState(
            icon = emptyIcon,
            title = emptyTitle,
            body = emptyBody
        )
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(1.5.dp),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp),
            verticalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            items(posts, key = { it.id }) { post ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.8f)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onPostClick(post.id) }
                ) {
                    TuraburaneImage(
                        mediaData = post.mediaData,
                        contentDescription = post.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (showPlayBadge || post.mediaType == "reel" || post.mediaType == "video") {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Video",
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
