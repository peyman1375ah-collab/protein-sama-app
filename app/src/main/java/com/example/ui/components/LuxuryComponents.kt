package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * Ornamental pointed burgundy-and-gold plaque matching the exact
 * "فاکتور فروش" center emblem from the reference invoice.
 */
@Composable
fun OrnamentalTitlePlaque(
    title: String,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left horizontal gold rule
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(SamaGold.copy(alpha = 0.2f), SamaGoldLight, SamaGold)
                    )
                )
        )
        // Central ornamental pointed shield plaque
        Box(
            modifier = Modifier
                .height(height)
                .widthIn(min = 176.dp)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val tip = 14f.dp.toPx()
                val corner = 10f.dp.toPx()

                val path = Path().apply {
                    moveTo(tip, 0f)
                    lineTo(w - tip, 0f)
                    quadraticTo(w - tip + 3f, h * 0.28f, w, h * 0.5f)
                    quadraticTo(w - tip + 3f, h * 0.72f, w - tip, h)
                    lineTo(tip, h)
                    quadraticTo(tip - 3f, h * 0.72f, 0f, h * 0.5f)
                    quadraticTo(tip - 3f, h * 0.28f, tip, 0f)
                    close()
                }
                // Drop shadow feel
                drawPath(
                    path = path,
                    color = SamaBurgundyDeep.copy(alpha = 0.22f),
                    style = Stroke(width = corner * 0.45f)
                )
                // Burgundy rich vertical fill
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        listOf(SamaBurgundyBright, SamaBurgundy, SamaBurgundyDeep)
                    )
                )
                // Metallic gold border
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        listOf(SamaGoldDark, SamaGoldBright, SamaGold, SamaGoldBright, SamaGoldDark)
                    ),
                    style = Stroke(width = 2.5f.dp.toPx())
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                ),
                color = SamaCreamLight,
                modifier = Modifier.padding(horizontal = 26.dp)
            )
        }
        // Right horizontal gold rule
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(SamaGold, SamaGoldLight, SamaGold.copy(alpha = 0.2f))
                    )
                )
        )
    }
}

/**
 * Subtle sweeping golden curved ribbon divider for headers & footers.
 */
@Composable
fun GoldWaveBottomRibbon(
    modifier: Modifier = Modifier,
    height: Dp = 28.dp,
    flipForFooter: Boolean = false
) {
    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        val w = size.width
        val h = size.height
        if (!flipForFooter) {
            // Top header bottom wave (cream rises softly beneath metallic gold swoosh)
            val goldPath = Path().apply {
                moveTo(0f, h * 0.15f)
                cubicTo(w * 0.22f, h * 0.95f, w * 0.48f, h * 0.05f, w, h * 0.65f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = goldPath,
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFFB48120), Color(0xFFFBE293), Color(0xFFD2A13A), Color(0xFFF0D075), Color(0xFFAA781B))
                )
            )
            val creamPath = Path().apply {
                moveTo(0f, h * 0.42f)
                cubicTo(w * 0.22f, h * 1.15f, w * 0.50f, h * 0.25f, w, h * 0.85f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path = creamPath, color = SamaCream)
        } else {
            // Footer sweeping gold arch rising above burgundy bar
            val goldArch = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.78f)
                cubicTo(w * 0.28f, h * 0.15f, w * 0.75f, h * 0.10f, w, h * 0.55f)
                lineTo(w, h)
                close()
            }
            drawPath(
                path = goldArch,
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFFB88625), Color(0xFFFCE293), Color(0xFFCFA038), Color(0xFFF6DB87), Color(0xFFB17D1E))
                )
            )
            val burgundyArch = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.94f)
                cubicTo(w * 0.32f, h * 0.38f, w * 0.75f, h * 0.34f, w, h * 0.76f)
                lineTo(w, h)
                close()
            }
            drawPath(
                path = burgundyArch,
                brush = Brush.verticalGradient(listOf(SamaBurgundy, SamaBurgundyDeep))
            )
        }
    }
}

/**
 * Subtle diamond damask ornamental overlay drawn on burgundy surfaces.
 */
@Composable
fun BurgundyDamaskBackground(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(SamaBurgundyBright, SamaBurgundy, SamaBurgundyDeep),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
        )
        val step = 28.dp.toPx()
        val diamondColor = Color.White.copy(alpha = 0.045f)
        val stroke = Stroke(width = 1.dp.toPx())
        var y = -step
        while (y < size.height + step) {
            var x = -step
            while (x < size.width + step) {
                val p = Path().apply {
                    moveTo(x, y - step * 0.36f)
                    lineTo(x + step * 0.36f, y)
                    lineTo(x, y + step * 0.36f)
                    lineTo(x - step * 0.36f, y)
                    close()
                }
                drawPath(p, color = diamondColor, style = stroke)
                drawCircle(color = diamondColor, radius = 2.dp.toPx(), center = Offset(x, y))
                x += step
            }
            y += step
        }
    }
}
