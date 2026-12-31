package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.auth.AccountSessionManager
import com.example.auth.AuthScreen
import com.example.auth.currentUserHasPassword
import com.example.auth.signOutUser
import com.example.data.AccountStore
import com.google.firebase.FirebaseApp
import com.example.data.MainTab
import com.example.data.OverlayScreen
import com.example.data.Post
import com.example.data.SavedAccount
import com.example.data.SettingsStore
import com.example.data.ThemeMode
import com.example.data.TuraburaneRepository
import com.example.data.UiState
import com.example.ui.TuraburaneViewModel
import com.example.ui.components.AccountSwitcherSheet
import com.example.ui.components.AppSidebarDrawerContent
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.FloatingBottomNavBar
import com.example.ui.components.FloatingNavItem
import com.example.ui.components.InstagramNotificationBanner
import com.example.ui.components.InstagramShareSheet
import com.example.ui.components.MiniYouTubeAudioAnchor
import com.example.ui.components.ReelAudioMiniPlayer
import com.example.ui.components.ShareTarget
import com.example.ui.components.TuraburaneSplashScreen
import com.example.ui.components.UserAvatar
import com.example.ui.theme.HeartRed
import com.example.data.NotificationItem
import com.example.ui.screens.BadgeSubscriptionScreen
import com.example.ui.screens.CallScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CreateMode
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.EditPostScreen
import com.example.ui.screens.EditProfileScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FollowListScreen
import com.example.ui.screens.GroupChatScreen
import com.example.ui.screens.HighlightViewerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IncomingCallBanner
import com.example.ui.screens.ManageAccountScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.MurabureChatScreen
import com.example.ui.screens.MurabureHubScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PasswordAndSecurityScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PostDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.SavedPostsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoryViewerScreen
import com.example.ui.screens.YourActivityScreen
import com.example.calls.ActiveCallPiPInfo
import com.example.calls.CallActionReceiver
import com.example.calls.CallActionType
import com.example.calls.CallForegroundService
import com.example.calls.CallStateBridge
import com.example.media.PipPermissionHelper
import com.example.media.ReelAudioManager
import com.example.notifications.BackgroundSyncService
import com.example.notifications.TuraburaneNotifier
import com.example.ui.components.AppUpdateDialog
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.TuraburaneTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

data class NotificationLaunchTarget(
    val route: String,
    val postId: String,
    val actorId: String,
    val actorName: String,
    val actorAvatar: String,
    val callId: String = "",
    val autoAcceptCall: Boolean = false,
    val username: String = "",
    val nonce: Long = System.currentTimeMillis()
)

class MainActivity : ComponentActivity() {
    private val _pendingLaunch = MutableStateFlow<NotificationLaunchTarget?>(null)

    override fun attachBaseContext(newBase: Context) {
        val savedLang = SettingsStore.readSavedLanguage(newBase)
        val locale = Locale.forLanguageTag(savedLang.code)
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TuraburaneNotifier.ensureChannels(this)
        AppUpdateManager.cleanupInstalledApkIfNeeded(this)
        handleNotificationIntent(intent)
        enableEdgeToEdge()
        setContent {
            val launchTarget by _pendingLaunch.asStateFlow().collectAsStateWithLifecycle()
            TuraburaneRoot(
                pendingLaunch = launchTarget,
                onLaunchConsumed = { _pendingLaunch.value = null },
                onEnterCallPip = { isVideo -> enterCallPipIfSupported(isVideo) },
                onEnterReelPip = { enterReelPipIfPermitted() },
                onUpdateLockScreenCallMode = { enabled -> updateLockScreenCallWindow(enabled) },
                onUpdateScreenPrivacy = { enabled -> updateScreenPrivacyWindow(enabled) }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        AppUpdateManager.cleanupInstalledApkIfNeeded(this)
        AppUpdateManager.onPermissionCheckResumed(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val info = CallStateBridge.pipInfo.value
        if (info != null && PipPermissionHelper.isPipPermissionGranted(this)) {
            enterCallPipIfSupported(info.isVideo)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        CallStateBridge.setInPipMode(isInPictureInPictureMode)
        if (!isInPictureInPictureMode && CallStateBridge.pipInfo.value != null) {
            CallStateBridge.setCallMinimized(false)
        }
    }

    private fun enterCallPipIfSupported(isVideo: Boolean): Boolean {
        if (!PipPermissionHelper.isPipSupported(this)) return false
        if (!PipPermissionHelper.isPipPermissionGranted(this)) return false
        return try {
            val aspectRatio = if (isVideo) Rational(9, 16) else Rational(16, 10)
            val paramsBuilder = PictureInPictureParams.Builder().setAspectRatio(aspectRatio)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                paramsBuilder.setAutoEnterEnabled(true)
            }
            enterPictureInPictureMode(paramsBuilder.build())
        } catch (_: IllegalStateException) {
            false
        }
    }

    private fun enterReelPipIfPermitted(): Boolean {
        if (!PipPermissionHelper.isPipSupported(this)) return false
        if (!PipPermissionHelper.isPipPermissionGranted(this)) return false
        return try {
            val paramsBuilder = PictureInPictureParams.Builder().setAspectRatio(Rational(9, 16))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                paramsBuilder.setAutoEnterEnabled(false)
            }
            enterPictureInPictureMode(paramsBuilder.build())
        } catch (_: IllegalStateException) {
            false
        }
    }

    private fun updateLockScreenCallWindow(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(enabled)
            setTurnScreenOn(enabled)
        } else {
            @Suppress("DEPRECATION")
            if (enabled) {
                window.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                        WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                )
            } else {
                window.clearFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                        WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                )
            }
        }
    }

    private fun updateScreenPrivacyWindow(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        if (intent.action == Intent.ACTION_VIEW && data != null) {
            val host = data.host?.lowercase().orEmpty()
            if (host == "turaburane.vercel.app") {
                val segments = data.pathSegments.orEmpty()
                val section = segments.getOrNull(0)?.lowercase().orEmpty()
                val param = segments.getOrNull(1)?.trim().orEmpty()
                if (param.isNotBlank()) {
                    when (section) {
                        "post" -> {
                            _pendingLaunch.value = NotificationLaunchTarget(
                                route = "deeplink_post",
                                postId = param,
                                actorId = "",
                                actorName = "",
                                actorAvatar = ""
                            )
                            intent.data = null
                            return
                        }
                        "reel" -> {
                            _pendingLaunch.value = NotificationLaunchTarget(
                                route = "deeplink_reel",
                                postId = param,
                                actorId = "",
                                actorName = "",
                                actorAvatar = ""
                            )
                            intent.data = null
                            return
                        }
                        "profile" -> {
                            _pendingLaunch.value = NotificationLaunchTarget(
                                route = "deeplink_profile",
                                postId = "",
                                actorId = "",
                                actorName = "",
                                actorAvatar = "",
                                username = param.removePrefix("@")
                            )
                            intent.data = null
                            return
                        }
                    }
                }
            }
        }
        val route = intent.getStringExtra(TuraburaneNotifier.EXTRA_OPEN_ROUTE) ?: return
        _pendingLaunch.value = NotificationLaunchTarget(
            route = route,
            postId = intent.getStringExtra(TuraburaneNotifier.EXTRA_POST_ID).orEmpty(),
            actorId = intent.getStringExtra(TuraburaneNotifier.EXTRA_ACTOR_ID).orEmpty(),
            actorName = intent.getStringExtra(TuraburaneNotifier.EXTRA_ACTOR_NAME).orEmpty(),
            actorAvatar = intent.getStringExtra(TuraburaneNotifier.EXTRA_ACTOR_AVATAR).orEmpty(),
            callId = intent.getStringExtra(TuraburaneNotifier.EXTRA_CALL_ID).orEmpty(),
            autoAcceptCall = intent.getBooleanExtra(CallActionReceiver.EXTRA_AUTO_ACCEPT_CALL, false)
        )
        intent.removeExtra(TuraburaneNotifier.EXTRA_OPEN_ROUTE)
        intent.removeExtra(CallActionReceiver.EXTRA_AUTO_ACCEPT_CALL)
    }
}

@Composable
private fun TuraburaneRoot(
    pendingLaunch: NotificationLaunchTarget? = null,
    onLaunchConsumed: () -> Unit = {},
    onEnterCallPip: (isVideo: Boolean) -> Boolean = { false },
    onEnterReelPip: () -> Boolean = { false },
    onUpdateLockScreenCallMode: (Boolean) -> Unit = {},
    onUpdateScreenPrivacy: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val settingsStore = remember(context) { SettingsStore(context.applicationContext) }
    val accountStore = remember(context) { AccountStore(context.applicationContext) }
    val rootScope = rememberCoroutineScope()
    val rootCredentialManager = remember(context) { CredentialManager.create(context) }
    val appSettings by settingsStore.settings.collectAsStateWithLifecycle()

    LaunchedEffect(appSettings.blockScreenshots) {
        onUpdateScreenPrivacy(appSettings.blockScreenshots)
    }
    val savedAccounts by accountStore.accounts.collectAsStateWithLifecycle()
    val storedActiveUid by accountStore.activeUid.collectAsStateWithLifecycle()
    val startupSession = remember(context) {
        AccountSessionManager.resolveStartupSession(context, savedAccounts, storedActiveUid)
    }
    var activeSlotName by remember {
        mutableStateOf(startupSession?.first ?: FirebaseApp.DEFAULT_APP_NAME)
    }
    var currentUser by remember { mutableStateOf(startupSession?.second) }
    var showAddAccountAuth by remember { mutableStateOf(false) }
    var addAccountSlot by remember { mutableStateOf(FirebaseApp.DEFAULT_APP_NAME) }
    var addAccountInitialIdentifier by remember { mutableStateOf("") }
    var addAccountInfoMessage by remember { mutableStateOf<String?>(null) }

    val activeAuth = remember(context, activeSlotName) {
        AccountSessionManager.authForSlot(context, activeSlotName)
    }

    DisposableEffect(activeAuth) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        activeAuth.addAuthStateListener(listener)
        onDispose { activeAuth.removeAuthStateListener(listener) }
    }

    val switchToSavedAccount: (SavedAccount) -> Boolean = { account ->
        val live = AccountSessionManager.findLiveSlotAndUser(context, account)
        if (live != null) {
            val (slot, liveUser) = live
            activeSlotName = slot
            currentUser = liveUser
            accountStore.setActiveUid(liveUser.uid)
            accountStore.upsert(account, explicitSlot = slot)
            showAddAccountAuth = false
            addAccountInitialIdentifier = ""
            addAccountInfoMessage = null
            true
        } else {
            false
        }
    }

    val openAddAccountScreen: (SavedAccount?, String?) -> Unit = { prefillAccount, info ->
        addAccountSlot = AccountSessionManager.allocateSlotForNewAccount(context, savedAccounts)
        addAccountInitialIdentifier = prefillAccount?.email?.ifBlank { prefillAccount.username }.orEmpty()
        addAccountInfoMessage = info
        showAddAccountAuth = true
    }

    val user = currentUser
    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1600L)
        showSplash = false
    }

    if (showSplash) {
        TuraburaneSplashScreen()
        return
    }

    val systemDark = isSystemInDarkTheme()
    val useDark = when (appSettings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val currentConfig = LocalConfiguration.current
    val localizedContext = remember(context, appSettings.language) {
        Locale.setDefault(Locale.forLanguageTag(appSettings.language.code))
        SettingsStore.createLocalizedContext(context, appSettings.language)
    }
    val localizedConfig = remember(currentConfig, appSettings.language) {
        Configuration(currentConfig).apply {
            setLocale(Locale.forLanguageTag(appSettings.language.code))
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig
    ) {
        if (user == null || showAddAccountAuth) {
            val targetSlot = if (showAddAccountAuth) addAccountSlot else activeSlotName
            val targetAuth = remember(context, targetSlot) {
                AccountSessionManager.authForSlot(context, targetSlot)
            }
            TuraburaneTheme(darkTheme = useDark) {
                AuthScreen(
                    savedAccounts = savedAccounts,
                    targetAuth = targetAuth,
                    forceLoginForm = showAddAccountAuth,
                    initialIdentifier = if (showAddAccountAuth) addAccountInitialIdentifier else "",
                    initialInfoMessage = if (showAddAccountAuth) addAccountInfoMessage else null,
                    onSelectSavedAccount = { acc -> switchToSavedAccount(acc) },
                    onCancel = if (showAddAccountAuth && user != null) {
                        {
                            showAddAccountAuth = false
                            addAccountInitialIdentifier = ""
                            addAccountInfoMessage = null
                        }
                    } else null,
                    onAuthSuccess = {
                        val nextUser = targetAuth.currentUser
                        if (nextUser != null) {
                            accountStore.upsert(
                                SavedAccount(
                                    uid = nextUser.uid,
                                    email = nextUser.email.orEmpty(),
                                    displayName = nextUser.displayName.orEmpty(),
                                    avatarData = nextUser.photoUrl?.toString().orEmpty(),
                                    appSlot = targetSlot
                                ),
                                explicitSlot = targetSlot
                            )
                            accountStore.setActiveUid(nextUser.uid)
                            activeSlotName = targetSlot
                            currentUser = nextUser
                        }
                        showAddAccountAuth = false
                        addAccountInitialIdentifier = ""
                        addAccountInfoMessage = null
                    }
                )
            }
        } else {
            LaunchedEffect(user.uid, user.email, user.displayName, user.photoUrl, activeSlotName) {
                accountStore.setActiveUid(user.uid)
                accountStore.upsert(
                    SavedAccount(
                        uid = user.uid,
                        email = user.email.orEmpty(),
                        displayName = user.displayName.orEmpty(),
                        avatarData = user.photoUrl?.toString().orEmpty(),
                        appSlot = activeSlotName
                    ),
                    explicitSlot = activeSlotName
                )
            }
            key(user.uid) {
                val vm: TuraburaneViewModel = viewModel(
                    key = "${activeSlotName}_${user.uid}",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val slotAuth = AccountSessionManager.authForSlot(app, activeSlotName)
                            val slotDb = AccountSessionManager.firestoreForSlot(app, activeSlotName, dbId)
                            TuraburaneViewModel(
                                repository = TuraburaneRepository(slotDb, slotAuth),
                                currentUserId = user.uid,
                                currentUserEmail = user.email.orEmpty(),
                                initialDisplayName = user.displayName.orEmpty(),
                                initialPhotoUrl = user.photoUrl?.toString().orEmpty()
                            )
                        }
                    }
                )

                TuraburaneTheme(darkTheme = useDark) {
                    TuraburaneAppShell(
                        viewModel = vm,
                        settingsStore = settingsStore,
                        accountStore = accountStore,
                        activeSlotName = activeSlotName,
                        currentUserEmail = user.email.orEmpty(),
                        isDarkTheme = useDark,
                        pendingLaunch = pendingLaunch,
                        onLaunchConsumed = onLaunchConsumed,
                        onEnterCallPip = onEnterCallPip,
                        onEnterReelPip = onEnterReelPip,
                        onUpdateLockScreenCallMode = onUpdateLockScreenCallMode,
                        onSwitchToSavedAccount = { acc ->
                            val switched = switchToSavedAccount(acc)
                            if (!switched) {
                                openAddAccountScreen(
                                    acc,
                                    "Sign in once to keep ${acc.username.ifBlank { acc.displayName.ifBlank { "this account" } }} saved on this device."
                                )
                            }
                        },
                        onOpenAddAccount = { openAddAccountScreen(null, null) },
                        onSignOutActiveAccount = {
                            val signingOutUid = user.uid
                            BackgroundSyncService.stop(context)
                            accountStore.setActiveUid("")
                            signOutUser(
                                credentialManager = rootCredentialManager,
                                scope = rootScope,
                                targetAuth = activeAuth,
                                onSignOutComplete = {
                                    if (currentUser?.uid == signingOutUid) {
                                        currentUser = null
                                    }
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}

private val FLOATING_NAV_ITEMS = listOf(
    FloatingNavItem(
        tab = MainTab.HOME,
        labelRes = R.string.nav_home,
        testTag = "nav_home",
        iconRes = R.drawable.ic_home_nav,
        selectedIconRes = R.drawable.ic_home_nav
    ),
    FloatingNavItem(
        tab = MainTab.EXPLORE,
        labelRes = R.string.nav_explore,
        icon = Icons.Outlined.Explore,
        selectedIcon = Icons.Rounded.Explore,
        testTag = "nav_explore"
    ),
    FloatingNavItem(
        tab = MainTab.CREATE,
        labelRes = R.string.nav_create,
        icon = Icons.Rounded.Add,
        selectedIcon = Icons.Rounded.Add,
        testTag = "nav_create"
    ),
    FloatingNavItem(
        tab = MainTab.CHATS,
        labelRes = R.string.nav_chats,
        testTag = "nav_chats",
        iconRes = R.drawable.ic_chat_nav,
        selectedIconRes = R.drawable.ic_chat_nav
    ),
    FloatingNavItem(
        tab = MainTab.PROFILE,
        labelRes = R.string.nav_profile,
        icon = Icons.Outlined.Person,
        selectedIcon = Icons.Rounded.Person,
        testTag = "nav_profile"
    )
)

@Composable
private fun TuraburaneAppShell(
    viewModel: TuraburaneViewModel,
    settingsStore: SettingsStore,
    accountStore: AccountStore,
    activeSlotName: String,
    currentUserEmail: String,
    isDarkTheme: Boolean,
    pendingLaunch: NotificationLaunchTarget? = null,
    onLaunchConsumed: () -> Unit = {},
    onEnterCallPip: (isVideo: Boolean) -> Boolean = { false },
    onEnterReelPip: () -> Boolean = { false },
    onUpdateLockScreenCallMode: (Boolean) -> Unit = {},
    onSwitchToSavedAccount: (SavedAccount) -> Unit = {},
    onOpenAddAccount: () -> Unit = {},
    onSignOutActiveAccount: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val appSettings by settingsStore.settings.collectAsStateWithLifecycle()
    val savedAccounts by accountStore.accounts.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val currentOverlay by viewModel.currentOverlay.collectAsStateWithLifecycle()
    val profilesState by viewModel.profilesState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val myHighlights by viewModel.myHighlightsState.collectAsStateWithLifecycle()
    val activeProfileHighlights by viewModel.activeProfileHighlightsState.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val myFollowerIds by viewModel.myFollowerIds.collectAsStateWithLifecycle()
    val savedPostIds by viewModel.savedPostIds.collectAsStateWithLifecycle()
    val myReupIds by viewModel.myReupIds.collectAsStateWithLifecycle()
    val activeProfileReupIds by viewModel.activeProfileReupIds.collectAsStateWithLifecycle()
    val myPlaylists by viewModel.myPlaylists.collectAsStateWithLifecycle()
    val activeProfilePlaylists by viewModel.activeProfilePlaylists.collectAsStateWithLifecycle()
    val watchedHistory by viewModel.watchedHistory.collectAsStateWithLifecycle()
    val myLikedPostEntries by viewModel.myLikedPostEntries.collectAsStateWithLifecycle()
    val myCommentEntries by viewModel.myCommentEntries.collectAsStateWithLifecycle()
    val activeSessions by viewModel.activeSessions.collectAsStateWithLifecycle()
    val isRefreshingFeed by viewModel.isRefreshingFeed.collectAsStateWithLifecycle()
    val feedRefreshSeed by viewModel.feedRefreshSeed.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val seenStoryIds by viewModel.seenStoryIds.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishing.collectAsStateWithLifecycle()
    val publishError by viewModel.publishError.collectAsStateWithLifecycle()
    val activeCommentPostId by viewModel.activeCommentPostId.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val murabureGroupsState by viewModel.murabureGroupsState.collectAsStateWithLifecycle()
    val activeMurabureMessagesState by viewModel.activeMurabureMessagesState.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val incomingCall by viewModel.incomingCall.collectAsStateWithLifecycle()
    val remoteIceCandidates by viewModel.remoteIceCandidates.collectAsStateWithLifecycle()
    val isInPipMode by CallStateBridge.isInPipMode.collectAsStateWithLifecycle()
    val isCallMinimized by CallStateBridge.isCallMinimized.collectAsStateWithLifecycle()
    val isCallMuted by CallStateBridge.isMuted.collectAsStateWithLifecycle()
    val activeFollowerIds by viewModel.activeFollowerIds.collectAsStateWithLifecycle()
    val activeFollowingIdsForUser by viewModel.activeFollowingIdsForUser.collectAsStateWithLifecycle()
    val badgeSubscriptions by viewModel.badgeSubscriptionsState.collectAsStateWithLifecycle()

    val currentSessionId = remember(context) {
        val prefs = context.getSharedPreferences("turaburane_device", Context.MODE_PRIVATE)
        val existing = prefs.getString("device_session_id", null)
        if (!existing.isNullOrBlank()) {
            existing
        } else {
            val generated = "dev_" + UUID.randomUUID().toString().replace("-", "").take(20)
            prefs.edit().putString("device_session_id", generated).apply()
            generated
        }
    }
    LaunchedEffect(viewModel.currentUserId, currentSessionId) {
        val mfg = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = Build.MODEL
        val deviceName = if (model.startsWith(mfg, ignoreCase = true)) model else "$mfg $model"
        viewModel.registerCurrentSession(
            sessionId = currentSessionId,
            deviceName = deviceName,
            osVersion = "Android ${Build.VERSION.RELEASE}"
        )
    }

    var pendingShareTarget by remember { mutableStateOf<ShareTarget?>(null) }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var showPipPermissionDialog by remember { mutableStateOf(false) }
    var awaitingPipGrant by remember { mutableStateOf(false) }
    var createInitialMode by remember { mutableStateOf(CreateMode.POST) }
    var activePushBanner by remember { mutableStateOf<NotificationItem?>(null) }
    var isGlobalMediaMuted by rememberSaveable { mutableStateOf(true) }
    val setGlobalMediaMuted: (Boolean) -> Unit = { muted ->
        isGlobalMediaMuted = muted
        ReelAudioManager.setMuted(context, muted)
    }
    var hasAccountPassword by remember { mutableStateOf(currentUserHasPassword()) }
    var passwordReminderDismissed by rememberSaveable { mutableStateOf(false) }
    val activeReelAudio by ReelAudioManager.activeAudio.collectAsStateWithLifecycle()

    LaunchedEffect(currentOverlay) {
        hasAccountPassword = currentUserHasPassword()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, awaitingPipGrant) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccountPassword = currentUserHasPassword()
                if (awaitingPipGrant) {
                    awaitingPipGrant = false
                    if (PipPermissionHelper.canUseFloatingMode(context)) {
                        viewModel.showMessage(context.getString(R.string.reels_pip_granted))
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requestReelPip: () -> Unit = {
        when {
            !PipPermissionHelper.isPipSupported(context) && !PipPermissionHelper.hasOverlayPermission(context) -> {
                showPipPermissionDialog = true
            }
            !PipPermissionHelper.canUseFloatingMode(context) -> {
                showPipPermissionDialog = true
            }
            PipPermissionHelper.isPipSupported(context) -> {
                onEnterReelPip()
            }
            else -> {
                // Fallback message when only Display over other apps is enabled on a device without native PiP
                viewModel.showMessage(context.getString(R.string.reels_pip_granted))
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val verifiedUserIds = remember(allProfiles) {
        allProfiles.asSequence().filter { it.isVerified }.map { it.userId }.toSet()
    }
    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val allStories = (storiesState as? UiState.Success)?.data.orEmpty()
    val myProfile = viewModel.myProfile(allProfiles)

    var pendingCallLaunch by remember { mutableStateOf<Pair<OverlayScreen.Chat, String>?>(null) }
    val latestMyProfile by rememberUpdatedState(myProfile)
    val latestActiveCall by rememberUpdatedState(activeCall)

    // Pre-call camera & microphone permission launcher (requests immediately on tapping Call)
    val callPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val pending = pendingCallLaunch
        pendingCallLaunch = null
        if (pending != null) {
            val (chat, callType) = pending
            viewModel.startCall(
                caller = latestMyProfile,
                calleeId = chat.otherUserId,
                calleeName = chat.otherUsername,
                calleeAvatar = chat.otherAvatar,
                type = callType
            )
        }
    }

    val startCallWithPermissions: (OverlayScreen.Chat, String) -> Unit = { chat, callType ->
        val needed = if (callType == "video") {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val missing = needed.any {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing) {
            pendingCallLaunch = chat to callType
            callPermLauncher.launch(needed)
        } else {
            viewModel.startCall(
                caller = latestMyProfile,
                calleeId = chat.otherUserId,
                calleeName = chat.otherUsername,
                calleeAvatar = chat.otherAvatar,
                type = callType
            )
        }
    }

    val seenStoryPrefs = remember(context, viewModel.currentUserId) {
        context.getSharedPreferences("turaburane_seen_stories_${viewModel.currentUserId}", android.content.Context.MODE_PRIVATE)
    }
    LaunchedEffect(seenStoryPrefs) {
        val saved = seenStoryPrefs.getStringSet("seen_ids", emptySet()).orEmpty()
        if (saved.isNotEmpty()) viewModel.restoreSeenStories(saved)
    }
    LaunchedEffect(seenStoryIds, seenStoryPrefs) {
        if (seenStoryIds.isNotEmpty()) {
            seenStoryPrefs.edit().putStringSet("seen_ids", seenStoryIds).apply()
        }
    }
    val hasActiveStoryFor: (String) -> Boolean = { uid ->
        allStories.any { it.authorId == uid }
    }
    val isStorySeenFor: (String) -> Boolean = { uid ->
        val list = allStories.filter { it.authorId == uid }
        list.isNotEmpty() && list.all { seenStoryIds.contains(it.id) }
    }

    LaunchedEffect(myProfile.userId, myProfile.username, myProfile.displayName, myProfile.avatarData, currentUserEmail) {
        if (myProfile.userId.isNotBlank()) {
            accountStore.upsert(
                SavedAccount(
                    uid = myProfile.userId,
                    email = currentUserEmail,
                    username = myProfile.username,
                    displayName = myProfile.displayName,
                    avatarData = myProfile.avatarData,
                    appSlot = activeSlotName
                ),
                explicitSlot = activeSlotName
            )
            viewModel.syncMyUsernameLookup(myProfile.username, currentUserEmail)
        }
    }
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    // Exclude chat message notifications from in-app Notifications menu & badge (still delivered as device notifications)
    val unreadNotificationsCount = notifications.count { !it.seen && it.type != "message" }
    val hasUnreadNotifications = unreadNotificationsCount > 0
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val unreadChatsCount = conversations.count { it.isUnreadFor(viewModel.currentUserId) }

    // Keep background sync service running while signed in to deliver incoming notifications and calls
    val updateState by AppUpdateManager.state.collectAsStateWithLifecycle()
    var activeDownloadJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(viewModel.currentUserId) {
        if (viewModel.currentUserId.isNotBlank()) {
            BackgroundSyncService.start(context)
            // Ensure any leftover update APK from a previous install is deleted immediately
            AppUpdateManager.cleanupInstalledApkIfNeeded(context)
            if (AppUpdateManager.consumeApkCleanedNotice(context)) {
                viewModel.showMessage(context.getString(R.string.update_cleaned_toast))
            }
            // Quietly check for a newer release once per signed-in session
            AppUpdateManager.checkForUpdate(context, silentIfUpToDate = true)
        }
    }

    // Request POST_NOTIFICATIONS once on Android 13+ so likes/comments/shares/messages alert device
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* graceful opt-in or opt-out */ }
    LaunchedEffect(viewModel.currentUserId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !TuraburaneNotifier.hasNotificationPermission(context)
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Real-time Instagram-style push notifications (in-app floating banner + Android heads-up alert)
    var seenNotifBaselineReady by remember(viewModel.currentUserId) { mutableStateOf(false) }
    val alertedNotifIds = remember(viewModel.currentUserId) { mutableSetOf<String>() }
    LaunchedEffect(notificationsState, appSettings) {
        val success = notificationsState as? UiState.Success ?: return@LaunchedEffect
        val list = success.data
        if (!seenNotifBaselineReady) {
            list.forEach { if (it.id.isNotBlank()) alertedNotifIds.add(it.id) }
            seenNotifBaselineReady = true
            return@LaunchedEffect
        }
        list.forEach { item ->
            if (item.id.isNotBlank() &&
                !item.seen &&
                item.actorId != viewModel.currentUserId &&
                alertedNotifIds.add(item.id)
            ) {
                val watchingThisChat = item.type == "message" &&
                    (currentOverlay as? OverlayScreen.Chat)?.otherUserId == item.actorId
                if (!watchingThisChat && TuraburaneNotifier.shouldNotify(item, appSettings)) {
                    activePushBanner = item
                    TuraburaneNotifier.showDeviceNotification(context, item, appSettings)
                }
            }
        }
    }

    // Sync external CallForegroundService (CallStyle full-screen incoming & ongoing notifications)
    LaunchedEffect(activeCall, incomingCall, isCallMuted) {
        val ongoing = activeCall
        val incoming = if (ongoing == null) incomingCall else null
        when {
            ongoing != null -> {
                val cid = ongoing.callId.ifBlank { ongoing.id }
                onUpdateLockScreenCallMode(true)
                CallStateBridge.setActiveCallInfo(
                    ActiveCallPiPInfo(
                        callId = cid,
                        peerName = ongoing.peerName(viewModel.currentUserId).ifBlank { "Turaburane" },
                        isVideo = ongoing.isVideo(),
                        isAccepted = ongoing.status == "accepted"
                    )
                )
                CallForegroundService.showOngoing(
                    context = context,
                    callId = cid,
                    peerName = ongoing.peerName(viewModel.currentUserId).ifBlank { "Turaburane" },
                    peerAvatar = ongoing.peerAvatar(viewModel.currentUserId),
                    isVideo = ongoing.isVideo(),
                    isMuted = isCallMuted,
                    startedAtEpochMs = ongoing.answeredAtEpochMs.takeIf { it > 0L } ?: 0L
                )
            }
            incoming != null -> {
                val cid = incoming.callId.ifBlank { incoming.id }
                onUpdateLockScreenCallMode(true)
                CallStateBridge.setActiveCallInfo(null)
                CallForegroundService.showIncoming(
                    context = context,
                    callId = cid,
                    peerName = incoming.callerName.ifBlank { "Turaburane" },
                    peerAvatar = incoming.callerAvatar,
                    isVideo = incoming.isVideo()
                )
            }
            else -> {
                onUpdateLockScreenCallMode(false)
                CallStateBridge.setActiveCallInfo(null)
                CallForegroundService.stop(context)
            }
        }
    }

    // Handle external notification buttons (Accept, Decline, Hang up, Mute)
    LaunchedEffect(viewModel.currentUserId) {
        CallStateBridge.actions.collect { action ->
            val profile = latestMyProfile
            when (action.type) {
                CallActionType.ACCEPT -> {
                    viewModel.acceptCallById(action.callId)
                    CallStateBridge.setCallMinimized(false)
                }
                CallActionType.DECLINE -> {
                    viewModel.declineCallById(action.callId, profile)
                }
                CallActionType.HANGUP -> {
                    val current = latestActiveCall
                    if (current != null) {
                        viewModel.endCall(current, profile, 0L, false)
                    } else {
                        viewModel.declineCallById(action.callId, profile)
                    }
                }
                CallActionType.TOGGLE_MUTE -> {
                    CallStateBridge.setMuted(!CallStateBridge.isMuted.value)
                }
                CallActionType.OPEN_CALL -> {
                    viewModel.openCallById(action.callId)
                    CallStateBridge.setCallMinimized(false)
                }
            }
        }
    }

    // Route taps from Android device notifications and turaburane.vercel.app links straight to the right screen
    LaunchedEffect(pendingLaunch?.nonce, allProfiles.size) {
        val target = pendingLaunch ?: return@LaunchedEffect
        when (target.route) {
            "deeplink_post" -> if (target.postId.isNotBlank()) {
                viewModel.pushOverlay(OverlayScreen.PostDetail(target.postId))
                onLaunchConsumed()
            } else {
                onLaunchConsumed()
            }
            "deeplink_reel" -> {
                viewModel.pushOverlay(OverlayScreen.Reels(initialReelId = target.postId))
                onLaunchConsumed()
            }
            "deeplink_profile" -> {
                val handle = target.username.trim().removePrefix("@")
                if (handle.isBlank()) {
                    onLaunchConsumed()
                } else {
                    val matched = allProfiles.firstOrNull { it.username.equals(handle, ignoreCase = true) }
                    when {
                        matched != null && matched.userId == viewModel.currentUserId -> {
                            viewModel.selectTab(MainTab.PROFILE)
                            onLaunchConsumed()
                        }
                        matched != null -> {
                            viewModel.pushOverlay(OverlayScreen.UserProfileDetail(matched.userId))
                            onLaunchConsumed()
                        }
                        allProfiles.isNotEmpty() -> {
                            viewModel.showMessage("Profile @$handle not found")
                            onLaunchConsumed()
                        }
                        // Else wait for allProfiles to finish loading from Firestore
                    }
                }
            }
            TuraburaneNotifier.ROUTE_CALL -> {
                if (target.callId.isNotBlank()) {
                    if (target.autoAcceptCall) {
                        viewModel.acceptCallById(target.callId)
                    } else {
                        viewModel.openCallById(target.callId)
                    }
                    CallStateBridge.setCallMinimized(false)
                }
                onLaunchConsumed()
            }
            TuraburaneNotifier.ROUTE_POST -> {
                if (target.postId.isNotBlank()) {
                    viewModel.pushOverlay(OverlayScreen.PostDetail(target.postId))
                } else {
                    viewModel.pushOverlay(OverlayScreen.Notifications)
                }
                onLaunchConsumed()
            }
            TuraburaneNotifier.ROUTE_CHAT -> {
                if (target.actorId.isNotBlank()) {
                    viewModel.pushOverlay(
                        OverlayScreen.Chat(
                            otherUserId = target.actorId,
                            otherUsername = target.actorName.ifBlank { "Chat" },
                            otherAvatar = target.actorAvatar
                        )
                    )
                } else {
                    viewModel.selectTab(MainTab.CHATS)
                }
                onLaunchConsumed()
            }
            TuraburaneNotifier.ROUTE_PROFILE -> {
                if (target.actorId.isNotBlank()) {
                    viewModel.pushOverlay(OverlayScreen.UserProfileDetail(target.actorId))
                } else {
                    viewModel.pushOverlay(OverlayScreen.Notifications)
                }
                onLaunchConsumed()
            }
            else -> {
                viewModel.pushOverlay(OverlayScreen.Notifications)
                onLaunchConsumed()
            }
        }
    }

    val shareTextExternally: (String) -> Unit = { body ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share via"))
    }

    val toggleThemeAction: () -> Unit = {
        settingsStore.update {
            it.copy(themeMode = if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
        }
    }

    if (currentOverlay == OverlayScreen.None && activeTab != MainTab.HOME) {
        BackHandler { viewModel.selectTab(MainTab.HOME) }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    if (drawerState.isOpen) {
        BackHandler { scope.launch { drawerState.close() } }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isMediumScreen = maxWidth >= 600.dp && maxWidth < 840.dp
        val isLargeScreen = maxWidth >= 840.dp
        val useRail = maxWidth >= 600.dp

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isLargeScreen && !isInPipMode && currentOverlay == OverlayScreen.None && activeTab != MainTab.CREATE,
            drawerContent = {
                AppSidebarDrawerContent(
                    currentProfile = myProfile,
                    activeTab = activeTab,
                    unreadChatsCount = unreadChatsCount,
                    hasUnreadNotifications = hasUnreadNotifications,
                    onSelectUpdates = {
                        scope.launch { drawerState.close() }
                        viewModel.selectTab(MainTab.HOME)
                    },
                    onSelectExplore = {
                        scope.launch { drawerState.close() }
                        viewModel.selectTab(MainTab.EXPLORE)
                    },
                    onSelectReels = {
                        scope.launch { drawerState.close() }
                        viewModel.pushOverlay(OverlayScreen.Reels())
                    },
                    onSelectCreatePost = {
                        scope.launch { drawerState.close() }
                        createInitialMode = CreateMode.POST
                        viewModel.selectTab(MainTab.CREATE)
                    },
                    onSelectCreateStory = {
                        scope.launch { drawerState.close() }
                        createInitialMode = CreateMode.STORY
                        viewModel.selectTab(MainTab.CREATE)
                    },
                    onSelectCreateReel = {
                        scope.launch { drawerState.close() }
                        createInitialMode = CreateMode.REEL
                        viewModel.selectTab(MainTab.CREATE)
                    },
                    onSelectChats = {
                        scope.launch { drawerState.close() }
                        viewModel.selectTab(MainTab.CHATS)
                    },
                    onSelectGroups = {
                        scope.launch { drawerState.close() }
                        viewModel.pushOverlay(OverlayScreen.MurabureHub)
                    },
                    onSelectActivity = {
                        scope.launch { drawerState.close() }
                        viewModel.pushOverlay(OverlayScreen.Notifications)
                    },
                    onSelectSaved = {
                        scope.launch { drawerState.close() }
                        viewModel.pushOverlay(OverlayScreen.SavedPosts)
                    },
                    onSelectVerified = {
                        scope.launch { drawerState.close() }
                        viewModel.pushOverlay(OverlayScreen.BadgeSubscription)
                    },
                    onSelectEditProfile = {
                        scope.launch { drawerState.close() }
                        viewModel.pushOverlay(OverlayScreen.EditProfile)
                    },
                    onSelectProfile = {
                        scope.launch { drawerState.close() }
                        viewModel.selectTab(MainTab.PROFILE)
                    },
                    onSelectSettings = {
                        scope.launch { drawerState.close() }
                        viewModel.pushOverlay(OverlayScreen.Settings)
                    },
                    onSwitchAccount = {
                        scope.launch { drawerState.close() }
                        showAccountSwitcher = true
                    },
                    onToggleTheme = {
                        scope.launch { drawerState.close() }
                        toggleThemeAction()
                    },
                    onSignOut = {
                        scope.launch { drawerState.close() }
                        onSignOutActiveAccount()
                    }
                )
            }
        ) {
        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = if (!useRail && currentOverlay == OverlayScreen.None && activeTab != MainTab.CREATE) {
                        Modifier
                            .navigationBarsPadding()
                            .padding(bottom = 66.dp)
                    } else {
                        Modifier.navigationBarsPadding()
                    }
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isLargeScreen && !isInPipMode && currentOverlay == OverlayScreen.None && activeTab != MainTab.CREATE) {
                        // Left-aligned sidebar for large screens with core navigation only
                        Row(
                            modifier = Modifier
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(228.dp)
                                    .fillMaxHeight()
                                    .statusBarsPadding()
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val refreshTransition = rememberInfiniteTransition(label = "sidebar_refresh")
                                val refreshAngle by refreshTransition.animateFloat(
                                    initialValue = 0f,
                                    targetValue = 360f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(durationMillis = 800, easing = LinearEasing),
                                        repeatMode = RepeatMode.Restart
                                    ),
                                    label = "sidebar_refresh_angle"
                                )
                                @Composable
                                fun SidebarRow(
                                    label: String,
                                    selected: Boolean,
                                    testTag: String,
                                    badgeCount: Int = 0,
                                    showDot: Boolean = false,
                                    onClick: () -> Unit,
                                    leadingIcon: @Composable () -> Unit
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)
                                                else androidx.compose.ui.graphics.Color.Transparent
                                            )
                                            .clickable(onClick = onClick)
                                            .padding(horizontal = 12.dp)
                                            .testTag(testTag),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Start
                                    ) {
                                        Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                                            leadingIcon()
                                            if (showDot && badgeCount == 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(HeartRed)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (badgeCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(HeartRed)
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = androidx.compose.ui.graphics.Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))

                                SidebarRow(
                                    label = stringResource(R.string.nav_home),
                                    selected = activeTab == MainTab.HOME,
                                    testTag = "sidebar_nav_updates",
                                    onClick = {
                                        if (activeTab == MainTab.HOME) viewModel.refreshFeed()
                                        else viewModel.selectTab(MainTab.HOME)
                                    },
                                    leadingIcon = {
                                        if (activeTab == MainTab.HOME && isRefreshingFeed) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = "Refreshing updates",
                                                modifier = Modifier.size(24.dp).rotate(refreshAngle)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (activeTab == MainTab.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
                                                contentDescription = stringResource(R.string.nav_home),
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                )
                                SidebarRow(
                                    label = stringResource(R.string.nav_explore),
                                    selected = activeTab == MainTab.EXPLORE,
                                    testTag = "sidebar_nav_explore",
                                    onClick = { viewModel.selectTab(MainTab.EXPLORE) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (activeTab == MainTab.EXPLORE) Icons.Rounded.Explore else Icons.Outlined.Explore,
                                            contentDescription = stringResource(R.string.nav_explore),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                )
                                SidebarRow(
                                    label = stringResource(R.string.nav_reels),
                                    selected = false,
                                    testTag = "sidebar_nav_reels",
                                    onClick = { viewModel.pushOverlay(OverlayScreen.Reels()) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_reels),
                                            contentDescription = stringResource(R.string.nav_reels),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                )
                                SidebarRow(
                                    label = stringResource(R.string.nav_create),
                                    selected = activeTab == MainTab.CREATE,
                                    testTag = "sidebar_nav_create",
                                    onClick = {
                                        createInitialMode = CreateMode.POST
                                        viewModel.selectTab(MainTab.CREATE)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.AddBox,
                                            contentDescription = stringResource(R.string.nav_create),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                )
                                SidebarRow(
                                    label = stringResource(R.string.nav_chats),
                                    selected = activeTab == MainTab.CHATS,
                                    badgeCount = if (activeTab != MainTab.CHATS) unreadChatsCount else 0,
                                    testTag = "sidebar_nav_chats",
                                    onClick = { viewModel.selectTab(MainTab.CHATS) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_chat_nav),
                                            contentDescription = stringResource(R.string.nav_chats),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                )
                                SidebarRow(
                                    label = stringResource(R.string.nav_groups),
                                    selected = false,
                                    testTag = "sidebar_nav_murabure",
                                    onClick = { viewModel.pushOverlay(OverlayScreen.MurabureHub) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Groups,
                                            contentDescription = stringResource(R.string.nav_groups),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                )
                                SidebarRow(
                                    label = stringResource(R.string.nav_activity),
                                    selected = false,
                                    showDot = hasUnreadNotifications,
                                    testTag = "sidebar_nav_activity",
                                    onClick = { viewModel.pushOverlay(OverlayScreen.Notifications) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Notifications,
                                            contentDescription = stringResource(R.string.nav_activity),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                )
                                val profileSelected = activeTab == MainTab.PROFILE
                                SidebarRow(
                                    label = stringResource(R.string.nav_profile),
                                    selected = profileSelected,
                                    testTag = "nav_profile",
                                    onClick = { viewModel.selectTab(MainTab.PROFILE) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .border(
                                                    width = if (profileSelected) 1.8.dp else 1.dp,
                                                    color = if (profileSelected) MaterialTheme.colorScheme.onBackground
                                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                    shape = CircleShape
                                                )
                                                .padding(1.5.dp)
                                                .clip(CircleShape)
                                        ) {
                                            UserAvatar(
                                                avatarData = myProfile.avatarData,
                                                username = myProfile.username,
                                                size = 23.dp
                                            )
                                        }
                                    }
                                )
                            }
                            VerticalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    } else if (isMediumScreen && !isInPipMode && currentOverlay == OverlayScreen.None && activeTab != MainTab.CREATE) {
                        val railColors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onBackground,
                            selectedTextColor = MaterialTheme.colorScheme.onBackground,
                            indicatorColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
                        )
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .statusBarsPadding()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                FLOATING_NAV_ITEMS.filter { it.tab != MainTab.PROFILE }.forEach { meta ->
                                    val selected = activeTab == meta.tab
                                    val showRefreshIcon = meta.tab == MainTab.HOME && isRefreshingFeed
                                    val refreshTransition = rememberInfiniteTransition(label = "rail_refresh")
                                    val refreshAngle by refreshTransition.animateFloat(
                                        initialValue = 0f,
                                        targetValue = 360f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(durationMillis = 800, easing = LinearEasing),
                                            repeatMode = RepeatMode.Restart
                                        ),
                                        label = "rail_refresh_angle"
                                    )
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            if (meta.tab == MainTab.HOME && activeTab == MainTab.HOME) {
                                                viewModel.refreshFeed()
                                            } else {
                                                if (meta.tab == MainTab.CREATE) createInitialMode = CreateMode.POST
                                                viewModel.selectTab(meta.tab)
                                            }
                                        },
                                        icon = {
                                            Box {
                                                if (showRefreshIcon) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Refresh,
                                                        contentDescription = "Refreshing updates",
                                                        modifier = Modifier
                                                            .size(24.dp)
                                                            .rotate(refreshAngle)
                                                    )
                                                } else {
                                                    val drawableRes = if (selected) meta.selectedIconRes ?: meta.iconRes else meta.iconRes
                                                    val vectorIcon = if (selected) meta.selectedIcon ?: meta.icon else meta.icon
                                                    if (drawableRes != null) {
                                                        Icon(
                                                            painter = painterResource(id = drawableRes),
                                                            contentDescription = stringResource(meta.labelRes),
                                                            modifier = Modifier.size(if (meta.tab == MainTab.CREATE) 28.dp else 24.dp)
                                                        )
                                                    } else if (vectorIcon != null) {
                                                        Icon(
                                                            imageVector = vectorIcon,
                                                            contentDescription = stringResource(meta.labelRes)
                                                        )
                                                    }
                                                }
                                                if (meta.tab == MainTab.CHATS && unreadChatsCount > 0 && !selected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(HeartRed)
                                                    )
                                                }
                                            }
                                        },
                                        label = { Text(stringResource(meta.labelRes)) },
                                        colors = railColors,
                                        modifier = Modifier.testTag(meta.testTag)
                                    )
                                    if (meta.tab == MainTab.EXPLORE) {
                                        NavigationRailItem(
                                            selected = false,
                                            onClick = { viewModel.pushOverlay(OverlayScreen.Reels()) },
                                            icon = {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_reels),
                                                    contentDescription = stringResource(R.string.nav_reels),
                                                    modifier = Modifier.size(23.dp)
                                                )
                                            },
                                            label = { Text(stringResource(R.string.nav_reels)) },
                                            colors = railColors,
                                            modifier = Modifier.testTag("rail_nav_reels")
                                        )
                                    }
                                }
                                NavigationRailItem(
                                    selected = false,
                                    onClick = { viewModel.pushOverlay(OverlayScreen.MurabureHub) },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Groups,
                                            contentDescription = stringResource(R.string.nav_groups)
                                        )
                                    },
                                    label = { Text(stringResource(R.string.nav_groups)) },
                                    colors = railColors,
                                    modifier = Modifier.testTag("rail_nav_groups")
                                )
                                NavigationRailItem(
                                    selected = false,
                                    onClick = { viewModel.pushOverlay(OverlayScreen.Notifications) },
                                    icon = {
                                        Box {
                                            Icon(
                                                imageVector = Icons.Outlined.Notifications,
                                                contentDescription = stringResource(R.string.nav_activity)
                                            )
                                            if (hasUnreadNotifications) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(HeartRed)
                                                )
                                            }
                                        }
                                    },
                                    label = { Text(stringResource(R.string.nav_activity)) },
                                    colors = railColors,
                                    modifier = Modifier.testTag("rail_nav_activity")
                                )
                                val profileSelected = activeTab == MainTab.PROFILE
                                NavigationRailItem(
                                    selected = profileSelected,
                                    onClick = { viewModel.selectTab(MainTab.PROFILE) },
                                    icon = {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .border(
                                                    width = if (profileSelected) 1.8.dp else 1.dp,
                                                    color = if (profileSelected) MaterialTheme.colorScheme.onBackground
                                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                    shape = CircleShape
                                                )
                                                .padding(1.5.dp)
                                                .clip(CircleShape)
                                        ) {
                                            UserAvatar(
                                                avatarData = myProfile.avatarData,
                                                username = myProfile.username,
                                                size = 25.dp
                                            )
                                        }
                                    },
                                    label = { Text(stringResource(R.string.nav_profile)) },
                                    colors = railColors,
                                    modifier = Modifier.testTag("nav_profile")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        val tabModifier = if (activeTab == MainTab.CHATS) Modifier else Modifier.statusBarsPadding()
                        Crossfade(targetState = activeTab, label = "tab_crossfade") { tab ->
                            when (tab) {
                                MainTab.HOME -> HomeScreen(
                                    currentProfile = myProfile,
                                    postsState = postsState,
                                    storiesState = storiesState,
                                    likedPostIds = likedPostIds,
                                    reuppedPostIds = myReupIds,
                                    savedPostIds = savedPostIds,
                                    seenStoryIds = seenStoryIds,
                                    followingIds = followingIds,
                                    hasUnreadNotifications = hasUnreadNotifications,
                                    unreadNotificationsCount = unreadNotificationsCount,
                                    unreadChatsCount = unreadChatsCount,
                                    onReelsClick = { viewModel.pushOverlay(OverlayScreen.Reels()) },
                                    onNotificationsClick = { viewModel.pushOverlay(OverlayScreen.Notifications) },
                                    onMessagesClick = { viewModel.selectTab(MainTab.CHATS) },
                                    onCreateStoryClick = {
                                        createInitialMode = CreateMode.STORY
                                        viewModel.selectTab(MainTab.CREATE)
                                    },
                                    onCreatePostClick = {
                                        createInitialMode = CreateMode.POST
                                        viewModel.selectTab(MainTab.CREATE)
                                    },
                                    onOpenStoryViewer = { authorId ->
                                        viewModel.pushOverlay(OverlayScreen.StoryViewer(authorId))
                                    },
                                    onAuthorClick = { uid ->
                                        if (uid == viewModel.currentUserId) viewModel.selectTab(MainTab.PROFILE)
                                        else viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid))
                                    },
                                    onLikeToggle = { post -> viewModel.toggleLike(post, myProfile) },
                                    onDoubleTapLike = { post ->
                                        if (!likedPostIds.contains(post.id)) {
                                            viewModel.toggleLike(post, myProfile)
                                        }
                                    },
                                    onCommentClick = { post -> viewModel.openComments(post.id) },
                                    onShareClick = { post -> pendingShareTarget = ShareTarget.PostOrReel(post) },
                                    onReupToggle = { post -> viewModel.toggleReup(post, myProfile) },
                                    onSaveToggle = { post -> viewModel.toggleSave(post.id) },
                                    onEditPost = { post -> viewModel.pushOverlay(OverlayScreen.EditPost(post.id)) },
                                    onDeletePost = { post -> viewModel.deletePost(post) },
                                    onRecordWatch = { post -> viewModel.recordWatch(post) },
                                    onOpenReel = { post -> viewModel.pushOverlay(OverlayScreen.Reels(initialReelId = post.id)) },
                                    isRefreshing = isRefreshingFeed,
                                    feedRefreshSeed = feedRefreshSeed,
                                    onRefresh = { viewModel.refreshFeed() },
                                    hideLikeCounts = appSettings.hideLikeCounts,
                                    autoPlayVideos = appSettings.autoPlayVideos,
                                    externalMuted = isGlobalMediaMuted,
                                    onGlobalMuteChange = setGlobalMediaMuted,
                                    verifiedUserIds = verifiedUserIds,
                                    onMenuClick = if (isLargeScreen) null else {
                                        { scope.launch { drawerState.open() } }
                                    },
                                    showMenuAsMoreVert = isMediumScreen,
                                    showPasswordReminder = !hasAccountPassword && !passwordReminderDismissed,
                                    onSetPasswordClick = { viewModel.pushOverlay(OverlayScreen.PasswordAndSecurity) },
                                    onDismissPasswordReminder = { passwordReminderDismissed = true },
                                    modifier = tabModifier
                                )

                                MainTab.EXPLORE -> ExploreScreen(
                                    currentUserId = viewModel.currentUserId,
                                    profilesState = profilesState,
                                    postsState = postsState,
                                    followingIds = followingIds,
                                    followerIds = myFollowerIds,
                                    onFollowToggle = { uid -> viewModel.toggleFollow(uid, myProfile) },
                                    onUserClick = { uid ->
                                        if (uid == viewModel.currentUserId) viewModel.selectTab(MainTab.PROFILE)
                                        else viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid))
                                    },
                                    onPostClick = { postId -> viewModel.pushOverlay(OverlayScreen.PostDetail(postId)) },
                                    modifier = tabModifier
                                )

                                MainTab.CREATE -> CreateScreen(
                                    isPublishing = isPublishing,
                                    publishError = publishError,
                                    initialMode = createInitialMode,
                                    onClose = { viewModel.selectTab(MainTab.HOME) },
                                    onClearError = { viewModel.clearPublishError() },
                                    onPublishPost = { mediaData, mediaType, caption, location, category, audio, filter, videoData, localVideoUri, videoDurationMs, extraMedia, music, reset ->
                                        viewModel.publishPost(
                                            author = myProfile,
                                            mediaData = mediaData,
                                            mediaType = mediaType,
                                            caption = caption,
                                            location = location,
                                            category = category,
                                            audioTrack = audio,
                                            filterName = filter,
                                            videoData = videoData,
                                            localVideoUri = localVideoUri,
                                            videoDurationMs = videoDurationMs,
                                            extraMedia = extraMedia,
                                            music = music,
                                            onComplete = reset
                                        )
                                    },
                                    onPublishStory = { mediaData, caption, filter, mediaType, videoData, localVideoUri, videoDurationMs, music, reset ->
                                        viewModel.publishStory(
                                            author = myProfile,
                                            mediaData = mediaData,
                                            caption = caption,
                                            filterName = filter,
                                            mediaType = mediaType,
                                            videoData = videoData,
                                            localVideoUri = localVideoUri,
                                            videoDurationMs = videoDurationMs,
                                            music = music,
                                            onComplete = reset
                                        )
                                    }
                                )

                                MainTab.CHATS -> MessagesScreen(
                                    currentProfile = myProfile,
                                    conversationsState = conversationsState,
                                    notesState = notesState,
                                    allUsers = allProfiles,
                                    onBack = null,
                                    hasBottomNav = !useRail,
                                    onSaveNote = { text -> viewModel.saveNote(myProfile, text) },
                                    onDeleteNote = { viewModel.deleteNote() },
                                    onReplyToNote = { note, replyText ->
                                        viewModel.sendMessage(
                                            sender = myProfile,
                                            otherUserId = note.userId,
                                            otherUsername = note.username,
                                            otherAvatar = note.avatarData,
                                            text = replyText
                                        )
                                        viewModel.showMessage("Reply sent to @${note.username}")
                                    },
                                    onOpenChat = { uid, name, avatar ->
                                        val convId = com.example.data.MediaUtils.deterministicConversationId(viewModel.currentUserId, uid)
                                        if (appSettings.hiddenConversationIds.contains(convId)) {
                                            settingsStore.update { it.copy(hiddenConversationIds = it.hiddenConversationIds - convId) }
                                        }
                                        viewModel.pushOverlay(OverlayScreen.Chat(uid, name, avatar))
                                    },
                                    onOpenGroupChat = { convId ->
                                        if (appSettings.hiddenConversationIds.contains(convId)) {
                                            settingsStore.update { it.copy(hiddenConversationIds = it.hiddenConversationIds - convId) }
                                        }
                                        viewModel.pushOverlay(OverlayScreen.GroupChat(convId))
                                    },
                                    onCreateGroupChat = { members, groupName ->
                                        viewModel.createGroupChat(
                                            creator = myProfile,
                                            members = members,
                                            groupName = groupName,
                                            onCreated = { convId ->
                                                viewModel.pushOverlay(OverlayScreen.GroupChat(convId))
                                            }
                                        )
                                    },
                                    onOpenMurabure = {
                                        viewModel.pushOverlay(OverlayScreen.MurabureHub)
                                    },
                                    activeStories = allStories,
                                    seenStoryIds = seenStoryIds,
                                    mutedConversationIds = appSettings.mutedConversationIds,
                                    pinnedConversationIds = appSettings.pinnedConversationIds,
                                    hiddenConversationIds = appSettings.hiddenConversationIds,
                                    onMarkAsRead = { otherUid ->
                                        viewModel.markChatSeen(otherUid)
                                        viewModel.showMessage("Marked as read")
                                    },
                                    onMarkAsUnread = { otherUid ->
                                        viewModel.markChatUnread(otherUid)
                                        viewModel.showMessage("Marked as unread")
                                    },
                                    onToggleMuteChat = { convId ->
                                        val nowMuted = !appSettings.mutedConversationIds.contains(convId)
                                        settingsStore.update {
                                            it.copy(
                                                mutedConversationIds = if (nowMuted) it.mutedConversationIds + convId
                                                else it.mutedConversationIds - convId
                                            )
                                        }
                                        viewModel.showMessage(if (nowMuted) "Chat muted" else "Chat unmuted")
                                    },
                                    onTogglePinChat = { convId ->
                                        val nowPinned = !appSettings.pinnedConversationIds.contains(convId)
                                        settingsStore.update {
                                            it.copy(
                                                pinnedConversationIds = if (nowPinned) it.pinnedConversationIds + convId
                                                else it.pinnedConversationIds - convId
                                            )
                                        }
                                        viewModel.showMessage(if (nowPinned) "Chat pinned" else "Chat unpinned")
                                    },
                                    onDeleteChat = { convId ->
                                        settingsStore.update {
                                            it.copy(
                                                hiddenConversationIds = it.hiddenConversationIds + convId,
                                                pinnedConversationIds = it.pinnedConversationIds - convId
                                            )
                                        }
                                        viewModel.showMessage("Chat removed from your inbox")
                                    },
                                    onViewProfile = { uid ->
                                        if (uid == viewModel.currentUserId) viewModel.selectTab(MainTab.PROFILE)
                                        else viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid))
                                    }
                                )

                                MainTab.PROFILE -> ProfileScreen(
                                    profile = myProfile,
                                    isOwnProfile = true,
                                    allPosts = allPosts,
                                    savedPostIds = savedPostIds,
                                    reuppedPostIds = myReupIds,
                                    playlists = myPlaylists,
                                    highlights = myHighlights,
                                    isFollowing = false,
                                    followsYou = false,
                                    followingIds = followingIds,
                                    followerIds = myFollowerIds,
                                    suggestedUsers = allProfiles.filter { it.userId != viewModel.currentUserId }.take(12),
                                    hasActiveStory = hasActiveStoryFor(viewModel.currentUserId),
                                    storySeen = isStorySeenFor(viewModel.currentUserId),
                                    onCreatePostClick = {
                                        createInitialMode = CreateMode.POST
                                        viewModel.selectTab(MainTab.CREATE)
                                    },
                                    onCreateStoryClick = {
                                        createInitialMode = CreateMode.STORY
                                        viewModel.selectTab(MainTab.CREATE)
                                    },
                                    onEditProfileClick = { viewModel.pushOverlay(OverlayScreen.EditProfile) },
                                    onShareProfileClick = {
                                        shareTextExternally("Follow @${myProfile.username} on Turaburane!\nhttps://turaburane.vercel.app/profile/${myProfile.username}")
                                    },
                                    onFollowToggle = {},
                                    onFollowUserToggle = { uid -> viewModel.toggleFollow(uid, myProfile) },
                                    onUserClick = { uid ->
                                        viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid))
                                    },
                                    onMessageClick = {},
                                    onFollowersClick = {
                                        viewModel.pushOverlay(OverlayScreen.FollowList(myProfile.userId, showFollowers = true))
                                    },
                                    onFollowingClick = {
                                        viewModel.pushOverlay(OverlayScreen.FollowList(myProfile.userId, showFollowers = false))
                                    },
                                    onStoryRingClick = {
                                        viewModel.pushOverlay(OverlayScreen.StoryViewer(myProfile.userId))
                                    },
                                    onHighlightClick = { h -> viewModel.pushOverlay(OverlayScreen.HighlightViewer(h)) },
                                    onAddHighlight = { title, cover, caption ->
                                        viewModel.addHighlight(title, cover, cover, caption)
                                    },
                                    onPostClick = { postId -> viewModel.pushOverlay(OverlayScreen.PostDetail(postId)) },
                                    onCreatePlaylist = { title, desc -> viewModel.createPlaylist(title, desc) },
                                    onUpdatePlaylist = { id, title, desc -> viewModel.updatePlaylist(id, title, desc) },
                                    onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                                    onOpenPlaylist = { pl ->
                                        viewModel.pushOverlay(OverlayScreen.PlaylistDetail(myProfile.userId, pl.id))
                                    },
                                    onOpenSettings = { viewModel.pushOverlay(OverlayScreen.Settings) },
                                    onOpenBadgeSubscription = { viewModel.pushOverlay(OverlayScreen.BadgeSubscription) },
                                    onOpenAccountSwitcher = { showAccountSwitcher = true },
                                    onToggleTheme = toggleThemeAction,
                                    onSignOutClick = { onSignOutActiveAccount() },
                                    modifier = tabModifier
                                )
                            }
                        }

                        // Full-screen Overlays
                        when (val overlay = currentOverlay) {
                            OverlayScreen.None -> Unit
                            is OverlayScreen.Reels -> ReelsScreen(
                                postsState = postsState,
                                currentUserId = viewModel.currentUserId,
                                likedPostIds = likedPostIds,
                                savedPostIds = savedPostIds,
                                followingIds = followingIds,
                                followerIds = myFollowerIds,
                                verifiedUserIds = verifiedUserIds,
                                initialReelId = overlay.initialReelId,
                                playlistReelIds = overlay.playlistReelIds,
                                playlistTitle = overlay.playlistTitle,
                                reuppedPostIds = myReupIds,
                                playlists = myPlaylists,
                                notInterestedPostIds = appSettings.notInterestedPostIds,
                                onLikeToggle = { post -> viewModel.toggleLike(post, myProfile) },
                                onDoubleTapLike = { post ->
                                    if (!likedPostIds.contains(post.id)) {
                                        viewModel.toggleLike(post, myProfile)
                                    }
                                },
                                onCommentClick = { post -> viewModel.openComments(post.id) },
                                onShareClick = { post -> pendingShareTarget = ShareTarget.PostOrReel(post) },
                                onReupToggle = { post -> viewModel.toggleReup(post, myProfile) },
                                onToggleReelInPlaylist = { pl, reel -> viewModel.toggleReelInPlaylist(pl, reel) },
                                onCreatePlaylistWithReel = { title, desc, reel ->
                                    viewModel.createPlaylist(title, desc, initialReel = reel)
                                },
                                onRecordWatch = { post -> viewModel.recordWatch(post) },
                                onCopyLink = { url ->
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Turaburane", url))
                                    viewModel.showMessage("Link copied to clipboard")
                                },
                                onSaveToggle = { post -> viewModel.toggleSave(post.id) },
                                onFollowToggle = { uid -> viewModel.toggleFollow(uid, myProfile) },
                                onAuthorClick = { uid ->
                                    viewModel.popOverlay()
                                    if (uid == viewModel.currentUserId) viewModel.selectTab(MainTab.PROFILE)
                                    else viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid))
                                },
                                onEditPost = { post -> viewModel.pushOverlay(OverlayScreen.EditPost(post.id)) },
                                onDeletePost = { post -> viewModel.deletePost(post) },
                                onMarkNotInterested = { post ->
                                    settingsStore.update { it.copy(notInterestedPostIds = it.notInterestedPostIds + post.id) }
                                    viewModel.showMessage(context.getString(R.string.reels_options_hidden))
                                },
                                onReportReel = {
                                    viewModel.showMessage(context.getString(R.string.reels_options_reported))
                                },
                                onCreateReelClick = {
                                    createInitialMode = CreateMode.REEL
                                    viewModel.selectTab(MainTab.CREATE)
                                },
                                onBack = { viewModel.popOverlay() },
                                hasBottomNav = false,
                                autoPlayVideos = appSettings.autoPlayVideos,
                                externalMuted = isGlobalMediaMuted,
                                onMuteChange = setGlobalMediaMuted,
                                isInPipMode = isInPipMode,
                                activeAudioPostId = activeReelAudio?.postId,
                                isAudioPlaying = activeReelAudio?.isPlaying == true,
                                isAudioLoading = activeReelAudio?.isLoading == true,
                                onTogglePlayAsAudio = { reel ->
                                    if (activeReelAudio?.postId == reel.id) {
                                        ReelAudioManager.stop(context)
                                    } else {
                                        val started = ReelAudioManager.startForReel(context, reel)
                                        if (started) {
                                            viewModel.showMessage(context.getString(R.string.reels_audio_mode_active))
                                        } else {
                                            viewModel.showMessage(context.getString(R.string.reels_audio_no_source))
                                        }
                                    }
                                },
                                onToggleAudioPlayPause = { ReelAudioManager.togglePlayPause(context) },
                                onAudioMuteChanged = setGlobalMediaMuted,
                                onEnterPip = { requestReelPip() }
                            )
                            OverlayScreen.Notifications -> NotificationsScreen(
                                notificationsState = notificationsState,
                                allPosts = allPosts,
                                followingIds = followingIds,
                                verifiedUserIds = verifiedUserIds,
                                onBack = { viewModel.popOverlay() },
                                onUserClick = { uid -> viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid)) },
                                onPostClick = { postId -> viewModel.pushOverlay(OverlayScreen.PostDetail(postId)) },
                                onOpenChat = { uid, name, avatar ->
                                    viewModel.pushOverlay(OverlayScreen.Chat(uid, name, avatar))
                                },
                                onFollowToggle = { uid -> viewModel.toggleFollow(uid, myProfile) },
                                onMarkSeen = { viewModel.markNotificationsSeen(it) }
                            )
                            OverlayScreen.Messages -> MessagesScreen(
                                currentProfile = myProfile,
                                conversationsState = conversationsState,
                                notesState = notesState,
                                allUsers = allProfiles,
                                onBack = { viewModel.popOverlay() },
                                onSaveNote = { text -> viewModel.saveNote(myProfile, text) },
                                onDeleteNote = { viewModel.deleteNote() },
                                onReplyToNote = { note, replyText ->
                                    viewModel.sendMessage(
                                        sender = myProfile,
                                        otherUserId = note.userId,
                                        otherUsername = note.username,
                                        otherAvatar = note.avatarData,
                                        text = replyText
                                    )
                                    viewModel.showMessage("Reply sent to @${note.username}")
                                },
                                onOpenChat = { uid, name, avatar ->
                                    viewModel.pushOverlay(OverlayScreen.Chat(uid, name, avatar))
                                },
                                onOpenGroupChat = { convId ->
                                    viewModel.pushOverlay(OverlayScreen.GroupChat(convId))
                                },
                                onCreateGroupChat = { members, groupName ->
                                    viewModel.createGroupChat(
                                        creator = myProfile,
                                        members = members,
                                        groupName = groupName,
                                        onCreated = { convId ->
                                            viewModel.pushOverlay(OverlayScreen.GroupChat(convId))
                                        }
                                    )
                                },
                                onOpenMurabure = {
                                    viewModel.pushOverlay(OverlayScreen.MurabureHub)
                                },
                                activeStories = allStories,
                                seenStoryIds = seenStoryIds
                            )
                            is OverlayScreen.GroupChat -> {
                                val groupConv = conversations.firstOrNull { it.id == overlay.conversationId }
                                if (groupConv != null) {
                                    GroupChatScreen(
                                        currentProfile = myProfile,
                                        conversation = groupConv,
                                        messagesState = activeMessagesState,
                                        allPosts = allPosts,
                                        allUsers = allProfiles,
                                        onBack = { viewModel.popOverlay() },
                                        onMemberClick = { uid ->
                                            if (uid == viewModel.currentUserId) {
                                                viewModel.popOverlay()
                                                viewModel.selectTab(MainTab.PROFILE)
                                            } else {
                                                viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid))
                                            }
                                        },
                                        onPostClick = { postId -> viewModel.pushOverlay(OverlayScreen.PostDetail(postId)) },
                                        onSendMessage = { text, attachment ->
                                            viewModel.sendGroupMessage(
                                                conversationId = groupConv.id,
                                                sender = myProfile,
                                                text = text,
                                                attachment = attachment
                                            )
                                        },
                                        onDeleteMessage = { msgId ->
                                            viewModel.deleteGroupMessage(groupConv.id, msgId)
                                        },
                                        onRenameGroup = { newName ->
                                            viewModel.renameGroupChat(groupConv.id, newName)
                                        },
                                        onAddMembers = { members ->
                                            viewModel.addMembersToGroup(groupConv.id, members)
                                        },
                                        onRemoveMember = { memberId, isSelf ->
                                            viewModel.leaveOrRemoveGroupMember(
                                                conversationId = groupConv.id,
                                                memberId = memberId,
                                                isSelf = isSelf,
                                                onLeft = { viewModel.popOverlay() }
                                            )
                                        },
                                        onShowToast = { msg -> viewModel.showMessage(msg) }
                                    )
                                } else {
                                    LaunchedEffect(overlay.conversationId) {
                                        viewModel.popOverlay()
                                    }
                                }
                            }
                            OverlayScreen.MurabureHub -> MurabureHubScreen(
                                currentUserId = viewModel.currentUserId,
                                groupsState = murabureGroupsState,
                                onBack = { viewModel.popOverlay() },
                                onOpenGroup = { gid ->
                                    viewModel.pushOverlay(OverlayScreen.MurabureChat(gid))
                                },
                                onCreateGroup = { name, desc, password, code, alias, onCreated ->
                                    viewModel.createMurabureGroup(
                                        groupName = name,
                                        description = desc,
                                        rawPassword = password,
                                        customReferralCode = code,
                                        creatorAlias = alias,
                                        onCreated = onCreated
                                    )
                                },
                                onJoinGroup = { code, password, alias, onJoined, onError ->
                                    viewModel.joinMurabureByCode(
                                        code = code,
                                        password = password,
                                        alias = alias,
                                        onJoined = onJoined,
                                        onError = onError
                                    )
                                },
                                onShowToast = { msg -> viewModel.showMessage(msg) }
                            )
                            is OverlayScreen.MurabureChat -> {
                                val murabureGroups = (murabureGroupsState as? UiState.Success)?.data.orEmpty()
                                val group = murabureGroups.firstOrNull { it.id == overlay.groupId }
                                if (group != null) {
                                    MurabureChatScreen(
                                        currentUserId = viewModel.currentUserId,
                                        group = group,
                                        messagesState = activeMurabureMessagesState,
                                        onBack = { viewModel.popOverlay() },
                                        onSendMessage = { alias, color, text, attachment ->
                                            viewModel.sendMurabureMessage(
                                                groupId = group.id,
                                                alias = alias,
                                                color = color,
                                                text = text,
                                                attachment = attachment
                                            )
                                        },
                                        onDeleteMessage = { msgId ->
                                            viewModel.deleteMurabureMessage(group.id, msgId)
                                        },
                                        onUpdateSettings = { name, desc, newPassword, clearPassword, regenerateCode ->
                                            viewModel.updateMurabureSettings(
                                                group = group,
                                                newName = name,
                                                newDescription = desc,
                                                newPassword = newPassword,
                                                clearPassword = clearPassword,
                                                regenerateCode = regenerateCode
                                            )
                                        },
                                        onUpdateAlias = { alias ->
                                            viewModel.updateMurabureAlias(group.id, alias)
                                        },
                                        onLeaveGroup = {
                                            viewModel.leaveMurabureGroup(group.id) {
                                                viewModel.popOverlay()
                                            }
                                        },
                                        onDeleteGroup = {
                                            viewModel.deleteMurabureGroup(group) {
                                                viewModel.popOverlay()
                                            }
                                        },
                                        onShowToast = { msg -> viewModel.showMessage(msg) }
                                    )
                                } else {
                                    LaunchedEffect(overlay.groupId) {
                                        viewModel.popOverlay()
                                    }
                                }
                            }
                            is OverlayScreen.Chat -> ChatScreen(
                                currentUserId = viewModel.currentUserId,
                                otherUsername = overlay.otherUsername,
                                otherAvatar = overlay.otherAvatar,
                                messagesState = activeMessagesState,
                                allPosts = allPosts,
                                allUsers = allProfiles,
                                onBack = { viewModel.popOverlay() },
                                onOtherUserClick = {
                                    viewModel.pushOverlay(OverlayScreen.UserProfileDetail(overlay.otherUserId))
                                },
                                onPostClick = { postId -> viewModel.pushOverlay(OverlayScreen.PostDetail(postId)) },
                                onSendMessage = { text ->
                                    viewModel.sendMessage(
                                        sender = myProfile,
                                        otherUserId = overlay.otherUserId,
                                        otherUsername = overlay.otherUsername,
                                        otherAvatar = overlay.otherAvatar,
                                        text = text
                                    )
                                },
                                onSendAttachment = { caption, attachment ->
                                    viewModel.sendMessage(
                                        sender = myProfile,
                                        otherUserId = overlay.otherUserId,
                                        otherUsername = overlay.otherUsername,
                                        otherAvatar = overlay.otherAvatar,
                                        text = caption,
                                        attachment = attachment
                                    )
                                },
                                onDeleteMessage = { msgId ->
                                    viewModel.deleteMessage(overlay.otherUserId, msgId)
                                },
                                onForwardMessage = { recipient, text, sharedPostId, attachment ->
                                    viewModel.sendMessage(
                                        sender = myProfile,
                                        otherUserId = recipient.userId,
                                        otherUsername = recipient.username,
                                        otherAvatar = recipient.avatarData,
                                        text = text,
                                        sharedPostId = sharedPostId,
                                        attachment = attachment
                                    )
                                    viewModel.showMessage("Forwarded to @${recipient.username}")
                                },
                                onShowToast = { msg -> viewModel.showMessage(msg) },
                                onStartAudioCall = {
                                    startCallWithPermissions(overlay, "audio")
                                },
                                onStartVideoCall = {
                                    startCallWithPermissions(overlay, "video")
                                },
                                otherHasActiveStory = hasActiveStoryFor(overlay.otherUserId),
                                otherStorySeen = isStorySeenFor(overlay.otherUserId),
                                conversation = conversations.firstOrNull {
                                    it.id == com.example.data.MediaUtils.deterministicConversationId(
                                        viewModel.currentUserId,
                                        overlay.otherUserId
                                    )
                                },
                                isSelfChat = overlay.otherUserId == viewModel.currentUserId,
                                onTypingChanged = { isTyping ->
                                    viewModel.setChatTyping(overlay.otherUserId, isTyping)
                                },
                                onMarkSeen = {
                                    viewModel.markChatSeen(overlay.otherUserId)
                                }
                            )
                            is OverlayScreen.UserProfileDetail -> {
                                val targetProfile = allProfiles.firstOrNull { it.userId == overlay.userId }
                                if (targetProfile != null) {
                                    val isMe = targetProfile.userId == viewModel.currentUserId
                                    ProfileScreen(
                                        profile = targetProfile,
                                        isOwnProfile = isMe,
                                        allPosts = allPosts,
                                        savedPostIds = savedPostIds,
                                        reuppedPostIds = if (isMe) myReupIds else activeProfileReupIds,
                                        playlists = if (isMe) myPlaylists else activeProfilePlaylists,
                                        highlights = if (isMe) myHighlights else activeProfileHighlights,
                                        isFollowing = followingIds.contains(targetProfile.userId),
                                        followsYou = myFollowerIds.contains(targetProfile.userId),
                                        followingIds = followingIds,
                                        followerIds = myFollowerIds,
                                        suggestedUsers = allProfiles.filter { it.userId != viewModel.currentUserId && it.userId != targetProfile.userId }.take(12),
                                        hasActiveStory = hasActiveStoryFor(targetProfile.userId),
                                        storySeen = isStorySeenFor(targetProfile.userId),
                                        onBack = { viewModel.popOverlay() },
                                        onCreatePostClick = {
                                            createInitialMode = CreateMode.POST
                                            viewModel.selectTab(MainTab.CREATE)
                                        },
                                        onCreateStoryClick = {
                                            createInitialMode = CreateMode.STORY
                                            viewModel.selectTab(MainTab.CREATE)
                                        },
                                        onEditProfileClick = { viewModel.pushOverlay(OverlayScreen.EditProfile) },
                                        onShareProfileClick = {
                                            shareTextExternally("Check out @${targetProfile.username} on Turaburane!\nhttps://turaburane.vercel.app/profile/${targetProfile.username}")
                                        },
                                        onFollowToggle = { viewModel.toggleFollow(targetProfile.userId, myProfile) },
                                        onFollowUserToggle = { uid -> viewModel.toggleFollow(uid, myProfile) },
                                        onUserClick = { uid ->
                                            if (uid == viewModel.currentUserId) viewModel.selectTab(MainTab.PROFILE)
                                            else viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid))
                                        },
                                        onMessageClick = {
                                            viewModel.pushOverlay(
                                                OverlayScreen.Chat(
                                                    targetProfile.userId,
                                                    targetProfile.username,
                                                    targetProfile.avatarData
                                                )
                                            )
                                        },
                                        onFollowersClick = {
                                            viewModel.pushOverlay(OverlayScreen.FollowList(targetProfile.userId, showFollowers = true))
                                        },
                                        onFollowingClick = {
                                            viewModel.pushOverlay(OverlayScreen.FollowList(targetProfile.userId, showFollowers = false))
                                        },
                                        onStoryRingClick = {
                                            viewModel.pushOverlay(OverlayScreen.StoryViewer(targetProfile.userId))
                                        },
                                        onHighlightClick = { h -> viewModel.pushOverlay(OverlayScreen.HighlightViewer(h)) },
                                        onAddHighlight = { title, cover, caption ->
                                            viewModel.addHighlight(title, cover, cover, caption)
                                        },
                                        onPostClick = { postId -> viewModel.pushOverlay(OverlayScreen.PostDetail(postId)) },
                                        onCreatePlaylist = { title, desc -> viewModel.createPlaylist(title, desc) },
                                        onUpdatePlaylist = { id, title, desc -> viewModel.updatePlaylist(id, title, desc) },
                                        onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                                        onOpenPlaylist = { pl ->
                                            viewModel.pushOverlay(OverlayScreen.PlaylistDetail(targetProfile.userId, pl.id))
                                        },
                                        onOpenSettings = { viewModel.pushOverlay(OverlayScreen.Settings) },
                                        onToggleTheme = toggleThemeAction,
                                        onSignOutClick = { onSignOutActiveAccount() },
                                        modifier = Modifier.statusBarsPadding()
                                    )
                                } else {
                                    PostDetailScreen(
                                        post = null,
                                        currentUserId = viewModel.currentUserId,
                                        liked = false,
                                        saved = false,
                                        hasActiveStory = false,
                                        onBack = { viewModel.popOverlay() },
                                        onAuthorClick = {},
                                        onStoryRingClick = {},
                                        onLikeToggle = {},
                                        onDoubleTapLike = {},
                                        onCommentClick = {},
                                        onShareClick = {},
                                        onSaveToggle = {},
                                        onDeletePost = {}
                                    )
                                }
                            }
                            is OverlayScreen.PostDetail -> {
                                val post = allPosts.firstOrNull { it.id == overlay.postId }
                                PostDetailScreen(
                                    post = post,
                                    currentUserId = viewModel.currentUserId,
                                    liked = post != null && likedPostIds.contains(post.id),
                                    saved = post != null && savedPostIds.contains(post.id),
                                    hasActiveStory = post != null && hasActiveStoryFor(post.authorId),
                                    storySeen = post != null && isStorySeenFor(post.authorId),
                                    onBack = { viewModel.popOverlay() },
                                    onAuthorClick = {
                                        post?.let {
                                            if (it.authorId == viewModel.currentUserId) viewModel.selectTab(MainTab.PROFILE)
                                            else viewModel.pushOverlay(OverlayScreen.UserProfileDetail(it.authorId))
                                        }
                                    },
                                    onStoryRingClick = {
                                        post?.let { viewModel.pushOverlay(OverlayScreen.StoryViewer(it.authorId)) }
                                    },
                                    onLikeToggle = { post?.let { viewModel.toggleLike(it, myProfile) } },
                                    onDoubleTapLike = {
                                        post?.let {
                                            if (!likedPostIds.contains(it.id)) viewModel.toggleLike(it, myProfile)
                                        }
                                    },
                                    onCommentClick = { post?.let { viewModel.openComments(it.id) } },
                                    onShareClick = { post?.let { pendingShareTarget = ShareTarget.PostOrReel(it) } },
                                    onSaveToggle = { post?.let { viewModel.toggleSave(it.id) } },
                                    reupped = post != null && myReupIds.contains(post.id),
                                    onReupToggle = { post?.let { viewModel.toggleReup(it, myProfile) } },
                                    onWatchRecorded = { post?.let { viewModel.recordWatch(it) } },
                                    onEditPost = {
                                        post?.let { viewModel.pushOverlay(OverlayScreen.EditPost(it.id)) }
                                    },
                                    onDeletePost = {
                                        post?.let { viewModel.deletePost(it) { viewModel.popOverlay() } }
                                    },
                                    autoPlayVideos = appSettings.autoPlayVideos,
                                    externalMuted = isGlobalMediaMuted,
                                    onMuteChange = setGlobalMediaMuted,
                                    authorIsVerified = post != null && verifiedUserIds.contains(post.authorId)
                                )
                            }
                            is OverlayScreen.EditPost -> {
                                val post = allPosts.firstOrNull { it.id == overlay.postId }
                                if (post != null) {
                                    EditPostScreen(
                                        post = post,
                                        isSaving = isPublishing,
                                        onBack = { viewModel.popOverlay() },
                                        onSave = { caption, location, category, audioTrack, filterName, music ->
                                            viewModel.editPost(
                                                postId = post.id,
                                                caption = caption,
                                                location = location,
                                                category = category,
                                                audioTrack = audioTrack,
                                                filterName = filterName,
                                                music = music,
                                                updateMusic = true
                                            ) { viewModel.popOverlay() }
                                        }
                                    )
                                } else {
                                    LaunchedEffect(Unit) { viewModel.popOverlay() }
                                }
                            }
                            is OverlayScreen.StoryViewer -> {
                                val authorStories = allStories.filter { it.authorId == overlay.authorId }
                                StoryViewerScreen(
                                    stories = authorStories,
                                    currentUserId = viewModel.currentUserId,
                                    verifiedUserIds = verifiedUserIds,
                                    onClose = { viewModel.popOverlay() },
                                    onStorySeen = { viewModel.markStorySeen(it) },
                                    onAuthorClick = { uid ->
                                        viewModel.popOverlay()
                                        if (uid == viewModel.currentUserId) viewModel.selectTab(MainTab.PROFILE)
                                        else viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid))
                                    },
                                    onLikeStory = { story -> viewModel.likeStory(story, myProfile) },
                                    onShareStory = { story -> pendingShareTarget = ShareTarget.StoryItem(story) },
                                    onPinToHighlight = { story, title ->
                                        viewModel.addHighlight(
                                            title = title,
                                            coverMediaData = story.mediaData,
                                            storyMediaData = story.mediaData,
                                            storyCaption = story.caption
                                        )
                                    },
                                    onSendReply = { story, text -> viewModel.sendStoryReply(story, myProfile, text) },
                                    onDeleteStory = { story -> viewModel.deleteStory(story) { viewModel.popOverlay() } },
                                    isPaused = pendingShareTarget != null
                                )
                            }
                            is OverlayScreen.HighlightViewer -> HighlightViewerScreen(
                                highlight = overlay.highlight,
                                isOwner = overlay.highlight.userId == viewModel.currentUserId,
                                onClose = { viewModel.popOverlay() },
                                onDelete = {
                                    viewModel.deleteHighlight(overlay.highlight.id) { viewModel.popOverlay() }
                                }
                            )
                            OverlayScreen.EditProfile -> EditProfileScreen(
                                profile = myProfile,
                                onBack = { viewModel.popOverlay() },
                                onSave = { username, displayName, bio, website, avatarData ->
                                    viewModel.updateProfile(username, displayName, bio, website, avatarData) {
                                        viewModel.popOverlay()
                                    }
                                }
                            )
                            is OverlayScreen.FollowList -> FollowListScreen(
                                title = if (overlay.showFollowers) "Followers" else "Following",
                                userIds = if (overlay.showFollowers) activeFollowerIds else activeFollowingIdsForUser,
                                allUsers = allProfiles,
                                currentUserId = viewModel.currentUserId,
                                followingIds = followingIds,
                                followerIds = myFollowerIds,
                                onBack = { viewModel.popOverlay() },
                                onUserClick = { uid ->
                                    if (uid == viewModel.currentUserId) viewModel.selectTab(MainTab.PROFILE)
                                    else viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid))
                                },
                                onFollowToggle = { uid -> viewModel.toggleFollow(uid, myProfile) }
                            )
                            OverlayScreen.Settings -> SettingsScreen(
                                settings = appSettings,
                                currentProfile = myProfile,
                                allUsers = allProfiles,
                                savedCount = savedPostIds.size,
                                postsCount = allPosts.count { it.authorId == viewModel.currentUserId },
                                savedAccountsCount = savedAccounts.size.coerceAtLeast(1),
                                onBack = { viewModel.popOverlay() },
                                onUpdateSettings = { transform -> settingsStore.update(transform) },
                                onEditProfile = { viewModel.pushOverlay(OverlayScreen.EditProfile) },
                                onOpenManageAccount = { viewModel.pushOverlay(OverlayScreen.ManageAccount) },
                                onOpenBadgeSubscription = { viewModel.pushOverlay(OverlayScreen.BadgeSubscription) },
                                onOpenAccountSwitcher = { showAccountSwitcher = true },
                                onOpenSaved = { viewModel.pushOverlay(OverlayScreen.SavedPosts) },
                                onOpenActivity = { viewModel.pushOverlay(OverlayScreen.YourActivity()) },
                                onShowMessage = { viewModel.showMessage(it) },
                                onSignOut = { onSignOutActiveAccount() },
                                isCheckingUpdate = updateState is AppUpdateState.Checking,
                                onCheckForUpdate = {
                                    scope.launch {
                                        AppUpdateManager.checkForUpdate(context, silentIfUpToDate = false)
                                    }
                                }
                            )
                            OverlayScreen.ManageAccount -> ManageAccountScreen(
                                currentProfile = myProfile,
                                onBack = { viewModel.popOverlay() },
                                onOpenPersonalDetails = { viewModel.pushOverlay(OverlayScreen.EditProfile) },
                                onOpenPasswordAndSecurity = { viewModel.pushOverlay(OverlayScreen.PasswordAndSecurity) },
                                onOpenVerificationBadge = { viewModel.pushOverlay(OverlayScreen.BadgeSubscription) },
                                onDeleteAccount = { onResult ->
                                    viewModel.deleteAccount(
                                        onSuccess = {
                                            BackgroundSyncService.stop(context)
                                            accountStore.remove(viewModel.currentUserId)
                                            onResult(true, null)
                                            onSignOutActiveAccount()
                                        },
                                        onError = { msg -> onResult(false, msg) }
                                    )
                                }
                            )
                            OverlayScreen.PasswordAndSecurity -> PasswordAndSecurityScreen(
                                currentProfile = myProfile,
                                settings = appSettings,
                                sessions = activeSessions,
                                currentSessionId = currentSessionId,
                                onBack = { viewModel.popOverlay() },
                                onUpdateSettings = { transform -> settingsStore.update(transform) },
                                onRemoveSession = { sid -> viewModel.removeSession(sid) },
                                onSignOutCurrentDevice = { onSignOutActiveAccount() }
                            )
                            is OverlayScreen.YourActivity -> YourActivityScreen(
                                allPosts = allPosts,
                                watchedHistory = watchedHistory,
                                likedEntries = myLikedPostEntries,
                                commentEntries = myCommentEntries,
                                reupPostIds = myReupIds,
                                initialTab = overlay.initialTab,
                                onBack = { viewModel.popOverlay() },
                                onPostClick = { postId -> viewModel.pushOverlay(OverlayScreen.PostDetail(postId)) }
                            )
                            is OverlayScreen.PlaylistDetail -> {
                                val isOwner = overlay.ownerUserId == viewModel.currentUserId
                                val sourceList = if (isOwner) myPlaylists else activeProfilePlaylists
                                val pl = sourceList.firstOrNull { it.id == overlay.playlistId }
                                val ownerName = allProfiles.firstOrNull { it.userId == overlay.ownerUserId }?.username
                                    ?: myProfile.username
                                PlaylistDetailScreen(
                                    playlist = pl,
                                    ownerUsername = ownerName,
                                    isOwner = isOwner,
                                    allPosts = allPosts,
                                    onBack = { viewModel.popOverlay() },
                                    onPlayAll = { ids, title ->
                                        viewModel.pushOverlay(
                                            OverlayScreen.Reels(
                                                initialReelId = ids.firstOrNull().orEmpty(),
                                                playlistReelIds = ids,
                                                playlistTitle = title
                                            )
                                        )
                                    },
                                    onOpenReel = { reelId, ids, title ->
                                        viewModel.pushOverlay(
                                            OverlayScreen.Reels(
                                                initialReelId = reelId,
                                                playlistReelIds = ids,
                                                playlistTitle = title
                                            )
                                        )
                                    },
                                    onRemoveReel = { playlist, reel -> viewModel.toggleReelInPlaylist(playlist, reel) },
                                    onUpdatePlaylist = { id, title, desc -> viewModel.updatePlaylist(id, title, desc) },
                                    onDeletePlaylist = { id -> viewModel.deletePlaylist(id) }
                                )
                            }
                            OverlayScreen.SavedPosts -> SavedPostsScreen(
                                posts = allPosts.filter { savedPostIds.contains(it.id) },
                                onBack = { viewModel.popOverlay() },
                                onPostClick = { postId -> viewModel.pushOverlay(OverlayScreen.PostDetail(postId)) }
                            )
                            OverlayScreen.BadgeSubscription -> BadgeSubscriptionScreen(
                                currentProfile = myProfile,
                                subscriptions = badgeSubscriptions,
                                isLoading = profilesState is UiState.Loading,
                                isSubmitting = isPublishing,
                                onBack = { viewModel.popOverlay() },
                                onToggleFreeBadge = { enabled, onDone ->
                                    viewModel.setFreeVerifiedBadge(
                                        enabled = enabled,
                                        username = myProfile.username,
                                        onDone = onDone
                                    )
                                }
                            )
                        }
                    }
                }

                // Persistent hidden YouTube embed anchor when a YouTube-music Reel is in "Play as audio" mode
                val ytAudioSession = activeReelAudio
                if (ytAudioSession != null && ytAudioSession.isYouTube && ytAudioSession.musicTrack != null) {
                    MiniYouTubeAudioAnchor(
                        videoId = ytAudioSession.musicTrack.videoId,
                        startSec = ytAudioSession.musicTrack.startSec,
                        clipSec = ytAudioSession.musicTrack.clipSec,
                        isPlaying = ytAudioSession.isPlaying,
                        isMuted = ytAudioSession.isMuted,
                        shouldPreload = true,
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                }

                // Floating Reel Audio Mini-Player (shown outside Reels screen while background audio plays)
                val audioBarSession = activeReelAudio
                if (audioBarSession != null && !isInPipMode && currentOverlay !is OverlayScreen.Reels && activeTab != MainTab.CREATE) {
                    ReelAudioMiniPlayer(
                        session = audioBarSession,
                        onOpenReel = {
                            viewModel.pushOverlay(OverlayScreen.Reels(initialReelId = audioBarSession.postId))
                        },
                        onTogglePlayPause = { ReelAudioManager.togglePlayPause(context) },
                        onClose = { ReelAudioManager.stop(context) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                bottom = if (!useRail && currentOverlay == OverlayScreen.None) 68.dp else 12.dp
                            )
                    )
                }

                // Detached Floating Bottom Navigation Bar (hidden on tablets/rail, Create Studio, PiP, or full-screen overlays)
                if (!useRail && !isInPipMode && currentOverlay == OverlayScreen.None && activeTab != MainTab.CREATE) {
                    FloatingBottomNavBar(
                        items = FLOATING_NAV_ITEMS,
                        activeTab = activeTab,
                        avatarData = myProfile.avatarData,
                        username = myProfile.username,
                        hasUnreadChats = unreadChatsCount > 0,
                        isRefreshingUpdates = isRefreshingFeed,
                        onSelectTab = { tab ->
                            if (tab == MainTab.HOME && activeTab == MainTab.HOME) {
                                viewModel.refreshFeed()
                            } else {
                                if (tab == MainTab.CREATE) createInitialMode = CreateMode.POST
                                viewModel.selectTab(tab)
                            }
                        },
                        onProfileLongPress = { showAccountSwitcher = true },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                // Real-time Instagram-style floating push notification banner
                if (!isInPipMode) {
                    val bannerPostThumb = activePushBanner?.postId?.takeIf { it.isNotBlank() }?.let { pid ->
                        allPosts.firstOrNull { it.id == pid }?.mediaData
                    }
                    InstagramNotificationBanner(
                        notification = activePushBanner,
                        postThumbnailData = bannerPostThumb,
                        onOpen = { item ->
                            if (item.id.isNotBlank()) {
                                viewModel.markNotificationsSeen(listOf(item))
                            }
                            when (TuraburaneNotifier.routeFor(item)) {
                                TuraburaneNotifier.ROUTE_POST -> {
                                    if (item.postId.isNotBlank()) {
                                        viewModel.pushOverlay(OverlayScreen.PostDetail(item.postId))
                                    } else {
                                        viewModel.pushOverlay(OverlayScreen.Notifications)
                                    }
                                }
                                TuraburaneNotifier.ROUTE_CHAT -> {
                                    if (item.actorId.isNotBlank()) {
                                        viewModel.pushOverlay(
                                            OverlayScreen.Chat(
                                                otherUserId = item.actorId,
                                                otherUsername = item.actorUsername.ifBlank { "Chat" },
                                                otherAvatar = item.actorAvatar
                                            )
                                        )
                                    } else {
                                        viewModel.selectTab(MainTab.CHATS)
                                    }
                                }
                                TuraburaneNotifier.ROUTE_PROFILE -> {
                                    if (item.actorId.isNotBlank()) {
                                        viewModel.pushOverlay(OverlayScreen.UserProfileDetail(item.actorId))
                                    } else {
                                        viewModel.pushOverlay(OverlayScreen.Notifications)
                                    }
                                }
                                else -> viewModel.pushOverlay(OverlayScreen.Notifications)
                            }
                        },
                        onDismiss = { activePushBanner = null },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )

                    // Real-time Incoming Call Banner (floating top heads-up)
                    IncomingCallBanner(
                        call = if (activeCall == null) incomingCall else null,
                        onAccept = { call -> viewModel.acceptCall(call) },
                        onDecline = { call -> viewModel.declineCall(call, myProfile) },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }

                // Full-screen Active Audio / Video Call Screen (Real-time WebRTC + PiP + Minimize)
                activeCall?.let { call ->
                    CallScreen(
                        call = call,
                        currentUserId = viewModel.currentUserId,
                        myUsername = myProfile.username,
                        myAvatar = myProfile.avatarData,
                        remoteIceCandidates = remoteIceCandidates,
                        isInPipMode = isInPipMode,
                        isMinimized = isCallMinimized,
                        onMinimize = {
                            val enteredPip = onEnterCallPip(call.isVideo())
                            if (!enteredPip) {
                                CallStateBridge.setCallMinimized(true)
                            }
                        },
                        onExpand = { CallStateBridge.setCallMinimized(false) },
                        onLocalOffer = { sdp, type ->
                            viewModel.saveCallOffer(call.callId.ifBlank { call.id }, sdp, type)
                        },
                        onLocalAnswer = { sdp, type ->
                            viewModel.saveCallAnswer(call.callId.ifBlank { call.id }, sdp, type)
                        },
                        onLocalIceCandidate = { candidate, sdpMid, sdpMLineIndex ->
                            viewModel.sendIceCandidate(call, candidate, sdpMid, sdpMLineIndex)
                        },
                        onPermissionsUpdated = { hasAudio, hasCamera ->
                            if (hasAudio || hasCamera) {
                                CallForegroundService.showOngoing(
                                    context = context,
                                    callId = call.callId.ifBlank { call.id },
                                    peerName = call.peerName(viewModel.currentUserId).ifBlank { "Turaburane" },
                                    peerAvatar = call.peerAvatar(viewModel.currentUserId),
                                    isVideo = call.isVideo(),
                                    isMuted = isCallMuted,
                                    startedAtEpochMs = call.answeredAtEpochMs.takeIf { it > 0L } ?: 0L
                                )
                            }
                        },
                        onEndCall = { durationSeconds, wasMissed ->
                            CallForegroundService.stop(context)
                            viewModel.endCall(call, myProfile, durationSeconds, wasMissed)
                        }
                    )
                }
            }
        }
        } // end ModalNavigationDrawer
    }

    // Comments Bottom Sheet
    val commentPost = activeCommentPostId?.let { id -> allPosts.firstOrNull { it.id == id } }
    if (commentPost != null) {
        CommentsBottomSheet(
            post = commentPost,
            commentsState = activeCommentsState,
            currentUserId = viewModel.currentUserId,
            verifiedUserIds = verifiedUserIds,
            onDismiss = { viewModel.closeComments() },
            onSendComment = { text -> viewModel.addComment(commentPost, myProfile, text) },
            onDeleteComment = { comment -> viewModel.deleteComment(commentPost.id, comment) },
            onAuthorClick = { uid ->
                viewModel.closeComments()
                if (uid == viewModel.currentUserId) viewModel.selectTab(MainTab.PROFILE)
                else viewModel.pushOverlay(OverlayScreen.UserProfileDetail(uid))
            }
        )
    }

    // Unified Instagram Share Sheet (Posts, Reels, and Stories)
    pendingShareTarget?.let { target ->
        val savedPost = (target as? ShareTarget.PostOrReel)?.post
        InstagramShareSheet(
            target = target,
            users = allProfiles,
            currentUserId = viewModel.currentUserId,
            isSaved = savedPost != null && savedPostIds.contains(savedPost.id),
            onDismiss = { pendingShareTarget = null },
            onSendToUsers = { recipients, noteText ->
                recipients.forEach { recipient ->
                    val messageBody = when (target) {
                        is ShareTarget.PostOrReel -> noteText
                        is ShareTarget.StoryItem -> {
                            val prefix = "Shared @${target.story.authorUsername}'s story"
                            if (noteText.isNotBlank()) "$prefix: $noteText" else prefix
                        }
                    }
                    val sharedLabel = when (target) {
                        is ShareTarget.PostOrReel -> if (target.post.mediaType == "reel") "reel" else "post"
                        is ShareTarget.StoryItem -> "story"
                    }
                    val sharedAuthorId = when (target) {
                        is ShareTarget.PostOrReel -> target.post.authorId
                        is ShareTarget.StoryItem -> target.story.authorId
                    }
                    viewModel.sendMessage(
                        sender = myProfile,
                        otherUserId = recipient.userId,
                        otherUsername = recipient.username,
                        otherAvatar = recipient.avatarData,
                        text = messageBody,
                        sharedPostId = savedPost?.id.orEmpty(),
                        sharedAuthorId = sharedAuthorId,
                        sharedLabel = sharedLabel
                    )
                }
                val label = if (recipients.size == 1) "Sent to @${recipients.first().username}"
                else "Sent to ${recipients.size} people"
                viewModel.showMessage(label)
            },
            onAddToStory = {
                val media = target.previewMedia
                val captionText = "Via @${target.authorUsername}" +
                    if (target.caption.isNotBlank()) " • ${target.caption}" else ""
                val isVideo = when (target) {
                    is ShareTarget.PostOrReel -> target.post.hasPlayableVideo()
                    is ShareTarget.StoryItem -> target.story.hasPlayableVideo()
                }
                val videoData = when (target) {
                    is ShareTarget.PostOrReel -> target.post.videoData
                    is ShareTarget.StoryItem -> target.story.videoData
                }
                val localVideoUri = when (target) {
                    is ShareTarget.PostOrReel -> target.post.localVideoUri
                    is ShareTarget.StoryItem -> target.story.localVideoUri
                }
                val videoDurationMs = when (target) {
                    is ShareTarget.PostOrReel -> target.post.videoDurationMs
                    is ShareTarget.StoryItem -> target.story.videoDurationMs
                }
                val sharedLabel = when (target) {
                    is ShareTarget.PostOrReel -> if (target.post.mediaType == "reel") "reel" else "post"
                    is ShareTarget.StoryItem -> "story"
                }
                val sharedAuthorId = when (target) {
                    is ShareTarget.PostOrReel -> target.post.authorId
                    is ShareTarget.StoryItem -> target.story.authorId
                }
                viewModel.publishStory(
                    author = myProfile,
                    mediaData = media,
                    caption = captionText.take(180),
                    filterName = target.filterName,
                    mediaType = if (isVideo) "video" else "photo",
                    videoData = videoData,
                    localVideoUri = localVideoUri,
                    videoDurationMs = videoDurationMs,
                    onComplete = {
                        viewModel.notifyShareToStory(
                            recipientId = sharedAuthorId,
                            actor = myProfile,
                            postId = savedPost?.id.orEmpty(),
                            label = sharedLabel
                        )
                        viewModel.showMessage("Added to your story!")
                    }
                )
            },
            onCopyLink = { shareText ->
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("Turaburane", shareText))
                viewModel.showMessage("Link copied to clipboard")
            },
            onToggleSave = if (savedPost != null) {
                { viewModel.toggleSave(savedPost.id) }
            } else null,
            onExternalShare = { msg -> shareTextExternally(msg) }
        )
    }

    // Instagram-style Account Switcher Sheet: instant switch for saved sessions, AuthScreen for Add account
    if (showAccountSwitcher) {
        AccountSwitcherSheet(
            accounts = savedAccounts,
            activeUid = viewModel.currentUserId,
            onDismiss = { showAccountSwitcher = false },
            onSwitchToAccount = { acc -> onSwitchToSavedAccount(acc) },
            onAddAccount = { onOpenAddAccount() },
            onRemoveAccount = { acc ->
                AccountSessionManager.signOutSlotIfMatches(context, acc.appSlot, acc.uid)
                accountStore.remove(acc.uid)
            },
            onSignOutCurrent = { onSignOutActiveAccount() }
        )
    }

    // Picture-in-Picture or Display over other apps Permission Dialog
    if (showPipPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPipPermissionDialog = false },
            title = { Text(stringResource(R.string.reels_pip_perm_title)) },
            text = { Text(stringResource(R.string.reels_pip_perm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPipPermissionDialog = false
                        awaitingPipGrant = true
                        PipPermissionHelper.openPipSettings(context)
                    },
                    modifier = Modifier.testTag("pip_perm_allow_button")
                ) {
                    Text(stringResource(R.string.reels_pip_perm_allow))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showPipPermissionDialog = false
                            awaitingPipGrant = true
                            PipPermissionHelper.openOverlaySettings(context)
                        },
                        modifier = Modifier.testTag("pip_perm_overlay_button")
                    ) {
                        Text(stringResource(R.string.reels_pip_overlay_allow))
                    }
                    TextButton(
                        onClick = { showPipPermissionDialog = false },
                        modifier = Modifier.testTag("pip_perm_cancel_button")
                    ) {
                        Text(stringResource(R.string.reels_pip_perm_cancel))
                    }
                }
            }
        )
    }

    // In-App Update Check, Download, Verify, Install & Auto-Delete Dialog
    AppUpdateDialog(
        state = updateState,
        onDownload = { info ->
            activeDownloadJob?.cancel()
            activeDownloadJob = scope.launch {
                val result = AppUpdateManager.downloadAndVerifyUpdate(context, info)
                if (result is AppUpdateState.ReadyToInstall) {
                    AppUpdateManager.launchInstaller(context, result.apkFile)
                }
            }
        },
        onCancelDownload = {
            activeDownloadJob?.cancel()
            activeDownloadJob = null
            AppUpdateManager.dismiss(context, deleteDownloadedApk = true)
        },
        onInstall = { ready ->
            AppUpdateManager.launchInstaller(context, ready.apkFile)
        },
        onOpenPermissionSettings = {
            AppUpdateManager.openInstallPermissionSettings(context)
        },
        onRetry = { retryInfo ->
            activeDownloadJob?.cancel()
            activeDownloadJob = scope.launch {
                if (retryInfo != null) {
                    val result = AppUpdateManager.downloadAndVerifyUpdate(context, retryInfo)
                    if (result is AppUpdateState.ReadyToInstall) {
                        AppUpdateManager.launchInstaller(context, result.apkFile)
                    }
                } else {
                    AppUpdateManager.checkForUpdate(context, silentIfUpToDate = false)
                }
            }
        },
        onDismiss = {
            AppUpdateManager.dismiss(context, deleteDownloadedApk = false)
        }
    )
}
