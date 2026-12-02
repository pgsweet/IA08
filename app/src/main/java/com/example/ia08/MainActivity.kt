package com.example.ia08

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ia08.ui.theme.IA08Theme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IA08Theme {
                Scaffold { padding ->
                    DoodleScreen(Modifier.padding(padding))
                }
            }
        }
    }
}

private data class Brush(val color: Color, val width: Dp)

private class SketchStroke(val brush: Brush, firstPoint: Offset) {
    val points = mutableStateListOf(firstPoint)

    fun addPoint(point: Offset) {
        if (point != points.last()) points.add(point)
    }
}

private val palette = listOf(
    "Ink" to Color(0xFF20202D),
    "Red" to Color(0xFFC53253),
    "Orange" to Color(0xFFDB711D),
    "Green" to Color(0xFF25825B),
    "Blue" to Color(0xFF2567BD),
    "Purple" to Color(0xFF7950BA),
)

@Composable
private fun DoodleScreen(modifier: Modifier = Modifier) {
    val strokes = remember { mutableStateListOf<SketchStroke>() }
    var activeStroke by remember { mutableStateOf<SketchStroke?>(null) }
    var colorIndex by remember { mutableStateOf(0) }
    var brushSize by remember { mutableStateOf(8f) }
    val brush by rememberUpdatedState(Brush(palette[colorIndex].second, brushSize.dp))
    var replaying by remember { mutableStateOf(false) }
    var replayStroke by remember { mutableStateOf(0) }
    var replayPoints by remember { mutableStateOf(0) }

    LaunchedEffect(replaying) {
        if (!replaying) return@LaunchedEffect

        for ((index, stroke) in strokes.withIndex()) {
            replayStroke = index
            replayPoints = 1
            val count = stroke.points.size
            val durationNanos = (count * 9L).coerceIn(180L, 900L) * 1_000_000L
            val start = withFrameNanos { it }
            while (replayPoints < count) {
                withFrameNanos { frame ->
                    val fraction = ((frame - start).toDouble() / durationNanos).coerceAtMost(1.0)
                    replayPoints = 1 + ((count - 1) * fraction).toInt()
                }
            }
            delay(90)
        }
        replaying = false
    }

    Column(
        modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Doodle", style = MaterialTheme.typography.headlineMedium)

        val canvasShape = RoundedCornerShape(16.dp)
        Canvas(
            Modifier.weight(1f).fillMaxWidth()
                .clip(canvasShape)
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, canvasShape)
                .semantics { contentDescription = "Drawing canvas" }
                .pointerInput(replaying) {
                    if (replaying) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val stroke = SketchStroke(brush, down.position)
                        activeStroke = stroke
                        try {
                            do {
                                val change = awaitPointerEvent().changes
                                    .firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed) break
                                stroke.addPoint(change.position)
                                change.consume()
                                if (!change.pressed) {
                                    strokes.add(stroke)
                                    break
                                }
                            } while (true)
                        } finally {
                            activeStroke = null
                        }
                    }
                },
        ) {
            if (replaying) {
                for (index in 0 until replayStroke) drawSketchStroke(strokes[index])
                drawSketchStroke(strokes[replayStroke], replayPoints)
            } else {
                strokes.forEach { drawSketchStroke(it) }
                activeStroke?.let { drawSketchStroke(it) }
            }
        }

        Text("Brush color", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            palette.forEachIndexed { index, (name, color) ->
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .selectable(
                            selected = index == colorIndex,
                            enabled = !replaying,
                            role = Role.RadioButton,
                            onClick = { colorIndex = index },
                        )
                        .semantics { contentDescription = name }
                        .border(
                            2.dp,
                            if (index == colorIndex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(30.dp).background(color, CircleShape))
                }
            }
        }
        Text("Brush size: ${brushSize.roundToInt()}", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = brushSize,
            onValueChange = { brushSize = it },
            modifier = Modifier.height(36.dp).semantics { contentDescription = "Brush size" },
            enabled = !replaying,
            valueRange = 2f..36f,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (replaying) {
                        replaying = false
                    } else {
                        replayStroke = 0
                        replayPoints = 0
                        replaying = true
                    }
                },
                enabled = strokes.isNotEmpty() && activeStroke == null,
            ) {
                Text(if (replaying) "Stop Replay" else "Replay")
            }
            OutlinedButton(
                onClick = { strokes.clear() },
                enabled = !replaying && strokes.isNotEmpty() && activeStroke == null,
            ) {
                Text("Clear Canvas")
            }
        }
    }
}

private fun DrawScope.drawSketchStroke(stroke: SketchStroke, pointCount: Int = stroke.points.size) {
    if (pointCount == 0) return

    val width = stroke.brush.width.toPx()
    val first = stroke.points.first()
    if (pointCount == 1) {
        drawCircle(stroke.brush.color, radius = width / 2f, center = first)
        return
    }

    val path = Path().apply {
        moveTo(first.x, first.y)
        for (index in 1 until pointCount) {
            val point = stroke.points[index]
            lineTo(point.x, point.y)
        }
    }
    drawPath(path, stroke.brush.color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
