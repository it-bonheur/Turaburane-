package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.ChatAttachmentPayload
import com.example.data.ChatAttachmentResult
import com.example.data.ChatFileUtils
import com.example.data.MediaUtils
import com.example.data.MurabureGroup
import com.example.data.MurabureMessage
import com.example.data.MurabureUtils
import com.example.data.UiState
import com.example.ui.components.TuraburaneEmptyState
import com.example.ui.components.TuraburaneImage
import com.example.ui.theme.HeartRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Murabure Hub — anonymous group chats gated by referral code & optional password.
 */
@Composable
fun MurabureHubScreen(
    currentUserId: String,
    groupsState: UiState<List<MurabureGroup>>,
    onBack: () -> Unit,
    onOpenGroup: (String) -> Unit,
    onCreateGroup: (name: String, desc: String, password: String, code: String, alias: String, onCreated: (MurabureGroup) -> Unit) -> Unit,
    onJoinGroup: (code: String, password: String, alias: String, onJoined: (String) -> Unit, onError: (String) -> Unit) -> Unit,
    onShowToast: (String) -> Unit
) {
    BackHandler { onBack() }

    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    var showCreateSheet by remember { mutableStateOf(false) }
    var showJoinSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .testTag("murabure_hub_screen")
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
            Icon(
                painter = painterResource(id = R.drawable.ic_murabure_nav),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Murabure",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Anonymous groups",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

        // Create / Join CTA row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { showCreateSheet = true },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("murabure_create_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Create", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { showJoinSheet = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("murabure_join_button")
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Join code", fontWeight = FontWeight.Bold)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (groups.isEmpty()) {
                item(key = "murabure_empty") {
                    TuraburaneEmptyState(
                        icon = Icons.Rounded.Group,
                        title = "No anonymous groups yet",
                        body = "Create a private Murabure group with a referral code and optional password, or join one using a code."
                    )
                }
            } else {
                items(groups, key = { it.id }) { group ->
                    val alias = group.myAlias(currentUserId)
                    val color = Color(group.myColor(currentUserId))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenGroup(group.id) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("murabure_group_row_${group.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(color.copy(alpha = 0.16f))
                                .border(1.5.dp, color.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_murabure_nav),
                                contentDescription = group.groupName,
                                tint = color,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = group.groupName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (group.passwordProtected) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Password protected",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${group.lastMessageAlias.ifBlank { "Anon" }}: ${group.lastMessageText.ifBlank { "No messages yet" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "You're $alias · ${group.memberIds.size} members · ${group.referralCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = MediaUtils.formatRelativeTime(group.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateMurabureSheet(
            onCreate = { name, desc, password, code, alias ->
                onCreateGroup(name, desc, password, code, alias) { created ->
                    showCreateSheet = false
                    onShowToast("Murabure group created")
                    onOpenGroup(created.id)
                }
            },
            onDismiss = { showCreateSheet = false }
        )
    }

    if (showJoinSheet) {
        JoinMurabureSheet(
            onJoin = { code, password, alias, onError ->
                onJoinGroup(
                    code,
                    password,
                    alias,
                    { gid ->
                        showJoinSheet = false
                        onShowToast("Joined anonymous group")
                        onOpenGroup(gid)
                    },
                    onError
                )
            },
            onDismiss = { showJoinSheet = false }
        )
    }
}

/**
 * Instagram-style Reminder modal shown whenever a user sets or updates a Murabure password.
 */
@Composable
fun MuraburePasswordReminderDialog(
    groupName: String,
    referralCode: String,
    password: String,
    onConfirmSaved: () -> Unit,
    onEditAgain: () -> Unit
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onEditAgain) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("murabure_password_reminder_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0095F6).copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color(0xFF0095F6),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Reminder: Save your password",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Anyone joining \"$groupName\" needs both the referral code and this password. Keep it safe — we store it encrypted and cannot recover it for you.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Referral code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(referralCode, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Password", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(password, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val cb = context.getSystemService(ClipboardManager::class.java)
                                cb?.setPrimaryClip(
                                    ClipData.newPlainText(
                                        "Murabure invite",
                                        "Join \"$groupName\" on Murabure\nCode: $referralCode\nPassword: $password"
                                    )
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy details",
                            tint = Color(0xFF0095F6),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Copy code & password",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0095F6)
                        )
                    }
                }

                // Instagram stacked hairline-divider buttons
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clickable(onClick = onConfirmSaved)
                        .testTag("murabure_reminder_confirm_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "I've saved it",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0095F6)
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clickable(onClick = onEditAgain)
                        .testTag("murabure_reminder_back_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Go back",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateMurabureSheet(
    onCreate: (name: String, desc: String, password: String, code: String, alias: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var code by remember { mutableStateOf(MurabureUtils.generateReferralCode()) }
    var password by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var alias by remember { mutableStateOf(MurabureUtils.randomAlias()) }
    var showPasswordReminder by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Create Murabure group",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                label = { Text("Group name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("murabure_create_name_input")
            )
            OutlinedTextField(
                value = desc,
                onValueChange = { if (it.length <= 200) desc = it },
                label = { Text("Description (optional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = alias,
                onValueChange = { if (it.length <= 40) alias = it },
                label = { Text("Your anonymous name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    IconButton(onClick = { alias = MurabureUtils.randomAlias() }) {
                        Icon(Icons.Rounded.Casino, contentDescription = "Random alias")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = code,
                onValueChange = { code = MurabureUtils.normalizeReferralCode(it) },
                label = { Text("Referral code") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    IconButton(onClick = { code = MurabureUtils.generateReferralCode() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate code")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("murabure_create_code_input")
            )
            OutlinedTextField(
                value = password,
                onValueChange = { if (it.length <= 64) password = it },
                label = { Text("Password (optional)") },
                singleLine = true,
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPass = !showPass }) {
                        Icon(
                            if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle password"
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("murabure_create_password_input")
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    if (password.trim().isNotEmpty()) {
                        showPasswordReminder = true
                    } else {
                        onCreate(name, desc, "", code, alias)
                    }
                },
                enabled = name.trim().isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("murabure_create_submit_button")
            ) {
                Text("Create anonymous group", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showPasswordReminder) {
        MuraburePasswordReminderDialog(
            groupName = name.trim().ifBlank { "Murabure group" },
            referralCode = code.ifBlank { "AUTO" },
            password = password.trim(),
            onConfirmSaved = {
                showPasswordReminder = false
                onCreate(name, desc, password.trim(), code, alias)
            },
            onEditAgain = { showPasswordReminder = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JoinMurabureSheet(
    onJoin: (code: String, password: String, alias: String, onError: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var alias by remember { mutableStateOf(MurabureUtils.randomAlias()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Join Murabure",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
            OutlinedTextField(
                value = code,
                onValueChange = {
                    code = MurabureUtils.normalizeReferralCode(it)
                    errorMsg = null
                },
                label = { Text("Referral code (e.g. MRB-7K4Q9X)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("murabure_join_code_input")
            )
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMsg = null
                },
                label = { Text("Password (if required)") },
                singleLine = true,
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPass = !showPass }) {
                        Icon(
                            if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle password"
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("murabure_join_password_input")
            )
            OutlinedTextField(
                value = alias,
                onValueChange = { if (it.length <= 40) alias = it },
                label = { Text("Your anonymous name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    IconButton(onClick = { alias = MurabureUtils.randomAlias() }) {
                        Icon(Icons.Rounded.Casino, contentDescription = "Random alias")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (!errorMsg.isNullOrBlank()) {
                Text(
                    text = errorMsg.orEmpty(),
                    color = HeartRed,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    onJoin(code, password, alias) { err -> errorMsg = err }
                },
                enabled = code.length >= 4,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("murabure_join_submit_button")
            ) {
                Text("Join anonymously", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Anonymous Murabure Group Chat thread — identical UI & UX to Instagram Group Chat,
 * displaying ONLY anonymous aliases and colored avatar badges (zero real identities).
 */
@Composable
fun MurabureChatScreen(
    currentUserId: String,
    group: MurabureGroup,
    messagesState: UiState<List<MurabureMessage>>,
    onBack: () -> Unit,
    onSendMessage: (alias: String, color: Long, text: String, attachment: ChatAttachmentPayload?) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onUpdateSettings: (name: String, desc: String, newPassword: String?, clearPassword: Boolean, regenerateCode: Boolean) -> Unit,
    onUpdateAlias: (String) -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) {
        context.getSharedPreferences("turaburane_chat_themes", Context.MODE_PRIVATE)
    }

    val themeKey = "murabure_${group.id}"
    var themeColors by remember(themeKey) {
        val saved = prefs.getString("theme_$themeKey", "MONOCHROME") ?: "MONOCHROME"
        mutableStateOf(saved)
    }
    var bgPath by remember(themeKey) {
        mutableStateOf(prefs.getString("bg_$themeKey", null))
    }
    val bubbleBrush = remember(themeColors) {
        Brush.linearGradient(chatThemeGradientByName(themeColors))
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val myAlias = group.myAlias(currentUserId)
    val myColor = group.myColor(currentUserId)
    val isCreator = group.creatorId == currentUserId

    var draft by remember { mutableStateOf("") }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var pendingAttachment by remember { mutableStateOf<ChatAttachmentPayload?>(null) }
    var isPreparingAttachment by remember { mutableStateOf(false) }

    val voiceRecorder = remember(context) { VoiceNoteRecorderController(context) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var voiceElapsedMs by remember { mutableStateOf(0L) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size)
    }
    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            val started = System.currentTimeMillis()
            while (isRecordingVoice) {
                voiceElapsedMs = (System.currentTimeMillis() - started).coerceAtLeast(0L)
                delay(150L)
            }
        } else voiceElapsedMs = 0L
    }
    DisposableEffect(group.id) {
        onDispose { voiceRecorder.cancel() }
    }
    BackHandler { onBack() }

    val fileTooLargeMsg = stringResource(R.string.chat_file_too_large)
    val fileReadErrMsg = stringResource(R.string.chat_file_error)
    val voicePermErrMsg = stringResource(R.string.chat_voice_permission_required)
    val voiceTooShortMsg = stringResource(R.string.chat_voice_too_short)
    val voiceFailMsg = stringResource(R.string.chat_voice_failed)

    val stagePickedUri: (android.net.Uri?, String?) -> Unit = { uri, forcedType ->
        if (uri != null) {
            isPreparingAttachment = true
            scope.launch {
                when (val res = ChatFileUtils.prepareAttachment(context, uri, forcedType)) {
                    is ChatAttachmentResult.Ready -> pendingAttachment = res.payload
                    is ChatAttachmentResult.TooLarge -> onShowToast(fileTooLargeMsg)
                    is ChatAttachmentResult.Unreadable -> onShowToast(fileReadErrMsg)
                }
                isPreparingAttachment = false
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { stagePickedUri(it, ChatFileUtils.TYPE_IMAGE) }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { stagePickedUri(it, ChatFileUtils.TYPE_VIDEO) }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { stagePickedUri(it, null) }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { stagePickedUri(it, ChatFileUtils.TYPE_AUDIO) }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = MurabureUtils.saveChatBackground(context, themeKey, uri)
                if (saved != null) {
                    bgPath = saved
                    prefs.edit().putString("bg_$themeKey", saved).apply()
                    onShowToast("Background updated")
                }
            }
        }
    }
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (voiceRecorder.start()) isRecordingVoice = true else onShowToast(voiceFailMsg)
        } else onShowToast(voicePermErrMsg)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .testTag("murabure_chat_screen")
    ) {
        // Top Bar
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
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { showInfoSheet = true },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(myColor).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_murabure_nav),
                        contentDescription = null,
                        tint = Color(myColor),
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = group.groupName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (group.passwordProtected) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        text = "${group.memberIds.size} anonymous · You're $myAlias",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = { showThemeSheet = true }, modifier = Modifier.testTag("murabure_theme_button")) {
                Icon(Icons.Rounded.Palette, contentDescription = stringResource(R.string.chat_theme_title))
            }
            IconButton(onClick = { showInfoSheet = true }, modifier = Modifier.testTag("murabure_info_button")) {
                Icon(Icons.Rounded.Info, contentDescription = "Group info")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

        // Messages area with optional wallpaper background
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!bgPath.isNullOrBlank()) {
                TuraburaneImage(
                    mediaData = "file://$bgPath",
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.28f))
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item(key = "murabure_intro") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_murabure_nav),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(group.groupName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (group.description.isNotBlank()) {
                            Text(
                                group.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "Code: ${group.referralCode}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                itemsIndexed(messages, key = { _, m -> m.id }) { idx, msg ->
                    val isMine = msg.senderId == currentUserId
                    val prevMsg = messages.getOrNull(idx - 1)
                    val showDateStamp = idx == 0 || !ChatFileUtils.isSameCalendarDay(prevMsg?.createdAt, msg.createdAt)
                    val prevSame = prevMsg?.senderId == msg.senderId && !showDateStamp
                    val badgeColor = Color(msg.senderColor)
                    val asChatMsg = remember(msg) { msg.toChatMessage() }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                    ) {
                        if (showDateStamp) {
                            val label = ChatFileUtils.formatChatDateStamp(msg.createdAt)
                            if (label.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (!isMine && !prevSame) {
                            Text(
                                text = msg.senderAlias.ifBlank { "Anonymous" },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeColor,
                                modifier = Modifier.padding(start = 36.dp, top = 6.dp, bottom = 2.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (!isMine) {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = msg.senderAlias.firstOrNull()?.uppercase() ?: "?",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 278.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .then(
                                        if (isMine) Modifier.background(bubbleBrush)
                                        else Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                    .padding(
                                        horizontal = if (msg.hasAttachment()) 8.dp else 14.dp,
                                        vertical = if (msg.hasAttachment()) 8.dp else 10.dp
                                    )
                            ) {
                                Column {
                                    if (msg.hasAttachment()) {
                                        ChatAttachmentBubbleContent(
                                            message = asChatMsg,
                                            isMine = isMine,
                                            onShowToast = onShowToast
                                        )
                                        if (msg.text.isNotBlank()) Spacer(modifier = Modifier.height(6.dp))
                                    }
                                    if (msg.text.isNotBlank()) {
                                        Text(
                                            text = msg.text,
                                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        PendingAttachmentComposerStrip(
            pending = pendingAttachment,
            isPreparing = isPreparingAttachment,
            onRemove = { pendingAttachment = null }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
        if (isRecordingVoice) {
            InstagramVoiceRecordingBar(
                elapsedMs = voiceElapsedMs,
                bubbleBrush = bubbleBrush,
                onCancel = {
                    isRecordingVoice = false
                    voiceRecorder.cancel()
                },
                onSend = {
                    isRecordingVoice = false
                    val rec = voiceRecorder.stop()
                    if (rec == null) onShowToast(voiceTooShortMsg)
                    else {
                        isPreparingAttachment = true
                        scope.launch {
                            when (val res = ChatFileUtils.prepareAudioFile(context, rec.file, rec.durationMs)) {
                                is ChatAttachmentResult.Ready -> onSendMessage(myAlias, myColor, "", res.payload)
                                is ChatAttachmentResult.TooLarge -> onShowToast(fileTooLargeMsg)
                                is ChatAttachmentResult.Unreadable -> onShowToast(voiceFailMsg)
                            }
                            isPreparingAttachment = false
                        }
                    }
                }
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 1000) draft = it },
                    placeholder = { Text("Message as $myAlias...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showAttachmentSheet = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.chat_attach_file))
                }
                val canSend = draft.trim().isNotEmpty() || pendingAttachment != null
                if (!canSend) {
                    IconButton(onClick = {
                        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) {
                            if (voiceRecorder.start()) isRecordingVoice = true else onShowToast(voiceFailMsg)
                        } else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }) {
                        Icon(Icons.Outlined.Mic, contentDescription = stringResource(R.string.chat_voice_record))
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(bubbleBrush)
                            .clickable {
                                val textToSend = draft.trim()
                                val att = pendingAttachment
                                onSendMessage(myAlias, myColor, textToSend, att)
                                draft = ""
                                pendingAttachment = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }

    if (showAttachmentSheet) {
        ChatAttachmentSheet(
            onPickPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onPickVideo = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
            onPickDocument = { docPicker.launch(arrayOf("*/*")) },
            onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
            onDismiss = { showAttachmentSheet = false }
        )
    }

    if (showThemeSheet) {
        ChatThemeAndBackgroundSheet(
            selectedPresetName = themeColors,
            hasBackgroundImage = !bgPath.isNullOrBlank(),
            onSelectPreset = { name ->
                themeColors = name
                prefs.edit().putString("theme_$themeKey", name).apply()
            },
            onPickBackgroundImage = {
                bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemoveBackgroundImage = {
                MurabureUtils.removeChatBackground(bgPath)
                bgPath = null
                prefs.edit().remove("bg_$themeKey").apply()
                onShowToast("Background removed")
            },
            onDismiss = { showThemeSheet = false }
        )
    }

    if (showInfoSheet) {
        MurabureInfoSheet(
            group = group,
            isCreator = isCreator,
            myAlias = myAlias,
            onCopyCode = {
                val cb = context.getSystemService(ClipboardManager::class.java)
                cb?.setPrimaryClip(ClipData.newPlainText("Referral code", group.referralCode))
                onShowToast("Referral code copied")
            },
            onUpdateAlias = onUpdateAlias,
            onUpdateSettings = onUpdateSettings,
            onLeaveGroup = {
                showInfoSheet = false
                onLeaveGroup()
            },
            onDeleteGroup = {
                showInfoSheet = false
                onDeleteGroup()
            },
            onDismiss = { showInfoSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MurabureInfoSheet(
    group: MurabureGroup,
    isCreator: Boolean,
    myAlias: String,
    onCopyCode: () -> Unit,
    onUpdateAlias: (String) -> Unit,
    onUpdateSettings: (name: String, desc: String, newPassword: String?, clearPassword: Boolean, regenerateCode: Boolean) -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onDismiss: () -> Unit
) {
    var aliasDraft by remember(myAlias) { mutableStateOf(myAlias) }
    var newPassword by remember { mutableStateOf("") }
    var showReminder by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(group.groupName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCopyCode)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Referral code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(group.referralCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = aliasDraft,
                    onValueChange = { if (it.length <= 40) aliasDraft = it },
                    label = { Text("Your alias") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onUpdateAlias(aliasDraft) }, shape = RoundedCornerShape(12.dp)) {
                    Text("Save")
                }
            }
            if (isCreator) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                Text("Creator controls", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { if (it.length <= 64) newPassword = it },
                        label = { Text(if (group.passwordProtected) "Change password" else "Set password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { if (newPassword.trim().isNotEmpty()) showReminder = true },
                        enabled = newPassword.trim().isNotEmpty(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Set")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onUpdateSettings(group.groupName, group.description, null, false, true) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New code")
                    }
                    if (group.passwordProtected) {
                        OutlinedButton(
                            onClick = { onUpdateSettings(group.groupName, group.description, null, true, false) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remove pass")
                        }
                    }
                }
                OutlinedButton(
                    onClick = onDeleteGroup,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = HeartRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Murabure group")
                }
            } else {
                OutlinedButton(
                    onClick = onLeaveGroup,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = HeartRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Leave group")
                }
            }
        }
    }

    if (showReminder) {
        MuraburePasswordReminderDialog(
            groupName = group.groupName,
            referralCode = group.referralCode,
            password = newPassword.trim(),
            onConfirmSaved = {
                val p = newPassword.trim()
                showReminder = false
                newPassword = ""
                onUpdateSettings(group.groupName, group.description, p, false, false)
            },
            onEditAgain = { showReminder = false }
        )
    }
}

private fun chatThemeGradientByName(name: String): List<Color> = when (name) {
    "LOVE" -> listOf(Color(0xFFFF4D6D), Color(0xFFE01E5A))
    "OCEAN" -> listOf(Color(0xFF0095F6), Color(0xFF00C6FF))
    "CANDY" -> listOf(Color(0xFF833AB4), Color(0xFFF56040))
    "LOFI" -> listOf(Color(0xFF6366F1), Color(0xFF8B5CF6))
    "FOREST" -> listOf(Color(0xFF10B981), Color(0xFF047857))
    "CHILL" -> listOf(Color(0xFF38BDF8), Color(0xFF6366F1))
    "EMBER" -> listOf(Color(0xFFFB923C), Color(0xFFDC2626))
    else -> listOf(Color(0xFF3A3A44), Color(0xFF26262E))
}
