package client.zenthra.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import client.zenthra.mixin.OptionInstanceAccessor
import net.minecraft.client.OptionInstance
import net.minecraft.locale.Language
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.util.FormattedCharSequence
import kotlin.math.roundToInt

/**
 * One option of the game: its values, limits and texts stay those of the game, only the control changes.
 * After PolyPlus' SettingsOptionRows, GPL-3.0, © Polyfrost.
 */
@Suppress("UNCHECKED_CAST")
internal class GameOption(option: OptionInstance<*>) {
	private val option = option as OptionInstance<Any>
	private val inside = option as Any as OptionInstanceAccessor<Any>
	private val values: Any = this.option.values()
	private val missing = inside.`zenthra$caption`().contents.let { it is TranslatableContents && !Language.getInstance().has(it.key) }
	/** Some options only name themselves together with their value. */
	val name: String = if (missing) full(this.option.get()).substringBefore(':').trim() else option.toString()

	/** What the game says when the mouse stays on it. */
	val hint: String? get() = runCatching {
		inside.`zenthra$tooltip`().apply(option.get())?.toCharSequence(mc)?.joinToString(" ", transform = ::plain)?.trim()?.ifEmpty { null }
	}.getOrNull()

	val changed: Boolean get() = option.get() != inside.`zenthra$initialValue`()

	fun reset() = set(inside.`zenthra$initialValue`())

	private fun set(value: Any) {
//? if <26.1 {
/*		if (values is OptionInstance.CycleableValueSet<*> && !slides()) {
			(values as OptionInstance.CycleableValueSet<Any>).valueSetter().set(option, value)
			return
		}
*///?}
		option.set(value)
	}

	/** Some options are a slider or a list, depending on the computer. */
	private fun slides(): Boolean =
//? if >=26.1 {
		values !is OptionInstance.CycleableValueSet<*>
//?} else {
/*		values !is OptionInstance.CycleableValueSet<*> || values is OptionInstance.SliderableOrCyclableValueSet<*> && !values.createCycleButton()
*///?}

	private fun full(value: Any): String = runCatching { inside.`zenthra$text`().apply(value).string }.getOrElse { value.toString() }

	/** The value alone: the game writes "Name: value". */
	private fun text(value: Any): String {
		val all = full(value)
		return (if (all.startsWith(name)) all.substring(name.length).trimStart(':', ' ', '\u00a0', '\u202f') else all).ifEmpty { all }
	}

	@Composable
	fun RowScope.Control(revision: Int, changed: () -> Unit) {
		fun apply(value: Any) {
			if (value != option.get()) set(value)
			changed()
		}
		val now = remember(revision) { option.get() }
		val list: List<Any>? = when {
			!slides() -> (values as OptionInstance.CycleableValueSet<Any>).valueListSupplier().selectedList
//? if >=1.21.11
			values is OptionInstance.SliderableEnum<*> -> values.values() as List<Any>
			else -> null
		}
		if (list != null) {
			if (now is Boolean && list.size == 2) SwitchControl(name, now, ::apply)
			else {
				val all = if (now in list) list else listOf(now) + list
				ChoiceControl(name, all.map(::text), all.indexOf(now)) { apply(all[it]) }
			}
		} else if (values is OptionInstance.IntRangeBase) {
			val from = values.minInclusive()
			val to = values.maxInclusive()
			SliderControl(name, (now as Int).coerceIn(from, to).toFloat(), from.toFloat()..to.toFloat(), 1f, values.applyValueImmediately(), { text(it.roundToInt()) }) { apply(it.roundToInt()) }
		} else {
			val slider = values as OptionInstance.SliderableValueSet<Any>
			fun at(position: Float) = slider.fromSliderValue(position.toDouble().coerceIn(0.0, 1.0))
			SliderControl(name, slider.toSliderValue(now).toFloat(), 0f..1f, 0f, slider.applyValueImmediately(), { text(at(it)) }) { apply(at(it)) }
		}
	}

	private fun plain(line: FormattedCharSequence): String = StringBuilder().also { text ->
		line.accept { _, _, code ->
			text.appendCodePoint(code)
			true
		}
	}.toString()
}

