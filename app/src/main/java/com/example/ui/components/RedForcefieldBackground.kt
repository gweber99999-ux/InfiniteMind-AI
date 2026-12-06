package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DeepRuby
import com.example.ui.theme.ElectricCrimson
import com.example.ui.theme.EmberCoral
import com.example.ui.theme.ObsidianBackground
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class FieldParticle(
    val xRatio: Float,
    val yRatio: Float,
    val speed: Float,
    val radiusDp: Float,
    val phase: Float
)

@Composable
fun RedForcefieldBackground(
    isEnergized: Boolean,
    isPaused: Boolean = false,
    modifier: Modifier = Modifier
) {
    val timeState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPaused) {
        if (isPaused) return@LaunchedEffect
        var lastTimeMs = System.currentTimeMillis()
        while (true) {
            delay(40L) // ~25 FPS ambient tick prevents emulator/GPU overload while staying smooth
            val now = System.currentTimeMillis()
            val dt = ((now - lastTimeMs).coerceIn(1L, 120L)) / 1000f
            lastTimeMs = now
            timeState.floatValue = (timeState.floatValue + dt) % 3600f
        }
    }

    val energyBoostState = animateFloatAsState(
        targetValue = if (isEnergized) 1.45f else 1.0f,
        animationSpec = tween(durationMillis = 550),
        label = "forcefield_energy_boost"
    )

    val particles = remember {
        List(14) { index ->
            FieldParticle(
                xRatio = ((index * 41 + 13) % 100) / 100f,
                yRatio = ((index * 59 + 7) % 100) / 100f,
                speed = 0.025f + (index % 5) * 0.01f,
                radiusDp = 1.6f + (index % 3) * 0.9f,
                phase = index * 0.9f
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val maxDim = maxOf(w, h).coerceAtLeast(1f)

                    val waveCount = 4
                    val steps = 18
                    val wavePaths = List(waveCount) { Path() }

                    val core1Radius = maxDim * 0.56f
                    val core1Brush = Brush.radialGradient(
                        colors = listOf(
                            ElectricCrimson.copy(alpha = 0.30f),
                            DeepRuby.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset.Zero,
                        radius = core1Radius
                    )

                    val core2Radius = maxDim * 0.45f
                    val core2Brush = Brush.radialGradient(
                        colors = listOf(
                            EmberCoral.copy(alpha = 0.18f),
                            DeepRuby.copy(alpha = 0.11f),
                            Color.Transparent
                        ),
                        center = Offset.Zero,
                        radius = core2Radius
                    )

                    val scrimBrush = Brush.verticalGradient(
                        colors = listOf(
                            ObsidianBackground.copy(alpha = 0.46f),
                            Color.Transparent,
                            Color.Transparent,
                            ObsidianBackground.copy(alpha = 0.56f)
                        )
                    )

                    val auraStroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    val filamentStroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    val ringStroke = Stroke(width = 1.5.dp.toPx())

                    onDrawBehind {
                        if (w <= 0f || h <= 0f) return@onDrawBehind

                        val energyBoost = energyBoostState.value
                        val t = timeState.floatValue * (if (isEnergized) 1.3f else 0.85f)

                        // 1. Deep obsidian base
                        drawRect(color = ObsidianBackground)

                        // 2. Drifting radial crimson energy cores (zero per-frame Brush allocation)
                        val core1X = w * (0.5f + 0.22f * sin(t * 0.42f))
                        val core1Y = h * (0.36f + 0.13f * cos(t * 0.31f))
                        translate(left = core1X, top = core1Y) {
                            drawCircle(
                                brush = core1Brush,
                                radius = core1Radius,
                                center = Offset.Zero,
                                alpha = (0.85f * energyBoost).coerceAtMost(1f)
                            )
                        }

                        val core2X = w * (0.48f - 0.25f * cos(t * 0.35f))
                        val core2Y = h * (0.72f + 0.11f * sin(t * 0.27f))
                        translate(left = core2X, top = core2Y) {
                            drawCircle(
                                brush = core2Brush,
                                radius = core2Radius,
                                center = Offset.Zero,
                                alpha = (0.85f * energyBoost).coerceAtMost(1f)
                            )
                        }

                        // 3. Concentric pulsing forcefield rings
                        val core1Center = Offset(core1X, core1Y)
                        val ringCount = 3
                        for (i in 0 until ringCount) {
                            val cycle = ((t * 0.22f + i / ringCount.toFloat()) % 1f)
                            val radius = maxDim * (0.14f + cycle * 0.56f)
                            val alpha = ((1f - cycle) * 0.16f * energyBoost).coerceIn(0f, 0.32f)
                            drawCircle(
                                color = ElectricCrimson.copy(alpha = alpha),
                                radius = radius,
                                center = core1Center,
                                style = ringStroke
                            )
                        }

                        // 4. Flowing magnetic forcefield ribbons (pre-allocated Paths)
                        val dx = w / steps
                        for (layer in 0 until waveCount) {
                            val baseY = h * (0.20f + layer * 0.19f)
                            val amplitude = h * (0.045f + (layer % 2) * 0.018f) * energyBoost
                            val freq = (1.6f + layer * 0.35f) * PI.toFloat() / w
                            val speed = (0.85f + layer * 0.2f) * (if (layer % 2 == 0) 1f else -1f)

                            val path = wavePaths[layer]
                            path.reset()
                            for (step in 0..steps) {
                                val x = step * dx
                                val wave1 = sin(x * freq + t * speed + layer)
                                val wave2 = cos(x * freq * 0.55f - t * speed * 0.7f)
                                val y = baseY + amplitude * (0.65f * wave1 + 0.35f * wave2)
                                if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }

                            val glowAlpha = ((0.08f + (layer % 2) * 0.04f) * energyBoost).coerceAtMost(0.24f)
                            val strokeAlpha = ((0.20f + (layer % 2) * 0.06f) * energyBoost).coerceAtMost(0.45f)

                            drawPath(
                                path = path,
                                color = DeepRuby.copy(alpha = glowAlpha),
                                style = auraStroke
                            )
                            drawPath(
                                path = path,
                                color = (if (layer % 2 == 0) ElectricCrimson else EmberCoral).copy(alpha = strokeAlpha),
                                style = filamentStroke
                            )
                        }

                        // 5. Floating crimson energy particles
                        for (p in particles) {
                            val y = ((p.yRatio - t * p.speed).mod(1f) + 1f).mod(1f) * h
                            val xDrift = sin(t * 0.9f + p.phase) * w * 0.035f
                            val x = (p.xRatio * w + xDrift).coerceIn(0f, w)
                            val pulse = 0.55f + 0.45f * sin(t * 2.1f + p.phase)
                            val alpha = ((0.24f + 0.32f * pulse) * energyBoost).coerceAtMost(0.78f)

                            drawCircle(
                                color = ElectricCrimson.copy(alpha = alpha),
                                radius = p.radiusDp.dp.toPx() * (0.85f + 0.25f * pulse),
                                center = Offset(x, y)
                            )
                        }

                        // 6. Top & bottom dark scrim (cached Brush)
                        drawRect(brush = scrimBrush)
                    }
                }
        )
    }
}
