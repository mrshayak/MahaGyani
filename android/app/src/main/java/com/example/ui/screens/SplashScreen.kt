package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GlassHighlight
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBlueLight
import com.example.ui.theme.RoyalCyanGlow
import com.example.ui.theme.RoyalIceGlow
import com.example.ui.theme.RoyalMidnight
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Premium 3D Glassmorphic Orbital Splash (~2500ms) with true shared-element transition:
 * - Phase 1: Expanding radial royal-blue aura + multi-ring shockwaves + 3D tilted frosted squircle spring-in
 * - Phase 2: Dual tilted 3D elliptical orbital rings (with front/back occlusion), specular glass sheen,
 *            and floating frosted micro-pills (All Qs, OMR, 5x Squad, AI)
 * - Phase 3: Curved royal-blue wave morphs upward while the frosted squircle glides along a curved arc
 *            into the bilingual header emblem slot, seamlessly revealing the live screen beneath.
 */
@Composable
fun SplashScreen(
    isHindi: Boolean = false,
    onRevealProgress: (Float) -> Unit = {},
    onFinished: () -> Unit,
) {
    val auraProgress = remember { Animatable(0f) }
    val emblemScale = remember { Animatable(0.28f) }
    val emblemTiltX = remember { Animatable(26f) }
    val emblemTiltY = remember { Animatable(-24f) }
    val titleAlpha = remember { Animatable(0f) }
    val pillsProgress = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(-0.6f) }
    val progressBar = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }
    var skipRequested by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "splash_orbit")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing)),
        label = "orbitAngle",
    )
    val floatBob by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
        label = "floatBob",
    )

    val glideEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    LaunchedEffect(Unit) {
        // Phase 1: Aura expansion + 3D frosted squircle spring entrance
        launch {
            auraProgress.animateTo(1f, tween(980, easing = FastOutSlowInEasing))
        }
        launch {
            emblemScale.animateTo(
                1f,
                spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessLow),
            )
        }
        launch {
            emblemTiltX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow))
        }
        launch {
            emblemTiltY.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow))
        }
        launch {
            progressBar.animateTo(1f, tween(1720, easing = FastOutSlowInEasing))
        }

        // Phase 2: Wordmark, orbital micro-pills, and diagonal glass sheen sweep
        delay(280)
        launch { titleAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
        delay(140)
        launch { pillsProgress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
        launch {
            delay(180)
            sheenProgress.animateTo(1.6f, tween(760, easing = FastOutSlowInEasing))
        }

        // Hold for orbital spectacle (unless tapped to skip early)
        var elapsed = 0
        while (elapsed < 1260 && !skipRequested) {
            delay(40)
            elapsed += 40
        }

        // Phase 3: Shared-element upward glide + curved royal-blue wave reveal
        exitProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 740, easing = glideEasing),
        ) {
            onRevealProgress(value)
        }
        onFinished()
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("splash_screen")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                skipRequested = true
            },
    ) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val exit = exitProgress.value
        val contentFadeOut = (1f - exit * 2.1f).coerceIn(0f, 1f)
        val headerTargetH = with(density) { (statusTop + 172.dp).toPx() }
        val statusTopPx = with(density) { statusTop.toPx() }
        val emblemTargetSizePx = with(density) { 40.dp.toPx() }
        val emblemStartSizePx = with(density) { 116.dp.toPx() }

        // Background curved wave container morphing upward into the header
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Clean final fade-out in last 20% to hand off seamlessly to the live header
                    alpha = (1f - ((exit - 0.78f) / 0.22f).coerceIn(0f, 1f))
                },
        ) {
            val currentBottomY = lerpFloat(size.height + 80.dp.toPx(), headerTargetH, exit)
            val curveBulge = lerpFloat(0f, 44.dp.toPx(), sin(exit * PI).toFloat())

            val wavePath = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, currentBottomY - curveBulge * 0.25f)
                quadraticBezierTo(
                    size.width * 0.5f,
                    currentBottomY + curveBulge + (if (exit > 0.05f) 22.dp.toPx() * exit else 0f),
                    0f,
                    currentBottomY - curveBulge * 0.25f,
                )
                close()
            }

            clipPath(wavePath) {
                // Multi-stop atmospheric royal-blue gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(RoyalMidnight, RoyalBlueDeep, RoyalBlue, RoyalBlueLight),
                        startY = 0f,
                        endY = size.height,
                    ),
                )

                // Ambient floating corner glows for 3D depth
                val centerY = lerpFloat(size.height * 0.42f, statusTopPx + 42.dp.toPx(), exit)
                val center = Offset(size.width * 0.5f, centerY)
                val aura = auraProgress.value

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(RoyalCyanGlow.copy(alpha = 0.34f * aura), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.14f),
                        radius = size.minDimension * 0.62f,
                    ),
                    radius = size.minDimension * 0.62f,
                    center = Offset(size.width * 0.88f, size.height * 0.14f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(RoyalBlueLight.copy(alpha = 0.38f * aura), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.78f),
                        radius = size.minDimension * 0.72f,
                    ),
                    radius = size.minDimension * 0.72f,
                    center = Offset(size.width * 0.12f, size.height * 0.78f),
                )

                // Subtle architectural dot grid texture
                val dotStep = 34.dp.toPx()
                val dotAlpha = 0.075f * contentFadeOut
                if (dotAlpha > 0.005f) {
                    var gx = dotStep * 0.5f
                    while (gx < size.width) {
                        var gy = dotStep * 0.5f
                        while (gy < size.height) {
                            drawCircle(
                                color = Color.White.copy(alpha = dotAlpha),
                                radius = 1.25.dp.toPx(),
                                center = Offset(gx, gy),
                            )
                            gy += dotStep
                        }
                        gx += dotStep
                    }
                }

                // Phase 1: Expanding radial royal-blue aura & concentric shockwave rings
                val baseR = size.minDimension * 0.25f * (0.5f + 0.5f * aura)
                val pulse = 0.5f + 0.5f * sin(floatBob)

                // Inner luminous aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f * aura),
                            RoyalCyanGlow.copy(alpha = 0.22f * aura),
                            RoyalBlueLight.copy(alpha = 0.09f * aura),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = baseR * (2.65f + pulse * 0.18f),
                    ),
                    radius = baseR * (2.65f + pulse * 0.18f),
                    center = center,
                )

                // Concentric shockwave halo
                val ringAlpha = contentFadeOut * aura
                if (ringAlpha > 0.01f) {
                    val shockR = baseR * (1.2f + (aura * 1.15f))
                    drawCircle(
                        color = RoyalIceGlow.copy(alpha = 0.22f * (1f - aura * 0.45f) * contentFadeOut),
                        radius = shockR,
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f * ringAlpha),
                        radius = baseR * 1.72f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    // BACK half of tilted 3D glass orbital rings (behind emblem)
                    drawTiltedOrbitHalf(
                        center = center,
                        rx = baseR * 1.56f,
                        ry = baseR * 0.56f,
                        tiltDeg = -21f,
                        startDeg = 180f,
                        sweepDeg = 180f,
                        ringColor = Color.White.copy(alpha = 0.28f * ringAlpha),
                        strokeWidth = 2.dp.toPx(),
                        shimmerAngle = orbitAngle,
                        shimmerColor = RoyalIceGlow.copy(alpha = 0.9f * ringAlpha),
                    )
                    drawTiltedOrbitHalf(
                        center = center,
                        rx = baseR * 1.98f,
                        ry = baseR * 0.72f,
                        tiltDeg = 19f,
                        startDeg = 180f,
                        sweepDeg = 180f,
                        ringColor = RoyalCyanGlow.copy(alpha = 0.26f * ringAlpha),
                        strokeWidth = 1.5.dp.toPx(),
                        shimmerAngle = (-orbitAngle * 0.85f + 360f) % 360f,
                        shimmerColor = WarningAmber.copy(alpha = 0.85f * ringAlpha),
                    )
                }
            }

            // Crisp specular bottom wave rim during Phase 3 morph
            if (exit > 0.02f) {
                val rimPath = Path().apply {
                    moveTo(0f, currentBottomY - curveBulge * 0.25f)
                    quadraticBezierTo(
                        size.width * 0.5f,
                        currentBottomY + curveBulge + 22.dp.toPx() * exit,
                        size.width,
                        currentBottomY - curveBulge * 0.25f,
                    )
                }
                drawPath(
                    path = rimPath,
                    color = Color.White.copy(alpha = 0.45f * (1f - exit * 0.6f)),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }

        // Start & target coordinates for the shared-element frosted squircle emblem
        val startCenterX = screenW * 0.5f
        val startCenterY = screenH * 0.42f + with(density) { (sin(floatBob) * 5f).dp.toPx() } * (1f - exit)
        val targetCenterX = with(density) { 20.dp.toPx() } + emblemTargetSizePx * 0.5f
        val targetCenterY = statusTopPx + with(density) { 20.dp.toPx() } + emblemTargetSizePx * 0.5f

        // Smooth curved arc path during upward glide
        val arcControlX = lerpFloat(startCenterX, targetCenterX, 0.25f) - with(density) { 28.dp.toPx() * sin(exit * PI).toFloat() }
        val arcControlY = lerpFloat(startCenterY, targetCenterY, 0.68f)
        val inv = 1f - exit
        val emblemCenterX = inv * inv * startCenterX + 2 * inv * exit * arcControlX + exit * exit * targetCenterX
        val emblemCenterY = inv * inv * startCenterY + 2 * inv * exit * arcControlY + exit * exit * targetCenterY
        val currentSizePx = lerpFloat(emblemStartSizePx, emblemTargetSizePx, exit)
        val currentSizeDp = with(density) { currentSizePx.toDp() }
        val squircleScale = emblemScale.value

        // Floating 3D Glassmorphic Squircle Emblem (shared element)
        Box(
            modifier = Modifier
                .offset(
                    x = with(density) { (emblemCenterX - currentSizePx * 0.5f).toDp() },
                    y = with(density) { (emblemCenterY - currentSizePx * 0.5f).toDp() },
                )
                .size(currentSizeDp)
                .graphicsLayer {
                    scaleX = squircleScale
                    scaleY = squircleScale
                    rotationX = emblemTiltX.value * (1f - exit) + sin(floatBob) * 3.5f * (1f - exit)
                    rotationY = emblemTiltY.value * (1f - exit) + cos(floatBob) * 4.5f * (1f - exit)
                    cameraDistance = 12f * density.density
                    alpha = (1f - ((exit - 0.84f) / 0.16f).coerceIn(0f, 1f))
                }
                .drawBehind {
                    // Ambient 3D floating drop glow beneath the squircle
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.42f * (1f - exit * 0.6f)), Color.Transparent),
                            center = Offset(size.width / 2f, size.height * 0.58f),
                            radius = size.maxDimension * 0.88f,
                        ),
                        radius = size.maxDimension * 0.88f,
                        center = Offset(size.width / 2f, size.height * 0.58f),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            val outerCorner = lerpDp(34.dp, 12.dp, exit)
            val innerSize = lerpDp(80.dp, 28.dp, exit)
            val innerCorner = lerpDp(24.dp, 9.dp, exit)
            val iconSize = lerpDp(46.dp, 19.dp, exit)

            // Outer frosted 3D glass housing
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(outerCorner))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.44f),
                                Color.White.copy(alpha = 0.14f),
                                RoyalCyanGlow.copy(alpha = 0.24f),
                            ),
                            start = Offset.Zero,
                            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                        ),
                    )
                    .drawBehind {
                        // Crisp specular border gradient
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.92f),
                                    GlassStroke.copy(alpha = 0.4f),
                                    RoyalIceGlow.copy(alpha = 0.72f),
                                ),
                            ),
                            cornerRadius = CornerRadius(outerCorner.toPx()),
                            style = Stroke(width = 1.8.dp.toPx()),
                        )

                        // Diagonal glass sheen sweep (Phase 2)
                        val sheen = sheenProgress.value
                        if (sheen in -0.5f..1.5f && exit < 0.2f) {
                            val sx = sheen * size.width
                            drawLine(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.Transparent, GlassHighlight, Color.Transparent),
                                    start = Offset(sx - 34.dp.toPx(), 0f),
                                    end = Offset(sx + 34.dp.toPx(), size.height),
                                ),
                                start = Offset(sx - 24.dp.toPx(), -10.dp.toPx()),
                                end = Offset(sx + 24.dp.toPx(), size.height + 10.dp.toPx()),
                                strokeWidth = 30.dp.toPx(),
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                // Inner sculpted porcelain-white squircle
                Surface(
                    modifier = Modifier.size(innerSize),
                    shape = RoundedCornerShape(innerCorner),
                    color = Color.White,
                    shadowElevation = (12 * (1f - exit)).dp,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color.White, RoyalIceGlow.copy(alpha = 0.26f)),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "MahaMarathon emblem",
                            tint = RoyalBlue,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                }
            }
        }

        // FRONT half of tilted 3D orbital rings + orbiting glowing spheres (in front of emblem!)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .alpha(contentFadeOut * auraProgress.value),
        ) {
            val center = Offset(size.width * 0.5f, size.height * 0.42f)
            val baseR = size.minDimension * 0.25f * (0.5f + 0.5f * auraProgress.value)

            drawTiltedOrbitHalf(
                center = center,
                rx = baseR * 1.56f,
                ry = baseR * 0.56f,
                tiltDeg = -21f,
                startDeg = 0f,
                sweepDeg = 180f,
                ringColor = Color.White.copy(alpha = 0.48f),
                strokeWidth = 2.2.dp.toPx(),
                shimmerAngle = orbitAngle,
                shimmerColor = Color.White.copy(alpha = 0.96f),
            )
            drawTiltedOrbitHalf(
                center = center,
                rx = baseR * 1.98f,
                ry = baseR * 0.72f,
                tiltDeg = 19f,
                startDeg = 0f,
                sweepDeg = 180f,
                ringColor = RoyalIceGlow.copy(alpha = 0.36f),
                strokeWidth = 1.6.dp.toPx(),
                shimmerAngle = (-orbitAngle * 0.85f + 360f) % 360f,
                shimmerColor = WarningAmber,
            )

            // Orbiting luminous nodes in 3D tilted coordinates
            drawOrbitNode(
                center = center,
                rx = baseR * 1.56f,
                ry = baseR * 0.56f,
                tiltDeg = -21f,
                angleDeg = orbitAngle,
                nodeColor = Color.White,
                glowColor = RoyalCyanGlow,
                radiusPx = 4.6.dp.toPx(),
            )
            drawOrbitNode(
                center = center,
                rx = baseR * 1.98f,
                ry = baseR * 0.72f,
                tiltDeg = 19f,
                angleDeg = (-orbitAngle * 0.85f + 120f),
                nodeColor = WarningAmber,
                glowColor = WarningAmber.copy(alpha = 0.55f),
                radiusPx = 5.4.dp.toPx(),
            )
        }

        // Spatial floating frosted micro-pills orbiting the emblem
        val pills = pillsProgress.value
        val pillAlpha = pills * contentFadeOut
        if (pillAlpha > 0.01f) {
            val bob1 = sin(floatBob) * 5f
            val bob2 = cos(floatBob + 0.9f) * 5f
            val bob3 = sin(floatBob + 2.1f) * 4f
            val bob4 = cos(floatBob + 3.0f) * 4.5f

            val baseCx = with(density) { (screenW * 0.5f).toDp() }
            val baseCy = with(density) { (screenH * 0.42f).toDp() }

            FloatingGlassMicroPill(
                icon = Icons.Filled.Layers,
                label = if (isHindi) "सभी प्रश्न" else "All Qs",
                modifier = Modifier
                    .offset(x = baseCx - 150.dp, y = baseCy - 92.dp + bob1.dp)
                    .scale(0.6f + 0.4f * pills)
                    .alpha(pillAlpha),
            )
            FloatingGlassMicroPill(
                icon = Icons.Filled.CheckCircle,
                label = "OMR",
                modifier = Modifier
                    .offset(x = baseCx + 68.dp, y = baseCy - 102.dp + bob2.dp)
                    .scale(0.6f + 0.4f * pills)
                    .alpha(pillAlpha),
            )
            FloatingGlassMicroPill(
                icon = Icons.Filled.Groups,
                label = if (isHindi) "5x स्क्वाड" else "5x Squad",
                modifier = Modifier
                    .offset(x = baseCx - 156.dp, y = baseCy + 54.dp + bob3.dp)
                    .scale(0.6f + 0.4f * pills)
                    .alpha(pillAlpha),
            )
            FloatingGlassMicroPill(
                icon = Icons.Filled.AutoAwesome,
                label = "AI Merge",
                modifier = Modifier
                    .offset(x = baseCx + 62.dp, y = baseCy + 46.dp + bob4.dp)
                    .scale(0.6f + 0.4f * pills)
                    .alpha(pillAlpha),
            )
        }

        // Bilingual Brand Title + Subtitle + Progress bar
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (138f - exit * 78f).dp)
                .alpha(titleAlpha.value * contentFadeOut),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "MahaGyani",
                style = MaterialTheme.typography.displaySmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.8).sp,
                ),
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
            ) {
                Text(
                    text = if (isHindi) "महामैराथन • स्मार्ट OMR और AI" else "महामैराथन • Royal Bento Light",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color.White.copy(alpha = 0.94f),
                        fontWeight = FontWeight.Medium,
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }

            Spacer(Modifier.height(26.dp))

            // Slim luminous progress rail
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
            ) {
                Box(
                    modifier = Modifier
                        .width((124f * progressBar.value).dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(RoyalIceGlow, Color.White, WarningAmber),
                            ),
                        ),
                )
            }
        }

        // Copyright footer at bottom
        Text(
            text = "v1.0.0 • © Lumopus — MahaGyani",
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White.copy(alpha = 0.72f * contentFadeOut),
                letterSpacing = 0.4.sp,
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 34.dp),
        )
    }
}

/**
 * Matching frosted squircle emblem placed inside the bilingual Auth & Home header
 * so the shared-element splash glide lands seamlessly into place.
 */
@Composable
fun HeaderFrostedEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.14f)),
                ),
            )
            .drawBehind {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.58f),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(size * 0.7f),
            shape = RoundedCornerShape(9.dp),
            color = Color.White,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = "MahaMarathon emblem",
                    tint = RoyalBlue,
                    modifier = Modifier.size(size * 0.46f),
                )
            }
        }
    }
}

@Composable
private fun FloatingGlassMicroPill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.42f)),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = RoyalIceGlow,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

private fun DrawScope.drawTiltedOrbitHalf(
    center: Offset,
    rx: Float,
    ry: Float,
    tiltDeg: Float,
    startDeg: Float,
    sweepDeg: Float,
    ringColor: Color,
    strokeWidth: Float,
    shimmerAngle: Float,
    shimmerColor: Color,
) {
    val topLeft = Offset(center.x - rx, center.y - ry)
    val arcSize = Size(rx * 2f, ry * 2f)
    rotate(degrees = tiltDeg, pivot = center) {
        drawArc(
            color = ringColor,
            startAngle = startDeg,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )

        // Check if shimmer arc overlaps this half-ring
        val endDeg = startDeg + sweepDeg
        val norm = ((shimmerAngle % 360f) + 360f) % 360f
        if (norm in startDeg..endDeg) {
            val sSweep = (endDeg - norm).coerceAtMost(54f)
            if (sSweep > 2f) {
                drawArc(
                    color = shimmerColor,
                    startAngle = norm,
                    sweepAngle = sSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.45f, cap = StrokeCap.Round),
                )
            }
        }
    }
}

private fun DrawScope.drawOrbitNode(
    center: Offset,
    rx: Float,
    ry: Float,
    tiltDeg: Float,
    angleDeg: Float,
    nodeColor: Color,
    glowColor: Color,
    radiusPx: Float,
) {
    val rad = angleDeg * PI / 180.0
    val localX = (rx * cos(rad)).toFloat()
    val localY = (ry * sin(rad)).toFloat()
    val tiltRad = tiltDeg * PI / 180.0
    val wx = center.x + (localX * cos(tiltRad) - localY * sin(tiltRad)).toFloat()
    val wy = center.y + (localX * sin(tiltRad) + localY * cos(tiltRad)).toFloat()
    val pos = Offset(wx, wy)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowColor.copy(alpha = 0.85f), Color.Transparent),
            center = pos,
            radius = radiusPx * 3.1f,
        ),
        radius = radiusPx * 3.1f,
        center = pos,
    )
    drawCircle(color = nodeColor, radius = radiusPx, center = pos)
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun lerpDp(start: Dp, stop: Dp, fraction: Float): Dp =
    start + (stop - start) * fraction
