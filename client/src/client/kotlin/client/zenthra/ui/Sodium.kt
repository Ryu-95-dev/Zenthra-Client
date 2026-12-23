package client.zenthra.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import client.zenthra.Zenthra
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.function.Consumer
import kotlin.math.roundToInt
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Sodium's options, and those other mods add to it, read from Sodium itself: it keeps the values, limits and texts.
 * After PolyPlus' SodiumBridge, GPL-3.0, © Polyfrost.
 */
internal class Sodium private constructor() {
	/** One page of Sodium. {@code external}: another mod's own screen. */
	class Page(val name: String, val page: Any, val external: Consumer<Screen>?)

	class Group(val name: String?, val rows: List<Row>)

	/** {@code open}: a button to another screen, instead of a value. */
	class Row(val name: String, val hint: String?, val enabled: Boolean, val reset: (() -> Unit)?, val open: ((Screen) -> Unit)?, val control: @Composable RowScope.(() -> Unit) -> Unit)

	private val config: Field = sodium("client.config.ConfigManager").getField("CONFIG")
	private val configClass = sodium("client.config.structure.Config")
	private val getModOptions = configClass.getMethod("getModOptions")
	private val applyAllOptions = configClass.getMethod("applyAllOptions")
	private val resetAllOptions = configClass.getMethod("resetAllOptionsFromBindings")
	private val anyOptionChanged = configClass.getMethod("anyOptionChanged")
	private val invalidateRebuild = configClass.getMethod("invalidateGlobalRebuildDependents")

	private val modOptionsClass = sodium("client.config.structure.ModOptions")
	private val modName = modOptionsClass.getMethod("name")
	private val modPages = modOptionsClass.getMethod("pages")

	private val pageClass = sodium("client.config.structure.Page")
	private val pageName = pageClass.getMethod("name")
	private val pageGroups = pageClass.getMethod("groups")
	private val optionPageClass = sodium("client.config.structure.OptionPage")
	private val externalPageClass = sodium("client.config.structure.ExternalPage")
	private val externalPageConsumer = externalPageClass.getMethod("currentScreenConsumer")

	private val groupClass = sodium("client.config.structure.OptionGroup")
	private val groupName = groupClass.getMethod("name")
	private val groupOptions = groupClass.getMethod("options")

	private val optionClass = sodium("client.config.structure.Option")
	private val optionName = optionClass.getMethod("getName")
	private val optionEnabled = optionClass.getMethod("isEnabled")
	private val optionTooltip = optionClass.getMethod("getTooltip")
	private val optionFlags = optionClass.getMethod("getFlags")

	private val statefulClass = sodium("client.config.structure.StatefulOption")
	private val validatedValue = statefulClass.getMethod("getValidatedValue")
	private val appliedValue = statefulClass.getMethod("getAppliedValue")
	private val modifyValue = statefulClass.getMethod("modifyValue", Any::class.java)
	private val defaultValue: Method? = runCatching { statefulClass.getMethod("getDefaultValue") }.getOrNull()
	private val dependentGet: Method? = runCatching { sodium("client.config.value.DependentValue").getMethod("get", configClass) }.getOrNull()

	private val booleanClass = sodium("client.config.structure.BooleanOption")
	private val integerClass = sodium("client.config.structure.IntegerOption")
	private val integerValidator = integerClass.getMethod("getSteppedValidator")
	private val integerFormat = integerClass.getMethod("formatValue", Int::class.javaPrimitiveType)
	private val validatorClass = sodium("api.config.option.SteppedValidator")
	private val validatorMin = validatorClass.getMethod("min")
	private val validatorMax = validatorClass.getMethod("max")
	private val validatorStep = validatorClass.getMethod("step")

	private val enumClass = sodium("client.config.structure.EnumOption")
	private val enumType = enumClass.getMethod("getEnumClass")
	private val enumAllowed = enumClass.getMethod("isValueAllowed", Enum::class.java)
	private val enumName = enumClass.getMethod("getElementName", Enum::class.java)

	private val buttonClass = sodium("client.config.structure.ExternalButtonOption")
	private val buttonConsumer = buttonClass.getMethod("getCurrentScreenConsumer")

	private val createScreen = sodium("client.gui.VideoSettingsScreen").getMethod("createScreen", Screen::class.java, optionPageClass)
	private val sodiumOptions = sodium("client.SodiumClientMod").getMethod("options")
	private val optionsReadOnly = sodium("client.gui.SodiumOptions").getMethod("isReadOnly")

	private fun call(method: Method, target: Any?, vararg args: Any?): Any? = method.invoke(target, *args)

	private fun list(method: Method, target: Any?): List<Any> = (call(method, target) as List<*>).filterNotNull()

	private fun text(component: Any?): String = (component as? Component)?.string.orEmpty()

	fun pages(): List<Page> {
		val config = config.get(null) ?: return emptyList()
		if (call(optionsReadOnly, call(sodiumOptions, null)) == true) return emptyList()
		return list(getModOptions, config).flatMap { mod ->
			list(modPages, mod).mapNotNull { page ->
				@Suppress("UNCHECKED_CAST")
				val external = if (externalPageClass.isInstance(page)) call(externalPageConsumer, page) as? Consumer<Screen> else null
				if (external == null && !optionPageClass.isInstance(page)) null
				else Page(text(call(pageName, page)).ifBlank { call(modName, mod) as? String ?: "?" }, page, external)
			}
		}
	}

	fun groups(page: Page): List<Group> = list(pageGroups, page.page).map { group ->
		Group(text(call(groupName, group)).ifBlank { null }, list(groupOptions, group).map { row(it, page) })
	}

	fun dirty(): Boolean = config.get(null)?.let { call(anyOptionChanged, it) as Boolean } ?: false

	/** The options may have changed elsewhere since the last visit. */
	fun begin() {
		val config = config.get(null) ?: return
		if (!dirty()) call(resetAllOptions, config)
		call(invalidateRebuild, config)
	}

	fun apply() {
		if (dirty()) call(applyAllOptions, config.get(null))
	}

	fun undo() {
		config.get(null)?.let { call(resetAllOptions, it) }
	}

	private fun row(option: Any, page: Page): Row {
		val name = text(call(optionName, option))
		val tip = runCatching { text(call(optionTooltip, option)) }.getOrDefault("")
		val restart = (call(optionFlags, option) as? Set<*>).orEmpty().any { it.toString() == RESTART }
		val hint = listOfNotNull(tip.takeIf { it.isNotBlank() && (" " in it || "." !in it) }, if (restart) tr("zenthra.settings.restart") else null).joinToString(" ").ifBlank { null }
		val enabled = call(optionEnabled, option) as Boolean
		val control: (@Composable RowScope.(() -> Unit) -> Unit)? = when {
			booleanClass.isInstance(option) -> { again -> SwitchControl(name, call(validatedValue, option) as Boolean) { modify(option, it); again() } }
			integerClass.isInstance(option) -> slider(option, name)
			enumClass.isInstance(option) -> choice(option, name)
			else -> null
		}
		if (control != null) return Row(name, hint, enabled, reset(option), null, control)
		@Suppress("UNCHECKED_CAST")
		val screen = if (buttonClass.isInstance(option)) call(buttonConsumer, option) as? Consumer<Screen> else null
		return Row(name, hint, enabled, null, { host -> if (screen != null) screen.accept(host) else (call(createScreen, null, host, page.page) as? Screen)?.let(::open) }) {}
	}

	private fun reset(option: Any): (() -> Unit)? = runCatching {
		val default = call(dependentGet!!, call(defaultValue!!, option), config.get(null))!!
		if (call(validatedValue, option) == default) null else ({ modify(option, default) })
	}.getOrNull()

	private fun slider(option: Any, name: String): (@Composable RowScope.(() -> Unit) -> Unit)? {
		val validator = call(integerValidator, option) ?: return null
		val min = call(validatorMin, validator) as Int
		val max = call(validatorMax, validator) as Int
		val step = (call(validatorStep, validator) as Int).coerceAtLeast(1)
		if (max <= min) return null
		fun snap(value: Float) = (min + ((value - min) / step).roundToInt() * step).coerceIn(min, max)
		return { again ->
			SliderControl(name, (call(validatedValue, option) as Int).toFloat(), min.toFloat()..max.toFloat(), step.toFloat(), true, { text(call(integerFormat, option, snap(it))) }) {
				modify(option, snap(it))
				again()
			}
		}
	}

	private fun choice(option: Any, name: String): (@Composable RowScope.(() -> Unit) -> Unit)? {
		val all = (call(enumType, option) as? Class<*>)?.enumConstants.orEmpty().filterIsInstance<Enum<*>>().filter { call(enumAllowed, option, it) as Boolean }
		val now = call(validatedValue, option) as Enum<*>
		val values = if (now in all) all else listOf(now) + all
		return { again ->
			ChoiceControl(name, values.map { value -> text(call(enumName, option, value)).ifBlank { value.name } }, values.indexOf(now)) {
				modify(option, values[it])
				again()
			}
		}
	}

	private fun modify(option: Any, value: Any) {
		val applied = call(appliedValue, option)
		call(modifyValue, option, if (applied == value) applied else value)
	}

	companion object {
		private const val RESTART = "sodium:builtin_option_flag.requires_game_restart"
		private var failed = !FabricLoader.getInstance().isModLoaded("sodium")
		private val instance by lazy { Sodium() }

		/** Runs this with Sodium; {@code otherwise} without it, or once its insides are no longer those known here. */
		fun <T> use(otherwise: T, block: (Sodium) -> T): T {
			if (failed) return otherwise
			return try {
				block(instance)
			} catch (e: Throwable) {
				if (e is VirtualMachineError) throw e
				failed = true
				Zenthra.LOG.warn("Réglages de Sodium illisibles : son propre écran sera ouvert", e)
				otherwise
			}
		}

		private fun sodium(name: String): Class<*> = Class.forName("net.caffeinemc.mods.sodium.$name")
	}
}
