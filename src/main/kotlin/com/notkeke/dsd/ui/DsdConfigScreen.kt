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
import dev.isxander.yacl3.api.ButtonOption
import dev.isxander.yacl3.api.ConfigCategory
import dev.isxander.yacl3.api.LabelOption
import dev.isxander.yacl3.api.Option
import dev.isxander.yacl3.api.OptionDescription
import dev.isxander.yacl3.api.YetAnotherConfigLib
import dev.isxander.yacl3.api.controller.ControllerBuilder
import dev.isxander.yacl3.api.controller.EnumDropdownControllerBuilder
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

    private fun buildCategory(spec: CategorySpec, config: DsdConfig, configParent: Screen?): ConfigCategory {
        val category = ConfigCategory.createBuilder().name(Component.translatable(spec.titleKey))

        spec.options.forEach { optionSpec ->
            category.option(buildOption(optionSpec, config, configParent))
            when (optionSpec.id) {
                "leap.template" ->
                    category.option(LabelOption.create(Component.translatable("dsd.hint.leap_template")))
            }
        }

        when (spec.id) {
            "general" -> category.option(versionLabel())
            "api" -> category.option(keyStatusLabel())
        }

        return category.build()
    }

    private fun buildOption(spec: OptionSpec, config: DsdConfig, configParent: Screen?): Option<*> = when (spec) {
        is BooleanOptionSpec -> booleanOption(spec)
        is IntSliderOptionSpec -> intSliderOption(spec)
        is FloatSliderOptionSpec -> floatSliderOption(spec)
        is TextOptionSpec -> if (spec.masked) maskedTextLabel(spec) else textOption(spec)
        is EnumOptionSpec -> enumOption(spec)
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

    private fun enumOption(spec: EnumOptionSpec): Option<Enum<*>> =
        Option.createBuilder<Enum<*>>()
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
            .controller { option -> enumDropdown(option) }
            .build()

    /**
     * A real dropdown (not a click-to-cycle control) for every enum setting.
     *
     * [dev.isxander.yacl3.gui.controllers.dropdown.EnumDropdownController] reads the constants from
     * the *current value's* declaring class at runtime, so the erased static type used here is safe:
     * the binding still stores the real enum instance.
     */
    @Suppress("UNCHECKED_CAST")
    private fun enumDropdown(option: Option<Enum<*>>): ControllerBuilder<Enum<*>> {
        val typedOption = option as Option<ErasedEnum>
        val builder = EnumDropdownControllerBuilder.create(typedOption)
            .formatValue { value -> Component.translatable("dsd.enum." + value.name.lowercase()) }
        return builder as ControllerBuilder<Enum<*>>
    }

    /** Only used to satisfy the builder's generic bound; no value of this type is ever created. */
    private enum class ErasedEnum { UNUSED }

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
        "action.general.sampleStats" -> Component.translatable("dsd.button.show")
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

            "action.general.sampleStats" ->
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
