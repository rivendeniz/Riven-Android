package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Splash ekranı ve marka başlıkları için animasyonlu neon "R" vektör logosu.
 * Gövde/kavis ve sağ çapraz bacak ayrı PathMeasure ile çizildiği için "R" harfi
 * tüm animasyon aşamalarında eksiksiz görünür.
 */
@Composable
fun AnimatedNeonRivenLogo(
    drawProgress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary
) {
    val infiniteTransition = rememberInfiniteTransition(label = "r_logo_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "r_logo_pulse_alpha"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Riven Launcher neon R logosu" }
    ) {
        val w = this.size.width
        val h = this.size.height

        // Altıgen siber çerçeve yolu
        val hexPath = Path().apply {
            moveTo(w * 0.50f, h * 0.05f)
            lineTo(w * 0.90f, h * 0.27f)
            lineTo(w * 0.90f, h * 0.73f)
            lineTo(w * 0.50f, h * 0.95f)
            lineTo(w * 0.10f, h * 0.73f)
            lineTo(w * 0.10f, h * 0.27f)
            close()
        }

        // "R" harfinin sol dikey gövdesi ve üst kapalı kavisi (1. kontur)
        val rBowlPath = Path().apply {
            moveTo(w * 0.33f, h * 0.75f)
            lineTo(w * 0.33f, h * 0.25f)
            lineTo(w * 0.59f, h * 0.25f)
            lineTo(w * 0.69f, h * 0.33f)
            lineTo(w * 0.69f, h * 0.44f)
            lineTo(w * 0.59f, h * 0.52f)
            lineTo(w * 0.33f, h * 0.52f)
        }

        // "R" harfinin sağ çapraz bacağı (2. kontur - ayrı PathMeasure ile çizilir)
        val rLegPath = Path().apply {
            moveTo(w * 0.49f, h * 0.52f)
            lineTo(w * 0.71f, h * 0.75f)
        }

        val clamped = drawProgress.coerceIn(0f, 1f)
        val neonBrush = Brush.linearGradient(
            colors = listOf(primaryColor, secondaryColor),
            start = Offset.Zero,
            end = Offset(w, h)
        )

        // Arka glow halkası
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.22f * pulse * clamped),
                    secondaryColor.copy(alpha = 0.14f * pulse * clamped),
                    Color.Transparent
                )
            ),
            radius = w * 0.48f
        )

        // Altıgen çerçevenin ilerlemeli çizimi
        val hexMeasure = PathMeasure().apply { setPath(hexPath, false) }
        val animatedHex = Path()
        hexMeasure.getSegment(0f, hexMeasure.length * clamped, animatedHex, true)

        drawPath(
            path = animatedHex,
            brush = neonBrush,
            style = Stroke(width = w * 0.032f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            alpha = 0.35f * pulse
        )
        drawPath(
            path = animatedHex,
            brush = neonBrush,
            style = Stroke(width = w * 0.016f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            alpha = 0.90f
        )

        // "R" harfi gövde + kavis + sağ çapraz bacak çizimi
        val rProgress = ((clamped - 0.12f) / 0.88f).coerceIn(0f, 1f)
        val bowlProgress = (rProgress / 0.75f).coerceIn(0f, 1f)
        val legProgress = ((rProgress - 0.45f) / 0.55f).coerceIn(0f, 1f)

        val bowlMeasure = PathMeasure().apply { setPath(rBowlPath, false) }
        val animatedBowl = Path()
        bowlMeasure.getSegment(0f, bowlMeasure.length * bowlProgress, animatedBowl, true)

        val legMeasure = PathMeasure().apply { setPath(rLegPath, false) }
        val animatedLeg = Path()
        legMeasure.getSegment(0f, legMeasure.length * legProgress, animatedLeg, true)

        val combinedR = Path().apply {
            addPath(animatedBowl)
            addPath(animatedLeg)
        }

        // Dış neon hale
        drawPath(
            path = combinedR,
            brush = neonBrush,
            style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            alpha = 0.28f * pulse
        )
        // Çekirdek keskin neon çizgi
        drawPath(
            path = combinedR,
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.95f), primaryColor, secondaryColor)
            ),
            style = Stroke(width = w * 0.056f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
