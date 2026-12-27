package com.notkeke.dsd.ui

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.DsdMod
import com.notkeke.dsd.core.config.DsdConfig
import com.notkeke.dsd.core.util.Mask
import com.notkeke.dsd.stats.StatsFeature
import com.notkeke.dsd.ui.screens.ApiKeyScreen
import com.notkeke.dsd.ui.screens.AutofillScreen
import com.notkeke.dsd.ui.screens.BlockListScreen
import com.notkeke.dsd.ui.screens.SearchScreen
import com.notkeke.dsd.ui.screens.ChoiceScreen
import com.notkeke.dsd.ui.screens.LeapPreviewScreen
import dev.isxander.yacl3.api.ButtonOption
import dev.isxander.yacl3.api.ConfigCategory
import dev.isxander.yacl3.api.LabelOption
import dev.isxander.yacl3.api.Option
import dev.isxander.yacl3.api.OptionAddable
import dev.isxander.yacl3.api.OptionDescription
import dev.isxander.yacl3.api.OptionGroup
import dev.isxander.yacl3.api.YetAnotherConfigLib
import dev.isxander.yacl3.api.controller.ControllerBuilder
import dev.isxander.yacl3.api.controller.FloatSliderControllerBuilder
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder
import dev.isxander.yacl3.api.controller.StringControllerBuilder
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder
import dev.isxander.yacl3.api.utils.OptionUtils
import dev.isxander.yacl3.gui.YACLScreen
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import java.util.function.Consumer
import java.util.function.Supplier

/**
 * Builds the YACL screen from the pure [SettingsModel].
 *
 * This is the only file in the mod that references YACL types, which is what lets the rest of the
 * client (and [DsdRootScreen]) load and work when YACL is not installed. YACL requires the options to
 * be rebuilt on every screen creation, so nothing here is cached between screens.
 */
object DsdConfigScreen {

    fun create(parent: Screen?, config: DsdConfig): Screen {
        val builder = YetAnotherConfigLib.createBuilder()
            .title(Component.translatable("dsd.title"))
            .save {
                DsdMod.configStore.markDirty()
                DsdMod.configStore.flushIfDirty()
            }

        SettingsModel.categories(config).forEach { category ->
            builder.category(buildCategory(category, config, parent))
        }

        return builder.build().generateScreen(parent)
    }

    /** Category tab the given config screen is showing, or `-1` when it cannot be read. */
    fun currentCategoryIndex(screen: Screen): Int = runCatching {
        val yacl = screen as? YACLScreen ?: return -1
        yacl.tabNavigationBar.tabs.indexOf(yacl.tabManager.currentTab)
    }.getOrDefault(-1)

    /**
     * Reopens [screen] on [categoryIndex].
     *
     * Rebuilding the YACL screen always lands on the first tab, which would send a user who just changed
     * a Leap setting back to General. The screen must already be initialised (i.e. after `setScreen`).
     */
    fun selectCategory(screen: Screen, categoryIndex: Int) {
        if (categoryIndex < 0) return
        runCatching {
            val yacl = screen as? YACLScreen ?: return
            val tab = yacl.tabNavigationBar.tabs.getOrNull(categoryIndex) ?: return
            yacl.tabManager.setCurrentTab(tab, false)
        }.onFailure { error -> Dsd.logger.warn("[DSD] could not restore settings tab", error) }
    }

    private fun buildCategory(spec: CategorySpec, config: DsdConfig, configParent: Screen?): ConfigCategory {
        val category = ConfigCategory.createBuilder().name(Component.translatable(spec.titleKey))

        spec.options.forEach { optionSpec -> addOption(category, optionSpec, config, configParent) }
        spec.groups.forEach { groupSpec ->
            val group = OptionGroup.createBuilder()
                .name(Component.translatable(groupSpec.titleKey))
                .collapsed(groupSpec.collapsed)
            groupSpec.descriptionKey?.let { key ->
                group.description(OptionDescription.of(Component.translatable(key)))
            }
            groupSpec.options.forEach { optionSpec -> addOption(group, optionSpec, config, configParent) }
            category.group(group.build())
        }

        when (spec.id) {
            "general" -> category.option(versionLabel())
            "api" -> category.option(keyStatusLabel())
        }

        return category.build()
    }

    /** Adds one option (plus any inline hint) to the root category or a collapsible group. */
    private fun addOption(
        target: OptionAddable,
        optionSpec: OptionSpec,
        config: DsdConfig,
        configParent: Screen?,
    ) {
        target.option(buildOption(optionSpec, config, configParent))
        if (optionSpec.id == "leap.template") {
            target.option(LabelOption.create(Component.translatable("dsd.hint.leap_template")))
        }
    }

    private fun buildOption(spec: OptionSpec, config: DsdConfig, configParent: Screen?): Option<*> = when (spec) {
        is BooleanOptionSpec -> booleanOption(spec)
        is IntSliderOptionSpec -> intSliderOption(spec)
        is FloatSliderOptionSpec -> floatSliderOption(spec)
        is TextOptionSpec -> if (spec.masked) maskedTextLabel(spec) else textOption(spec)
        is EnumOptionSpec -> enumChoiceOption(spec, configParent)
        is ActionOptionSpec -> actionOption(spec, config, configParent)
    }

    private fun describe(spec: OptionSpec, builder: (OptionDescription) -> Unit): Unit {
        spec.descriptionKey?.let { builder(OptionDescription.of(Component.translatable(it))) }
    }

    private fun booleanOption(spec: BooleanOptionSpec): Option<Boolean> =
        Option.createBuilder<Boolean>()
            .name(Component.translatable(spec.labelKey))
            .available(spec.available())
            .also { builder -> describe(spec) { builder.description(it) } }
            .binding(
                spec.getter(),
                Supplier { spec.getter() },
                Consumer { value ->
                    spec.setter(value)
                    DsdMod.configStore.markDirty()
                },
            )
            .controller { option -> TickBoxControllerBuilder.create(option) }
            .build()

    private fun intSliderOption(spec: IntSliderOptionSpec): Option<Int> =
        Option.createBuilder<Int>()
            .name(Component.translatable(spec.labelKey))
            .available(spec.available())
            .also { builder -> describe(spec) { builder.description(it) } }
            .binding(
                spec.getter(),
                Supplier { spec.getter() },
                Consumer { value ->
                    spec.setter(value)
                    DsdMod.configStore.markDirty()
                },
            )
            .controller { option ->
                IntegerSliderControllerBuilder.create(option)
                    .range(spec.min, spec.max)
                    .step(spec.step)
            }
            .build()

    private fun floatSliderOption(spec: FloatSliderOptionSpec): Option<Float> =
        Option.createBuilder<Float>()
            .name(Component.translatable(spec.labelKey))
            .available(spec.available())
            .also { builder -> describe(spec) { builder.description(it) } }
            .binding(
                spec.getter(),
                Supplier { spec.getter() },
                Consumer { value ->
                    spec.setter(value)
                    DsdMod.configStore.markDirty()
                },
            )
            .controller { option ->
                FloatSliderControllerBuilder.create(option)
                    .range(spec.min, spec.max)
                    .step(spec.step)
            }
            .build()

    private fun textOption(spec: TextOptionSpec): Option<String> =
        Option.createBuilder<String>()
            .name(Component.translatable(spec.labelKey))
            .available(spec.available())
            .also { builder -> describe(spec) { builder.description(it) } }
            .binding(
                spec.getter(),
                Supplier { spec.getter() },
                Consumer { value ->
                    if (spec.id == "ui.openKey") {
                        val previous = DsdMod.configStore.config.ui.openKey
                        spec.setter(value)
                        if (!OpenKeyBinding.apply(DsdMod.configStore.config.ui.openKey)) {
                            DsdMod.configStore.config.ui.openKey = previous
                        }
                    } else {
                        spec.setter(value)
                    }
                    DsdMod.configStore.markDirty()
                },
            )
            .controller { option -> StringControllerBuilder.create(option) }
            .build()

    /** The API key is never editable in place: the label only ever shows [Mask.apiKey] output. */
    private fun maskedTextLabel(spec: TextOptionSpec): Option<*> =
        LabelOption.create(
            Component.translatable(spec.labelKey)
                .append(Component.literal(": " + spec.getter())),
        )

    /**
     * A button showing the value in effect; pressing it opens [ChoiceScreen].
     *
     * YACL's dropdown popup renders broken on 26.2 (transparent window drawn over the neighbouring
     * rows), so enums are no longer dropdown controllers. This also keeps the value list in one place:
     * `ChoiceScreen` renders [EnumOptionSpec.values] and writes the pick through the same setter.
     */
    private fun enumChoiceOption(spec: EnumOptionSpec, configParent: Screen?): Option<*> =
        ButtonOption.createBuilder()
            .name(Component.translatable(spec.labelKey))
            .text(Component.translatable(SettingsModel.enumLabelKey(spec.getter())))
            .available(spec.available())
            .also { builder -> describe(spec) { builder.description(it) } }
            .action { screen, _ ->
                applyPending(screen)
                val category = currentCategoryIndex(screen)
                Dsd.mc.gui.setScreen(ChoiceScreen(screen, spec, configParent, category))
            }
            .build()

    private fun actionOption(spec: ActionOptionSpec, config: DsdConfig, configParent: Screen?): Option<*> =
        ButtonOption.createBuilder()
            .name(Component.translatable(spec.labelKey))
            .text(buttonText(spec.id, config))
            .available(spec.available())
            .also { builder -> describe(spec) { builder.description(it) } }
            .action { screen, _ -> runAction(spec.id, screen, config, configParent) }
            .build()

    private fun buttonText(id: String, config: DsdConfig): Component = when (id) {
        "action.api.changeKey" -> Component.translatable("dsd.button.change")
        "action.api.clearKey" -> Component.translatable("dsd.button.clear")
        "action.api.testKey" -> Component.translatable("dsd.button.test")
        "action.stats.search" -> Component.translatable("dsd.button.search")
        // Click-to-bind control: the button itself displays the binding, so pressing it starts capture.
        "ui.openKey" -> Component.literal(prettyKey(config.ui.openKey))
        "action.stats.sampleStats" -> Component.translatable("dsd.button.show")
        else -> Component.translatable("dsd.button.open")
    }

    private fun prettyKey(raw: String): String =
        raw.removePrefix("key.keyboard.").removePrefix("key.mouse.").uppercase()

    private fun runAction(id: String, screen: YACLScreen, config: DsdConfig, configParent: Screen?) {
        // Persist whatever the user already changed before navigating away (YACL keeps values
        // pending until Save, so leaving the screen would otherwise silently drop them).
        applyPending(screen)

        when (id) {
            "ui.openKey" ->
                Dsd.mc.gui.setScreen(KeybindCaptureScreen(configParent, config.ui.openKey))

            "action.stats.sampleStats" ->
                StatsFeature.debugRenderSample()

            "action.api.changeKey" ->
                Dsd.mc.gui.setScreen(ApiKeyScreen(screen, configParent, config))

            "action.api.clearKey" -> {
                DsdMod.configStore.update { it.api.key = "" }
                DsdMod.configStore.flushIfDirty()
                Dsd.mc.gui.setScreen(create(configParent, config))
            }

            "action.api.testKey" -> DsdRootScreen.keyTester?.invoke(config.api.key)

            "action.stats.search" ->
                Dsd.mc.gui.setScreen(SearchScreen(screen))

            "block.entries" ->
                Dsd.mc.gui.setScreen(BlockListScreen(screen))

            "autofill.rules" ->
                Dsd.mc.gui.setScreen(AutofillScreen(screen))

            "action.leap.preview" ->
                Dsd.mc.gui.setScreen(LeapPreviewScreen(screen))
        }
    }

    private fun applyPending(screen: YACLScreen) {
        OptionUtils.forEachOptions(screen.config) { option -> option.applyValue() }
        DsdMod.configStore.flushIfDirty()
    }

    private fun versionLabel(): LabelOption =
        LabelOption.create(Component.translatable("dsd.option.general.version", modVersion()))

    private fun keyStatusLabel(): LabelOption =
        LabelOption.create(
            if (DsdRootScreen.keyTester == null) {
                Component.translatable("dsd.status.not_connected")
            } else {
                Component.translatable("dsd.status.test_ready")
            },
        )

    private fun modVersion(): String =
        runCatching {
            FabricLoader.getInstance().getModContainer(Dsd.ID)
                .map { container -> container.metadata.version.friendlyString }
                .orElse("?")
        }.getOrDefault("?")
}
