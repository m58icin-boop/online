package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.BackHandler
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.example.content.GameContentCatalog
import com.example.game.KesifAdasiGame
import com.example.network.parseRoomInviteCode
import com.example.ui.AppScreen
import com.example.ui.AppViewModel
import com.example.ui.GameHudOverlay
import com.example.ui.LobbyScreen
import com.example.ui.MenuScreen
import com.example.ui.OpenRoomsScreen
import com.example.ui.RolesGuideDialog
import com.example.ui.UpdateDialog
import com.example.ui.theme.CloudCream
import com.example.ui.theme.LagoonBlue
import com.example.ui.theme.SunAmber
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay

/**
 * MainActivity extends libGDX's AndroidApplication while implementing Jetpack Lifecycle,
 * ViewModelStore, SavedStateRegistry, and OnBackPressedDispatcher owners.
 * - Initializes libGDX synchronously in onCreate() so lifecycle callbacks never NPE.
 * - Handles deep-link room invites (kesifadasi://join?code=XXX).
 * - Requests RECORD_AUDIO automatically when entering a room so voice chat opens immediately.
 */
class MainActivity :
    AndroidApplication(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner,
    OnBackPressedDispatcherOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    private val backDispatcher = OnBackPressedDispatcher { finish() }

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val onBackPressedDispatcher: OnBackPressedDispatcher get() = backDispatcher

    private lateinit var viewModel: AppViewModel
    private lateinit var kesifGame: KesifAdasiGame
    private var hasAutoPromptedMic = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installCrashRecorder()
        savedStateController.performRestore(savedInstanceState)
        super.onCreate(savedInstanceState)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        GameContentCatalog.initialize(applicationContext)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[AppViewModel::class.java]
        handleRoomInvite(intent)

        val initialState = viewModel.uiState.value
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useGyroscope = false
            useImmersiveMode = false
            r = 8
            g = 8
            b = 8
            a = 8
            depth = 24
            stencil = 8
            numSamples = initialState.graphicsQuality.msaaSamples
        }

        kesifGame = KesifAdasiGame(
            roomCode = initialState.roomCode,
            selfUid = initialState.selfUid.ifEmpty { "local-player" },
            initialNickname = initialState.nickname,
            initialAvatarId = initialState.avatarId,
            repository = viewModel.repository,
            inputState = viewModel.gameInput,
            onLootEarned = { loot ->
                runOnUiThread {
                    viewModel.onLootEarned(loot)
                }
            },
            onHudUpdate = { hudSnap ->
                runOnUiThread {
                    viewModel.onHudSnapshotFromEngine(hudSnap)
                }
            }
        )

        val gdxView = initializeForView(kesifGame, config).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val rootContainer = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setViewTreeLifecycleOwner(this@MainActivity)
            setViewTreeViewModelStoreOwner(this@MainActivity)
            setViewTreeSavedStateRegistryOwner(this@MainActivity)
            setViewTreeOnBackPressedDispatcherOwner(this@MainActivity)
        }

        val composeOverlay = ComposeView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setContent {
                MyApplicationTheme {
                    KesifAdasiRoot(
                        viewModel = viewModel,
                        onRequestMicPermission = { autoPrompt ->
                            requestMicPermission(autoPrompt)
                        },
                        onResetMicPrompt = { hasAutoPromptedMic = false },
                        onSessionChanged = { active, roomCode, uid, nickname, avatarId ->
                            kesifGame.configureSession(
                                active = active,
                                roomCode = roomCode,
                                selfUid = uid,
                                nickname = nickname,
                                avatarId = avatarId
                            )
                        }
                    )
                }
            }
        }

        rootContainer.addView(gdxView)
        rootContainer.addView(composeOverlay)
        setContentView(rootContainer)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRoomInvite(intent)
    }

    private fun handleRoomInvite(inviteIntent: Intent?) {
        val roomCode = parseRoomInviteCode(inviteIntent?.data?.toString()) ?: return
        viewModel.playUiSound()
        viewModel.joinOpenRoom(roomCode)
    }

    private fun requestMicPermission(autoPrompt: Boolean) {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.onMicPermissionResult(true)
            return
        }
        if (autoPrompt && hasAutoPromptedMic) return
        hasAutoPromptedMic = true
        runCatching {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_RECORD_AUDIO)
        }
    }

    @Deprecated("Handled via Activity callback for libGDX AndroidApplication")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_RECORD_AUDIO) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            viewModel.onMicPermissionResult(granted)
        }
    }

    private fun installCrashRecorder() {
        if (crashRecorderInstalled) return
        crashRecorderInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val trace = Log.getStackTraceString(throwable).take(2000)
                getSharedPreferences("kesif_crash", Context.MODE_PRIVATE)
                    .edit()
                    .putString("last_crash", "Thread: ${thread.name}\n$trace")
                    .commit()
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private const val REQ_RECORD_AUDIO = 4102
        @Volatile private var crashRecorderInstalled = false
    }

    override fun onStart() {
        super.onStart()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    }

    override fun onResume() {
        super.onResume()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onPause() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        super.onPause()
    }

    override fun onStop() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        savedStateController.performSave(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Android API, routed to OnBackPressedDispatcher")
    override fun onBackPressed() {
        backDispatcher.onBackPressed()
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }
}

@Composable
private fun KesifAdasiRoot(
    viewModel: AppViewModel,
    onRequestMicPermission: (autoPrompt: Boolean) -> Unit,
    onResetMicPrompt: () -> Unit,
    onSessionChanged: (active: Boolean, roomCode: String, uid: String, nickname: String, avatarId: Int) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val contentUpdateState by viewModel.contentUpdateState.collectAsStateWithLifecycle()
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(1900L)
        showSplash = false
    }

    // Automatically check / request RECORD_AUDIO once per room session so voice chat opens right away
    LaunchedEffect(state.screen) {
        if (state.screen == AppScreen.MENU) {
            onResetMicPrompt()
        } else if (state.screen == AppScreen.LOBBY || state.screen == AppScreen.PLAYING) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.onMicPermissionResult(true)
            } else if (!voiceState.hasMicPermission && voiceState.isVoiceEnabled) {
                onRequestMicPermission(true)
            }
        }
    }

    LaunchedEffect(
        state.screen,
        state.roomCode,
        state.selfUid,
        state.nickname,
        state.avatarId,
        state.roomSnapshot?.meta?.mapId
    ) {
        viewModel.gameInput.showHeroPreview = (state.screen == AppScreen.MENU)
        viewModel.gameInput.previewAvatarId = state.avatarId
        viewModel.gameInput.selectedMapId = state.roomSnapshot?.meta?.mapId ?: 0
        onSessionChanged(
            state.screen == AppScreen.PLAYING,
            state.roomCode,
            state.selfUid,
            state.nickname,
            state.avatarId
        )
    }

    when (state.screen) {
        AppScreen.MENU -> MenuScreen(
            state = state,
            onNicknameChange = viewModel::updateNickname,
            onSelectAvatar = {
                viewModel.playUiSound()
                viewModel.selectAvatar(it)
            },
            onHeroPreviewTap = {
                viewModel.playUiSound()
                viewModel.triggerHeroPreviewAction()
            },
            onPlayClick = {
                viewModel.playUiSound()
                viewModel.openRoomsBrowser()
            },
            onOpenGuide = {
                viewModel.playUiSound()
                viewModel.toggleGuideModal(true)
            },
            onOpenUpdates = {
                viewModel.playUiSound()
                viewModel.openUpdateDialog()
            },
            onToggleAudio = viewModel::toggleAudio,
            onSelectGraphicsQuality = viewModel::selectGraphicsQuality,
            updateState = updateState,
            onDismissError = viewModel::clearError
        )

        AppScreen.OPEN_ROOMS -> {
            BackHandler { viewModel.closeRoomsBrowser() }
            OpenRoomsScreen(
                state = state,
                onBack = viewModel::closeRoomsBrowser,
                onRefresh = {
                    viewModel.playUiSound()
                    viewModel.refreshOpenRooms()
                },
                onCreateRoom = {
                    viewModel.playUiSound()
                    viewModel.createRoom()
                },
                onJoinRoom = {
                    viewModel.playUiSound()
                    viewModel.joinOpenRoom(it)
                },
                onDismissError = viewModel::clearError
            )
        }

        AppScreen.LOBBY -> {
            BackHandler { viewModel.finishAndReturnToMenu(deleteRoom = false) }
            LobbyScreen(
                state = state,
                voiceState = voiceState,
                onToggleMic = viewModel::toggleMicMute,
                onToggleVoice = viewModel::toggleVoiceEnabled,
                onRequestMicPermission = { onRequestMicPermission(false) },
                onToggleReady = viewModel::toggleReady,
                onStartGame = viewModel::startGame,
                onSelectMap = viewModel::selectMap,
                onLeave = { viewModel.finishAndReturnToMenu(deleteRoom = false) }
            )
        }

        AppScreen.PLAYING -> {
            BackHandler {
                if (state.showQuickChat) {
                    viewModel.toggleQuickChat(false)
                } else {
                    viewModel.finishAndReturnToMenu(deleteRoom = false)
                }
            }
            GameHudOverlay(
                state = state,
                voiceState = voiceState,
                onToggleMic = viewModel::toggleMicMute,
                onToggleVoice = viewModel::toggleVoiceEnabled,
                onRequestMicPermission = { onRequestMicPermission(false) },
                onJoystickMove = { x, y -> viewModel.gameInput.setJoystick(x, y) },
                onCameraDrag = { dx -> viewModel.gameInput.addCameraDrag(dx) },
                onActionPressed = { viewModel.gameInput.triggerAction() },
                onSkillPressed = { viewModel.gameInput.triggerSkill() },
                onSelectRole = viewModel::selectRole,
                onOpenQuickChat = { viewModel.toggleQuickChat(true) },
                onCloseQuickChat = { viewModel.toggleQuickChat(false) },
                onSelectEmote = viewModel::sendPresetEmote,
                onOpenGuide = { viewModel.toggleGuideModal(true) },
                onLeaveGame = { viewModel.finishAndReturnToMenu(deleteRoom = false) },
                onPlayAgain = viewModel::replayFromVictory,
                onNextBossWave = viewModel::spawnNextBossWave,
                onCompleteAndExit = { viewModel.finishAndReturnToMenu(deleteRoom = true) },
                onToggleDebug = viewModel::toggleDebugOverlay,
                onToggleAudio = viewModel::toggleAudio,
                onCopyDebugReport = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cb?.setPrimaryClip(ClipData.newPlainText("Keşif Adası Debug", viewModel.buildDebugReport()))
                },
                onClearDebugLogs = viewModel::clearDebugLogs
            )
        }
    }

    if (state.showGuideModal) {
        RolesGuideDialog(onDismiss = { viewModel.toggleGuideModal(false) })
    }

    if (updateState.showDialog) {
        UpdateDialog(
            state = updateState,
            onDismiss = viewModel::closeUpdateDialog,
            onCheckNow = viewModel::checkUpdatesNow,
            onDownloadAndInstall = viewModel::downloadUpdate,
            onRetryInstall = viewModel::retryInstallUpdate
        )
    }

    AnimatedVisibility(
        visible = showSplash || !state.contentUpdateReady,
        enter = fadeIn(tween(300)) + scaleIn(initialScale = 0.96f, animationSpec = tween(380)),
        exit = fadeOut(tween(350))
    ) {
        SplashOverlay(
            statusText = if (state.contentUpdateReady) {
                "Ada seni bekliyor"
            } else {
                contentUpdateState.statusMessage
            }
        )
    }

    var lastCrashReport by remember {
        mutableStateOf(
            context.getSharedPreferences("kesif_crash", Context.MODE_PRIVATE)
                .getString("last_crash", null)
        )
    }
    if (!lastCrashReport.isNullOrBlank()) {
        val reportText = lastCrashReport.orEmpty()
        AlertDialog(
            onDismissRequest = {
                context.getSharedPreferences("kesif_crash", Context.MODE_PRIVATE)
                    .edit().remove("last_crash").apply()
                lastCrashReport = null
            },
            title = { Text("Son Kapanma Kaydı") },
            text = {
                Text(
                    text = reportText,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cb?.setPrimaryClip(ClipData.newPlainText("Keşif Adası Crash", reportText))
                    context.getSharedPreferences("kesif_crash", Context.MODE_PRIVATE)
                        .edit().remove("last_crash").apply()
                    lastCrashReport = null
                }) {
                    Text("Kopyala")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    context.getSharedPreferences("kesif_crash", Context.MODE_PRIVATE)
                        .edit().remove("last_crash").apply()
                    lastCrashReport = null
                }) {
                    Text("Kapat")
                }
            }
        )
    }
}

@Composable
private fun SplashOverlay(statusText: String) {
    val pulse by rememberInfiniteTransition().animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splashLogoPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0C3049), Color(0xFF116B83), Color(0xFF12344D))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_kesif_icon),
                contentDescription = null,
                modifier = Modifier
                    .size(132.dp)
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                    }
            )
            Text(
                text = stringResource(id = R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = CloudCream
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.titleMedium,
                color = CloudCream.copy(alpha = 0.82f),
                textAlign = TextAlign.Center
            )
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(0.38f),
                color = SunAmber,
                trackColor = LagoonBlue.copy(alpha = 0.55f)
            )
            Text(
                text = "Güncel oyun dosyaları hazırlanıyor",
                style = MaterialTheme.typography.labelLarge,
                color = CloudCream.copy(alpha = 0.72f)
            )
        }
    }
}
