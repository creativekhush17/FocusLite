package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.SocialPlatform
import com.example.ui.theme.InstagramGradientEnd
import com.example.ui.theme.InstagramGradientMid1
import com.example.ui.theme.InstagramGradientMid2
import com.example.ui.theme.InstagramGradientStart
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SnapchatYellow
import com.example.ui.theme.XObsidian
import com.example.ui.theme.YouTubeRed

/**
 * Crisp vector-drawn app badge for each of the 4 supported platforms.
 * Scales smoothly from 32dp list icons to 124dp Home carousel cards.
 */
@Composable
fun PlatformBadgeIcon(
    platform: SocialPlatform,
    size: Dp,
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    dimmed: Boolean = false
) {
    val corner = size * 0.24f
    val shape = RoundedCornerShape(corner)
    val alpha = if (dimmed) 0.35f else 1f

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (elevated) {
                    Modifier.shadow(
                        elevation = 14.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.14f),
                        spotColor = Color.Black.copy(alpha = 0.18f)
                    )
                } else Modifier
            )
            .clip(shape),
        contentAlignment = Alignment.Center
    ) {
        when (platform) {
            SocialPlatform.INSTAGRAM -> InstagramGlyph(alpha)
            SocialPlatform.YOUTUBE -> YouTubeGlyph(alpha)
            SocialPlatform.SNAPCHAT -> SnapchatGlyph(alpha)
            SocialPlatform.X -> XGlyph(alpha)
        }
    }
}

@Composable
private fun InstagramGlyph(alpha: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    InstagramGradientStart.copy(alpha = alpha),
                    InstagramGradientMid1.copy(alpha = alpha),
                    InstagramGradientMid2.copy(alpha = alpha),
                    InstagramGradientEnd.copy(alpha = alpha)
                ),
                start = Offset(0f, h),
                end = Offset(w, 0f)
            )
        )
        val stroke = w * 0.075f
        val pad = w * 0.21f
        val inner = w - pad * 2f
        drawRoundRect(
            color = PureWhite.copy(alpha = alpha),
            topLeft = Offset(pad, pad),
            size = Size(inner, inner),
            cornerRadius = CornerRadius(inner * 0.28f, inner * 0.28f),
            style = Stroke(width = stroke)
        )
        drawCircle(
            color = PureWhite.copy(alpha = alpha),
            radius = inner * 0.23f,
            center = Offset(w / 2f, h / 2f),
            style = Stroke(width = stroke)
        )
        drawCircle(
            color = PureWhite.copy(alpha = alpha),
            radius = stroke * 0.65f,
            center = Offset(w * 0.68f, h * 0.32f)
        )
    }
}

@Composable
private fun YouTubeGlyph(alpha: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(color = PureWhite.copy(alpha = alpha))
        // Red rounded rectangle
        val boxW = w * 0.72f
        val boxH = h * 0.50f
        val left = (w - boxW) / 2f
        val top = (h - boxH) / 2f
        drawRoundRect(
            color = YouTubeRed.copy(alpha = alpha),
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(boxH * 0.28f, boxH * 0.28f)
        )
        // White play triangle
        val playPath = Path().apply {
            moveTo(w * 0.43f, h * 0.38f)
            lineTo(w * 0.62f, h * 0.50f)
            lineTo(w * 0.43f, h * 0.62f)
            close()
        }
        drawPath(playPath, color = PureWhite.copy(alpha = alpha))
    }
}

@Composable
private fun SnapchatGlyph(alpha: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(color = SnapchatYellow.copy(alpha = alpha))

        val ghost = Path().apply {
            moveTo(w * 0.50f, h * 0.22f)
            cubicTo(w * 0.34f, h * 0.22f, w * 0.31f, h * 0.35f, w * 0.32f, h * 0.47f)
            cubicTo(w * 0.27f, h * 0.48f, w * 0.23f, h * 0.50f, w * 0.24f, h * 0.54f)
            cubicTo(w * 0.25f, h * 0.57f, w * 0.30f, h * 0.58f, w * 0.31f, h * 0.60f)
            cubicTo(w * 0.28f, h * 0.66f, w * 0.22f, h * 0.69f, w * 0.20f, h * 0.71f)
            cubicTo(w * 0.23f, h * 0.74f, w * 0.30f, h * 0.74f, w * 0.35f, h * 0.76f)
            cubicTo(w * 0.40f, h * 0.79f, w * 0.44f, h * 0.80f, w * 0.50f, h * 0.80f)
            cubicTo(w * 0.56f, h * 0.80f, w * 0.60f, h * 0.79f, w * 0.65f, h * 0.76f)
            cubicTo(w * 0.70f, h * 0.74f, w * 0.77f, h * 0.74f, w * 0.80f, h * 0.71f)
            cubicTo(w * 0.78f, h * 0.69f, w * 0.72f, h * 0.66f, w * 0.69f, h * 0.60f)
            cubicTo(w * 0.70f, h * 0.58f, w * 0.75f, h * 0.57f, w * 0.76f, h * 0.54f)
            cubicTo(w * 0.77f, h * 0.50f, w * 0.73f, h * 0.48f, w * 0.68f, h * 0.47f)
            cubicTo(w * 0.69f, h * 0.35f, w * 0.66f, h * 0.22f, w * 0.50f, h * 0.22f)
            close()
        }
        drawPath(ghost, color = PureWhite.copy(alpha = alpha))
        drawPath(
            ghost,
            color = Obsidian.copy(alpha = alpha),
            style = Stroke(width = w * 0.045f, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun XGlyph(alpha: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(color = XObsidian.copy(alpha = alpha))

        // Crisp stylized X
        val leftBand = Path().apply {
            moveTo(w * 0.24f, h * 0.24f)
            lineTo(w * 0.36f, h * 0.24f)
            lineTo(w * 0.76f, h * 0.76f)
            lineTo(w * 0.64f, h * 0.76f)
            close()
        }
        drawPath(leftBand, color = PureWhite.copy(alpha = alpha))
        drawLine(
            color = PureWhite.copy(alpha = alpha),
            start = Offset(w * 0.73f, h * 0.25f),
            end = Offset(w * 0.27f, h * 0.75f),
            strokeWidth = w * 0.085f,
            cap = StrokeCap.Square
        )
    }
}

/**
 * FocusLite geometric brand monogram badge (used in Pick Apps center hub & header).
 */
@Composable
fun FocusLiteMonogramBadge(
    size: Dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(size * 0.26f)
    Box(
        modifier = modifier
            .size(size)
            .shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.16f))
            .clip(shape)
            .background(Obsidian)
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val shield = Path().apply {
                moveTo(w * 0.50f, h * 0.18f)
                lineTo(w * 0.78f, h * 0.29f)
                lineTo(w * 0.78f, h * 0.52f)
                cubicTo(w * 0.78f, h * 0.68f, w * 0.64f, h * 0.78f, w * 0.50f, h * 0.83f)
                cubicTo(w * 0.36f, h * 0.78f, w * 0.22f, h * 0.68f, w * 0.22f, h * 0.52f)
                lineTo(w * 0.22f, h * 0.29f)
                close()
            }
            drawPath(
                shield,
                color = PureWhite,
                style = Stroke(width = w * 0.075f, join = StrokeJoin.Round)
            )
            // Center 4-point focus spark
            val spark = Path().apply {
                moveTo(w * 0.50f, h * 0.34f)
                lineTo(w * 0.55f, h * 0.45f)
                lineTo(w * 0.66f, h * 0.50f)
                lineTo(w * 0.55f, h * 0.55f)
                lineTo(w * 0.50f, h * 0.66f)
                lineTo(w * 0.45f, h * 0.55f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(w * 0.45f, h * 0.45f)
                close()
            }
            drawPath(spark, color = PureWhite)
        }
    }
}
