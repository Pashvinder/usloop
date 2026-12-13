package com.usloop.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val HandDrawnButtonShape = RoundedCornerShape(
    topStart = 18.dp,
    topEnd = 13.dp,
    bottomEnd = 17.dp,
    bottomStart = 12.dp
)

val HandDrawnCardShape = RoundedCornerShape(
    topStart = 16.dp,
    topEnd = 20.dp,
    bottomEnd = 14.dp,
    bottomStart = 18.dp
)

val HandDrawnChipShape = RoundedCornerShape(
    topStart = 14.dp,
    topEnd = 11.dp,
    bottomEnd = 15.dp,
    bottomStart = 10.dp
)

@Composable
fun JournalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = UsloopColors.Peach,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed && enabled) 2.dp else 0.dp,
        animationSpec = tween(durationMillis = 150),
        label = "buttonPressOffset"
    )
    val bgColor = if (enabled) containerColor else containerColor.copy(alpha = 0.45f)
    val borderColor = if (enabled) UsloopColors.Ink else UsloopColors.Ink.copy(alpha = 0.45f)
    val isPaperFill = containerColor == UsloopColors.Paper || containerColor == UsloopColors.PaperBorderTint
    val fgColor = if (isPaperFill) UsloopColors.Ink else UsloopColors.OnPastel

    CompositionLocalProvider(LocalContentColor provides fgColor) {
        Row(
            modifier = modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .offset(y = pressOffset)
                .clip(HandDrawnButtonShape)
                .background(bgColor, HandDrawnButtonShape)
                .border(BorderStroke(2.dp, borderColor), HandDrawnButtonShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
fun JournalTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = UsloopColors.Peach,
    enabled: Boolean = true
) {
    JournalButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = containerColor,
        enabled = enabled
    ) {
        val fg = LocalContentColor.current
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) fg else fg.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun JournalChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedColor: Color = UsloopColors.Butter
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed && enabled) 2.dp else 0.dp,
        animationSpec = tween(durationMillis = 150),
        label = "chipPressOffset"
    )
    val fill = when {
        !enabled && selected -> selectedColor.copy(alpha = 0.6f)
        !enabled -> UsloopColors.Paper.copy(alpha = 0.6f)
        selected -> selectedColor
        else -> UsloopColors.Paper
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .offset(y = pressOffset)
            .clip(HandDrawnChipShape)
            .background(fill, HandDrawnChipShape)
            .border(2.dp, UsloopColors.Ink.copy(alpha = if (enabled) 1f else 0.5f), HandDrawnChipShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val textColor = if (selected) UsloopColors.OnPastel else UsloopColors.Ink
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor.copy(alpha = if (enabled) 1f else 0.5f)
        )
    }
}

@Composable
fun JournalCard(
    modifier: Modifier = Modifier,
    containerColor: Color = UsloopColors.Paper,
    contentPadding: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(HandDrawnCardShape)
            .background(containerColor, HandDrawnCardShape)
            .border(2.dp, UsloopColors.Ink, HandDrawnCardShape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun SquiggleUnderline(
    modifier: Modifier = Modifier.fillMaxWidth(0.5f).height(10.dp),
    color: Color = UsloopColors.Ink
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, h * 0.6f)
            val segments = 6
            val segW = w / segments
            for (i in 0 until segments) {
                val x1 = i * segW + segW * 0.5f
                val y1 = if (i % 2 == 0) h * 0.15f else h * 0.95f
                val x2 = (i + 1) * segW
                val y2 = h * 0.55f
                quadraticTo(x1, y1, x2, y2)
            }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun DoodleArrowDown(
    modifier: Modifier = Modifier.size(44.dp),
    color: Color = UsloopColors.Ink
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.35f, h * 0.1f)
            quadraticTo(w * 0.65f, h * 0.45f, w * 0.5f, h * 0.85f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.32f, h * 0.68f),
            end = Offset(w * 0.5f, h * 0.87f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.68f, h * 0.66f),
            end = Offset(w * 0.5f, h * 0.87f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun TinyCameraDoodle(
    modifier: Modifier = Modifier.size(56.dp),
    color: Color = UsloopColors.Ink
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        val body = Path().apply {
            moveTo(w * 0.14f, h * 0.34f)
            lineTo(w * 0.32f, h * 0.34f)
            lineTo(w * 0.38f, h * 0.22f)
            lineTo(w * 0.62f, h * 0.22f)
            lineTo(w * 0.68f, h * 0.34f)
            lineTo(w * 0.86f, h * 0.34f)
            lineTo(w * 0.86f, h * 0.78f)
            lineTo(w * 0.14f, h * 0.78f)
            close()
        }
        drawPath(body, color = color, style = stroke)
        drawCircle(
            color = color,
            radius = w * 0.15f,
            center = Offset(w * 0.5f, h * 0.56f),
            style = stroke
        )
        drawCircle(
            color = color,
            radius = 2.dp.toPx(),
            center = Offset(w * 0.75f, h * 0.44f)
        )
    }
}

@Composable
fun UsloopDoodleLoader(
    modifier: Modifier = Modifier.size(56.dp)
) {
    val transition = rememberInfiniteTransition(label = "doodleLoader")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val ink = UsloopColors.Ink
    val peach = UsloopColors.Peach
    val sky = UsloopColors.Sky
    val rose = UsloopColors.Rose

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val loop = Path().apply {
            moveTo(w * 0.5f, h * 0.5f)
            cubicTo(w * 0.35f, h * 0.25f, w * 0.12f, h * 0.3f, w * 0.12f, h * 0.5f)
            cubicTo(w * 0.12f, h * 0.7f, w * 0.35f, h * 0.75f, w * 0.5f, h * 0.5f)
            cubicTo(w * 0.65f, h * 0.25f, w * 0.88f, h * 0.3f, w * 0.88f, h * 0.5f)
            cubicTo(w * 0.88f, h * 0.7f, w * 0.65f, h * 0.75f, w * 0.5f, h * 0.5f)
        }
        drawPath(loop, color = ink, style = stroke)

        val dotX = w * 0.5f + kotlin.math.cos(phase) * (w * 0.30f)
        val dotY = h * 0.5f + kotlin.math.sin(phase * 2f) * (h * 0.14f)
        val dotColor = if (kotlin.math.cos(phase) >= 0f) sky else peach
        drawCircle(color = dotColor, radius = 5.dp.toPx(), center = Offset(dotX, dotY))
        drawCircle(color = ink, radius = 5.dp.toPx(), center = Offset(dotX, dotY), style = Stroke(width = 1.8.dp.toPx()))
        drawCircle(color = rose, radius = 3.dp.toPx(), center = Offset(w * 0.5f, h * 0.78f))
    }
}
