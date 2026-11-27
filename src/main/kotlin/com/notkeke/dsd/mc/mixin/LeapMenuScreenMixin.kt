package com.notkeke.dsd.mc.mixin

import com.notkeke.dsd.mc.McLeapOverlay
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/**
 * The one approved client mixin (`AGENTS.md` §1, `docs/spec/leap.md` §3): the custom leap menu
 * **replaces** the vanilla Spirit Leap / Teleport to Player screen instead of drawing on top of it.
 *
 * Injecting at the head of [Screen.extractRenderStateWithTooltipAndSubtitles] and cancelling means the
 * container, its title, item tooltips and the vanilla dim/blur background are never drawn — the
 * background is the live world, exactly like Odin.
 *
 * This class is glue only: it decides nothing and draws nothing. [McLeapOverlay.drawReplacement] owns
 * the gate and the rendering and never lets an exception escape, so a failure simply leaves the
 * vanilla screen visible.
 */
@Mixin(Screen::class)
abstract class LeapMenuScreenMixin {

    // After mixin application this class *is* a Screen, so the cast is real at runtime; the compiler
    // only sees the un-merged declaration.
    @Suppress("CAST_NEVER_SUCCEEDS")
    @Inject(
        method = ["extractRenderStateWithTooltipAndSubtitles"],
        at = [At("HEAD")],
        cancellable = true,
    )
    private fun dsdReplaceLeapMenu(
        graphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
        ci: CallbackInfo,
    ) {
        if (McLeapOverlay.drawReplacement(this as Screen, graphics, mouseX, mouseY, partialTick)) {
            ci.cancel()
        }
    }
}
