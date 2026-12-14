package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.firebase.CredentialAuthHelper
import com.example.firebase.LicenseAndProfileRepository
import com.example.firebase.authStateFlow
import com.example.ui.components.OneTimeNameLockDialog
import com.example.ui.components.TrialPromoDialog
import com.example.ui.screens.AssistantHomeScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DevSecurityLabScreen
import com.example.ui.screens.DeviceControlScreen
import com.example.ui.screens.MemoryVaultScreen
import com.example.ui.screens.PermissionActivationGateScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SaraAiTheme
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.SaraViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable

@Serializable object AssistantRoute
@Serializable object ControlsRoute
@Serializable object LabRoute
@Serializable object VaultRoute

private data class NavTab(
    val label: String,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianVoid.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianSurface.toArgb())
        )
        setContent {
            SaraAiTheme {
                AppContent(
                    onApplyWindowFlags = { keepScreenOn, alwaysActive ->
                        if (keepScreenOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                            setShowWhenLocked(alwaysActive)
                            setTurnScreenOn(alwaysActive)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AppContent(
    onApplyWindowFlags: (keepScreenOn: Boolean, alwaysActive: Boolean) -> Unit
) {
    val authUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    val currentUser = authUser
    if (currentUser == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(currentUser.uid) {
            val appContext = context.applicationContext
            val cloudRepo = remember(currentUser.uid) {
                LicenseAndProfileRepository(appContext)
            }
            val vm: SaraViewModel = viewModel(
                key = currentUser.uid,
                factory = viewModelFactory {
                    initializer {
                        SaraViewModel(
                            appContext = appContext,
                            currentUserId = currentUser.uid,
                            cloudRepo = cloudRepo,
                            signedInEmail = currentUser.email.orEmpty(),
                            signedInDisplayName = currentUser.displayName.orEmpty()
                        )
                    }
                }
            )
            SaraRootApp(
                userEmail = currentUser.email.orEmpty(),
                onApplyWindowFlags = onApplyWindowFlags,
                onSignOut = {
                    CredentialAuthHelper.signOut(credentialManager, scope)
                },
                viewModel = vm
            )
        }
    }
}

@Composable
private fun SaraRootApp(
    userEmail: String,
    onApplyWindowFlags: (keepScreenOn: Boolean, alwaysActive: Boolean) -> Unit,
    onSignOut: () -> Unit,
    viewModel: SaraViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val identity by viewModel.identityState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val voiceCommands by viewModel.voiceCommands.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isAcousticListening by viewModel.isAcousticListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val permissions by viewModel.permissionMatrix.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val labCodeOutput by viewModel.labCodeOutput.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val promoError by viewModel.promoError.collectAsStateWithLifecycle()

    var showNameDialog by remember { mutableStateOf(false) }
    var showTrialPromoDialog by remember { mutableStateOf(false) }
    var pendingAcousticAfterMic by remember { mutableStateOf(false) }

    LaunchedEffect(identity.keepScreenOn, identity.alwaysActiveEnabled) {
        onApplyWindowFlags(identity.keepScreenOn, identity.alwaysActiveEnabled)
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val multipleRuntimeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshSystemSnapshot()
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshSystemSnapshot()
        if (granted) {
            if (pendingAcousticAfterMic) {
                pendingAcousticAfterMic = false
                viewModel.startAcousticTfliteCommand()
            } else {
                viewModel.startVoiceListening()
            }
        } else {
            pendingAcousticAfterMic = false
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemSnapshot()
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemSnapshot()
    }

    val assistantRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemSnapshot()
    }

    fun requestAllRuntimePermissions() {
        val permsToAsk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        multipleRuntimeLauncher.launch(permsToAsk)
    }

    fun launchAssistantRoleSelection() {
        val intent = viewModel.requestAssistantRoleIntent()
        if (intent != null) {
            runCatching { assistantRoleLauncher.launch(intent) }
        }
    }

    fun toggleVoiceWithPermission() {
        if (isListening) {
            viewModel.stopVoiceListening()
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.startVoiceListening()
        } else {
            pendingAcousticAfterMic = false
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun triggerAcousticWithPermission() {
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.startAcousticTfliteCommand()
        } else {
            pendingAcousticAfterMic = true
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val isGatePending = !identity.assistantPermissionsConfirmed || !permissions.isActivationGateSatisfied

    if (isGatePending) {
        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { gatePadding ->
            PermissionActivationGateScreen(
                identity = identity,
                userEmail = userEmail,
                permissions = permissions,
                onRequestAllRuntimePermissions = { requestAllRuntimePermissions() },
                onRequestDeviceAdmin = {
                    deviceAdminLauncher.launch(viewModel.deviceAdminIntent())
                },
                onOpenAccessibilitySettings = {
                    viewModel.openAccessibilitySettings()
                },
                onRequestAssistantRole = { launchAssistantRoleSelection() },
                onOpenAppDetailsSettings = {
                    viewModel.openAppDetailsSettings()
                },
                onInitializeAiCore = {
                    viewModel.confirmActivationGate()
                },
                onSignOut = onSignOut,
                modifier = Modifier.padding(gatePadding)
            )
        }
        return
    }

    val tabs = remember {
        listOf(
            NavTab("J.A.R.V.I.S.", AssistantRoute, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_core"),
            NavTab("Controls", ControlsRoute, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_controls"),
            NavTab("Dev & Sec", LabRoute, Icons.Filled.Code, Icons.Outlined.Code, "nav_lab"),
            NavTab("Vault", VaultRoute, Icons.Filled.Lock, Icons.Outlined.Lock, "nav_vault")
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ObsidianElevated,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = ObsidianSurface) {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = AssistantRoute
                    ) {
                        composable<AssistantRoute> {
                            AssistantHomeScreen(
                                identity = identity,
                                telemetry = telemetry,
                                permissions = permissions,
                                messages = messages,
                                isListening = isListening,
                                isAcousticListening = isAcousticListening,
                                isSpeaking = isSpeaking,
                                isProcessing = isProcessing,
                                audioLevel = audioLevel,
                                partialTranscript = partialTranscript,
                                voiceError = voiceError,
                                onToggleVoice = { toggleVoiceWithPermission() },
                                onTriggerAcousticTflite = { triggerAcousticWithPermission() },
                                onToggleTts = { viewModel.toggleTts(!identity.ttsEnabled) },
                                onSelectVoicePersona = { viewModel.setVoicePersona(it) },
                                onToggleMemoryRetention = { viewModel.setMemoryRetentionEnabled(it) },
                                onToggleCloudUploadFirewall = { viewModel.setAllowCloudUploadPersonalData(it) },
                                onOpenTrialPromoDialog = {
                                    viewModel.clearPromoError()
                                    showTrialPromoDialog = true
                                },
                                onOpenNameLockDialog = { showNameDialog = true },
                                onSendMessage = { viewModel.sendUserMessage(it) }
                            )
                        }
                        composable<ControlsRoute> {
                            DeviceControlScreen(
                                identity = identity,
                                permissions = permissions,
                                apps = installedApps,
                                onLockScreen = { viewModel.lockScreenNow() },
                                onToggleAlwaysActive = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val hasNotif = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!hasNotif) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                    viewModel.setAlwaysActive(enabled)
                                },
                                onToggleKeepScreenOn = { viewModel.setKeepScreenOn(it) },
                                onToggleFlashlight = { viewModel.toggleFlashlight() },
                                onMuteAudio = { viewModel.adjustAudio(it) },
                                onOpenSettings = { viewModel.openSystemSettings(it) },
                                onTriggerGlobalAction = { viewModel.triggerGlobalAction(it) },
                                onRequestMicPermission = {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onRequestNotifPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onRequestDeviceAdmin = {
                                    deviceAdminLauncher.launch(viewModel.deviceAdminIntent())
                                },
                                onOpenAccessibilitySettings = {
                                    viewModel.openAccessibilitySettings()
                                },
                                onRequestAssistantRole = {
                                    launchAssistantRoleSelection()
                                },
                                onOpenAppDetailsSettings = {
                                    viewModel.openAppDetailsSettings()
                                },
                                onLaunchApp = { viewModel.launchApp(it) }
                            )
                        }
                        composable<LabRoute> {
                            DevSecurityLabScreen(
                                telemetry = telemetry,
                                apps = installedApps,
                                codeOutput = labCodeOutput,
                                onGenerateCode = { viewModel.synthesizeCode(it) },
                                onRefreshDiagnostics = { viewModel.refreshAppsAndSecurity() }
                            )
                        }
                        composable<VaultRoute> {
                            MemoryVaultScreen(
                                identity = identity,
                                userEmail = userEmail,
                                memories = memories,
                                voiceCommands = voiceCommands,
                                onToggleMemoryRetention = { viewModel.setMemoryRetentionEnabled(it) },
                                onToggleCloudUploadFirewall = { viewModel.setAllowCloudUploadPersonalData(it) },
                                onSelectVoicePersona = { viewModel.setVoicePersona(it) },
                                onTestVoicePersona = { viewModel.testVoicePersona(it) },
                                onOpenTrialPromoDialog = {
                                    viewModel.clearPromoError()
                                    showTrialPromoDialog = true
                                },
                                onSignOut = onSignOut,
                                onOpenNameLockDialog = { showNameDialog = true },
                                onAddVoiceCommand = { trig, type, arg, reply ->
                                    viewModel.addCustomVoiceCommand(trig, type, arg, reply)
                                },
                                onToggleVoiceCommand = { id, enabled ->
                                    viewModel.toggleVoiceCommand(id, enabled)
                                },
                                onDeleteVoiceCommand = { viewModel.deleteVoiceCommand(it) },
                                onSaveMemory = { title, content, cat ->
                                    viewModel.saveManualMemory(title, content, cat)
                                },
                                onDeleteMemory = { viewModel.deleteMemory(it) },
                                onWipeVault = { viewModel.wipeAllVaultData() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNameDialog) {
        OneTimeNameLockDialog(
            currentName = identity.assistantName,
            isAlreadyLocked = identity.isNameLocked,
            onDismiss = { showNameDialog = false },
            onConfirmPermanentName = { chosen ->
                viewModel.confirmOneTimeName(chosen)
                showNameDialog = false
            }
        )
    }

    val isBlockingGate = identity.license.isDailyQuotaExhausted
    if (showTrialPromoDialog || isBlockingGate) {
        TrialPromoDialog(
            license = identity.license,
            isBlockingGate = isBlockingGate,
            promoError = promoError,
            onDismiss = {
                viewModel.clearPromoError()
                showTrialPromoDialog = false
            },
            onRedeemPromo = { code ->
                viewModel.redeemPromoCode(code)
            },
            onSignOut = {
                showTrialPromoDialog = false
                onSignOut()
            }
        )
    }
}
