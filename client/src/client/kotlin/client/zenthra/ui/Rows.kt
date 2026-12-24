package client.zenthra.ui

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.core.Module
import client.zenthra.core.Setting
import client.zenthra.cosmetics.Cosmetics
import client.zenthra.cosmetics.Models
import client.zenthra.hud.HudElement
import org.polyfrost.design.ui.components.ButtonDefaults
import org.polyfrost.design.ui.components.ColorSwatchButton
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.roundToInt

/* The rows of the settings, for the game's options and Zenthra's alike. After PolyPlus' SettingsBody, GPL-3.0, © Polyfrost. */

/** A label, what it does, its control, and an arrow to get the default value back once it was changed. */
@Composable
internal fun SettingRow(label: String, hint: String?, reset: (() -> Unit)?, control: @Composable RowScope.() -> Unit) {
	val hover = rememberHoverState()
	Row(
		Modifier.fillMaxWidth().hoverable(hover.interactionSource).rowFrame(false, hover.hovered).heightIn(min = 46.dp).padding(horizontal = 12.dp, vertical = 6.dp),
		verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
	) {
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
			Text(label, style = style(14, FontWeight.Medium), maxLines = 2)
			if (hint != null) Text(hint, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 3)
		}
		if (reset != null) IconButton("undo", tr("zenthra.reset"), reset, iconSize = 14.dp)
		control()
	}
}

@Composable
internal fun SwitchControl(label: String, value: Boolean, set: (Boolean) -> Unit) = Switch(value, set, label = label, stateLabel = false)

@Composable
internal fun ChoiceControl(label: String, names: List<String>, selected: Int, set: (Int) -> Unit) =
	Select(selected, names.indices.toList(), set, Modifier.widthIn(min = 120.dp, max = 220.dp), label = { names.getOrElse(it) { "" } }, contentDescription = label)

/** {@code live}: applied while dragging; otherwise once, when the button is released. */
@Composable
internal fun SliderControl(label: String, value: Float, range: ClosedFloatingPointRange<Float>, step: Float, live: Boolean, text: (Float) -> String, set: (Float) -> Unit) {
	var dragged by remember { mutableStateOf<Float?>(null) }
	val shown = dragged ?: value
	Line(text(shown), Modifier.widthIn(min = 44.dp, max = 170.dp), PolyTheme.current.mutedText, PolyTheme.current.typography.small.copy(textAlign = TextAlign.End))
	Slider(shown, {
		dragged = it
		if (live) set(it)
	}, Modifier.width(170.dp), range, step, contentDescription = label, valueDescription = text, onValueChangeFinished = {
		dragged?.let(set)
		dragged = null
	})
}

/** The settings of a module. {@code edit} receives each change with the setting it is about. */
@Composable
internal fun SettingRows(module: Module, settings: List<Setting<*>>, edit: (Setting<*>, () -> Unit) -> Unit) {
	for (setting in settings) if (setting !is Setting.Spot && setting !is Setting.Drawing) key(setting) {
		val key = if (module is HudElement && setting in module.common) "zenthra.hud.setting.${setting.id()}" else "zenthra.module.${module.id()}.${setting.id()}"
		val label = tr(key)
		// Read here: the row is only drawn again when what it is given changes.
		val value = setting.get()
		SettingRow(label, null, if (setting.isInitial) null else ({ edit(setting) { setting.reset() } })) {
			when (setting) {
				is Setting.Toggle -> SwitchControl(label, value as Boolean) { edit(setting) { setting.set(it) } }
				is Setting.Choice -> {
					val all = setting.options + Cosmetics.Place.entries.firstOrNull { it.setting() === setting }?.let(Models::all).orEmpty()
					ChoiceControl(label, all.map { Models.name(it) ?: tr("$key.$it") }, all.indexOf(value)) { edit(setting) { setting.set(all[it]) } }
				}
				is Setting.Slider -> SliderControl(label, (value as Double).toFloat(), setting.min.toFloat()..setting.max.toFloat(), setting.step.toFloat(),
					// The menu would move under the mouse.
					setting !== Zenthra.UI.scale, { number(it, setting.step) }) { edit(setting) { setting.set(it.toDouble()) } }
				is Setting.Color -> ColorSwatchButton(Color(value as Int), { edit(setting) { setting.set(it.toArgb()) } })
				is Setting.Spot, is Setting.Drawing -> Unit
			}
		}
	}
}

private fun number(value: Float, step: Double) = if (step >= 1) value.roundToInt().toString() else ((value * 100).roundToInt() / 100f).toString()

@Composable
internal fun Rail(icon: String?, label: String, selected: Boolean, external: Boolean = false, onClick: () -> Unit) {
	val hover = rememberHoverState()
	val ink = if (selected) ButtonDefaults.contentColor(ControlStyle.Primary) else if (hover.hovered) PolyTheme.current.textColor else PolyTheme.current.textColorSecondary
	Row(
		Modifier.fillMaxWidth().rowFrame(selected, hover.hovered).hoverable(hover.interactionSource)
			.control(label, onClick, selected = selected, indication = false, interactionSource = hover.interactionSource).heightIn(min = 38.dp).padding(horizontal = 12.dp),
		verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
	) {
		if (icon != null) Icon(icon, null, Modifier.size(17.dp), ink)
		Line(label, Modifier.weight(1f), ink, style(14, FontWeight.Medium))
		if (external) Box { Icon(icon("chevron-right"), null, Modifier.size(14.dp), PolyTheme.current.mutedText) }
	}
}
