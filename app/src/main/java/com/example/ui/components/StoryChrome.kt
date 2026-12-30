package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class StoryKind { DAY, EVENING, RITUAL }

@Composable
fun StoryBackdrop(
    kind: StoryKind,
    totalSteps: Int,
    currentStep: Int,
    onClose: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val inf = rememberInfiniteTransition(label = "story_bg")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "story_phase"
    )
    val stars = remember {
        val rng = Random(42)
        List(36) { Triple(rng.nextFloat(), rng.nextFloat() * 0.78f, rng.nextFloat() * 2f + 1.2f) }
    }

    val bgBrush = when (kind) {
        StoryKind.DAY -> Brush.linearGradient(
            colors = listOf(Color(0xFFC86D4A), Color(0xFF9E5A88), Color(0xFF6B53A8))
        )
        StoryKind.EVENING -> Brush.verticalGradient(
            colors = listOf(Color(0xFF13112B), Color(0xFF1F1D4A), Color(0xFF312A63))
        )
        StoryKind.RITUAL -> Brush.linearGradient(
            colors = listOf(Color(0xFF153B34), Color(0xFF215E4D), Color(0xFF327A5F))
        )
    }

    val blob1 = when (kind) {
        StoryKind.DAY -> Color(0xFFFFD3A0).copy(alpha = 0.34f)
        StoryKind.EVENING -> Color(0xFF7B6EF6).copy(alpha = 0.25f)
        StoryKind.RITUAL -> Color(0xFF7ED9A4).copy(alpha = 0.22f)
    }
    val blob2 = when (kind) {
        StoryKind.DAY -> Color(0xFF7560FF).copy(alpha = 0.32f)
        StoryKind.EVENING -> Color(0xFFD69A64).copy(alpha = 0.22f)
        StoryKind.RITUAL -> Color(0xFF2F9485).copy(alpha = 0.26f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(blob1, Color.Transparent),
                    center = Offset(size.width * (0.25f + phase * 0.14f), size.height * (0.14f + phase * 0.06f)),
                    radius = size.width * 0.72f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(blob2, Color.Transparent),
                    center = Offset(size.width * (0.82f - phase * 0.12f), size.height * (0.68f - phase * 0.08f)),
                    radius = size.width * 0.76f
                )
            )
            if (kind == StoryKind.EVENING) {
                stars.forEachIndexed { idx, (fx, fy, r) ->
                    val tw = 0.4f + 0.6f * ((sin(phase * 2f * PI.toFloat() + idx * 1.1f) + 1f) / 2f)
                    drawCircle(
                        color = Color.White.copy(alpha = tw * 0.85f),
                        radius = r.dp.toPx(),
                        center = Offset(fx * size.width, fy * size.height)
                    )
                }
            }
        }

        // Top progress bar + close button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (totalSteps > 1) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(totalSteps) { i ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    when {
                                        i <= currentStep -> Color.White
                                        else -> Color.White.copy(alpha = 0.30f)
                                    }
                                )
                        )
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.22f)
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = Color.White)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 64.dp),
            content = content
        )
    }
}
