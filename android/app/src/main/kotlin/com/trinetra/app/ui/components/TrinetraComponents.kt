package com.trinetra.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trinetra.app.ui.TrinetraRoute
import com.trinetra.app.ui.theme.LocalTrinetraColors
import com.trinetra.app.ui.theme.TrinetraColors

enum class TrinetraIconKind {
    SHIELD,
    LOCK,
    WIFI_OFF,
    CHECK_CIRCLE,
    WARNING,
    PHONE,
    PHONE_END,
    MIC,
    MIC_OFF,
    BOLT,
    SETTINGS,
    TERMINAL,
    PSYCHOLOGY,
    ARROW_BACK,
    ARROW_FORWARD,
    CHEVRON_RIGHT,
    DELETE_SWEEP,
    DOWNLOAD,
    INFO,
    TRANSLATE,
    VOLUME_UP
}

@Composable
fun TrinetraIcon(
    kind: TrinetraIconKind,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            TrinetraIconKind.SHIELD -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.1f)
                    lineTo(w * 0.85f, h * 0.25f)
                    lineTo(w * 0.85f, h * 0.52f)
                    cubicTo(w * 0.85f, h * 0.74f, w * 0.68f, h * 0.86f, w * 0.5f, h * 0.92f)
                    cubicTo(w * 0.32f, h * 0.86f, w * 0.15f, h * 0.74f, w * 0.15f, h * 0.52f)
                    lineTo(w * 0.15f, h * 0.25f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
                drawLine(
                    color = tint,
                    start = Offset(w * 0.36f, h * 0.51f),
                    end = Offset(w * 0.46f, h * 0.61f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.46f, h * 0.61f),
                    end = Offset(w * 0.65f, h * 0.41f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
            }
            TrinetraIconKind.LOCK -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.2f, h * 0.44f),
                    size = Size(w * 0.6f, h * 0.44f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                val arc = Path().apply {
                    moveTo(w * 0.33f, h * 0.44f)
                    lineTo(w * 0.33f, h * 0.3f)
                    cubicTo(w * 0.33f, h * 0.15f, w * 0.67f, h * 0.15f, w * 0.67f, h * 0.3f)
                    lineTo(w * 0.67f, h * 0.44f)
                }
                drawPath(arc, color = tint, style = stroke)
            }
            TrinetraIconKind.WIFI_OFF -> {
                drawArc(
                    color = tint,
                    startAngle = 225f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(w * 0.12f, h * 0.22f),
                    size = Size(w * 0.76f, h * 0.76f),
                    style = stroke
                )
                drawArc(
                    color = tint,
                    startAngle = 225f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(w * 0.28f, h * 0.38f),
                    size = Size(w * 0.44f, h * 0.44f),
                    style = stroke
                )
                drawCircle(color = tint, radius = w * 0.06f, center = Offset(w * 0.5f, h * 0.76f))
                drawLine(
                    color = tint,
                    start = Offset(w * 0.18f, h * 0.18f),
                    end = Offset(w * 0.82f, h * 0.82f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
            }
            TrinetraIconKind.CHECK_CIRCLE -> {
                drawCircle(color = tint, radius = w * 0.4f, style = stroke)
                drawLine(
                    color = tint,
                    start = Offset(w * 0.33f, h * 0.51f),
                    end = Offset(w * 0.45f, h * 0.63f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.45f, h * 0.63f),
                    end = Offset(w * 0.68f, h * 0.38f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
            }
            TrinetraIconKind.WARNING -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.14f)
                    lineTo(w * 0.88f, h * 0.84f)
                    lineTo(w * 0.12f, h * 0.84f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
                drawLine(
                    color = tint,
                    start = Offset(w * 0.5f, h * 0.4f),
                    end = Offset(w * 0.5f, h * 0.6f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = tint, radius = w * 0.05f, center = Offset(w * 0.5f, h * 0.73f))
            }
            TrinetraIconKind.PHONE -> {
                val p = Path().apply {
                    moveTo(w * 0.25f, h * 0.2f)
                    lineTo(w * 0.4f, h * 0.2f)
                    lineTo(w * 0.46f, h * 0.36f)
                    lineTo(w * 0.36f, h * 0.45f)
                    cubicTo(w * 0.42f, h * 0.56f, w * 0.44f, h * 0.58f, w * 0.55f, h * 0.64f)
                    lineTo(w * 0.64f, h * 0.54f)
                    lineTo(w * 0.8f, h * 0.6f)
                    lineTo(w * 0.8f, h * 0.75f)
                    cubicTo(w * 0.8f, h * 0.82f, w * 0.72f, h * 0.85f, w * 0.65f, h * 0.84f)
                    cubicTo(w * 0.35f, h * 0.79f, w * 0.21f, h * 0.65f, w * 0.16f, h * 0.35f)
                    cubicTo(w * 0.15f, h * 0.28f, w * 0.18f, h * 0.2f, w * 0.25f, h * 0.2f)
                }
                drawPath(p, color = tint, style = stroke)
            }
            TrinetraIconKind.PHONE_END -> {
                val p = Path().apply {
                    moveTo(w * 0.14f, h * 0.56f)
                    cubicTo(w * 0.32f, h * 0.38f, w * 0.68f, h * 0.38f, w * 0.86f, h * 0.56f)
                    lineTo(w * 0.82f, h * 0.68f)
                    lineTo(w * 0.66f, h * 0.64f)
                    lineTo(w * 0.64f, h * 0.54f)
                    cubicTo(w * 0.54f, h * 0.51f, w * 0.46f, h * 0.51f, w * 0.36f, h * 0.54f)
                    lineTo(w * 0.34f, h * 0.64f)
                    lineTo(w * 0.18f, h * 0.68f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }
            TrinetraIconKind.MIC, TrinetraIconKind.MIC_OFF -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.37f, h * 0.14f),
                    size = Size(w * 0.26f, h * 0.44f),
                    cornerRadius = CornerRadius(w * 0.13f, w * 0.13f),
                    style = stroke
                )
                drawArc(
                    color = tint,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.25f, h * 0.32f),
                    size = Size(w * 0.5f, h * 0.4f),
                    style = stroke
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.5f, h * 0.72f),
                    end = Offset(w * 0.5f, h * 0.86f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
                if (kind == TrinetraIconKind.MIC_OFF) {
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.18f, h * 0.18f),
                        end = Offset(w * 0.82f, h * 0.82f),
                        strokeWidth = w * 0.09f,
                        cap = StrokeCap.Round
                    )
                }
            }
            TrinetraIconKind.BOLT -> {
                val p = Path().apply {
                    moveTo(w * 0.56f, h * 0.12f)
                    lineTo(w * 0.24f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.88f)
                    lineTo(w * 0.76f, h * 0.46f)
                    lineTo(w * 0.52f, h * 0.46f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }
            TrinetraIconKind.SETTINGS -> {
                drawCircle(color = tint, radius = w * 0.18f, style = stroke)
                drawCircle(color = tint, radius = w * 0.35f, style = stroke)
            }
            TrinetraIconKind.TERMINAL -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.14f, h * 0.2f),
                    size = Size(w * 0.72f, h * 0.6f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.28f, h * 0.4f),
                    end = Offset(w * 0.42f, h * 0.5f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.42f, h * 0.5f),
                    end = Offset(w * 0.28f, h * 0.6f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.5f, h * 0.6f),
                    end = Offset(w * 0.7f, h * 0.6f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
            }
            TrinetraIconKind.PSYCHOLOGY -> {
                drawCircle(color = tint, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.46f), style = stroke)
                drawLine(
                    color = tint,
                    start = Offset(w * 0.5f, h * 0.3f),
                    end = Offset(w * 0.5f, h * 0.62f),
                    strokeWidth = w * 0.08f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.34f, h * 0.46f),
                    end = Offset(w * 0.66f, h * 0.46f),
                    strokeWidth = w * 0.08f,
                    cap = StrokeCap.Round
                )
            }
            TrinetraIconKind.ARROW_BACK -> {
                drawLine(color = tint, start = Offset(w * 0.78f, h * 0.5f), end = Offset(w * 0.22f, h * 0.5f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.46f, h * 0.26f), end = Offset(w * 0.22f, h * 0.5f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.46f, h * 0.74f), end = Offset(w * 0.22f, h * 0.5f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
            }
            TrinetraIconKind.ARROW_FORWARD -> {
                drawLine(color = tint, start = Offset(w * 0.22f, h * 0.5f), end = Offset(w * 0.78f, h * 0.5f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.54f, h * 0.26f), end = Offset(w * 0.78f, h * 0.5f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.54f, h * 0.74f), end = Offset(w * 0.78f, h * 0.5f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
            }
            TrinetraIconKind.CHEVRON_RIGHT -> {
                drawLine(color = tint, start = Offset(w * 0.38f, h * 0.24f), end = Offset(w * 0.64f, h * 0.5f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.64f, h * 0.5f), end = Offset(w * 0.38f, h * 0.76f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
            }
            TrinetraIconKind.DELETE_SWEEP -> {
                drawLine(color = tint, start = Offset(w * 0.2f, h * 0.3f), end = Offset(w * 0.8f, h * 0.3f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.28f, h * 0.3f),
                    size = Size(w * 0.44f, h * 0.54f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                    style = stroke
                )
            }
            TrinetraIconKind.DOWNLOAD -> {
                drawLine(color = tint, start = Offset(w * 0.5f, h * 0.18f), end = Offset(w * 0.5f, h * 0.66f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.32f, h * 0.48f), end = Offset(w * 0.5f, h * 0.66f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.68f, h * 0.48f), end = Offset(w * 0.5f, h * 0.66f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.22f, h * 0.82f), end = Offset(w * 0.78f, h * 0.82f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
            }
            TrinetraIconKind.INFO -> {
                drawCircle(color = tint, radius = w * 0.4f, style = stroke)
                drawCircle(color = tint, radius = w * 0.05f, center = Offset(w * 0.5f, h * 0.32f))
                drawLine(color = tint, start = Offset(w * 0.5f, h * 0.46f), end = Offset(w * 0.5f, h * 0.7f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
            }
            TrinetraIconKind.TRANSLATE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.16f, h * 0.2f),
                    size = Size(w * 0.68f, h * 0.6f),
                    cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
                    style = stroke
                )
                drawLine(color = tint, start = Offset(w * 0.3f, h * 0.42f), end = Offset(w * 0.7f, h * 0.42f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.5f, h * 0.32f), end = Offset(w * 0.5f, h * 0.68f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }
            TrinetraIconKind.VOLUME_UP -> {
                val p = Path().apply {
                    moveTo(w * 0.2f, h * 0.4f)
                    lineTo(w * 0.36f, h * 0.4f)
                    lineTo(w * 0.56f, h * 0.22f)
                    lineTo(w * 0.56f, h * 0.78f)
                    lineTo(w * 0.36f, h * 0.6f)
                    lineTo(w * 0.2f, h * 0.6f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
                drawArc(
                    color = tint,
                    startAngle = -45f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(w * 0.54f, h * 0.3f),
                    size = Size(w * 0.26f, h * 0.4f),
                    style = stroke
                )
            }
        }
    }
}

@Composable
fun PulsingDot(
    color: Color,
    size: Dp = 8.dp
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    Box(
        modifier = Modifier
            .size(size)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    pulsing: Boolean = true,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.32f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (pulsing) {
                PulsingDot(color = color, size = 6.dp)
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GuardianCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalTrinetraColors.current
    val bg = containerColor ?: ext.card
    val stroke = borderColor ?: ext.border
    val baseModifier = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(bg)
        .border(1.dp, stroke, RoundedCornerShape(18.dp))
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(16.dp)

    Column(modifier = baseModifier, content = content)
}

@Composable
fun TelemetryStatTile(
    label: String,
    value: String,
    sublabel: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalTrinetraColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ext.cardElevated)
            .border(1.dp, ext.border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ext.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = ext.textPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.bodySmall,
            color = accent,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun TrinetraTopHeader(
    title: String,
    subtitle: String? = null,
    statusLabel: String? = null,
    statusColor: Color = TrinetraColors.SafeGreen,
    onBack: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val ext = LocalTrinetraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ext.cardElevated)
                ) {
                    TrinetraIcon(
                        kind = TrinetraIconKind.ARROW_BACK,
                        tint = ext.textPrimary,
                        size = 18.dp
                    )
                }
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = ext.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (statusLabel != null) {
                StatusPill(label = statusLabel, color = statusColor)
            }
            trailingAction?.invoke()
        }
    }
}

@Composable
fun TrinetraBottomNavBar(
    currentRoute: TrinetraRoute,
    onNavigate: (TrinetraRoute) -> Unit
) {
    val ext = LocalTrinetraColors.current
    Surface(
        color = ext.card,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, ext.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                label = "Guardian",
                icon = TrinetraIconKind.SHIELD,
                selected = currentRoute == TrinetraRoute.DASHBOARD,
                onClick = { onNavigate(TrinetraRoute.DASHBOARD) }
            )
            BottomNavItem(
                label = "Telemetry",
                icon = TrinetraIconKind.TERMINAL,
                selected = currentRoute == TrinetraRoute.TRANSPARENCY_PANEL,
                onClick = { onNavigate(TrinetraRoute.TRANSPARENCY_PANEL) }
            )
            BottomNavItem(
                label = "Settings",
                icon = TrinetraIconKind.SETTINGS,
                selected = currentRoute == TrinetraRoute.SETTINGS,
                onClick = { onNavigate(TrinetraRoute.SETTINGS) }
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    icon: TrinetraIconKind,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) TrinetraColors.PrimaryLight else LocalTrinetraColors.current.textMuted
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) TrinetraColors.PrimaryIndigo.copy(alpha = 0.22f) else Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            TrinetraIcon(kind = icon, tint = tint, size = 20.dp)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint
        )
    }
}

@Composable
fun AcousticWaveformBar(
    levelPercent: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val clamped = (levelPercent.coerceIn(0, 100) / 100f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(LocalTrinetraColors.current.cardOverlay)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction = clamped.coerceAtLeast(0.04f))
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(TrinetraColors.SecondaryCyan, accent)
                    )
                )
        )
    }
}
