package com.svaga.life

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.svaga.life.core.Content

/**
 * 16x16 pixel heroes, drawn cell by cell (placeholders until the artist's sprites).
 * B = the hero's colour, L = light fur, S = skin, D = outline, K = eyes, P = pink.
 */
private val SPRITES = mapOf(
    "fox" to listOf(
        "................",
        "..D..........D..",
        ".DBD........DBD.",
        ".DBBD......DBBD.",
        ".DBBBDDDDDDBBBD.",
        ".DBBBBBBBBBBBBD.",
        "DBBBBBBBBBBBBBBD",
        "DBBKKBBBBBBKKBBD",
        "DBBKKBBBBBBKKBBD",
        "DBLLLBBBBBBLLLBD",
        ".DLLLLLKKLLLLLD.",
        "..DLLLLLLLLLLD..",
        "...DDLLLLLLDD...",
        "....DBBBBBBD....",
        "...DBBDBBDBBD...",
        "...DDD.DD.DDD...",
    ),
    "human" to listOf(
        ".....DDDDDD.....",
        "...DDBBBBBBDD...",
        "..DBBBBBBBBBBD..",
        "..DBBBBBBBBBBD..",
        "..DBSSSSSSSSBD..",
        "..DSSKSSSSKSSD..",
        "..DSSKSSSSKSSD..",
        "..DSSSSSSSSSSD..",
        "...DSSSPPSSSD...",
        "....DDSSSSDD....",
        "...DBBBBBBBBD...",
        "..DBBDBBBBDBBD..",
        "..DSDBBBBBBDSD..",
        "....DBBDDBBD....",
        "....DKKD.DKKD...",
        "....DDDD.DDDD...",
    ),
    "wolf" to listOf(
        "..D..........D..",
        ".DBD........DBD.",
        ".DBBD......DBBD.",
        ".DBBBDDDDDDBBBD.",
        ".DBBBBBBBBBBBBD.",
        "DBBBBBBBBBBBBBBD",
        "DBBLKBBBBBBKLBBD",
        "DBBKKBBBBBBKKBBD",
        "DBBBBBLLLLBBBBBD",
        ".DBBBLLKKLLBBBD.",
        "..DBBLLLLLLBBD..",
        "...DBBLLLLBBD...",
        "....DDBBBBDD....",
        "....DBBBBBBD....",
        "...DBBDBBDBBD...",
        "...DDD.DD.DDD...",
    ),
    "cat" to listOf(
        "................",
        "................",
        ".DD..........DD.",
        ".DPD........DPD.",
        ".DBBDDDDDDDDBBD.",
        ".DBBBBBBBBBBBBD.",
        "DBBBBBBBBBBBBBBD",
        "DBBKKBBBBBBKKBBD",
        "DBBKLBBBBBBKLBBD",
        "DBBBBBBPPBBBBBBD",
        ".DBBLLBBBBLLBBD.",
        "..DBBBBBBBBBBD..",
        "...DDBBBBBBDD...",
        "....DBBBBBBD....",
        "...DBBDBBDBBD...",
        "...DDD.DD.DDD...",
    ),
)

fun heroColor(index: Int): Color = Color(Content.COLORS.getOrElse(index) { Content.COLORS[0] })

@Composable
fun Sprite(race: String, color: Int, modifier: Modifier = Modifier, colorOverride: Color? = null) {
    val rows = SPRITES[race] ?: SPRITES.getValue("fox")
    val body = colorOverride ?: heroColor(color)
    Canvas(modifier) {
        val cell = minOf(size.width, size.height) / 16f
        val ox = (size.width - cell * 16) / 2
        val oy = (size.height - cell * 16) / 2
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                val c = when (ch) {
                    'B' -> body
                    'L' -> Color(0xFFFFF1E0)
                    'S' -> Color(0xFFFFD2A6)
                    'D' -> Color(0xFF1A1020)
                    'K' -> Color(0xFF0A0C11)
                    'P' -> Color(0xFFFF9EB5)
                    else -> null
                }
                if (c != null) drawRect(c, Offset(ox + x * cell, oy + y * cell), Size(cell + 0.5f, cell + 0.5f))
            }
        }
    }
}

/**
 * Worn gear drawn over the hero in the same 16x16 grid, coloured by rarity:
 * a hat between the ears, a tunic, an amulet, a shield on the left and a weapon on the right.
 */
@Composable
fun GearOverlay(gear: Map<com.svaga.life.core.Slot, Color>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val cell = minOf(size.width, size.height) / 16f
        val ox = (size.width - cell * 16) / 2
        val oy = (size.height - cell * 16) / 2
        val dark = Color(0xFF1A1420)
        fun px(x: Int, y: Int, w: Int, h: Int, c: Color) =
            drawRect(c, Offset(ox + x * cell, oy + y * cell), Size(w * cell, h * cell))
        gear[com.svaga.life.core.Slot.BODY]?.let { c ->
            px(4, 13, 8, 2, c)
            px(4, 13, 8, 1, c.copy(alpha = 0.7f))
        }
        gear[com.svaga.life.core.Slot.AMULET]?.let { c ->
            px(7, 12, 2, 1, dark)
            px(7, 13, 2, 1, c)
        }
        gear[com.svaga.life.core.Slot.HEAD]?.let { c ->
            px(5, 1, 6, 1, dark)
            px(5, 2, 6, 2, c)
            px(4, 4, 8, 1, dark)
            px(7, 2, 2, 1, Color.White.copy(alpha = 0.5f))
        }
        gear[com.svaga.life.core.Slot.SHIELD]?.let { c ->
            px(-2, 9, 3, 5, dark)
            px(-2, 10, 3, 3, c)
        }
        gear[com.svaga.life.core.Slot.WEAPON]?.let { c ->
            px(16, 5, 1, 7, c)
            px(16, 5, 1, 1, Color.White)
            px(15, 12, 3, 1, dark)
            px(16, 13, 1, 2, dark)
        }
    }
}
