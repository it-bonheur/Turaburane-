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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.ChatAttachmentPayload
import com.example.data.ChatAttachmentResult
import com.example.data.ChatFileUtils
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.MurabureUtils
import com.example.data.Post
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.ChatThreadSkeleton
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.UserAvatar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Instagram-style Group Chat thread with member sender badges, voice notes,
 * file attachments with download, custom background wallpaper, and group info sheet.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GroupChatScreen(
    currentProfile: UserProfile,
    conversation: Conversation,
    messagesState: UiState<List<ChatMessage>>,
    allPosts: List<Post>,
    allUsers: List<UserProfile>,
    onBack: () -> Unit,
    onMemberClick: (String) -> Unit,
    onPostClick: (String) -> Unit,
    onSendMessage: (text: String, attachment: ChatAttachmentPayload?) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onRenameGroup: (String) -> Unit,
    onAddMembers: (List<UserProfile>) -> Unit,
    onRemoveMember: (memberId: String, isSelf: Boolean) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) {
        context.getSharedPreferences("turaburane_chat_themes", Context.MODE_PRIVATE)
    }

    val themeKey = "group_${conversation.id}"
    var themePreset by remember(themeKey) {
        val saved = prefs.getString("theme_$themeKey", ChatThemePreset.MONOCHROME.name)
        mutableStateOf(ChatThemePreset.entries.firstOrNull { it.name == saved } ?: ChatThemePreset.MONOCHROME)
    }
    var bgPath by remember(themeKey) {
        mutableStateOf(prefs.getString("bg_$themeKey", null))
    }
    val bubbleBrush = remember(themePreset) { Brush.linearGradient(themePreset.colors) }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val postsMap = remember(allPosts) { allPosts.associateBy { it.id } }
    val usersMap = remember(allUsers) { allUsers.associateBy { it.userId } }
    val isAdmin = conversation.adminIds.contains(currentProfile.userId) ||
        conversation.createdBy == currentProfile.userId

    var draft by remember { mutableStateOf("") }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var pendingAttachment by remember { mutableStateOf<ChatAttachmentPayload?>(null) }
    var isPreparingAttachment by remember { mutableStateOf(false) }
    var actionTargetMsg by remember { mutableStateOf<ChatMessage?>(null) }

    val voiceRecorder = remember(context) { VoiceNoteRecorderController(context) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var voiceElapsedMs by remember { mutableStateOf(0L) }

    BackHandler {
        when {
            actionTargetMsg != null -> actionTargetMsg = null
            showInfoSheet -> showInfoSheet = false
            showThemeSheet -> showThemeSheet = false
            else -> onBack()
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }
    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            val started = System.currentTimeMillis()
            voiceElapsedMs = 0L
            while (isRecordingVoice) {
                voiceElapsedMs = (System.currentTimeMillis() - started).coerceAtLeast(0L)
                delay(150L)
            }
        } else {
            voiceElapsedMs = 0L
        }
    }
    DisposableEffect(conversation.id) {
        onDispose { voiceRecorder.cancel() }
    }

    val fileTooLargeMsg = stringResource(R.string.chat_file_too_large)
    val fileReadErrMsg = stringResource(R.string.chat_file_error)
    val voicePermErrMsg = stringResource(R.string.chat_voice_permission_required)
    val voiceTooShortMsg = stringResource(R.string.chat_voice_too_short)
    val voiceFailMsg = stringResource(R.string.chat_voice_failed)

    val startVoice: () -> Unit = {
        if (voiceRecorder.start()) isRecordingVoice = true else onShowToast(voiceFailMsg)
    }
    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoice() else onShowToast(voicePermErrMsg)
    }

    val stageUri: (android.net.Uri?, String?) -> Unit = { uri, forced ->
        if (uri != null) {
            isPreparingAttachment = true
            scope.launch {
                when (val res = ChatFileUtils.prepareAttachment(context, uri, forced)) {
                    is ChatAttachmentResult.Ready -> pendingAttachment = res.payload
                    is ChatAttachmentResult.TooLarge -> onShowToast(fileTooLargeMsg)
                    is ChatAttachmentResult.Unreadable -> onShowToast(fileReadErrMsg)
                }
                isPreparingAttachment = false
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        stageUri(it, ChatFileUtils.TYPE_IMAGE)
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        stageUri(it, ChatFileUtils.TYPE_VIDEO)
    }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        stageUri(it, null)
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        stageUri(it, ChatFileUtils.TYPE_AUDIO)
    }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = MurabureUtils.saveChatBackground(context, themeKey, uri)
                if (saved != null) {
                    bgPath = saved
                    prefs.edit().putString("bg_$themeKey", saved).apply()
                    onShowToast("Background updated")
                } else {
                    onShowToast("Could not set background image")
                }
            }
        }
    }

    val title = conversation.groupName.ifBlank { "Group chat" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .testTag("group_chat_screen")
    ) {
        // Group Top Bar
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
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (conversation.groupAvatar.isNotBlank()) {
                        TuraburaneImage(
                            mediaData = conversation.groupAvatar,
                            contentDescription = title,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = title,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${conversation.participantIds.size} members",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = { showThemeSheet = true },
                modifier = Modifier.testTag("group_chat_theme_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = stringResource(R.string.chat_theme_title),
                    tint = if (themePreset == ChatThemePreset.MONOCHROME) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        themePreset.colors.first()
                    }
                )
            }
            IconButton(
                onClick = { showInfoSheet = true },
                modifier = Modifier.testTag("group_chat_info_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "Group info"
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

        // Messages area with optional wallpaper background
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (!bgPath.isNullOrBlank()) {
                TuraburaneImage(
                    mediaData = bgPath!!,
                    contentDescription = "Chat background",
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
                item(key = "group_intro") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${conversation.participantIds.size} members",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (messagesState is UiState.Loading) {
                    item(key = "group_loading") { ChatThreadSkeleton() }
                }

                itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                    val isMine = msg.senderId == currentProfile.userId
                    val prevMsg = messages.getOrNull(index - 1)
                    val nextMsg = messages.getOrNull(index + 1)
                    val showDateStamp = index == 0 || !ChatFileUtils.isSameCalendarDay(prevMsg?.createdAt, msg.createdAt)
                    val dateStampLabel = if (showDateStamp) ChatFileUtils.formatChatDateStamp(msg.createdAt) else ""
                    val prevSameSender = prevMsg?.senderId == msg.senderId && !showDateStamp
                    val nextSameSender = nextMsg?.senderId == msg.senderId
                    val senderProfile = usersMap[msg.senderId]
                    val senderName = msg.senderName.ifBlank {
                        senderProfile?.username
                            ?: conversation.memberNames[msg.senderId]
                            ?: "Member"
                    }
                    val senderAvatar = msg.senderAvatar.ifBlank {
                        senderProfile?.avatarData
                            ?: conversation.memberAvatars[msg.senderId]
                            ?: ""
                    }
                    val sharedPost = msg.sharedPostId.takeIf { it.isNotBlank() }?.let { postsMap[it] }
                    val parsed = remember(msg.text) { parseChatMessage(msg.text) }

                    val bubbleShape = RoundedCornerShape(
                        topStart = if (!isMine && prevSameSender) 6.dp else 20.dp,
                        topEnd = if (isMine && prevSameSender) 6.dp else 20.dp,
                        bottomStart = if (!isMine && nextSameSender) 6.dp else 20.dp,
                        bottomEnd = if (isMine && nextSameSender) 6.dp else 20.dp
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (prevSameSender) 1.dp else 6.dp),
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                    ) {
                        if (dateStampLabel.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dateStampLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!isMine && !prevSameSender) {
                            Text(
                                text = senderName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 38.dp, bottom = 2.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (!isMine) {
                                if (!nextSameSender) {
                                    UserAvatar(
                                        avatarData = senderAvatar,
                                        username = senderName,
                                        size = 26.dp,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .clickable { onMemberClick(msg.senderId) }
                                    )
                                } else {
                                    Spacer(modifier = Modifier.width(32.dp))
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .widthIn(max = 278.dp)
                                    .clip(bubbleShape)
                                    .then(
                                        if (isMine) Modifier.background(bubbleBrush)
                                        else Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { actionTargetMsg = msg }
                                    )
                                    .padding(
                                        horizontal = if (sharedPost != null || msg.hasAttachment()) 8.dp else 14.dp,
                                        vertical = if (sharedPost != null || msg.hasAttachment()) 8.dp else 10.dp
                                    )
                            ) {
                                Column {
                                    if (msg.hasAttachment()) {
                                        ChatAttachmentBubbleContent(
                                            message = msg,
                                            isMine = isMine,
                                            onShowToast = onShowToast
                                        )
                                        if (parsed.body.isNotBlank() || sharedPost != null) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                        }
                                    }
                                    if (sharedPost != null) {
                                        Column(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .clickable { onPostClick(sharedPost.id) }
                                        ) {
                                            TuraburaneImage(
                                                mediaData = sharedPost.mediaData,
                                                contentDescription = "Shared post",
                                                filterName = sharedPost.filterName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(155.dp)
                                            )
                                            Text(
                                                text = "@${sharedPost.authorUsername}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                        if (parsed.body.isNotBlank()) Spacer(modifier = Modifier.height(6.dp))
                                    }
                                    if (parsed.body.isNotBlank()) {
                                        Text(
                                            text = parsed.body,
                                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = if (msg.hasAttachment() || sharedPost != null) {
                                                Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            } else Modifier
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
                    if (rec == null) {
                        onShowToast(voiceTooShortMsg)
                    } else {
                        isPreparingAttachment = true
                        scope.launch {
                            when (val res = ChatFileUtils.prepareAudioFile(context, rec.file, rec.durationMs)) {
                                is ChatAttachmentResult.Ready -> onSendMessage("", res.payload)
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
                    placeholder = { Text("Message...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("group_chat_input")
                )
                IconButton(
                    onClick = { showAttachmentSheet = true },
                    modifier = Modifier.testTag("group_chat_attach_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.chat_attach_file)
                    )
                }
                val canSend = draft.trim().isNotEmpty() || pendingAttachment != null
                if (!canSend) {
                    IconButton(
                        onClick = {
                            val hasMic = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) startVoice() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        modifier = Modifier.testTag("group_chat_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = stringResource(R.string.chat_voice_record)
                        )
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
                                onSendMessage(textToSend, att)
                                draft = ""
                                pendingAttachment = null
                            }
                            .testTag("group_chat_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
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
            selectedPresetName = themePreset.name,
            hasBackgroundImage = !bgPath.isNullOrBlank(),
            onSelectPreset = { name ->
                val preset = ChatThemePreset.entries.firstOrNull { it.name == name } ?: ChatThemePreset.MONOCHROME
                themePreset = preset
                prefs.edit().putString("theme_$themeKey", preset.name).apply()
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

    actionTargetMsg?.let { msg ->
        val isMine = msg.senderId == currentProfile.userId
        AlertDialog(
            onDismissRequest = { actionTargetMsg = null },
            title = { Text("Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val cb = context.getSystemService(ClipboardManager::class.java)
                                cb?.setPrimaryClip(ClipData.newPlainText("Message", parseChatMessage(msg.text).body.ifBlank { msg.text }))
                                onShowToast("Copied")
                                actionTargetMsg = null
                            }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Copy")
                    }
                    if (isMine || isAdmin) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onDeleteMessage(msg.id)
                                    actionTargetMsg = null
                                }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(if (isMine) "Unsend" else "Remove message", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTargetMsg = null }) { Text("Close") }
            }
        )
    }

    if (showInfoSheet) {
        GroupInfoSheet(
            conversation = conversation,
            currentUserId = currentProfile.userId,
            isAdmin = isAdmin,
            allUsers = allUsers,
            onRename = { newName -> onRenameGroup(newName) },
            onAddMembers = { added -> onAddMembers(added) },
            onRemoveMember = { uid, isSelf -> onRemoveMember(uid, isSelf) },
            onMemberClick = { uid ->
                showInfoSheet = false
                onMemberClick(uid)
            },
            onDismiss = { showInfoSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupInfoSheet(
    conversation: Conversation,
    currentUserId: String,
    isAdmin: Boolean,
    allUsers: List<UserProfile>,
    onRename: (String) -> Unit,
    onAddMembers: (List<UserProfile>) -> Unit,
    onRemoveMember: (memberId: String, isSelf: Boolean) -> Unit,
    onMemberClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nameDraft by remember(conversation.groupName) { mutableStateOf(conversation.groupName) }
    var isEditingName by remember { mutableStateOf(false) }
    var showAddPicker by remember { mutableStateOf(false) }
    val selectedToAdd = remember { mutableStateListOf<UserProfile>() }

    val usersMap = remember(allUsers) { allUsers.associateBy { it.userId } }
    val candidateUsers = remember(allUsers, conversation.participantIds) {
        allUsers.filter { !conversation.participantIds.contains(it.userId) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("group_info_sheet"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp)
        ) {
            item {
                if (isEditingName) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { if (it.length <= 50) nameDraft = it },
                            label = { Text("Group name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val cleaned = nameDraft.trim()
                                if (cleaned.isNotEmpty()) onRename(cleaned)
                                isEditingName = false
                            }
                        ) {
                            Text("Save")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = conversation.groupName.ifBlank { "Group chat" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { isEditingName = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename group")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Members (${conversation.participantIds.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (candidateUsers.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showAddPicker = !showAddPicker }
                            .padding(bottom = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Add people",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (showAddPicker) {
                items(candidateUsers, key = { "add_${it.userId}" }) { user ->
                    val checked = selectedToAdd.any { it.userId == user.userId }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) selectedToAdd.removeAll { it.userId == user.userId }
                                else selectedToAdd.add(user)
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(avatarData = user.avatarData, username = user.username, size = 40.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(user.username, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (checked) MaterialTheme.colorScheme.onBackground else Color.Transparent)
                                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checked) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.background,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                if (selectedToAdd.isNotEmpty()) {
                    item {
                        Button(
                            onClick = {
                                onAddMembers(selectedToAdd.toList())
                                selectedToAdd.clear()
                                showAddPicker = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Text("Add ${selectedToAdd.size} member(s)")
                        }
                    }
                }
                item {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }

            items(conversation.participantIds, key = { "m_$it" }) { uid ->
                val user = usersMap[uid]
                val name = user?.username ?: conversation.memberNames[uid] ?: "Member"
                val avatar = user?.avatarData ?: conversation.memberAvatars[uid] ?: ""
                val isMemberAdmin = conversation.adminIds.contains(uid) || conversation.createdBy == uid
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onMemberClick(uid) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(avatarData = avatar, username = name, size = 44.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uid == currentUserId) "$name (You)" else name,
                            fontWeight = FontWeight.Medium
                        )
                        if (isMemberAdmin) {
                            Text(
                                text = "Admin",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isAdmin && uid != currentUserId) {
                        IconButton(onClick = { onRemoveMember(uid, false) }) {
                            Icon(
                                Icons.Rounded.PersonRemove,
                                contentDescription = "Remove member",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onDismiss()
                            onRemoveMember(currentUserId, true)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Leave group",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}
