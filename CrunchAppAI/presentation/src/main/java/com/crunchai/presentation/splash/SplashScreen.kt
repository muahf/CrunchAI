package com.crunchai.presentation.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crunchai.presentation.R
import com.crunchai.presentation.ui.theme.CrunchAiTheme
import kotlin.math.sin
import kotlin.random.Random

/**
 * Заставка CrunchAI: мята и тёплый персик из палитры, рыжий кот идёт к миске.
 */
@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progressAnim = remember { Animatable(0f) }
    val logoScaleAnim = remember { Animatable(0.7f) }
    val logoAlphaAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        logoAlphaAnim.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        logoScaleAnim.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1600, easing = LinearEasing),
        )
        onSplashFinished()
    }

    val progress = progressAnim.value
    val percentInt = (progress * 100).toInt().coerceIn(0, 100)
    val statusText =
        when {
            percentInt < 25 -> "Будим питомца..."
            percentInt < 50 -> "Слушаем хруст и мурчание..."
            percentInt < 75 -> "Открываем дневник питания..."
            percentInt < 95 -> "Насыпаем корм в миску..."
            else -> "Добро пожаловать в CrunchAI!"
        }

    val infiniteTransition = rememberInfiniteTransition(label = "splash")
    val walkStep by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(220, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "step",
    )
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "pulse",
    )
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "drift",
    )

    val mint = MaterialTheme.colorScheme.primary
    val mintWash = MaterialTheme.colorScheme.primaryContainer
    val peach = MaterialTheme.colorScheme.secondary
    val peachWash = MaterialTheme.colorScheme.secondaryContainer
    val cream = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onPrimaryContainer

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(mintWash, cream, peachWash.copy(alpha = 0.85f)),
                    ),
                ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-40).dp, y = 40.dp)
                    .size(220.dp)
                    .scale(pulseGlow)
                    .clip(CircleShape)
                    .background(mint.copy(alpha = 0.28f)),
        )
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 50.dp, y = 120.dp)
                    .size(180.dp)
                    .scale(2f - pulseGlow)
                    .clip(CircleShape)
                    .background(peach.copy(alpha = 0.22f)),
        )
        Box(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 80.dp)
                    .size(260.dp)
                    .clip(CircleShape)
                    .background(peachWash.copy(alpha = 0.7f)),
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val random = Random(7)
            val specks = listOf(mint, peach, Color(0xFFE7B23C), mintWash)
            repeat(28) { i ->
                val baseX = random.nextFloat() * size.width
                val baseY = random.nextFloat() * size.height
                val y = ((baseY - drift * size.height * (0.15f + (i % 4) * 0.08f)) % size.height + size.height) % size.height
                val wobble = sin(drift * 6f + i) * 10f
                drawCircle(
                    color = specks[i % specks.size].copy(alpha = 0.35f + (i % 3) * 0.12f),
                    radius = (3.dp.toPx() + (i % 4)),
                    center = Offset(baseX + wobble, y),
                )
            }
        }

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.height(12.dp))

            Column(
                modifier =
                    Modifier
                        .scale(logoScaleAnim.value)
                        .alpha(logoAlphaAnim.value),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier =
                            Modifier
                                .size(112.dp)
                                .scale(pulseGlow)
                                .clip(CircleShape)
                                .background(
                                    Brush.sweepGradient(listOf(mint, peach, Color(0xFFE7B23C), mint)),
                                ),
                    )
                    Box(
                        modifier =
                            Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(cream),
                    )
                    Box(
                        modifier =
                            Modifier
                                .size(84.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(mintWash, peachWash))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.paw),
                            contentDescription = null,
                            modifier =
                                Modifier
                                    .size(46.dp)
                                    .rotate(walkStep * 6f),
                            tint = ink,
                        )
                    }
                }

                Text(
                    text = "CrunchAI",
                    style =
                        MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 40.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                        ),
                    color = mint,
                )
                Text(
                    text = "Хруст, мурчание и миска под присмотром",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SplashChip("Хруст", mintWash, ink)
                    SplashChip("Мурчание", peachWash, MaterialTheme.colorScheme.onSecondaryContainer)
                    SplashChip("Миска", Color(0xFFFFE8B8), Color(0xFF5C4000))
                }
            }

            BoxWithConstraints(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                val catX = maxWidth.value * progress - 40f
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 28.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    repeat(8) { i ->
                        val threshold = (i + 1).toFloat() / 9f
                        val visible = progress >= threshold
                        val pawAlpha = if (visible) (1f - (progress - threshold)).coerceIn(0.25f, 1f) else 0f
                        Icon(
                            painter = painterResource(R.drawable.paw),
                            contentDescription = null,
                            modifier =
                                Modifier
                                    .offset(y = if (i % 2 == 0) (-10).dp else 8.dp)
                                    .size(22.dp)
                                    .rotate(if (i % 2 == 0) 16f else -16f)
                                    .alpha(pawAlpha),
                            tint = if (i % 2 == 0) mint else peach,
                        )
                    }
                }

                Box(
                    modifier =
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 8.dp)
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(peachWash),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.bowl),
                        contentDescription = null,
                        modifier = Modifier.size(30.dp),
                        tint = peach,
                    )
                }

                GingerCat(
                    modifier =
                        Modifier.offset(
                            x = catX.dp,
                            y = (sin(progress * 28f) * 6f).dp,
                        ),
                    walkStep = walkStep,
                    fur = peach,
                    belly = peachWash,
                    ear = Color(0xFFFF8A7A),
                    collar = mint,
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$percentInt%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = mint,
                        )
                    }
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(mint.copy(alpha = 0.12f)),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Brush.horizontalGradient(listOf(mint, Color(0xFFE7B23C), peach))),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SplashChip(
    text: String,
    background: Color,
    content: Color,
) {
    Surface(shape = RoundedCornerShape(20.dp), color = background) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = content,
        )
    }
}

@Composable
private fun GingerCat(
    walkStep: Float,
    fur: Color,
    belly: Color,
    ear: Color,
    collar: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.size(92.dp, 78.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Box(
            modifier =
                Modifier
                    .offset(x = 0.dp, y = (-18).dp)
                    .size(16.dp, 30.dp)
                    .rotate(-36f + walkStep * 16f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(fur),
        )
        Box(
            modifier =
                Modifier
                    .offset(x = 14.dp)
                    .size(54.dp, 38.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(fur),
        )
        Box(
            modifier =
                Modifier
                    .offset(x = 26.dp, y = 12.dp)
                    .size(28.dp, 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(belly),
        )
        Box(
            modifier =
                Modifier
                    .offset(x = 22.dp, y = 8.dp)
                    .size(22.dp, 8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(collar),
        )
        Box(
            modifier =
                Modifier
                    .offset(x = 52.dp, y = (-14).dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(fur),
        ) {
            val earWiggle = walkStep * 4f
            Box(
                modifier =
                    Modifier
                        .offset(x = 2.dp, y = (-4).dp)
                        .rotate(-12f + earWiggle)
                        .size(12.dp, 14.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(fur),
            )
            Box(
                modifier =
                    Modifier
                        .offset(x = 4.dp, y = (-1).dp)
                        .rotate(-12f + earWiggle)
                        .size(6.dp, 8.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(ear),
            )
            Box(
                modifier =
                    Modifier
                        .offset(x = 20.dp, y = (-4).dp)
                        .rotate(12f - earWiggle)
                        .size(12.dp, 14.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(fur),
            )
            Box(
                modifier =
                    Modifier
                        .offset(x = 22.dp, y = (-1).dp)
                        .rotate(12f - earWiggle)
                        .size(6.dp, 8.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(ear),
            )
            Box(
                modifier =
                    Modifier
                        .offset(x = 20.dp, y = 12.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color.White),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(3.dp)
                            .align(Alignment.CenterEnd)
                            .clip(CircleShape)
                            .background(Color(0xFF1B1F1D)),
                )
            }
            Box(
                modifier =
                    Modifier
                        .offset(x = 14.dp, y = 20.dp)
                        .size(5.dp, 4.dp)
                        .clip(CircleShape)
                        .background(ear),
            )
        }
        Box(
            modifier =
                Modifier
                    .offset(x = 18.dp + (walkStep * 6).dp, y = 32.dp)
                    .size(12.dp, 14.dp)
                    .clip(CircleShape)
                    .background(fur),
        )
        Box(
            modifier =
                Modifier
                    .offset(x = 48.dp - (walkStep * 6).dp, y = 32.dp)
                    .size(12.dp, 14.dp)
                    .clip(CircleShape)
                    .background(fur),
        )
    }
}

@Preview(name = "Splash", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun SplashPreview() {
    CrunchAiTheme {
        SplashScreen(onSplashFinished = {})
    }
}
