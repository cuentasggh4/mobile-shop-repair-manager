package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

/** Pattern is stored as dot numbers 1..9 (row by row) joined by "-", e.g. "1-2-3-6-9". */
object UnlockPattern {
    fun parse(value: String): List<Int> =
        value.split("-").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..9 }.distinct()

    fun serialize(nodes: List<Int>): String = nodes.joinToString("-")
}

private fun nodeCenter(index: Int, size: Float): Offset {
    val cell = size / 3f
    val row = (index - 1) / 3
    val col = (index - 1) % 3
    return Offset(cell * (col + 0.5f), cell * (row + 0.5f))
}

private fun DrawScope.drawPattern(nodes: List<Int>, extra: Offset?, lineColor: Color, dotColor: Color, activeColor: Color) {
    val side = size.minDimension
    val dotR = side / 28f
    for (i in 1..9) {
        val c = nodeCenter(i, side)
        drawCircle(if (i in nodes) activeColor else dotColor, radius = if (i in nodes) dotR * 1.5f else dotR, center = c)
    }
    val stroke = Stroke(width = side / 40f, cap = StrokeCap.Round)
    for (k in 1 until nodes.size) {
        drawLine(lineColor, nodeCenter(nodes[k - 1], side), nodeCenter(nodes[k], side), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
    if (extra != null && nodes.isNotEmpty()) {
        drawLine(lineColor.copy(alpha = 0.5f), nodeCenter(nodes.last(), side), extra, strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

/** 3x3 unlock pattern pad; [onChange] gets the serialized pattern ("" when cleared). */
@Composable
fun PatternPad(
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    padSize: Dp = 200.dp
) {
    var nodes by remember { mutableStateOf(listOf<Int>()) }
    var finger by remember { mutableStateOf<Offset?>(null) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val line = MaterialTheme.colorScheme.primary
    val dot = MaterialTheme.colorScheme.outline
    val active = MaterialTheme.colorScheme.primary

    fun hit(pos: Offset): Int? {
        val side = minOf(size.width, size.height).toFloat()
        if (side <= 0f) return null
        for (i in 1..9) {
            if ((nodeCenter(i, side) - pos).getDistance() <= side / 8f) return i
        }
        return null
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(padSize)
                .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size = it }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { start ->
                                nodes = emptyList()
                                finger = start
                                hit(start)?.let { nodes = listOf(it) }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                finger = change.position
                                val h = hit(change.position)
                                if (h != null && h !in nodes) nodes = nodes + h
                            },
                            onDragEnd = {
                                finger = null
                                onChange(UnlockPattern.serialize(nodes))
                            },
                            onDragCancel = { finger = null }
                        )
                    }
            ) {
                drawPattern(nodes, finger, line, dot, active)
            }
        }
        OutlinedButton(
            onClick = {
                nodes = emptyList()
                finger = null
                onChange("")
            },
            enabled = nodes.isNotEmpty(),
            modifier = Modifier.height(40.dp)
        ) {
            Text(stringResource(R.string.pat_clear))
        }
    }
}

/** Read-only drawing of a saved pattern, with the order as text next to it. */
@Composable
fun PatternView(pattern: String, modifier: Modifier = Modifier, viewSize: Dp = 120.dp) {
    val nodes = remember(pattern) { UnlockPattern.parse(pattern) }
    if (nodes.isEmpty()) return
    val line = MaterialTheme.colorScheme.primary
    val dot = MaterialTheme.colorScheme.outline
    Canvas(
        modifier = modifier
            .size(viewSize)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
    ) {
        drawPattern(nodes, null, line, dot, line)
        // Start point marker
        drawCircle(Color(0xFF10B981), radius = size.minDimension / 20f, center = nodeCenter(nodes.first(), size.minDimension))
    }
}
