package com.trin.stonks.ui.components

import android.content.Context
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.trin.stonks.utils.CalculationUtils
import com.trin.stonks.utils.LocalReceiptStorage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

fun createCameraUri(context: Context): Uri {
    val folder = File(context.cacheDir, "camera_images").apply { mkdirs() }
    val file = File(folder, "receipt_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "com.trin.stonks.fileprovider", file)
}

@Composable
fun StonksCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (isPressed) 0.985f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessHigh
            ),
            label = "card_press_scale"
        )
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = modifier.graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 0.dp
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 0.dp
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun AnimatedCurrencyText(
    amount: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    signed: Boolean = false,
    compact: Boolean = false,
    fontSize: TextUnit = 24.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    val animatedAmount by animateFloatAsState(
        targetValue = amount.toFloat(),
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "animated_currency"
    )
    val effectiveAmount = if (
        kotlin.math.abs(animatedAmount.toDouble() - amount) <= kotlin.math.max(0.01, kotlin.math.abs(amount) * 0.0005)
    ) {
        amount
    } else {
        animatedAmount.toDouble()
    }
    val display = when {
        compact && signed -> CalculationUtils.formatCompactSignedCurrency(effectiveAmount, currencySymbol)
        compact -> CalculationUtils.formatCompactCurrency(effectiveAmount, currencySymbol)
        signed -> CalculationUtils.formatSignedCurrency(effectiveAmount, currencySymbol)
        else -> CalculationUtils.formatCurrency(effectiveAmount, currencySymbol)
    }
    Text(
        text = display,
        fontSize = fontSize,
        fontWeight = fontWeight,
        letterSpacing = (-0.4).sp,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (action != null) {
            Spacer(modifier = Modifier.width(10.dp))
            action()
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    StonksCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun CollapsibleSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "chevron"
    )

    StonksCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = "Toggle Section",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(chevronRotation)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = tween(260, easing = FastOutSlowInEasing)) + fadeIn(animationSpec = tween(220)),
            exit = shrinkVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) + fadeOut(animationSpec = tween(160))
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 16.dp
                )
            ) {
                content()
            }
        }
    }
}

@Composable
fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color = color, shape = CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ReceiptViewerDialog(
    receiptUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isLocal = remember(receiptUrl) { LocalReceiptStorage.isLocalReceiptRef(receiptUrl) }
    val localExists = remember(receiptUrl) { LocalReceiptStorage.localReceiptExists(context, receiptUrl) }
    val imageModel = remember(receiptUrl) { LocalReceiptStorage.resolveImageModel(context, receiptUrl) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Proof of Purchase", fontWeight = FontWeight.Bold)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = if (isLocal) "On Device" else "Cloud",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isLocal && !localExists) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.BrokenImage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Receipt stored locally on another device or removed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clipToBounds()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = newScale
                                    offset = if (newScale > 1f) offset + pan else Offset.Zero
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = imageModel,
                            contentDescription = "Receipt Image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                        )
                    }
                    Text(
                        text = if (scale > 1f) "Pinch to zoom • Drag to pan" else "Pinch image to zoom",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isLocal && localExists) {
                    TextButton(onClick = { LocalReceiptStorage.shareLocalReceipt(context, receiptUrl) }) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = if (scale > 1f) {
            {
                TextButton(onClick = { scale = 1f; offset = Offset.Zero }) {
                    Text("Reset Zoom")
                }
            }
        } else null
    )
}

@Composable
fun StonksWaveLoader(
    title: String = "Connecting to your database...",
    subtitle: String = "Preparing your workspace"
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wave_loader")
    val barPhases = listOf(0, 110, 220, 330).mapIndexed { idx, delayMs ->
        infiniteTransition.animateFloat(
            initialValue = 0.24f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(560, delayMillis = delayMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wave_bar_$idx"
        )
    }
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave_glow"
    )

    val primary = MaterialTheme.colorScheme.primary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp)
    ) {
        Box(
            modifier = Modifier.size(112.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = glowAlpha), Color.Transparent)
                        )
                    )
            )
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.25f)),
                modifier = Modifier.size(84.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    barPhases.forEachIndexed { idx, anim ->
                        val alpha = 0.55f + (idx * 0.15f)
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .fillMaxHeight(anim.value)
                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                .background(primary.copy(alpha = alpha.coerceAtMost(1f)))
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun StonksSplashScreen(onAnimationFinished: () -> Unit) {
    val containerScale = remember { Animatable(0.75f) }
    val containerAlpha = remember { Animatable(0f) }
    val bar1Progress = remember { Animatable(0f) }
    val bar2Progress = remember { Animatable(0f) }
    val bar3Progress = remember { Animatable(0f) }
    val arrowProgress = remember { Animatable(0f) }
    val ringScale = remember { Animatable(0.7f) }
    val ringAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(18f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val progressPill = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // 1. Pop in badge + ambient pulse ring
        launch {
            containerAlpha.animateTo(1f, tween(260, easing = LinearOutSlowInEasing))
        }
        launch {
            containerScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            ringAlpha.animateTo(0.45f, tween(340))
            ringAlpha.animateTo(0f, tween(520))
        }
        launch {
            ringScale.animateTo(1.55f, tween(860, easing = FastOutSlowInEasing))
        }

        // 2. Staggered rising chart bars
        delay(90)
        launch {
            bar1Progress.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium))
        }
        delay(75)
        launch {
            bar2Progress.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium))
        }
        delay(75)
        launch {
            bar3Progress.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium))
        }

        // 3. Draw upward growth arrow + reveal brand typography
        delay(120)
        launch {
            arrowProgress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            textAlpha.animateTo(1f, tween(320, easing = LinearOutSlowInEasing))
        }
        launch {
            textOffsetY.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
        }
        delay(130)
        launch {
            subtitleAlpha.animateTo(1f, tween(280, easing = LinearOutSlowInEasing))
        }
        launch {
            progressPill.animateTo(1f, tween(520, easing = LinearEasing))
        }

        delay(560)

        // 4. Smooth scale-fade exit
        launch {
            exitScale.animateTo(1.06f, tween(260, easing = FastOutSlowInEasing))
        }
        exitAlpha.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
        onAnimationFinished()
    }

    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val background = MaterialTheme.colorScheme.background
    val onBackground = MaterialTheme.colorScheme.onBackground
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.08f),
                        background,
                        background,
                        primaryContainer.copy(alpha = 0.16f)
                    )
                )
            )
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            },
        contentAlignment = Alignment.Center
    ) {
        // Soft radial aura behind the center brand emblem
        Canvas(modifier = Modifier.size(280.dp)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.16f * containerAlpha.value), Color.Transparent)
                ),
                radius = size.minDimension / 2f
            )
            if (ringAlpha.value > 0.01f) {
                drawCircle(
                    color = primary.copy(alpha = ringAlpha.value),
                    radius = (size.minDimension * 0.24f) * ringScale.value,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Animated STONKS Emblem
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = primaryContainer,
                border = BorderStroke(1.5.dp, primary.copy(alpha = 0.28f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        scaleX = containerScale.value
                        scaleY = containerScale.value
                        alpha = containerAlpha.value
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val barW = w * 0.21f
                    val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    val baseY = h * 0.90f

                    val b1H = h * 0.30f * bar1Progress.value
                    val b2H = h * 0.44f * bar2Progress.value
                    val b3H = h * 0.58f * bar3Progress.value

                    if (b1H > 0f) {
                        drawRoundRect(
                            color = primary.copy(alpha = 0.55f),
                            topLeft = Offset(w * 0.08f, baseY - b1H),
                            size = Size(barW, b1H),
                            cornerRadius = radius
                        )
                    }
                    if (b2H > 0f) {
                        drawRoundRect(
                            color = primary.copy(alpha = 0.78f),
                            topLeft = Offset(w * 0.395f, baseY - b2H),
                            size = Size(barW, b2H),
                            cornerRadius = radius
                        )
                    }
                    if (b3H > 0f) {
                        drawRoundRect(
                            color = primary,
                            topLeft = Offset(w * 0.71f, baseY - b3H),
                            size = Size(barW, b3H),
                            cornerRadius = radius
                        )
                    }

                    // Animated upward trend line + arrowhead
                    if (arrowProgress.value > 0f) {
                        val trendPath = Path().apply {
                            moveTo(w * 0.08f, h * 0.46f)
                            lineTo(w * 0.38f, h * 0.25f)
                            lineTo(w * 0.58f, h * 0.35f)
                            lineTo(w * 0.88f, h * 0.11f)
                        }
                        val measure = PathMeasure()
                        measure.setPath(trendPath, false)
                        val partialPath = Path()
                        measure.getSegment(0f, measure.length * arrowProgress.value, partialPath, true)

                        drawPath(
                            path = partialPath,
                            color = primary,
                            style = Stroke(
                                width = 3.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        if (arrowProgress.value > 0.78f) {
                            val headAlpha = ((arrowProgress.value - 0.78f) / 0.22f).coerceIn(0f, 1f)
                            val headPath = Path().apply {
                                moveTo(w * 0.70f, h * 0.11f)
                                lineTo(w * 0.90f, h * 0.10f)
                                lineTo(w * 0.89f, h * 0.30f)
                            }
                            drawPath(
                                path = headPath,
                                color = primary.copy(alpha = headAlpha),
                                style = Stroke(
                                    width = 3.2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "STONKS",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 4.sp,
                color = onBackground,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textOffsetY.value
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Smart Business & Stock Ledger",
                style = MaterialTheme.typography.bodyMedium,
                color = onSurfaceVariant,
                modifier = Modifier.graphicsLayer {
                    alpha = subtitleAlpha.value
                }
            )

            Spacer(modifier = Modifier.height(26.dp))

            // Subtle progress indicator pill
            Box(
                modifier = Modifier
                    .width(92.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(primaryContainer)
                    .graphicsLayer { alpha = subtitleAlpha.value }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressPill.value)
                        .clip(CircleShape)
                        .background(primary)
                )
            }
        }
    }
}
