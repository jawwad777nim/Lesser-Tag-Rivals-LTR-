package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.TargetLockResult
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.HitEmerald
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.OnDarkSecondary

@Composable
fun LtrAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    // Rich translucent sapphire/cobalt aura background so frosted iOS glass cards glow beautifully
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1D4D),
                        Color(0xFF06112E),
                        Color(0xFF04091A)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Luminous top-right electric blue orb
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF2563EB).copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(size.width * 0.86f, size.height * 0.08f),
                    radius = size.width * 0.88f
                )
            )
            // Frosted cyan glow mid-left
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(HyperCyan.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(size.width * 0.06f, size.height * 0.38f),
                    radius = size.width * 0.85f
                )
            )
            // Deep indigo-blue orb bottom-right
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF0EA5E9).copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.82f),
                    radius = size.width * 0.80f
                )
            )
            // Subtle iOS-style crystalline horizon arc
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.045f), Color.Transparent),
                    center = Offset(size.width * 0.5f, -size.height * 0.08f),
                    radius = size.width * 0.95f
                )
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accentColor: Color = HyperCyan,
    cornerRadius: Dp = 22.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.36f),
                    accentColor.copy(alpha = 0.30f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        )
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.16f),
                        Color(0xFF0F2557).copy(alpha = 0.52f),
                        Color(0xFF081433).copy(alpha = 0.64f)
                    )
                )
            )
        ) {
            // Subtle top specular glass reflection strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.45f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(16.dp),
                content = content
            )
        }
    }
}

@Composable
fun TacticalCard(
    modifier: Modifier = Modifier,
    accentColor: Color = HyperCyan,
    backgroundColor: Color = Color.Transparent,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassCard(
        modifier = modifier,
        accentColor = accentColor,
        onClick = onClick,
        content = content
    )
}

@Composable
fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color = HyperCyan,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.32f),
                    accent.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.12f),
                            Color(0xFF0B1C44).copy(alpha = 0.56f)
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = OnDarkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StatBarRow(
    label: String,
    fraction: Float,
    accent: Color = HyperCyan
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = OnDarkSecondary,
            modifier = Modifier.size(width = 52.dp, height = 16.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(ElectricCobalt, accent)
                        )
                    )
            )
        }
    }
}

@Composable
fun RadarSweepCanvas(
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "internet_pulse")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.18f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_wave"
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * 0.44f

        listOf(1f, 0.7f, 0.42f).forEach { factor ->
            drawCircle(
                color = if (active) HyperCyan.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.18f),
                radius = radius * factor,
                center = center,
                style = Stroke(width = 2f)
            )
        }
        if (active) {
            drawCircle(
                color = HyperCyan.copy(alpha = (1f - pulse) * 0.55f),
                radius = radius * pulse,
                center = center,
                style = Stroke(width = 3.5f)
            )
            rotate(degrees = angle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.72f to Color.Transparent,
                        0.98f to HyperCyan.copy(alpha = 0.45f),
                        1.0f to Color.Transparent,
                        center = center
                    ),
                    startAngle = -50f,
                    sweepAngle = 50f,
                    useCenter = true,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2)
                )
            }
        }
        drawCircle(
            color = if (active) HitEmerald else HyperCyan,
            radius = 10f,
            center = center
        )
        drawCircle(
            color = Color.White,
            radius = 4f,
            center = center
        )
    }
}

@Composable
fun TacticalReticleOverlay(
    lock: TargetLockResult,
    beamProgress: Float,
    hitMarkerProgress: Float,
    isHitCrit: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = minOf(size.width, size.height) * 0.21f
        val reticleColor = when {
            lock.isQrVerified -> HitEmerald
            lock.isLocked -> HyperCyan
            else -> Color(0xFF7DD3FC)
        }

        if (beamProgress > 0.01f) {
            val alpha = beamProgress.coerceIn(0f, 1f)
            val start = Offset(cx, size.height * 0.88f)
            val end = Offset(cx, cy)
            drawLine(
                color = ElectricCobalt.copy(alpha = alpha * 0.55f),
                start = start,
                end = end,
                strokeWidth = 26f * alpha,
                cap = StrokeCap.Round
            )
            drawLine(
                color = HyperCyan.copy(alpha = alpha * 0.95f),
                start = start,
                end = end,
                strokeWidth = 10f * alpha,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = start,
                end = end,
                strokeWidth = 4f * alpha,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = HyperCyan.copy(alpha = alpha * 0.7f),
                radius = 34f * alpha,
                center = end
            )
        }

        drawCircle(
            color = reticleColor.copy(alpha = 0.25f),
            radius = outerR,
            center = Offset(cx, cy),
            style = Stroke(width = 3f)
        )
        if (lock.lockStrength > 0.03f) {
            drawArc(
                color = reticleColor,
                startAngle = -90f,
                sweepAngle = 360f * lock.lockStrength.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(cx - outerR, cy - outerR),
                size = Size(outerR * 2, outerR * 2),
                style = Stroke(width = 6f, cap = StrokeCap.Round)
            )
        }

        val boxHalf = outerR * 0.62f
        val arm = boxHalf * 0.42f
        val stroke = if (lock.isLocked) 5f else 3f
        val left = cx - boxHalf
        val right = cx + boxHalf
        val top = cy - boxHalf
        val bottom = cy + boxHalf

        drawLine(reticleColor, Offset(left, top), Offset(left + arm, top), stroke, StrokeCap.Round)
        drawLine(reticleColor, Offset(left, top), Offset(left, top + arm), stroke, StrokeCap.Round)
        drawLine(reticleColor, Offset(right, top), Offset(right - arm, top), stroke, StrokeCap.Round)
        drawLine(reticleColor, Offset(right, top), Offset(right, top + arm), stroke, StrokeCap.Round)
        drawLine(reticleColor, Offset(left, bottom), Offset(left + arm, bottom), stroke, StrokeCap.Round)
        drawLine(reticleColor, Offset(left, bottom), Offset(left, bottom - arm), stroke, StrokeCap.Round)
        drawLine(reticleColor, Offset(right, bottom), Offset(right - arm, bottom), stroke, StrokeCap.Round)
        drawLine(reticleColor, Offset(right, bottom), Offset(right, bottom - arm), stroke, StrokeCap.Round)

        if (lock.isLocked) {
            drawRoundRect(
                color = reticleColor.copy(alpha = 0.11f),
                topLeft = Offset(left, top),
                size = Size(boxHalf * 2, boxHalf * 2),
                cornerRadius = CornerRadius(14f, 14f)
            )
        }

        drawCircle(color = reticleColor, radius = 5f, center = Offset(cx, cy))
        drawCircle(color = Color.White, radius = 2.5f, center = Offset(cx, cy))

        if (hitMarkerProgress > 0.01f) {
            val hmAlpha = hitMarkerProgress.coerceIn(0f, 1f)
            val hmColor = if (isHitCrit) HitEmerald else HyperCyan
            val inner = 16f
            val outer = 46f * (1.25f - 0.25f * hmAlpha)
            val strokeW = if (isHitCrit) 8f else 6f
            drawLine(hmColor.copy(alpha = hmAlpha), Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), strokeW, StrokeCap.Round)
            drawLine(hmColor.copy(alpha = hmAlpha), Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), strokeW, StrokeCap.Round)
            drawLine(hmColor.copy(alpha = hmAlpha), Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), strokeW, StrokeCap.Round)
            drawLine(hmColor.copy(alpha = hmAlpha), Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), strokeW, StrokeCap.Round)
        }
    }
}
