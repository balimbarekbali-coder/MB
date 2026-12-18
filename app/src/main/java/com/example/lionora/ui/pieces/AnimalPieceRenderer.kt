package com.example.lionora.ui.pieces

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.PieceType
import com.example.ui.theme.Ivory
import com.example.ui.theme.Obsidian
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueLight
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldDark
import com.example.ui.theme.RoyalGoldLight
import com.example.ui.theme.RoyalRedBright
import com.example.ui.theme.Silver
import com.example.ui.theme.SilverBright
import com.example.ui.theme.SilverDark

private data class ArmyPalette(
    val primary: Color,
    val highlight: Color,
    val shadow: Color,
    val trim: Color,
    val accent: Color,
    val outline: Color,
    val eyeGlow: Color
)

private fun paletteFor(army: ArmyColor): ArmyPalette = when (army) {
    ArmyColor.ROYAL_GOLD -> ArmyPalette(
        primary = RoyalGold,
        highlight = RoyalGoldLight,
        shadow = RoyalGoldDark,
        trim = Obsidian,
        accent = RoyalRedBright,
        outline = Color(0xFF2B1C06),
        eyeGlow = Color(0xFFFFE599)
    )
    ArmyColor.ROYAL_SILVER -> ArmyPalette(
        primary = Silver,
        highlight = SilverBright,
        shadow = SilverDark,
        trim = Ivory,
        accent = RoyalBlue,
        outline = Color(0xFF1A253A),
        eyeGlow = RoyalBlueLight
    )
}

/**
 * Draws original procedural 3D-shaded forest-animal chess pieces.
 * Anchor is at bottom-center (baseCenter), scaled by [unitSize].
 */
fun DrawScope.drawAnimalPiece(
    army: ArmyColor,
    type: PieceType,
    baseCenter: Offset,
    unitSize: Float,
    isSelected: Boolean = false,
    is3DStyle: Boolean = true,
    reducedEffects: Boolean = false
) {
    val pal = paletteFor(army)
    val lift = if (isSelected) unitSize * 0.14f else 0f
    val c = Offset(baseCenter.x, baseCenter.y - lift)

    // Cast shadow on the board
    if (!reducedEffects) {
        drawOval(
            color = Color.Black.copy(alpha = if (isSelected) 0.48f else 0.36f),
            topLeft = Offset(baseCenter.x - unitSize * 0.40f, baseCenter.y - unitSize * 0.13f),
            size = Size(unitSize * 0.80f, unitSize * 0.26f)
        )
    }

    // Selection halo
    if (isSelected) {
        drawOval(
            color = RoyalGoldLight.copy(alpha = 0.55f),
            topLeft = Offset(baseCenter.x - unitSize * 0.46f, baseCenter.y - unitSize * 0.16f),
            size = Size(unitSize * 0.92f, unitSize * 0.32f),
            style = Stroke(width = unitSize * 0.045f)
        )
    }

    // Sculpted 3D Pedestal Base
    val baseW = when (type) {
        PieceType.KING, PieceType.QUEEN -> unitSize * 0.72f
        PieceType.ROOK -> unitSize * 0.70f
        PieceType.BISHOP, PieceType.KNIGHT -> unitSize * 0.64f
        PieceType.PAWN -> unitSize * 0.56f
    }
    val baseH = unitSize * (if (is3DStyle) 0.22f else 0.18f)

    // Pedestal dark rim (3D depth)
    drawOval(
        color = pal.trim,
        topLeft = Offset(c.x - baseW / 2f, c.y - baseH * 0.55f),
        size = Size(baseW, baseH)
    )
    // Pedestal metallic upper bevel
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(pal.highlight, pal.primary, pal.shadow),
            start = Offset(c.x - baseW / 2f, c.y - baseH),
            end = Offset(c.x + baseW / 2f, c.y + baseH * 0.3f)
        ),
        topLeft = Offset(c.x - baseW * 0.46f, c.y - baseH * 0.82f),
        size = Size(baseW * 0.92f, baseH * 0.84f)
    )
    // Accent collar ring
    drawOval(
        color = pal.accent,
        topLeft = Offset(c.x - baseW * 0.36f, c.y - baseH * 0.95f),
        size = Size(baseW * 0.72f, baseH * 0.48f)
    )

    val bodyTopY = c.y - baseH * 0.75f
    val s = unitSize

    // Flowing Royal Cape behind piece (Crimson for Royal Gold, Royal Blue for Royal Silver)
    val capeScale = when (type) {
        PieceType.KING, PieceType.QUEEN -> 1.0f
        PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT -> 0.88f
        PieceType.PAWN -> 0.72f
    }
    val capePath = Path().apply {
        moveTo(c.x - s * 0.16f * capeScale, bodyTopY - s * 0.42f * capeScale)
        quadraticTo(
            c.x - s * 0.34f * capeScale,
            bodyTopY - s * 0.14f * capeScale,
            c.x - s * 0.30f * capeScale,
            c.y - baseH * 0.25f
        )
        lineTo(c.x + s * 0.30f * capeScale, c.y - baseH * 0.25f)
        quadraticTo(
            c.x + s * 0.34f * capeScale,
            bodyTopY - s * 0.14f * capeScale,
            c.x + s * 0.16f * capeScale,
            bodyTopY - s * 0.42f * capeScale
        )
        close()
    }
    drawPath(capePath, color = pal.accent.copy(alpha = 0.92f))
    drawPath(capePath, color = pal.highlight.copy(alpha = 0.75f), style = Stroke(width = s * 0.018f))

    when (type) {
        PieceType.KING -> drawLionKing(c.x, bodyTopY, unitSize, pal)
        PieceType.QUEEN -> drawLionessQueen(c.x, bodyTopY, unitSize, pal)
        PieceType.ROOK -> drawBearRook(c.x, bodyTopY, unitSize, pal)
        PieceType.KNIGHT -> drawWolfKnight(c.x, bodyTopY, unitSize, pal)
        PieceType.BISHOP -> drawOwlBishop(c.x, bodyTopY, unitSize, pal)
        PieceType.PAWN -> drawRabbitPawn(c.x, bodyTopY, unitSize, pal)
    }
}

private fun DrawScope.drawLionKing(cx: Float, baseY: Float, s: Float, pal: ArmyPalette) {
    // Regal robed torso
    val torso = Path().apply {
        moveTo(cx - s * 0.27f, baseY)
        lineTo(cx - s * 0.20f, baseY - s * 0.48f)
        lineTo(cx + s * 0.20f, baseY - s * 0.48f)
        lineTo(cx + s * 0.27f, baseY)
        close()
    }
    drawPath(
        path = torso,
        brush = Brush.horizontalGradient(listOf(pal.shadow, pal.primary, pal.highlight, pal.shadow))
    )
    drawPath(torso, color = pal.outline, style = Stroke(width = s * 0.024f))

    // Royal sash/cape jewel
    val sash = Path().apply {
        moveTo(cx - s * 0.14f, baseY - s * 0.44f)
        lineTo(cx, baseY - s * 0.08f)
        lineTo(cx + s * 0.14f, baseY - s * 0.44f)
        close()
    }
    drawPath(sash, color = pal.accent)

    // Sculpted Lion Mane (spiked radiant halo)
    val maneCenter = Offset(cx, baseY - s * 0.66f)
    val manePath = Path().apply {
        val spikes = 12
        val outerR = s * 0.30f
        val innerR = s * 0.21f
        for (i in 0 until spikes * 2) {
            val angle = (i * Math.PI / spikes) - Math.PI / 2.0
            val r = if (i % 2 == 0) outerR else innerR
            val px = maneCenter.x + (kotlin.math.cos(angle) * r).toFloat()
            val py = maneCenter.y + (kotlin.math.sin(angle) * r).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    drawPath(
        manePath,
        brush = Brush.radialGradient(
            colors = listOf(pal.highlight, pal.shadow, pal.trim),
            center = maneCenter,
            radius = s * 0.32f
        )
    )
    drawPath(manePath, color = pal.outline, style = Stroke(width = s * 0.022f, join = StrokeJoin.Round))

    // Lion Face Shield
    drawCircle(
        brush = Brush.verticalGradient(listOf(pal.highlight, pal.primary)),
        radius = s * 0.16f,
        center = maneCenter
    )
    // Snout & Eyes
    drawCircle(pal.trim, radius = s * 0.025f, center = Offset(cx - s * 0.055f, maneCenter.y - s * 0.02f))
    drawCircle(pal.trim, radius = s * 0.025f, center = Offset(cx + s * 0.055f, maneCenter.y - s * 0.02f))
    drawCircle(pal.eyeGlow, radius = s * 0.013f, center = Offset(cx - s * 0.055f, maneCenter.y - s * 0.025f))
    drawCircle(pal.eyeGlow, radius = s * 0.013f, center = Offset(cx + s * 0.055f, maneCenter.y - s * 0.025f))
    // Nose triangle
    val nose = Path().apply {
        moveTo(cx - s * 0.035f, maneCenter.y + s * 0.03f)
        lineTo(cx + s * 0.035f, maneCenter.y + s * 0.03f)
        lineTo(cx, maneCenter.y + s * 0.075f)
        close()
    }
    drawPath(nose, color = pal.trim)

    // Imperial Crown + Cross finial
    val crownY = maneCenter.y - s * 0.22f
    val crown = Path().apply {
        moveTo(cx - s * 0.16f, crownY + s * 0.08f)
        lineTo(cx - s * 0.19f, crownY - s * 0.08f)
        lineTo(cx - s * 0.08f, crownY - s * 0.01f)
        lineTo(cx, crownY - s * 0.14f)
        lineTo(cx + s * 0.08f, crownY - s * 0.01f)
        lineTo(cx + s * 0.19f, crownY - s * 0.08f)
        lineTo(cx + s * 0.16f, crownY + s * 0.08f)
        close()
    }
    drawPath(crown, brush = Brush.verticalGradient(listOf(pal.highlight, pal.primary)))
    drawPath(crown, color = pal.outline, style = Stroke(width = s * 0.02f, join = StrokeJoin.Round))
    // Cross atop crown
    drawLine(
        color = pal.highlight,
        start = Offset(cx, crownY - s * 0.14f),
        end = Offset(cx, crownY - s * 0.24f),
        strokeWidth = s * 0.035f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = pal.highlight,
        start = Offset(cx - s * 0.045f, crownY - s * 0.20f),
        end = Offset(cx + s * 0.045f, crownY - s * 0.20f),
        strokeWidth = s * 0.03f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawLionessQueen(cx: Float, baseY: Float, s: Float, pal: ArmyPalette) {
    // Graceful slender royal gown
    val gown = Path().apply {
        moveTo(cx - s * 0.25f, baseY)
        quadraticTo(cx - s * 0.12f, baseY - s * 0.30f, cx - s * 0.15f, baseY - s * 0.50f)
        lineTo(cx + s * 0.15f, baseY - s * 0.50f)
        quadraticTo(cx + s * 0.12f, baseY - s * 0.30f, cx + s * 0.25f, baseY)
        close()
    }
    drawPath(gown, brush = Brush.horizontalGradient(listOf(pal.shadow, pal.primary, pal.highlight, pal.shadow)))
    drawPath(gown, color = pal.outline, style = Stroke(width = s * 0.022f))

    // Accent royal collar
    drawOval(
        color = pal.accent,
        topLeft = Offset(cx - s * 0.16f, baseY - s * 0.53f),
        size = Size(s * 0.32f, s * 0.10f)
    )

    // Sleek Lioness Head & Rounded Ears
    val headCenter = Offset(cx, baseY - s * 0.65f)
    drawCircle(pal.shadow, radius = s * 0.075f, center = Offset(cx - s * 0.14f, headCenter.y - s * 0.10f))
    drawCircle(pal.shadow, radius = s * 0.075f, center = Offset(cx + s * 0.14f, headCenter.y - s * 0.10f))
    drawCircle(
        brush = Brush.verticalGradient(listOf(pal.highlight, pal.primary, pal.shadow)),
        radius = s * 0.17f,
        center = headCenter
    )
    drawCircle(pal.outline, radius = s * 0.17f, center = headCenter, style = Stroke(width = s * 0.02f))

    // Eyes & Nose
    drawCircle(pal.trim, radius = s * 0.022f, center = Offset(cx - s * 0.055f, headCenter.y - s * 0.02f))
    drawCircle(pal.trim, radius = s * 0.022f, center = Offset(cx + s * 0.055f, headCenter.y - s * 0.02f))
    drawCircle(pal.eyeGlow, radius = s * 0.011f, center = Offset(cx - s * 0.055f, headCenter.y - s * 0.025f))
    drawCircle(pal.eyeGlow, radius = s * 0.011f, center = Offset(cx + s * 0.055f, headCenter.y - s * 0.025f))

    // Queen Tiara with glowing gemstone
    val tiaraY = headCenter.y - s * 0.16f
    val tiara = Path().apply {
        moveTo(cx - s * 0.15f, tiaraY + s * 0.03f)
        lineTo(cx - s * 0.10f, tiaraY - s * 0.10f)
        lineTo(cx - s * 0.04f, tiaraY - s * 0.03f)
        lineTo(cx, tiaraY - s * 0.16f)
        lineTo(cx + s * 0.04f, tiaraY - s * 0.03f)
        lineTo(cx + s * 0.10f, tiaraY - s * 0.10f)
        lineTo(cx + s * 0.15f, tiaraY + s * 0.03f)
        close()
    }
    drawPath(tiara, brush = Brush.verticalGradient(listOf(pal.highlight, pal.primary)))
    drawPath(tiara, color = pal.outline, style = Stroke(width = s * 0.02f, join = StrokeJoin.Round))
    drawCircle(pal.accent, radius = s * 0.032f, center = Offset(cx, tiaraY - s * 0.07f))
}

private fun DrawScope.drawBearRook(cx: Float, baseY: Float, s: Float, pal: ArmyPalette) {
    // Fortified Rook Tower Body
    val tower = Path().apply {
        moveTo(cx - s * 0.24f, baseY)
        lineTo(cx - s * 0.21f, baseY - s * 0.44f)
        lineTo(cx + s * 0.21f, baseY - s * 0.44f)
        lineTo(cx + s * 0.24f, baseY)
        close()
    }
    drawPath(tower, brush = Brush.horizontalGradient(listOf(pal.shadow, pal.primary, pal.highlight, pal.shadow)))
    drawPath(tower, color = pal.outline, style = Stroke(width = s * 0.024f))

    // Castle Battlement Crenellations on shoulders
    drawRoundRect(
        color = pal.trim,
        topLeft = Offset(cx - s * 0.25f, baseY - s * 0.50f),
        size = Size(s * 0.50f, s * 0.09f),
        cornerRadius = CornerRadius(s * 0.02f)
    )
    // Shield emblem on chest
    val shield = Path().apply {
        moveTo(cx - s * 0.10f, baseY - s * 0.36f)
        lineTo(cx + s * 0.10f, baseY - s * 0.36f)
        lineTo(cx + s * 0.08f, baseY - s * 0.18f)
        lineTo(cx, baseY - s * 0.11f)
        lineTo(cx - s * 0.08f, baseY - s * 0.18f)
        close()
    }
    drawPath(shield, color = pal.accent)

    // Guardian Bear Head with round ears & sturdy snout
    val headCenter = Offset(cx, baseY - s * 0.62f)
    drawCircle(pal.primary, radius = s * 0.07f, center = Offset(cx - s * 0.15f, headCenter.y - s * 0.12f))
    drawCircle(pal.primary, radius = s * 0.07f, center = Offset(cx + s * 0.15f, headCenter.y - s * 0.12f))
    drawCircle(pal.trim, radius = s * 0.035f, center = Offset(cx - s * 0.15f, headCenter.y - s * 0.12f))
    drawCircle(pal.trim, radius = s * 0.035f, center = Offset(cx + s * 0.15f, headCenter.y - s * 0.12f))

    drawCircle(
        brush = Brush.verticalGradient(listOf(pal.highlight, pal.primary, pal.shadow)),
        radius = s * 0.18f,
        center = headCenter
    )
    drawCircle(pal.outline, radius = s * 0.18f, center = headCenter, style = Stroke(width = s * 0.022f))

    // Snout muzzle
    drawOval(
        color = pal.highlight,
        topLeft = Offset(cx - s * 0.085f, headCenter.y - s * 0.01f),
        size = Size(s * 0.17f, s * 0.12f)
    )
    drawOval(
        color = pal.trim,
        topLeft = Offset(cx - s * 0.035f, headCenter.y + s * 0.01f),
        size = Size(s * 0.07f, s * 0.045f)
    )
    drawCircle(pal.trim, radius = s * 0.02f, center = Offset(cx - s * 0.065f, headCenter.y - s * 0.05f))
    drawCircle(pal.trim, radius = s * 0.02f, center = Offset(cx + s * 0.065f, headCenter.y - s * 0.05f))

    // Crown battlements on Bear's helm
    for (i in -1..1) {
        drawRect(
            color = pal.highlight,
            topLeft = Offset(cx + i * s * 0.085f - s * 0.028f, headCenter.y - s * 0.23f),
            size = Size(s * 0.056f, s * 0.07f)
        )
    }
}

private fun DrawScope.drawWolfKnight(cx: Float, baseY: Float, s: Float, pal: ArmyPalette) {
    // Dynamic Wolf Neck & Prowling Chest
    val body = Path().apply {
        moveTo(cx - s * 0.22f, baseY)
        quadraticTo(cx - s * 0.24f, baseY - s * 0.35f, cx - s * 0.06f, baseY - s * 0.62f)
        // Left pointed ear
        lineTo(cx - s * 0.11f, baseY - s * 0.85f)
        lineTo(cx + s * 0.01f, baseY - s * 0.72f)
        // Right pointed ear
        lineTo(cx + s * 0.09f, baseY - s * 0.86f)
        lineTo(cx + s * 0.12f, baseY - s * 0.66f)
        // Wolf Snout pointing right
        lineTo(cx + s * 0.27f, baseY - s * 0.56f)
        lineTo(cx + s * 0.24f, baseY - s * 0.47f)
        lineTo(cx + s * 0.10f, baseY - s * 0.46f)
        // Jaw & Mane tuft
        lineTo(cx + s * 0.16f, baseY - s * 0.32f)
        quadraticTo(cx + s * 0.18f, baseY - s * 0.15f, cx + s * 0.21f, baseY)
        close()
    }
    drawPath(body, brush = Brush.linearGradient(
        colors = listOf(pal.highlight, pal.primary, pal.shadow),
        start = Offset(cx - s * 0.20f, baseY - s * 0.80f),
        end = Offset(cx + s * 0.24f, baseY)
    ))
    drawPath(body, color = pal.outline, style = Stroke(width = s * 0.024f, join = StrokeJoin.Round))

    // Accent armor collar
    val collar = Path().apply {
        moveTo(cx - s * 0.17f, baseY - s * 0.28f)
        lineTo(cx + s * 0.15f, baseY - s * 0.24f)
        lineTo(cx + s * 0.18f, baseY - s * 0.16f)
        lineTo(cx - s * 0.19f, baseY - s * 0.20f)
        close()
    }
    drawPath(collar, color = pal.accent)

    // Fierce Wolf Eye & Nose tip
    drawCircle(pal.trim, radius = s * 0.03f, center = Offset(cx + s * 0.07f, baseY - s * 0.61f))
    drawCircle(pal.eyeGlow, radius = s * 0.017f, center = Offset(cx + s * 0.075f, baseY - s * 0.61f))
    drawCircle(pal.trim, radius = s * 0.028f, center = Offset(cx + s * 0.25f, baseY - s * 0.54f))
}

private fun DrawScope.drawOwlBishop(cx: Float, baseY: Float, s: Float, pal: ArmyPalette) {
    // Cloaked Owl Body with sculpted royal wings
    val body = Path().apply {
        moveTo(cx - s * 0.21f, baseY)
        quadraticTo(cx - s * 0.26f, baseY - s * 0.34f, cx - s * 0.13f, baseY - s * 0.55f)
        lineTo(cx + s * 0.13f, baseY - s * 0.55f)
        quadraticTo(cx + s * 0.26f, baseY - s * 0.34f, cx + s * 0.21f, baseY)
        close()
    }
    drawPath(body, brush = Brush.horizontalGradient(listOf(pal.shadow, pal.primary, pal.highlight, pal.shadow)))
    drawPath(body, color = pal.outline, style = Stroke(width = s * 0.022f))

    // Chest diamond crest
    val crest = Path().apply {
        moveTo(cx, baseY - s * 0.44f)
        lineTo(cx + s * 0.09f, baseY - s * 0.27f)
        lineTo(cx, baseY - s * 0.10f)
        lineTo(cx - s * 0.09f, baseY - s * 0.27f)
        close()
    }
    drawPath(crest, color = pal.accent)

    // Horned Owl Head + Feather Tufts
    val headCenter = Offset(cx, baseY - s * 0.62f)
    val head = Path().apply {
        moveTo(cx - s * 0.16f, headCenter.y + s * 0.04f)
        lineTo(cx - s * 0.21f, headCenter.y - s * 0.19f)
        lineTo(cx - s * 0.07f, headCenter.y - s * 0.11f)
        lineTo(cx, headCenter.y - s * 0.18f) // scholar finial
        lineTo(cx + s * 0.07f, headCenter.y - s * 0.11f)
        lineTo(cx + s * 0.21f, headCenter.y - s * 0.19f)
        lineTo(cx + s * 0.16f, headCenter.y + s * 0.04f)
        quadraticTo(cx, headCenter.y + s * 0.16f, cx - s * 0.16f, headCenter.y + s * 0.04f)
        close()
    }
    drawPath(head, brush = Brush.verticalGradient(listOf(pal.highlight, pal.primary)))
    drawPath(head, color = pal.outline, style = Stroke(width = s * 0.022f, join = StrokeJoin.Round))

    // Wise Owl Eyes
    drawCircle(pal.trim, radius = s * 0.052f, center = Offset(cx - s * 0.068f, headCenter.y - s * 0.02f))
    drawCircle(pal.trim, radius = s * 0.052f, center = Offset(cx + s * 0.068f, headCenter.y - s * 0.02f))
    drawCircle(pal.eyeGlow, radius = s * 0.026f, center = Offset(cx - s * 0.068f, headCenter.y - s * 0.02f))
    drawCircle(pal.eyeGlow, radius = s * 0.026f, center = Offset(cx + s * 0.068f, headCenter.y - s * 0.02f))

    // Beak
    val beak = Path().apply {
        moveTo(cx - s * 0.03f, headCenter.y + s * 0.01f)
        lineTo(cx + s * 0.03f, headCenter.y + s * 0.01f)
        lineTo(cx, headCenter.y + s * 0.08f)
        close()
    }
    drawPath(beak, color = pal.highlight)
}

private fun DrawScope.drawRabbitPawn(cx: Float, baseY: Float, s: Float, pal: ArmyPalette) {
    // Compact Scout Rabbit Body
    val body = Path().apply {
        moveTo(cx - s * 0.17f, baseY)
        quadraticTo(cx - s * 0.18f, baseY - s * 0.25f, cx - s * 0.10f, baseY - s * 0.36f)
        lineTo(cx + s * 0.10f, baseY - s * 0.36f)
        quadraticTo(cx + s * 0.18f, baseY - s * 0.25f, cx + s * 0.17f, baseY)
        close()
    }
    drawPath(body, brush = Brush.horizontalGradient(listOf(pal.shadow, pal.primary, pal.highlight, pal.shadow)))
    drawPath(body, color = pal.outline, style = Stroke(width = s * 0.022f))

    // Tunic medallion
    drawCircle(pal.accent, radius = s * 0.042f, center = Offset(cx, baseY - s * 0.19f))

    // Tall Twin Rabbit Ears
    val headCenter = Offset(cx, baseY - s * 0.45f)
    val leftEar = Path().apply {
        moveTo(cx - s * 0.09f, headCenter.y - s * 0.06f)
        quadraticTo(cx - s * 0.15f, headCenter.y - s * 0.34f, cx - s * 0.06f, headCenter.y - s * 0.34f)
        quadraticTo(cx - s * 0.02f, headCenter.y - s * 0.20f, cx - s * 0.02f, headCenter.y - s * 0.08f)
        close()
    }
    val rightEar = Path().apply {
        moveTo(cx + s * 0.02f, headCenter.y - s * 0.08f)
        quadraticTo(cx + s * 0.02f, headCenter.y - s * 0.20f, cx + s * 0.06f, headCenter.y - s * 0.34f)
        quadraticTo(cx + s * 0.15f, headCenter.y - s * 0.34f, cx + s * 0.09f, headCenter.y - s * 0.06f)
        close()
    }
    drawPath(leftEar, brush = Brush.verticalGradient(listOf(pal.highlight, pal.primary)))
    drawPath(rightEar, brush = Brush.verticalGradient(listOf(pal.highlight, pal.primary)))
    drawPath(leftEar, color = pal.outline, style = Stroke(width = s * 0.018f))
    drawPath(rightEar, color = pal.outline, style = Stroke(width = s * 0.018f))

    // Rabbit Head
    drawOval(
        brush = Brush.verticalGradient(listOf(pal.highlight, pal.primary)),
        topLeft = Offset(cx - s * 0.135f, headCenter.y - s * 0.12f),
        size = Size(s * 0.27f, s * 0.23f)
    )
    drawOval(
        color = pal.outline,
        topLeft = Offset(cx - s * 0.135f, headCenter.y - s * 0.12f),
        size = Size(s * 0.27f, s * 0.23f),
        style = Stroke(width = s * 0.02f)
    )

    // Bright alert eyes & little nose
    drawCircle(pal.trim, radius = s * 0.02f, center = Offset(cx - s * 0.05f, headCenter.y - s * 0.02f))
    drawCircle(pal.trim, radius = s * 0.02f, center = Offset(cx + s * 0.05f, headCenter.y - s * 0.02f))
    drawCircle(pal.eyeGlow, radius = s * 0.01f, center = Offset(cx - s * 0.05f, headCenter.y - s * 0.024f))
    drawCircle(pal.eyeGlow, radius = s * 0.01f, center = Offset(cx + s * 0.05f, headCenter.y - s * 0.024f))
    drawCircle(pal.accent, radius = s * 0.018f, center = Offset(cx, headCenter.y + s * 0.035f))
}
