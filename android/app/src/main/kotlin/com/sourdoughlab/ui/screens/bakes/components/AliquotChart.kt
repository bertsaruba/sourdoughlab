package com.sourdoughlab.ui.screens.bakes.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import kotlin.math.ceil
import kotlin.math.max

/**
 * Time-vs-rise line chart for one bake's aliquot readings.
 *
 * - X axis: hours since first reading (always 0-based for the bake).
 * - Y axis: rise %. Y range: 0 .. max(target, observed) padded ~10%.
 * - Target line drawn dashed.
 *
 * No external chart library — this is a plain Compose Canvas. Adequate for
 * 3-30 points; if we ever need pinch/pan we'll graduate to vico or similar.
 */
@Composable
fun AliquotChart(
    readings: List<AliquotReadingEntity>,
    targetPct: Int?,
    modifier: Modifier = Modifier,
) {
    if (readings.size < 2) return // a single dot isn't a chart

    val sorted = remember(readings) { readings.sortedBy { it.timestampMs } }
    val firstMs = sorted.first().timestampMs
    val lastMs = sorted.last().timestampMs
    val durationHours = max((lastMs - firstMs) / 3_600_000.0, 1.0)

    val maxObserved = sorted.maxOf { it.risePct }
    val maxY = max(targetPct?.toDouble() ?: 0.0, maxObserved) * 1.1 // +10% headroom
    val yMax = max(maxY, 25.0) // floor at 25% so first reading isn't squashed

    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val target = MaterialTheme.colorScheme.tertiary
    val grid = onSurface.copy(alpha = 0.15f)
    val labels = onSurface.copy(alpha = 0.7f)

    val tm = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = labels)

    Box(modifier = modifier.fillMaxWidth().height(180.dp).padding(top = 4.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(180.dp)) {
            val w = size.width
            val h = size.height
            val padL = 32.dp.toPx()
            val padR = 8.dp.toPx()
            val padT = 8.dp.toPx()
            val padB = 22.dp.toPx()
            val plotW = w - padL - padR
            val plotH = h - padT - padB

            // Y gridlines + labels — at 0, 25, 50, 75, 100 (or whatever fits yMax)
            val step = niceStep(yMax)
            var yTick = 0.0
            while (yTick <= yMax + 0.001) {
                val y = padT + plotH - (yTick / yMax * plotH).toFloat()
                drawLine(grid, Offset(padL, y), Offset(padL + plotW, y), strokeWidth = 1f)
                drawText(
                    textMeasurer = tm,
                    text = "${yTick.toInt()}",
                    topLeft = Offset(0f, y - 6.dp.toPx()),
                    style = labelStyle,
                )
                yTick += step
            }

            // X axis labels at 0, mid, end (in hours)
            listOf(0.0, durationHours / 2, durationHours).forEach { h0 ->
                val x = padL + (h0 / durationHours * plotW).toFloat()
                drawText(
                    textMeasurer = tm,
                    text = "${"%.1f".format(h0)}h",
                    topLeft = Offset(x - 12.dp.toPx(), padT + plotH + 4.dp.toPx()),
                    style = labelStyle,
                )
            }

            // Target line (dashed)
            targetPct?.let { tgt ->
                if (tgt <= yMax) {
                    val y = padT + plotH - (tgt / yMax * plotH).toFloat()
                    drawLine(
                        color = target,
                        start = Offset(padL, y),
                        end = Offset(padL + plotW, y),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                    )
                    drawText(
                        textMeasurer = tm,
                        text = "target ${tgt}%",
                        topLeft = Offset(padL + plotW - 50.dp.toPx(), y - 14.dp.toPx()),
                        style = labelStyle.copy(color = target),
                    )
                }
            }

            // Data line + points
            val points = sorted.map { r ->
                val hx = (r.timestampMs - firstMs) / 3_600_000.0
                Offset(
                    padL + (hx / durationHours * plotW).toFloat(),
                    padT + plotH - (r.risePct / yMax * plotH).toFloat(),
                )
            }
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(path, color = primary, style = Stroke(width = 3f))
            points.forEach { p ->
                drawCircle(color = primary, radius = 4.dp.toPx(), center = p)
            }
        }
    }
}

/** Pick a clean Y-axis step so we don't end up with 17.3% labels. */
private fun niceStep(max: Double): Double {
    val raw = max / 4.0
    val candidates = doubleArrayOf(5.0, 10.0, 20.0, 25.0, 50.0, 100.0)
    return candidates.firstOrNull { it >= raw } ?: ceil(raw / 50.0) * 50.0
}
