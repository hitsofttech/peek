package com.mustafashakir.peek.ui.instagram

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun IgHomeIcon(
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(w * 0.13f, h * 0.44f)
            lineTo(w * 0.50f, h * 0.12f)
            lineTo(w * 0.87f, h * 0.44f)
            lineTo(w * 0.87f, h * 0.84f)
            quadraticTo(w * 0.87f, h * 0.89f, w * 0.82f, h * 0.89f)
            lineTo(w * 0.62f, h * 0.89f)
            lineTo(w * 0.62f, h * 0.62f)
            quadraticTo(w * 0.62f, h * 0.56f, w * 0.56f, h * 0.56f)
            lineTo(w * 0.44f, h * 0.56f)
            quadraticTo(w * 0.38f, h * 0.56f, w * 0.38f, h * 0.62f)
            lineTo(w * 0.38f, h * 0.89f)
            lineTo(w * 0.18f, h * 0.89f)
            quadraticTo(w * 0.13f, h * 0.89f, w * 0.13f, h * 0.84f)
            close()
        }
        drawPath(path = path, color = tint, style = if (selected) Fill else stroke)
    }
}

@Composable
internal fun IgSearchIcon(
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val strokeWidth = if (selected) w * 0.115f else w * 0.082f
        val radius = w * 0.31f
        val center = Offset(w * 0.45f, w * 0.45f)
        drawCircle(
            color = tint,
            radius = radius,
            center = center,
            style = Stroke(width = strokeWidth),
        )
        val angle = (45.0 * PI / 180.0)
        val start = Offset(
            center.x + (radius * cos(angle)).toFloat(),
            center.y + (radius * sin(angle)).toFloat(),
        )
        val end = Offset(w * 0.88f, w * 0.88f)
        drawLine(
            color = tint,
            start = start,
            end = end,
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun IgCreatePlusIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.082f
        val inset = w * 0.11f
        drawRoundRect(
            color = tint,
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
            style = Stroke(width = strokeWidth),
        )
        val half = w * 0.50f
        val arm = w * 0.18f
        drawLine(tint, Offset(half - arm, half), Offset(half + arm, half), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(half, half - arm), Offset(half, half + arm), strokeWidth, StrokeCap.Round)
    }
}

@Composable
internal fun IgReelsIcon(
    selected: Boolean,
    tint: Color,
    cutoutColor: Color = Color.Black,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.082f
        val inset = w * 0.11f
        val rectSize = Size(w - inset * 2f, h - inset * 2f)
        val corner = CornerRadius(w * 0.24f, w * 0.24f)

        if (selected) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(inset, inset),
                size = rectSize,
                cornerRadius = corner,
                style = Fill,
            )
            // Top clapperboard divider line
            drawLine(
                color = cutoutColor,
                start = Offset(inset, h * 0.34f),
                end = Offset(w - inset, h * 0.34f),
                strokeWidth = strokeWidth * 0.85f,
            )
            drawLine(
                color = cutoutColor,
                start = Offset(w * 0.37f, inset),
                end = Offset(w * 0.45f, h * 0.34f),
                strokeWidth = strokeWidth * 0.85f,
            )
            drawLine(
                color = cutoutColor,
                start = Offset(w * 0.62f, inset),
                end = Offset(w * 0.70f, h * 0.34f),
                strokeWidth = strokeWidth * 0.85f,
            )
            // Play triangle cutout
            val play = Path().apply {
                moveTo(w * 0.42f, h * 0.47f)
                lineTo(w * 0.67f, h * 0.61f)
                lineTo(w * 0.42f, h * 0.75f)
                close()
            }
            drawPath(play, color = cutoutColor, style = Fill)
        } else {
            drawRoundRect(
                color = tint,
                topLeft = Offset(inset, inset),
                size = rectSize,
                cornerRadius = corner,
                style = Stroke(width = strokeWidth),
            )
            drawLine(
                color = tint,
                start = Offset(inset, h * 0.34f),
                end = Offset(w - inset, h * 0.34f),
                strokeWidth = strokeWidth,
            )
            drawLine(
                color = tint,
                start = Offset(w * 0.37f, inset),
                end = Offset(w * 0.45f, h * 0.34f),
                strokeWidth = strokeWidth,
            )
            drawLine(
                color = tint,
                start = Offset(w * 0.62f, inset),
                end = Offset(w * 0.70f, h * 0.34f),
                strokeWidth = strokeWidth,
            )
            val play = Path().apply {
                moveTo(w * 0.43f, h * 0.48f)
                lineTo(w * 0.65f, h * 0.61f)
                lineTo(w * 0.43f, h * 0.74f)
                close()
            }
            drawPath(play, color = tint, style = Fill)
        }
    }
}

@Composable
internal fun IgHeartIcon(
    liked: Boolean,
    tint: Color,
    likedTint: Color = Color(0xFFFF3040),
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.082f
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.84f)
            cubicTo(w * 0.12f, h * 0.58f, w * 0.08f, h * 0.32f, w * 0.24f, h * 0.19f)
            cubicTo(w * 0.35f, h * 0.11f, w * 0.47f, h * 0.18f, w * 0.50f, h * 0.28f)
            cubicTo(w * 0.53f, h * 0.18f, w * 0.65f, h * 0.11f, w * 0.76f, h * 0.19f)
            cubicTo(w * 0.92f, h * 0.32f, w * 0.88f, h * 0.58f, w * 0.50f, h * 0.84f)
            close()
        }
        if (liked) {
            drawPath(path, color = likedTint, style = Fill)
        } else {
            drawPath(
                path,
                color = tint,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
internal fun IgCommentIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.082f
        val path = Path().apply {
            val oval = Rect(w * 0.12f, h * 0.12f, w * 0.88f, h * 0.88f)
            arcTo(oval, startAngleDegrees = 56f, sweepAngleDegrees = 326f, forceMoveTo = false)
            lineTo(w * 0.88f, h * 0.87f)
            close()
        }
        drawPath(
            path,
            color = tint,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
internal fun IgSharePlaneIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.082f
        val outline = Path().apply {
            moveTo(w * 0.88f, h * 0.15f)
            lineTo(w * 0.12f, h * 0.15f)
            lineTo(w * 0.44f, h * 0.48f)
            lineTo(w * 0.54f, h * 0.87f)
            close()
        }
        drawPath(
            outline,
            color = tint,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.44f, h * 0.48f),
            end = Offset(w * 0.86f, h * 0.17f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun IgBookmarkIcon(
    saved: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.082f
        val path = Path().apply {
            moveTo(w * 0.20f, h * 0.14f)
            lineTo(w * 0.80f, h * 0.14f)
            lineTo(w * 0.80f, h * 0.87f)
            lineTo(w * 0.50f, h * 0.65f)
            lineTo(w * 0.20f, h * 0.87f)
            close()
        }
        if (saved) {
            drawPath(path, color = tint, style = Fill)
        } else {
            drawPath(
                path,
                color = tint,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
internal fun IgVerifiedBadge(
    modifier: Modifier = Modifier.size(14.dp),
    badgeColor: Color = Color(0xFF0095F6),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawCircle(color = badgeColor, radius = w * 0.46f)
        val check = Path().apply {
            moveTo(w * 0.29f, h * 0.51f)
            lineTo(w * 0.44f, h * 0.66f)
            lineTo(w * 0.72f, h * 0.36f)
        }
        drawPath(
            path = check,
            color = Color.White,
            style = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
internal fun IgGridIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.075f
        val inset = w * 0.11f
        val span = w - inset * 2f
        drawRect(
            color = tint,
            topLeft = Offset(inset, inset),
            size = Size(span, span),
            style = Stroke(width = strokeWidth),
        )
        val oneThird = inset + span / 3f
        val twoThird = inset + span * 2f / 3f
        drawLine(tint, Offset(oneThird, inset), Offset(oneThird, h - inset), strokeWidth)
        drawLine(tint, Offset(twoThird, inset), Offset(twoThird, h - inset), strokeWidth)
        drawLine(tint, Offset(inset, oneThird), Offset(w - inset, oneThird), strokeWidth)
        drawLine(tint, Offset(inset, twoThird), Offset(w - inset, twoThird), strokeWidth)
    }
}

@Composable
internal fun IgMenuIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.082f
        val left = w * 0.14f
        val right = w * 0.86f
        drawLine(tint, Offset(left, h * 0.26f), Offset(right, h * 0.26f), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(left, h * 0.50f), Offset(right, h * 0.50f), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(left, h * 0.74f), Offset(right, h * 0.74f), strokeWidth, StrokeCap.Round)
    }
}

@Composable
internal fun IgCarouselBadgeIcon(
    tint: Color = Color.White,
    modifier: Modifier = Modifier.size(18.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.14f, h * 0.26f),
            size = Size(w * 0.58f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = Fill,
        )
        val backPath = Path().apply {
            moveTo(w * 0.34f, h * 0.15f)
            lineTo(w * 0.76f, h * 0.15f)
            quadraticTo(w * 0.86f, h * 0.15f, w * 0.86f, h * 0.25f)
            lineTo(w * 0.86f, h * 0.67f)
        }
        drawPath(
            backPath,
            color = tint.copy(alpha = 0.85f),
            style = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
internal fun IgMoreVertIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp),
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val r = size.width * 0.085f
        drawCircle(tint, r, Offset(cx, size.height * 0.25f))
        drawCircle(tint, r, Offset(cx, size.height * 0.50f))
        drawCircle(tint, r, Offset(cx, size.height * 0.75f))
    }
}

@Composable
internal fun IgPasteLinkIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(23.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.082f
        // Clipboard frame
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.18f, h * 0.21f),
            size = Size(w * 0.64f, h * 0.68f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = Stroke(width = strokeWidth),
        )
        // Top clip tab
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.34f, h * 0.11f),
            size = Size(w * 0.32f, h * 0.16f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
            style = Stroke(width = strokeWidth),
        )
        // Center link dash inside clipboard
        drawLine(
            color = tint,
            start = Offset(w * 0.36f, h * 0.54f),
            end = Offset(w * 0.64f, h * 0.54f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.36f, h * 0.68f),
            end = Offset(w * 0.54f, h * 0.68f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}
