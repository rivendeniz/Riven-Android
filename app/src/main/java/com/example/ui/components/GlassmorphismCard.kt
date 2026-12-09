package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta

/**
 * Riven Launcher canlı Glassmorphism kart bileşeni.
 * Yarı saydam yüzey katmanı, Android 12+ cihazlarda blur iç parlama,
 * üst speküler ışık kenarlığı ve tıklanabilir kartlarda yaylı basma animasyonu sunar.
 */
@Composable
fun GlassmorphismCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryAccent: Color = MaterialTheme.colorScheme.secondary,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 460f),
        label = "glass_card_press_scale"
    )

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.30f),
            accentColor.copy(alpha = 0.58f),
            secondaryAccent.copy(alpha = 0.42f)
        )
    )
    val surfaceGradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.76f),
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.62f),
            accentColor.copy(alpha = 0.06f)
        )
    )

    val interactiveModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(color = accentColor),
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .border(BorderStroke(1.1.dp, borderBrush), shape)
            .then(interactiveModifier)
    ) {
        // Alt katman: API 31+ üzerinde Compose blur destekli canlı neon iç parlama
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.blur(18.dp)
                    } else {
                        Modifier
                    }
                )
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.17f),
                            secondaryAccent.copy(alpha = 0.11f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Ön katman: Net okunabilir yarı saydam cam yüzeyi
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(
                modifier = Modifier
                    .background(surfaceGradient)
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

/**
 * Arka planda yavaşça nefes alıp gezinen neon aurora küreleri barındıran derin obsidian tuval.
 */
@Composable
fun RivenAtmosphericBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val background = MaterialTheme.colorScheme.background

    val infiniteTransition = rememberInfiniteTransition(label = "riven_aurora_backdrop")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_drift"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_pulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background)
    ) {
        // Üst sol canlı neon cyan aurora küresi
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = pulse),
                            primary.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(180f + drift * 220f, 210f + drift * 120f),
                        radius = 920f
                    )
                )
        )
        // Alt sağ elektrik mor enerji parlaması
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            secondary.copy(alpha = pulse * 0.92f),
                            NeonMagenta.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(940f - drift * 180f, 1620f - drift * 160f),
                        radius = 980f
                    )
                )
        )
        // Orta sağ hafif zümrüt / cyan ışıltısı
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            NeonEmerald.copy(alpha = 0.07f + drift * 0.04f),
                            Color.Transparent
                        ),
                        center = Offset(820f, 840f + drift * 140f),
                        radius = 640f
                    )
                )
        )
        content()
    }
}
