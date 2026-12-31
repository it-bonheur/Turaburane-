package com.example.ui.screens

import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Hd
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ModeComment
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.CommentControl
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import java.io.File

@Composable
fun SettingsScreen(
    settings: AppSettings,
    currentProfile: UserProfile,
    allUsers: List<UserProfile>,
    savedCount: Int,
    postsCount: Int,
    savedAccountsCount: Int = 1,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onEditProfile: () -> Unit,
    onOpenManageAccount: () -> Unit = onEditProfile,
    onOpenBadgeSubscription: () -> Unit = {},
    onOpenAccountSwitcher: () -> Unit = {},
    onOpenSaved: () -> Unit,
    onOpenActivity: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    isCheckingUpdate: Boolean = false,
    onCheckForUpdate: () -> Unit = {}
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showCommentDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showCloseFriendsDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val q = searchQuery.trim().lowercase()
    fun matches(vararg terms: String): Boolean =
        q.isEmpty() || terms.any { it.lowercase().contains(q) }

    val otherUsers = remember(allUsers, currentProfile.userId) {
        allUsers.filter { it.userId != currentProfile.userId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            // Instagram Rounded Search Bar
            item(key = "settings_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.settings_search_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("settings_search_input")
                )
            }

            // Your account: ONLY TWO items — Manage account & Switch account
            if (matches("account", "manage", "profile", "password", "security", "verified", "badge", "switch")) {
                item(key = "accounts_center_header") {
                    Text(
                        text = stringResource(R.string.settings_your_account),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
                    )
                }
                item(key = "accounts_center") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .border(
                                0.75.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(18.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenManageAccount() }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("settings_manage_account_row"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    avatarData = currentProfile.avatarData,
                                    username = currentProfile.username,
                                    size = 34.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_manage_account),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_manage_account_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAccountSwitcher() }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("settings_switch_account_row"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SwitchAccount,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_switch_account_short),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (savedAccountsCount > 1) {
                                            stringResource(R.string.settings_saved_count, savedAccountsCount)
                                        } else {
                                            stringResource(R.string.settings_switch_account_sub)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
                    Spacer(modifier = Modifier.height(10.dp))
                }
                item { SettingsSectionBand() }
            }

            // How you use Turaburane (Your activity has Watched history, Liked, Comment, Re-up — no Notifications)
            if (matches("saved", "activity", "history", "likes", "comment", "re-up", "watched")) {
                item { SettingsSectionHeader(stringResource(R.string.settings_section_how_use)) }
                if (matches("saved", "bookmark")) {
                    item {
                        SettingsNavRow(
                            icon = Icons.Outlined.BookmarkBorder,
                            title = stringResource(R.string.settings_saved),
                            trailingText = if (savedCount > 0) "$savedCount" else "",
                            onClick = onOpenSaved
                        )
                    }
                }
                if (matches("activity", "history", "likes", "comment", "re-up", "watched")) {
                    item {
                        SettingsNavRow(
                            icon = Icons.Outlined.History,
                            title = stringResource(R.string.settings_your_activity),
                            trailingText = "",
                            onClick = onOpenActivity,
                            testTag = "settings_your_activity_row"
                        )
                    }
                }
                item { SettingsSectionBand() }
            }

            // Who can see your content
            if (matches("privacy", "security", "screenshot", "close friends", "blocked", "activity status")) {
                item { SettingsSectionHeader(stringResource(R.string.settings_section_who_see)) }
                if (matches("security", "screenshot", "privacy", "screen")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Outlined.Screenshot,
                            title = stringResource(R.string.security_screen_privacy),
                            subtitle = stringResource(R.string.security_screen_privacy_sub),
                            checked = settings.blockScreenshots,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(blockScreenshots = checked) }
                            }
                        )
                    }
                }
                if (matches("close friends", "stories")) {
                    item {
                        SettingsNavRow(
                            icon = Icons.Outlined.StarOutline,
                            title = stringResource(R.string.settings_close_friends),
                            trailingText = if (settings.closeFriendIds.isNotEmpty()) "${settings.closeFriendIds.size}" else "",
                            onClick = { showCloseFriendsDialog = true }
                        )
                    }
                }
                if (matches("blocked", "block")) {
                    item {
                        SettingsNavRow(
                            icon = Icons.Outlined.Block,
                            title = stringResource(R.string.settings_blocked),
                            trailingText = if (settings.blockedUserIds.isNotEmpty()) "${settings.blockedUserIds.size}" else "",
                            onClick = { showBlockedDialog = true }
                        )
                    }
                }
                if (matches("activity status", "online")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Outlined.Visibility,
                            title = stringResource(R.string.settings_activity_status),
                            subtitle = stringResource(R.string.settings_activity_status_sub),
                            checked = settings.showActivityStatus,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(showActivityStatus = checked) }
                            }
                        )
                    }
                }
                item { SettingsSectionBand() }
            }

            // How others can interact with you
            if (matches("messages", "read receipts", "comments", "likes", "counts")) {
                item { SettingsSectionHeader(stringResource(R.string.settings_section_interact)) }
                if (matches("messages", "read receipts", "chat")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Outlined.DoneAll,
                            title = stringResource(R.string.settings_read_receipts),
                            subtitle = stringResource(R.string.settings_read_receipts_sub),
                            checked = settings.readReceipts,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(readReceipts = checked) }
                            }
                        )
                    }
                }
                if (matches("comments", "reply")) {
                    item {
                        SettingsNavRow(
                            icon = Icons.Outlined.ModeComment,
                            title = stringResource(R.string.settings_comments),
                            trailingText = settings.commentControl.localizedLabel(),
                            onClick = { showCommentDialog = true }
                        )
                    }
                }
                if (matches("hide like counts", "likes", "counts")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Outlined.FavoriteBorder,
                            title = stringResource(R.string.settings_hide_likes),
                            subtitle = stringResource(R.string.settings_hide_likes_sub),
                            checked = settings.hideLikeCounts,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(hideLikeCounts = checked) }
                            }
                        )
                    }
                }
                item { SettingsSectionBand() }
            }

            // Your app and media
            if (matches("media", "video", "autoplay", "data saver", "quality", "theme", "dark", "language", "ururimi", "langue", "lugha")) {
                item { SettingsSectionHeader(stringResource(R.string.settings_section_app_media)) }
                if (matches("language", "ururimi", "langue", "lugha", "english", "kinyarwanda", "french", "kiswahili")) {
                    item {
                        SettingsNavRow(
                            icon = Icons.Outlined.Language,
                            title = stringResource(R.string.settings_language),
                            trailingText = settings.language.nativeName,
                            onClick = { showLanguageDialog = true },
                            testTag = "settings_language_row"
                        )
                    }
                }
                if (matches("theme", "dark", "light", "appearance", "system")) {
                    item {
                        SettingsNavRow(
                            icon = Icons.Outlined.DarkMode,
                            title = stringResource(R.string.settings_appearance),
                            trailingText = settings.themeMode.localizedLabel(),
                            onClick = { showThemeDialog = true }
                        )
                    }
                }
                if (matches("autoplay", "video", "reels")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Outlined.PlayCircle,
                            title = stringResource(R.string.settings_autoplay),
                            subtitle = stringResource(R.string.settings_autoplay_sub),
                            checked = settings.autoPlayVideos,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(autoPlayVideos = checked) }
                            }
                        )
                    }
                }
                if (matches("data saver", "cellular")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Outlined.DataSaverOn,
                            title = stringResource(R.string.settings_data_saver),
                            subtitle = stringResource(R.string.settings_data_saver_sub),
                            checked = settings.dataSaver,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(dataSaver = checked) }
                            }
                        )
                    }
                }
                item { SettingsSectionBand() }
            }

            // More info and support
            if (matches("cache", "clear", "about", "storage", "help", "version", "update")) {
                item { SettingsSectionHeader(stringResource(R.string.settings_section_tools)) }
                if (matches("cache", "clear", "video", "storage")) {
                    item {
                        SettingsNavRow(
                            icon = Icons.Outlined.DeleteSweep,
                            title = stringResource(R.string.settings_clear_cache),
                            onClick = {
                                val bytes = clearVideoCache(context)
                                val kb = bytes / 1024L
                                onShowMessage("Cleared ${kb} KB of video cache")
                            }
                        )
                    }
                }
                if (matches("update", "version", "download", "latest")) {
                    item {
                        SettingsNavRow(
                            icon = Icons.Rounded.SystemUpdate,
                            title = stringResource(R.string.update_check_title),
                            trailingText = if (isCheckingUpdate) {
                                stringResource(R.string.update_checking)
                            } else {
                                "v${BuildConfig.VERSION_NAME}"
                            },
                            onClick = {
                                if (!isCheckingUpdate) onCheckForUpdate()
                            },
                            testTag = "settings_check_updates_row"
                        )
                    }
                }
                if (matches("about", "version", "help")) {
                    item {
                        SettingsNavRow(
                            icon = Icons.Outlined.Info,
                            title = stringResource(R.string.settings_about),
                            trailingText = "v${BuildConfig.VERSION_NAME}",
                            onClick = { showAboutDialog = true }
                        )
                    }
                }
                item { SettingsSectionBand() }
            }

            // Login section (Instagram style)
            if (matches("login", "add account", "logout", "sign out")) {
                item { SettingsSectionHeader(stringResource(R.string.settings_section_login)) }
                item {
                    SettingsNavRow(
                        icon = Icons.Outlined.PersonAdd,
                        title = stringResource(R.string.settings_add_account),
                        onClick = onOpenAccountSwitcher
                    )
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSignOut() }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = stringResource(R.string.sign_out),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = stringResource(R.string.settings_log_out_user, currentProfile.username),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text(stringResource(R.string.settings_language)) },
            text = {
                Column {
                    AppLanguage.entries.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings { it.copy(language = lang) }
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 10.dp)
                                .testTag("lang_option_${lang.code}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.language == lang,
                                onClick = {
                                    onUpdateSettings { it.copy(language = lang) }
                                    showLanguageDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(lang.nativeName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                if (lang.nativeName != lang.englishName) {
                                    Text(
                                        lang.englishName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text(stringResource(R.string.done)) }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text(stringResource(R.string.settings_appearance)) },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings { it.copy(themeMode = mode) }
                                    showThemeDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.themeMode == mode,
                                onClick = {
                                    onUpdateSettings { it.copy(themeMode = mode) }
                                    showThemeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(mode.localizedLabel(), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text(stringResource(R.string.done)) }
            }
        )
    }

    if (showCommentDialog) {
        AlertDialog(
            onDismissRequest = { showCommentDialog = false },
            title = { Text(stringResource(R.string.settings_who_can_comment)) },
            text = {
                Column {
                    CommentControl.entries.forEach { control ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings { it.copy(commentControl = control) }
                                    showCommentDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.commentControl == control,
                                onClick = {
                                    onUpdateSettings { it.copy(commentControl = control) }
                                    showCommentDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(control.localizedLabel(), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCommentDialog = false }) { Text(stringResource(R.string.done)) }
            }
        )
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text(stringResource(R.string.settings_notif_prefs)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DialogSwitchRow(stringResource(R.string.notif_likes), settings.notifyLikes) { v ->
                        onUpdateSettings { it.copy(notifyLikes = v) }
                    }
                    DialogSwitchRow(stringResource(R.string.notif_comments), settings.notifyComments) { v ->
                        onUpdateSettings { it.copy(notifyComments = v) }
                    }
                    DialogSwitchRow(stringResource(R.string.notif_new_followers), settings.notifyFollowers) { v ->
                        onUpdateSettings { it.copy(notifyFollowers = v) }
                    }
                    DialogSwitchRow(stringResource(R.string.notif_direct_messages), settings.notifyMessages) { v ->
                        onUpdateSettings { it.copy(notifyMessages = v) }
                    }
                    DialogSwitchRow(stringResource(R.string.notif_stories_replies), settings.notifyStories) { v ->
                        onUpdateSettings { it.copy(notifyStories = v) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) { Text(stringResource(R.string.done)) }
            }
        )
    }

    if (showCloseFriendsDialog) {
        UserSelectionDialog(
            title = "Close Friends",
            users = otherUsers,
            selectedIds = settings.closeFriendIds,
            emptyText = "Other members who join Turaburane will appear here.",
            onToggle = { uid ->
                onUpdateSettings {
                    val next = if (it.closeFriendIds.contains(uid)) it.closeFriendIds - uid
                    else it.closeFriendIds + uid
                    it.copy(closeFriendIds = next)
                }
            },
            onDismiss = { showCloseFriendsDialog = false }
        )
    }

    if (showBlockedDialog) {
        UserSelectionDialog(
            title = "Blocked accounts",
            users = otherUsers,
            selectedIds = settings.blockedUserIds,
            emptyText = "No accounts available to manage.",
            onToggle = { uid ->
                onUpdateSettings {
                    val next = if (it.blockedUserIds.contains(uid)) it.blockedUserIds - uid
                    else it.blockedUserIds + uid
                    it.copy(blockedUserIds = next)
                }
            },
            onDismiss = { showBlockedDialog = false }
        )
    }

    if (showSecurityDialog) {
        val deviceLabel = remember {
            val mfg = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
            val model = Build.MODEL
            val name = if (model.startsWith(mfg, ignoreCase = true)) model else "$mfg $model"
            "$name · Android ${Build.VERSION.RELEASE}"
        }
        AlertDialog(
            onDismissRequest = { showSecurityDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.security_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings { it.copy(blockScreenshots = !it.blockScreenshots) }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Screenshot,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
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
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(blockScreenshots = checked) }
                                },
                                modifier = Modifier.testTag("security_block_screenshots_switch")
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.security_where_logged_in),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Smartphone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = deviceLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.security_active_now, currentProfile.username),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.security_protections_header),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SecurityProtectionRow(
                        title = stringResource(R.string.security_https_title),
                        subtitle = stringResource(R.string.security_https_sub)
                    )
                    SecurityProtectionRow(
                        title = stringResource(R.string.security_backup_title),
                        subtitle = stringResource(R.string.security_backup_sub)
                    )
                    SecurityProtectionRow(
                        title = stringResource(R.string.security_salted_password_title),
                        subtitle = stringResource(R.string.security_salted_password_sub)
                    )
                    SecurityProtectionRow(
                        title = stringResource(R.string.security_media_title),
                        subtitle = stringResource(R.string.security_media_sub)
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    TextButton(
                        onClick = {
                            showSecurityDialog = false
                            onEditProfile()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.security_account_details))
                    }
                    TextButton(
                        onClick = {
                            showSecurityDialog = false
                            onSignOut()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.security_sign_out_device),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSecurityDialog = false }) {
                    Text(stringResource(R.string.done))
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Turaburane") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Version ${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Turaburane is a real-time social photo, video, reel, story, notes & direct messaging app powered by live cloud sync.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Use the floating navigation bar at the bottom to jump quickly between Home, Explore, Create, Reels, and your Profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Close") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAboutDialog = false
                        onCheckForUpdate()
                    }
                ) {
                    Text(stringResource(R.string.update_check_title))
                }
            }
        )
    }
}

@Composable
private fun SecurityProtectionRow(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = Color(0xFF1E9E5A),
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsSectionBand() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    )
}

@Composable
private fun AccountsCenterMiniRow(
    icon: ImageVector,
    title: String,
    trailingText: String = "",
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (trailingText.isNotBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp)
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ThemeMode.localizedLabel(): String = when (this) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
}

@Composable
private fun CommentControl.localizedLabel(): String = when (this) {
    CommentControl.EVERYONE -> stringResource(R.string.comment_everyone)
    CommentControl.FOLLOWING -> stringResource(R.string.comment_following)
    CommentControl.OFF -> stringResource(R.string.comment_off)
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    trailingText: String = "",
    testTag: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (testTag != null) it.testTag(testTag) else it }
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        if (trailingText.isNotBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp)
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
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DialogSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun UserSelectionDialog(
    title: String,
    users: List<UserProfile>,
    selectedIds: Set<String>,
    emptyText: String,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (users.isEmpty()) {
                Text(
                    emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    users.take(15).forEach { user ->
                        val checked = selectedIds.contains(user.userId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(user.userId) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(avatarData = user.avatarData, username = user.username, size = 34.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(user.username, modifier = Modifier.weight(1f))
                            Checkbox(checked = checked, onCheckedChange = { onToggle(user.userId) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

private fun clearVideoCache(context: Context): Long {
    val dir = File(context.cacheDir, "turaburane_videos")
    if (!dir.exists()) return 0L
    var freed = 0L
    dir.listFiles()?.forEach { file ->
        freed += file.length()
        file.delete()
    }
    return freed
}
