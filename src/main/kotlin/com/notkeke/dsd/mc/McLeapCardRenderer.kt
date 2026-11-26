package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.config.LeapConfig
import com.notkeke.dsd.leap.DungeonPlayer
import com.notkeke.dsd.leap.LeapLayout
import com.notkeke.dsd.leap.cardTitleIsWhite
import com.notkeke.dsd.leap.classRgb
import com.notkeke.dsd.leap.panelRgb
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.PlayerFaceExtractor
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
    private const val BACKGROUND_ALPHA = 0xBF
    private const val WHITE = 0xFFFFFF
    private const val MINECRAFT_RED = 0xFF5555
    private const val PLACEHOLDER_RGB = 0x2A2A2A

    /** Text is always drawn with its drop shadow so it stays readable without a panel. */
    private const val TEXT_WITH_SHADOW = true

    /**
     * Draws every non-empty card, scaled around the screen centre.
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
                drawCard(graphics, player, quadrant, hostWidth, hostHeight, settings, hover(quadrant))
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
        hover: Float,
    ) {
        val rect = LeapLayout.logicalRect(quadrant, hostWidth, hostHeight, grow = hover * LeapLayout.GROW)
        val panelColor = panelRgb(settings.cardBackground, player.clazz)
        if (panelColor != null) {
            roundedRect(
                graphics,
                rect.x,
                rect.y,
                rect.width,
                rect.height,
                LeapLayout.CORNER_RADIUS,
                withAlpha(panelColor, BACKGROUND_ALPHA),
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

    /** Filled rectangle with approximated rounded corners (Fabric path: no custom shader). */
    private fun roundedRect(
        graphics: GuiGraphicsExtractor,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        color: Int,
    ) {
        val r = radius.coerceAtMost(minOf(width, height) / 2f)
        val left = x.toInt()
        val top = y.toInt()
        val right = (x + width).toInt()
        val bottom = (y + height).toInt()
        val rows = r.toInt()

        for (row in 0 until rows) {
            val dy = r - row - 0.5f
            val inset = (r - sqrt((r * r - dy * dy).coerceAtLeast(0f))).toInt()
            graphics.fill(left + inset, top + row, right - inset, top + row + 1, color)
            graphics.fill(left + inset, bottom - row - 1, right - inset, bottom - row, color)
        }
        graphics.fill(left, top + rows, right, bottom - rows, color)
    }

    private fun withAlpha(rgb: Int, alpha: Int): Int = (((alpha and 0xFF) shl 24) or (rgb and 0xFFFFFF))

    private fun opaque(rgb: Int): Int = withAlpha(rgb, 0xFF)
}
