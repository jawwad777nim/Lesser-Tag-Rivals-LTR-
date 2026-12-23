package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.data.OnlineArenaRepository
import com.example.engine.BlasterAudioEngine
import com.example.engine.HapticEngine
import com.example.model.ArenaState
import com.example.model.FeedEvent
import com.example.model.FeedKind
import com.example.model.MatchConfig
import com.example.model.MatchMode
import com.example.model.MatchSummary
import com.example.model.PlayerProfile
import com.example.ui.components.LtrAmbientBackground
import com.example.ui.screens.ArenaScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.ui.screens.BadgeScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.ElevatedBlue
import com.example.ui.theme.HitEmerald
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.LtrTheme
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.OnDarkPrimary
import com.example.ui.theme.OnDarkSecondary
import com.example.viewmodel.LtrViewModel
import com.example.viewmodel.MatchHistoryUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_HOME = "home"
private const val ROUTE_LOBBY = "lobby"
private const val ROUTE_ARENA = "arena"
private const val ROUTE_BADGE = "badge"
private const val ROUTE_STATS = "stats"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainTabs = listOf(
    NavTab(ROUTE_HOME, "PLAY", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavTab(ROUTE_LOBBY, "ONLINE", Icons.Rounded.Public, Icons.Outlined.Public, "nav_lobby"),
    NavTab(ROUTE_BADGE, "ABOUT", Icons.Rounded.Badge, Icons.Outlined.Badge, "nav_badge"),
    NavTab(ROUTE_STATS, "LOGS", Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_stats")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LtrTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var playingOfflineSolo by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                playingOfflineSolo = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        if (playingOfflineSolo) {
            OfflinePracticeArena(onExit = { playingOfflineSolo = false })
        } else {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onPlaySoloOffline = { playingOfflineSolo = true }
            )
        }
    } else {
        key(user.uid) {
            val defaultCallsign = (user.displayName?.substringBefore(" ") ?: "NOVA")
                .uppercase()
                .filter { it.isLetterOrDigit() || it == '_' }
                .take(12)
                .ifBlank { "NOVA_01" }

            val vm: LtrViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        LtrViewModel(
                            repository = OnlineArenaRepository(db),
                            currentUserId = user.uid,
                            defaultCallsign = defaultCallsign,
                            audioEngine = BlasterAudioEngine(),
                            hapticEngine = HapticEngine(app)
                        )
                    }
                }
            )
            LtrApp(
                vm = vm,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun LtrApp(
    vm: LtrViewModel,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

    val profile by vm.profile.collectAsStateWithLifecycle()
    val historyState by vm.matchHistoryState.collectAsStateWithLifecycle()
    val roomState by vm.roomState.collectAsStateWithLifecycle()
    val roomStatus by vm.roomStatus.collectAsStateWithLifecycle()
    val roomError by vm.roomError.collectAsStateWithLifecycle()
    val isRoomBusy by vm.isRoomBusy.collectAsStateWithLifecycle()
    val matchConfig by vm.matchConfig.collectAsStateWithLifecycle()
    val arenaState by vm.arenaState.collectAsStateWithLifecycle()
    val matchSummary by vm.matchSummary.collectAsStateWithLifecycle()
    val torchPulse by vm.torchPulse.collectAsStateWithLifecycle()
    val shouldEnterArena by vm.shouldEnterArena.collectAsStateWithLifecycle()

    val historyItems = (historyState as? MatchHistoryUiState.Success)?.items.orEmpty()
    val connectedCount = ((roomState?.players?.size ?: 1) - 1).coerceAtLeast(0)

    LaunchedEffect(shouldEnterArena) {
        if (shouldEnterArena) {
            vm.consumeEnterArenaTrigger()
            navController.navigate(ROUTE_ARENA) { launchSingleTop = true }
        }
    }

    val showBottomBar = currentRoute != ROUTE_ARENA

    Box(modifier = Modifier.fillMaxSize()) {
        LtrAmbientBackground {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = if (showBottomBar) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(ROUTE_HOME) {
                        HomeScreen(
                            profile = profile,
                            history = historyItems,
                            activeRoomCode = roomState?.roomCode,
                            roomPlayerCount = roomState?.players?.size ?: 0,
                            onStartPractice = {
                                vm.startMatch(practiceMode = true)
                                navController.navigate(ROUTE_ARENA) { launchSingleTop = true }
                            },
                            onOpenLobby = {
                                navController.navigate(ROUTE_LOBBY) {
                                    popUpTo(ROUTE_HOME) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onOpenBadge = {
                                navController.navigate(ROUTE_BADGE) {
                                    popUpTo(ROUTE_HOME) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onSelectBlaster = vm::setBlaster
                        )
                    }
                    composable(ROUTE_LOBBY) {
                        LobbyScreen(
                            currentUserId = vm.currentUserId,
                            profile = profile,
                            matchConfig = matchConfig,
                            roomState = roomState,
                            statusText = roomStatus,
                            errorText = roomError,
                            isBusy = isRoomBusy,
                            onCreateRoom = vm::createOnlineRoom,
                            onJoinRoom = vm::joinOnlineRoom,
                            onLeaveRoom = vm::leaveOnlineRoom,
                            onSetMode = vm::setMatchMode,
                            onSetDuration = vm::setDurationSec,
                            onSetDetection = vm::setDetectionMode,
                            onLaunchArena = { practice ->
                                vm.startMatch(practiceMode = practice)
                                navController.navigate(ROUTE_ARENA) { launchSingleTop = true }
                            }
                        )
                    }
                    composable(ROUTE_BADGE) {
                        BadgeScreen(
                            profile = profile,
                            userEmail = userEmail,
                            onSaveCallsign = vm::setCallsign,
                            onSelectTeam = vm::setTeam,
                            onSelectTargetPreset = vm::setTargetPreset,
                            onToggleSound = vm::toggleSound,
                            onToggleHaptics = vm::toggleHaptics,
                            onToggleTorch = vm::toggleTorchFlash,
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            }
                        )
                    }
                    composable(ROUTE_STATS) {
                        StatsScreen(
                            uiState = historyState,
                            onClearHistory = vm::clearHistory
                        )
                    }
                    composable(ROUTE_ARENA) {
                        ArenaScreen(
                            profile = profile,
                            state = arenaState,
                            connectedRivals = connectedCount,
                            torchPulse = torchPulse,
                            onTargetLockUpdate = vm::updateTargetLock,
                            onCameraReady = vm::updateCameraReady,
                            onFire = vm::fireBlaster,
                            onReload = vm::reloadBlaster,
                            onCalibrate = vm::calibrateCurrentReticleColor,
                            onToggleSound = vm::toggleSound,
                            onToggleTorch = vm::toggleTorchFlash,
                            onExit = {
                                vm.exitArenaEarly()
                                navController.popBackStack()
                            }
                        )
                    }
                }
            }

            // Floating Frosted iOS-Style Glass Navigation Pill
            if (showBottomBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(30.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.48f),
                                    HyperCyan.copy(alpha = 0.35f),
                                    Color.White.copy(alpha = 0.14f)
                                )
                            )
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 460.dp)
                            .height(66.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF1E3A8A).copy(alpha = 0.56f),
                                            Color(0xFF0A1638).copy(alpha = 0.78f)
                                        )
                                    )
                                )
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            mainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(
                                            if (selected) HyperCyan.copy(alpha = 0.24f) else Color.Transparent
                                        )
                                        .clickable {
                                            if (!selected) {
                                                navController.navigate(tab.route) {
                                                    popUpTo(ROUTE_HOME) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        }
                                        .testTag(tab.testTag),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                            tint = if (selected) HyperCyan else OnDarkSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) HyperCyan else OnDarkSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Post-match Summary Overlay
        matchSummary?.let { summary ->
            MatchSummaryDialog(
                summary = summary,
                onDismiss = { vm.dismissMatchSummary() },
                onPlayAgain = {
                    val solo = summary.rivalCount == 0
                    vm.dismissMatchSummary()
                    vm.startMatch(practiceMode = solo)
                    if (currentRoute != ROUTE_ARENA) {
                        navController.navigate(ROUTE_ARENA) { launchSingleTop = true }
                    }
                }
            )
        }
    }
}

@Composable
private fun MatchSummaryDialog(
    summary: MatchSummary,
    onDismiss: () -> Unit,
    onPlayAgain: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightPanel.copy(alpha = 0.96f),
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = if (summary.won) HitEmerald else HyperCyan,
                modifier = Modifier.size(38.dp)
            )
        },
        title = {
            Text(
                text = if (summary.won) "MISSION COMPLETE" else "SESSION LOGGED",
                style = MaterialTheme.typography.headlineMedium,
                color = OnDarkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(summary.modeLabel, style = MaterialTheme.typography.labelLarge, color = HyperCyan)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryStatPill("TAGS", "${summary.tags}", Modifier.weight(1f))
                    SummaryStatPill("ACC", "${summary.accuracy}%", Modifier.weight(1f))
                    SummaryStatPill("DMG", "${summary.damageDealt}", Modifier.weight(1f))
                }
                Text(
                    text = "${summary.hits}/${summary.shots} shots landed • Best streak: ${summary.bestStreak}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnDarkSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onPlayAgain,
                colors = ButtonDefaults.buttonColors(containerColor = HyperCyan, contentColor = AbyssNavy),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("summary_play_again_button")
            ) {
                Text("DEPLOY AGAIN", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = ElevatedBlue, contentColor = OnDarkPrimary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("summary_done_button")
            ) {
                Text("DONE", style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun SummaryStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ElectricCobalt.copy(alpha = 0.24f),
        border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = OnDarkSecondary)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, color = OnDarkPrimary)
        }
    }
}

@Composable
private fun OfflinePracticeArena(onExit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audioEngine = remember { BlasterAudioEngine() }
    val hapticEngine = remember { HapticEngine(context.applicationContext) }

    var profile by remember { mutableStateOf(PlayerProfile(callsign = "SOLO_01")) }
    var torchPulse by remember { mutableStateOf(false) }
    var lastFireAtMs by remember { mutableStateOf(0L) }
    var state by remember {
        mutableStateOf(
            ArenaState(
                isActive = true,
                config = MatchConfig(mode = MatchMode.PRACTICE, durationSec = 180),
                remainingSec = 180,
                health = 100,
                maxHealth = 100,
                ammo = profile.blaster.magSize,
                maxAmmo = profile.blaster.magSize,
                feed = listOf(FeedEvent(message = "OFFLINE RANGE • SIGN IN FOR ONLINE", kind = FeedKind.SYSTEM))
            )
        )
    }

    LaunchedEffect(profile.soundEnabled, profile.hapticsEnabled) {
        audioEngine.enabled = profile.soundEnabled
        hapticEngine.enabled = profile.hapticsEnabled
    }

    LaunchedEffect(Unit) {
        while (state.isActive && state.remainingSec > 0) {
            delay(1000L)
            state = state.copy(remainingSec = (state.remainingSec - 1).coerceAtLeast(0))
        }
    }

    fun triggerReload() {
        if (state.isReloading || state.ammo >= state.maxAmmo) return
        state = state.copy(isReloading = true)
        audioEngine.playReload()
        hapticEngine.reloadClick()
        scope.launch {
            delay(profile.blaster.reloadMs)
            state = state.copy(ammo = state.maxAmmo, isReloading = false)
        }
    }

    ArenaScreen(
        profile = profile,
        state = state,
        connectedRivals = 0,
        torchPulse = torchPulse,
        onTargetLockUpdate = { lock -> state = state.copy(targetLock = lock) },
        onCameraReady = { ready -> state = state.copy(cameraReady = ready) },
        onFire = {
            val now = System.currentTimeMillis()
            if (state.isReloading || now - lastFireAtMs < profile.blaster.fireCooldownMs) return@ArenaScreen
            if (state.ammo <= 0) {
                audioEngine.playEmptyClick()
                triggerReload()
                return@ArenaScreen
            }
            lastFireAtMs = now
            val nextAmmo = state.ammo - 1
            val isHit = state.targetLock.isLocked || state.targetLock.isQrVerified
            val isCrit = state.targetLock.isQrVerified
            val dmg = if (isHit) (if (isCrit) profile.blaster.critDamage else profile.blaster.damage) else 0
            val nextHits = if (isHit) state.hitsLanded + 1 else state.hitsLanded
            val nextTags = if (isHit && nextHits % 3 == 0) state.tagsScored + 1 else state.tagsScored
            val feedItem = when {
                isCrit -> FeedEvent(message = "QR CRIT HIT +$dmg", kind = FeedKind.TAG)
                isHit -> FeedEvent(message = "TARGET HIT +$dmg", kind = FeedKind.HIT)
                else -> FeedEvent(message = "SHOT FIRED", kind = FeedKind.SYSTEM)
            }
            state = state.copy(
                ammo = nextAmmo,
                shotsFired = state.shotsFired + 1,
                hitsLanded = nextHits,
                tagsScored = nextTags,
                damageDealt = state.damageDealt + dmg,
                lastShotAtMs = now,
                lastHitAtMs = if (isHit) now else state.lastHitAtMs,
                lastHitCrit = isCrit,
                feed = (listOf(feedItem) + state.feed).take(4)
            )
            audioEngine.playLaserShot(1.0f)
            hapticEngine.recoilPulse()
            if (isHit) {
                audioEngine.playHitConfirm(isCrit)
                hapticEngine.hitConfirm(isCrit)
            }
            if (profile.torchFlashEnabled) {
                scope.launch {
                    torchPulse = true
                    delay(70L)
                    torchPulse = false
                }
            }
            if (nextAmmo == 0) triggerReload()
        },
        onReload = { triggerReload() },
        onCalibrate = {
            val lock = state.targetLock
            if (lock.sampledSat > 0.15f) {
                profile = profile.copy(customHue = lock.sampledHue, customSat = (lock.sampledSat * 0.6f).coerceIn(0.22f, 0.5f))
                state = state.copy(feed = (listOf(FeedEvent(message = "LOCKED HUE ${lock.sampledHue.toInt()}°", kind = FeedKind.SYSTEM)) + state.feed).take(4))
            }
        },
        onToggleSound = { profile = profile.copy(soundEnabled = !profile.soundEnabled) },
        onToggleTorch = { profile = profile.copy(torchFlashEnabled = !profile.torchFlashEnabled) },
        onExit = onExit
    )
}

