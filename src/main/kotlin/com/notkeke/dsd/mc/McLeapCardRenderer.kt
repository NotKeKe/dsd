package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.config.LeapConfig
import com.notkeke.dsd.leap.DungeonPlayer
import com.notkeke.dsd.leap.LeapLayout
import com.notkeke.dsd.leap.cardTitleIsWhite
import com.notkeke.dsd.leap.classRgb
import com.notkeke.dsd.leap.panelAlpha
import com.notkeke.dsd.leap.panelRgb
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.PlayerFaceExtractor
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Draws the four leap cards.
 *
 * Extracted from `McLeapOverlay` so the settings preview renders exactly what the dungeon overlay
 * renders: one code path, no second copy that can drift. The caller owns the state (which players,
 * hover progress, scale) — this object only turns it into draw calls.
 */
object McLeapCardRenderer {

    private const val FACE_RATIO = 0.76f
    private const val FACE_INSET = 9f
    private const val TEXT_INSET = 15f
    private const val WHITE = 0xFFFFFF
    private const val MINECRAFT_RED = 0xFF5555
    private const val PLACEHOLDER_RGB = 0x2A2A2A

    /** Text is always drawn with its drop shadow so it stays readable without a panel. */
    private const val TEXT_WITH_SHADOW = true

    /**
     * Draws every non-empty card.
     *
     * The outer `leap.scale` is applied once around the screen centre. Each card then draws at its
     * resting rectangle and is scaled as a whole around its inner corner by
     * [LeapLayout.hoverTransform], so panel, head and text grow together (Odin parity) instead of only
     * the panel getting bigger.
     *
     * @param players the four quadrant slots, in quadrant order.
     * @param hover hover progress per quadrant, `0` resting … `1` fully grown.
     */
    fun drawAll(
        graphics: GuiGraphicsExtractor,
        players: List<DungeonPlayer>,
        hover: (Int) -> Float,
        settings: LeapConfig,
        hostWidth: Int,
        hostHeight: Int,
        scale: Float,
    ) {
        val centerX = hostWidth / 2f
        val centerY = hostHeight / 2f
        val pose = graphics.pose()
        pose.pushMatrix()
        try {
            pose.translate(centerX, centerY)
            pose.scale(scale, scale)
            pose.translate(-centerX, -centerY)
            for (quadrant in 0 until LeapLayout.QUADRANTS) {
                val player = players.getOrNull(quadrant) ?: continue
                if (player.isEmpty) continue

                val grow = hover(quadrant) * LeapLayout.GROW
                val transform = LeapLayout.hoverTransform(quadrant, hostWidth, hostHeight, grow)
                pose.pushMatrix()
                try {
                    pose.translate(transform.anchorX, transform.anchorY)
                    pose.scale(transform.scaleX, transform.scaleY)
                    pose.translate(-transform.anchorX, -transform.anchorY)
                    drawCard(graphics, player, quadrant, hostWidth, hostHeight, settings)
                } finally {
                    pose.popMatrix()
                }
            }
        } finally {
            pose.popMatrix()
        }
    }

    private fun drawCard(
        graphics: GuiGraphicsExtractor,
        player: DungeonPlayer,
        quadrant: Int,
        hostWidth: Int,
        hostHeight: Int,
        settings: LeapConfig,
    ) {
        val rect = LeapLayout.logicalRect(quadrant, hostWidth, hostHeight)
        val panelColor = panelRgb(settings.cardBackground, player.clazz)
        if (panelColor != null) {
            roundedRect(
                graphics,
                rect.x,
                rect.y,
                rect.width,
                rect.height,
                LeapLayout.CORNER_RADIUS,
                withAlpha(panelColor, panelAlpha(settings.cardBackground)),
            )
        }

        val face = (LeapLayout.CARD_HEIGHT * FACE_RATIO).toInt()
        val faceX = (rect.x + FACE_INSET).toInt()
        val faceY = (rect.y + FACE_INSET).toInt()
        // A placeholder keeps the layout readable when the head texture is not available yet (e.g. the
        // settings preview, or a teammate whose skin has not loaded).
        graphics.fill(faceX, faceY, faceX + face, faceY + face, withAlpha(PLACEHOLDER_RGB, 0xFF))
        runCatching {
            McTabList.skinOf(player.name)?.let { skin ->
                PlayerFaceExtractor.extractRenderState(graphics, skin, faceX, faceY, face)
            }
        }

        val font = Dsd.mc.font
        val textX = (rect.x + TEXT_INSET + face).toInt()
        val title = if (settings.onlyClass) player.clazz.name else player.name
        val titleColor = if (settings.cardTitleIsWhite) opaque(WHITE) else opaque(classRgb(player.clazz))
        graphics.text(font, title, textX, (rect.y + rect.height / 2.5f).toInt(), titleColor, TEXT_WITH_SHADOW)

        if (!settings.onlyClass || player.isDead) {
            val subtitle = if (player.isDead) "DEAD" else player.clazz.name.lowercase()
            val subtitleColor = if (player.isDead) opaque(MINECRAFT_RED) else opaque(WHITE)
            graphics.text(font, subtitle, textX, (rect.y + rect.height / 1.7f).toInt(), subtitleColor, TEXT_WITH_SHADOW)
        }
    }

    /**
     * Filled rectangle with anti-aliased rounded corners.
     *
     * Anti-aliasing is a coverage approximation and deliberately uses no custom shader: Odin paints its
     * rounded cards through a shader, which we do not port. Each row of the top/bottom band computes
     * the exact horizontal inset of the shape and paints the single boundary column on each side with
     * the covered fraction as its alpha, so the silhouette is smooth instead of stair-stepped.
     *
     * Supersampled by the current GUI scale so one fill unit is one device pixel, which keeps the
     * corners smooth at every GUI scale. The scale is capped at 8 on purpose: a 4K auto GUI scale can
     * reach 6-9, and the cap keeps the card fills bounded (4 cards x at most 6 fills per row x
     * rows = r * ss, i.e. roughly 2k fills per frame at GUI scale 9 -> 8) while one fill unit is still
     * exactly one device pixel for every GUI scale up to 8.
     */
    private fun roundedRect(
        graphics: GuiGraphicsExtractor,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        color: Int,
    ) {
        // Deliberate cap: GUI scale 9 is clamped to 8 so the per-frame fill count stays acceptable.
        val ss = Dsd.mc.window.guiScale.coerceIn(1, 8).toFloat()
        if (ss <= 1f) {
            fillRoundedRect(graphics, x, y, width, height, radius, color, 1f)
            return
        }

        val pose = graphics.pose()
        try {
            pose.pushMatrix()
            pose.scale(1f / ss, 1f / ss)
            fillRoundedRect(graphics, x, y, width, height, radius, color, ss)
        } finally {
            pose.popMatrix()
        }
    }

    /**
     * Draws the rounded rectangle with every coordinate multiplied by [ss] (the GUI scale), so each
     * fill lands on whole device pixels. Called directly for `ss == 1`, otherwise inside a `1 / ss`
     * pose scale.
     */
    private fun fillRoundedRect(
        graphics: GuiGraphicsExtractor,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        color: Int,
        ss: Float,
    ) {
        val r = (radius * ss).coerceAtMost(minOf(width, height) * ss / 2f)
        val left = (x * ss).toInt()
        val top = (y * ss).toInt()
        val right = ((x + width) * ss).toInt()
        val bottom = ((y + height) * ss).toInt()

        if (r <= 0.5f) {
            graphics.fill(left, top, right, bottom, color)
            return
        }

        val rows = r.toInt().coerceAtLeast(1)
        val baseAlpha = (color ushr 24) and 0xFF
        if (baseAlpha <= 0) return
        val rgb = color and 0xFFFFFF

        for (row in 0 until rows) {
            val dy = r - row - 0.5f
            val inset = r - sqrt((r * r - dy * dy).coerceAtLeast(0f))
            val whole = floor(inset).toInt()
            val frac = inset - whole
            val leftEdge = left + whole
            val rightEdge = right - whole

            if (frac > 0f) {
                // Interior columns are fully covered; the boundary column on each side is partial.
                graphics.fill(leftEdge + 1, top + row, rightEdge - 1, top + row + 1, color)
                graphics.fill(leftEdge + 1, bottom - row - 1, rightEdge - 1, bottom - row, color)

                val edgeAlpha = ((1f - frac) * baseAlpha).roundToInt().coerceIn(0, baseAlpha)
                if (edgeAlpha > 0) {
                    val edgeColor = withAlpha(rgb, edgeAlpha)
                    graphics.fill(leftEdge, top + row, leftEdge + 1, top + row + 1, edgeColor)
                    graphics.fill(rightEdge - 1, top + row, rightEdge, top + row + 1, edgeColor)
                    graphics.fill(leftEdge, bottom - row - 1, leftEdge + 1, bottom - row, edgeColor)
                    graphics.fill(rightEdge - 1, bottom - row - 1, rightEdge, bottom - row, edgeColor)
                }
            } else {
                graphics.fill(leftEdge, top + row, rightEdge, top + row + 1, color)
                graphics.fill(leftEdge, bottom - row - 1, rightEdge, bottom - row, color)
            }
        }
        graphics.fill(left, top + rows, right, bottom - rows, color)
    }

    private fun withAlpha(rgb: Int, alpha: Int): Int = (((alpha and 0xFF) shl 24) or (rgb and 0xFFFFFF))

    private fun opaque(rgb: Int): Int = withAlpha(rgb, 0xFF)
}
