package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.engine.OpticalTargetAnalyzer
import com.example.model.ArenaState
import com.example.model.FeedKind
import com.example.model.PlayerProfile
import com.example.model.TargetLockResult
import com.example.ui.components.TacticalReticleOverlay
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BorderCobalt
import com.example.ui.theme.DeepCrimsonOverlay
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.ElevatedBlue
import com.example.ui.theme.HitEmerald
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.OnDarkPrimary
import com.example.ui.theme.OnDarkSecondary
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.Executors

@Composable
fun ArenaScreen(
    profile: PlayerProfile,
    state: ArenaState,
    connectedRivals: Int,
    torchPulse: Boolean,
    onTargetLockUpdate: (TargetLockResult) -> Unit,
    onCameraReady: (Boolean) -> Unit,
    onFire: () -> Unit,
    onReload: () -> Unit,
    onCalibrate: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleTorch: () -> Unit,
    onExit: () -> Unit
) {
    BackHandler { onExit() }

    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraUnavailable by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Beam, hit-marker, damage vignette & trigger recoil animations
    val beamProgress = remember { Animatable(0f) }
    val hitMarkerProgress = remember { Animatable(0f) }
    val damageFlash = remember { Animatable(0f) }
    val triggerScale = remember { Animatable(1f) }

    LaunchedEffect(state.lastShotAtMs) {
        if (state.lastShotAtMs > 0L) {
            beamProgress.snapTo(1f)
            triggerScale.snapTo(0.88f)
            beamProgress.animateTo(0f, animationSpec = tween(180))
            triggerScale.animateTo(1f, animationSpec = tween(120))
        }
    }
    LaunchedEffect(state.lastHitAtMs) {
        if (state.lastHitAtMs > 0L) {
            hitMarkerProgress.snapTo(1f)
            hitMarkerProgress.animateTo(0f, animationSpec = tween(260))
        }
    }
    LaunchedEffect(state.lastDamageAtMs) {
        if (state.lastDamageAtMs > 0L) {
            damageFlash.snapTo(1f)
            damageFlash.animateTo(0f, animationSpec = tween(360))
        }
    }

    // Keep fallback target lock pulsing cleanly when no live camera feed is available
    LaunchedEffect(hasCameraPermission, cameraUnavailable) {
        if (!hasCameraPermission || cameraUnavailable) {
            onCameraReady(false)
            onTargetLockUpdate(
                TargetLockResult(
                    colorMatchRatio = 0.36f,
                    sampledHue = profile.activeHue,
                    sampledSat = 0.85f,
                    sampledVal = 0.9f,
                    lockStrength = 0.88f,
                    isLocked = true
                )
            )
            while (!hasCameraPermission || cameraUnavailable) {
                delay(1500L)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNavy)
    ) {
        // Live CameraX background or holographic blue range fallback
        if (hasCameraPermission && !cameraUnavailable) {
            CameraXTargetingView(
                profile = profile,
                state = state,
                torchPulse = torchPulse,
                onTargetLockUpdate = onTargetLockUpdate,
                onCameraState = { ready, unavailable ->
                    onCameraReady(ready)
                    cameraUnavailable = unavailable
                }
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.img_target_practice_1797999534388),
                contentDescription = "Holographic laser tag training target",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AbyssNavy.copy(alpha = 0.35f))
            )
        }

        // Subtle blue HUD vignette edges
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            AbyssNavy.copy(alpha = 0.72f),
                            Color.Transparent,
                            Color.Transparent,
                            AbyssNavy.copy(alpha = 0.86f)
                        )
                    )
                )
        )

        // Incoming damage vignette pulse
        if (damageFlash.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepCrimsonOverlay.copy(alpha = damageFlash.value * 0.65f))
            )
        }

        // Center tactical reticle & live laser FX canvas
        TacticalReticleOverlay(
            lock = state.targetLock,
            beamProgress = beamProgress.value,
            hitMarkerProgress = hitMarkerProgress.value,
            isHitCrit = state.lastHitCrit,
            modifier = Modifier.fillMaxSize()
        )

        // Top HUD Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Match timer + mode pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MidnightPanel.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (connectedRivals > 0) HitEmerald else HyperCyan)
                        )
                        Text(
                            text = formatTimer(state.remainingSec),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (state.remainingSec <= 15) WarningAmber else OnDarkPrimary
                        )
                        Text(
                            text = state.config.mode.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = HyperCyan
                        )
                    }
                }

                // Utility icon buttons (full 48dp touch targets)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier.testTag("arena_sound_button")
                    ) {
                        Icon(
                            imageVector = if (profile.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Toggle blaster sound",
                            tint = if (profile.soundEnabled) HyperCyan else OnDarkSecondary
                        )
                    }
                    IconButton(
                        onClick = onToggleTorch,
                        modifier = Modifier.testTag("arena_torch_button")
                    ) {
                        Icon(
                            imageVector = if (profile.torchFlashEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            contentDescription = "Toggle muzzle flash torch",
                            tint = if (profile.torchFlashEnabled) HyperCyan else OnDarkSecondary
                        )
                    }
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier.testTag("arena_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Exit arena",
                            tint = OnDarkPrimary
                        )
                    }
                }
            }

            // Shield bar & Score row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MidnightPanel.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, BorderCobalt.copy(alpha = 0.6f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = "Shield health",
                                    tint = if (state.health <= 30) AlertCoral else HyperCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("SHIELD", style = MaterialTheme.typography.labelSmall, color = OnDarkSecondary)
                            }
                            Text(
                                text = "${state.health}/${state.maxHealth}",
                                style = MaterialTheme.typography.labelMedium,
                                color = OnDarkPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(ElevatedBlue)
                        ) {
                            val hpFrac = (state.health.toFloat() / state.maxHealth.coerceAtLeast(1)).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(hpFrac)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(if (hpFrac < 0.3f) AlertCoral else HyperCyan)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MidnightPanel.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("TAGS", style = MaterialTheme.typography.labelSmall, color = HyperCyan)
                        Text(
                            text = "${state.tagsScored}",
                            style = MaterialTheme.typography.titleLarge,
                            color = OnDarkPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MidnightPanel.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, BorderCobalt.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("HITS", style = MaterialTheme.typography.labelSmall, color = OnDarkSecondary)
                        Text(
                            text = "${state.hitsLanded}",
                            style = MaterialTheme.typography.titleLarge,
                            color = HitEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Target Lock Status Pill
            val lock = state.targetLock
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MidnightPanel.copy(alpha = 0.75f),
                border = BorderStroke(
                    1.dp,
                    when {
                        lock.isQrVerified -> HitEmerald
                        lock.isLocked -> HyperCyan
                        else -> BorderCobalt.copy(alpha = 0.5f)
                    }
                ),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color.hsv(profile.activeHue, 0.85f, 0.95f))
                    )
                    val label = when {
                        lock.isQrVerified -> "QR LOCK: ${lock.qrCallsign}"
                        lock.isLocked -> "TARGET LOCK ${(lock.lockStrength * 100).toInt()}%"
                        !hasCameraPermission -> "TAP TO ENABLE CAMERA"
                        cameraUnavailable -> "RANGE SIMULATOR ACTIVE"
                        else -> "SCANNING • ${state.config.detectionMode.label}"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            lock.isQrVerified -> HitEmerald
                            lock.isLocked -> HyperCyan
                            else -> OnDarkSecondary
                        }
                    )
                }
            }

            // Compact live event feed
            Column(
                modifier = Modifier.align(Alignment.Start),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.feed.take(2).forEach { event ->
                    val pillColor = when (event.kind) {
                        FeedKind.TAG -> HitEmerald
                        FeedKind.HIT -> HyperCyan
                        FeedKind.DAMAGE -> AlertCoral
                        FeedKind.SYSTEM -> OnDarkSecondary
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AbyssNavy.copy(alpha = 0.68f)
                    ) {
                        Text(
                            text = event.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = pillColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        // Camera permission inline banner if denied
        if (!hasCameraPermission) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MidnightPanel.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.65f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "CAMERA ACCESS FOR LIVE TAG",
                        style = MaterialTheme.typography.titleLarge,
                        color = HyperCyan
                    )
                    Text(
                        text = "Enable the camera to aim at real rivals and scan QR badges. You can still test firing on the range target below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnDarkSecondary
                    )
                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HyperCyan,
                            contentColor = AbyssNavy
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("arena_grant_camera_button")
                    ) {
                        Text("ENABLE CAMERA", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Bottom Blaster Deck
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Ammo capacitor bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (state.isReloading) "RECHARGING..." else "${profile.blaster.displayName} • ${state.accuracyPercent}% ACC",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.isReloading) WarningAmber else HyperCyan
                )
                Text(
                    text = "${state.ammo}/${state.maxAmmo}",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (state.ammo <= 2) WarningAmber else OnDarkPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val cellCount = state.maxAmmo.coerceAtMost(20)
                for (i in 0 until cellCount) {
                    val active = i < state.ammo
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    state.isReloading -> WarningAmber.copy(alpha = 0.4f)
                                    active -> HyperCyan
                                    else -> ElevatedBlue.copy(alpha = 0.7f)
                                }
                            )
                    )
                }
            }

            // Fire controls row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Calibrate color lock
                Surface(
                    onClick = onCalibrate,
                    shape = RoundedCornerShape(16.dp),
                    color = MidnightPanel.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BorderCobalt),
                    modifier = Modifier
                        .size(width = 96.dp, height = 64.dp)
                        .testTag("arena_calibrate_button")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Colorize,
                            contentDescription = "Calibrate enemy shirt color",
                            tint = HyperCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "LOCK COLOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnDarkPrimary
                        )
                    }
                }

                // Giant tactile FIRE button
                Surface(
                    shape = CircleShape,
                    color = when {
                        state.isRespawning -> AlertCoral.copy(alpha = 0.4f)
                        state.targetLock.isQrVerified -> HitEmerald
                        state.targetLock.isLocked -> HyperCyan
                        else -> ElectricCobalt
                    },
                    border = BorderStroke(4.dp, Color.White.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .size(96.dp)
                        .scale(triggerScale.value)
                        .clip(CircleShape)
                        .clickable(
                            enabled = !state.isRespawning,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onFire
                        )
                        .testTag("arena_fire_button")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GpsFixed,
                            contentDescription = "Fire laser blaster",
                            tint = AbyssNavy,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "FIRE",
                            style = MaterialTheme.typography.titleLarge,
                            color = AbyssNavy,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Reload button
                Surface(
                    onClick = onReload,
                    shape = RoundedCornerShape(16.dp),
                    color = MidnightPanel.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, if (state.ammo == 0) WarningAmber else BorderCobalt),
                    modifier = Modifier
                        .size(width = 96.dp, height = 64.dp)
                        .testTag("arena_reload_button")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reload blaster",
                            tint = if (state.isReloading) WarningAmber else HyperCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (state.isReloading) "WAIT..." else "RELOAD",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnDarkPrimary
                        )
                    }
                }
            }
        }

        // Respawn Shield Overlay when eliminated
        AnimatedVisibility(
            visible = state.isRespawning,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AbyssNavy.copy(alpha = 0.86f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "SHIELDS DEPLETED",
                        style = MaterialTheme.typography.headlineLarge,
                        color = AlertCoral
                    )
                    Text(
                        text = "${state.respawnSec}",
                        style = MaterialTheme.typography.displayLarge,
                        color = HyperCyan
                    )
                    Text(
                        text = "Recharging plasma shield...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnDarkSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraXTargetingView(
    profile: PlayerProfile,
    state: ArenaState,
    torchPulse: Boolean,
    onTargetLockUpdate: (TargetLockResult) -> Unit,
    onCameraState: (ready: Boolean, unavailable: Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val analyzer = remember { OpticalTargetAnalyzer(onTargetLockUpdate) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(profile.activeHue, profile.activeHueTolerance, profile.activeMinSat, state.config.detectionMode) {
        analyzer.targetHue = profile.activeHue
        analyzer.targetHueTolerance = profile.activeHueTolerance
        analyzer.targetMinSat = profile.activeMinSat
        analyzer.detectionMode = state.config.detectionMode
    }

    LaunchedEffect(torchPulse, boundCamera) {
        runCatching { boundCamera?.cameraControl?.enableTorch(torchPulse) }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            analyzer.close()
            analyzerExecutor.shutdown()
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    LaunchedEffect(previewView, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                val provider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(analyzerExecutor, analyzer) }

                val selector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> null
                }

                if (selector == null) {
                    onCameraState(false, true)
                    return@addListener
                }

                provider.unbindAll()
                boundCamera = provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageAnalysis
                )
                onCameraState(true, false)
            } catch (_: Throwable) {
                onCameraState(false, true)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

private fun formatTimer(totalSec: Int): String {
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%d:%02d", m, s)
}
