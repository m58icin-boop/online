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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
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
import com.example.game.KesifAdasiGame
import com.example.ui.AppScreen
import com.example.ui.AppViewModel
import com.example.ui.GameHudOverlay
import com.example.ui.LobbyScreen
import com.example.ui.MenuScreen
import com.example.ui.RolesGuideDialog
import com.example.ui.UpdateDialog
import com.example.ui.theme.MyApplicationTheme

/**
 * MainActivity extends libGDX's AndroidApplication while implementing Jetpack Lifecycle,
 * ViewModelStore, SavedStateRegistry, and OnBackPressedDispatcher owners.
 * - Initializes libGDX synchronously in onCreate() so lifecycle callbacks never NPE.
 * - Handles deep-link room invites (kesifadasi://join?code=XXXX) and Android Share Sheet invites.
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

        WindowCompat.setDecorFitsSystemWindows(window, false)
        viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[AppViewModel::class.java]

        handleInviteIntent(intent)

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
            numSamples = 2
        }

        val initialState = viewModel.uiState.value
        kesifGame = KesifAdasiGame(
            roomCode = initialState.roomCode,
            selfUid = initialState.selfUid.ifEmpty { "local-player" },
            initialNickname = initialState.nickname,
            initialAvatarId = initialState.avatarId,
            repository = viewModel.repository,
            inputState = viewModel.gameInput,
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
                        onShareInvite = { code -> shareRoomInvite(code) },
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
        handleInviteIntent(intent)
    }

    private fun handleInviteIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "kesifadasi" && data.host == "join") {
            val code = data.getQueryParameter("code").orEmpty()
            if (code.length == 3) {
                viewModel.applyInviteCode(code)
            }
        }
    }

    private fun shareRoomInvite(roomCode: String) {
        if (roomCode.isBlank()) return
        val message = "Keşif Adası'nda 3B co-op maceraya katıl!\n" +
            "Oda Kodu: $roomCode\n" +
            "Hızlı Katıl: kesifadasi://join?code=$roomCode"
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Keşif Adası Daveti — #$roomCode")
            putExtra(Intent.EXTRA_TEXT, message)
        }
        startActivity(Intent.createChooser(shareIntent, "Arkadaşını Davet Et"))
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
    onShareInvite: (String) -> Unit,
    onSessionChanged: (active: Boolean, roomCode: String, uid: String, nickname: String, avatarId: Int) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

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

    LaunchedEffect(state.screen, state.roomCode, state.selfUid, state.nickname, state.avatarId) {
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
            onSelectAvatar = viewModel::selectAvatar,
            onCreateRoom = viewModel::createRoom,
            onOpenJoinDialog = { viewModel.toggleJoinDialog(true) },
            onCloseJoinDialog = { viewModel.toggleJoinDialog(false) },
            onJoinCodeChange = viewModel::updateJoinCode,
            onConfirmJoin = viewModel::joinRoom,
            onOpenGuide = { viewModel.toggleGuideModal(true) },
            onOpenUpdates = viewModel::openUpdateDialog,
            updateState = updateState,
            onDismissError = viewModel::clearError
        )

        AppScreen.LOBBY -> {
            BackHandler { viewModel.finishAndReturnToMenu(deleteRoom = false) }
            LobbyScreen(
                state = state,
                voiceState = voiceState,
                onToggleMic = viewModel::toggleMicMute,
                onToggleVoice = viewModel::toggleVoiceEnabled,
                onRequestMicPermission = { onRequestMicPermission(false) },
                onShareInvite = { onShareInvite(state.roomCode) },
                onToggleReady = viewModel::toggleReady,
                onStartGame = viewModel::startGame,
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
                onShareInvite = { onShareInvite(state.roomCode) },
                onJoystickMove = { x, y -> viewModel.gameInput.setJoystick(x, y) },
                onCameraDrag = { dx -> viewModel.gameInput.addCameraDrag(dx) },
                onActionPressed = { viewModel.gameInput.triggerAction() },
                onSelectRole = viewModel::selectRole,
                onOpenQuickChat = { viewModel.toggleQuickChat(true) },
                onCloseQuickChat = { viewModel.toggleQuickChat(false) },
                onSelectEmote = viewModel::sendPresetEmote,
                onOpenGuide = { viewModel.toggleGuideModal(true) },
                onLeaveGame = { viewModel.finishAndReturnToMenu(deleteRoom = false) },
                onPlayAgain = viewModel::replayFromVictory,
                onCompleteAndExit = { viewModel.finishAndReturnToMenu(deleteRoom = true) }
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
