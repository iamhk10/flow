package com.x.myview.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A 5 x 7 dot-matrix font for digits and a few signs: the signature look of Nothing phones. */
private val GLYPHS: Map<Char, List<String>> = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    ':' to listOf("0", "0", "1", "0", "1", "0", "0"),
    '.' to listOf("0", "0", "0", "0", "0", "0", "1"),
    ',' to listOf("00", "00", "00", "00", "00", "01", "10"),
    '-' to listOf("000", "000", "000", "111", "000", "000", "000"),
    '/' to listOf("00001", "00010", "00010", "00100", "01000", "01000", "10000"),
    '%' to listOf("11001", "11010", "00010", "00100", "01000", "01011", "10011"),
    ' ' to listOf("00", "00", "00", "00", "00", "00", "00"),
)

private fun glyph(c: Char): List<String> = GLYPHS[c] ?: GLYPHS[' ']!!

/** Width of [text] in dots (one blank column between characters). */
private fun dotsWide(text: String): Int = if (text.isEmpty()) 0 else text.sumOf { glyph(it)[0].length } + (text.length - 1)

/**
 * Draws [text] (digits, ":" "." "," "-" "/" "%" and spaces) as round dots. [pitch] is the distance between dot
 * centres. Characters it does not know are left blank.
 */
@Composable
fun DotText(text: String, modifier: Modifier = Modifier, pitch: Dp = 6.dp, color: Color = LocalContentColor.current) {
    val cols = dotsWide(text).coerceAtLeast(1)
    Canvas(modifier.then(Modifier.size(pitch * cols, pitch * 7))) {
        val p = pitch.toPx()
        var x = 0
        text.forEach { ch ->
            val g = glyph(ch)
            val w = g[0].length
            for (row in 0 until 7) for (col in 0 until w) {
                if (g[row][col] == '1') drawCircle(color, p * 0.38f, Offset((x + col) * p + p / 2f, row * p + p / 2f))
            }
            x += w + 1
        }
    }
}

/** A faint grid of dots, used to fill the corner of a hero card. */
fun androidx.compose.ui.graphics.drawscope.DrawScope.dotGrid(color: Color, pitchPx: Float, dotPx: Float) {
    var y = pitchPx / 2f
    while (y < size.height) {
        var x = pitchPx / 2f
        while (x < size.width) {
            drawCircle(color, dotPx, Offset(x, y))
            x += pitchPx
        }
        y += pitchPx
    }
}
