package client.zenthra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.core.Module
import client.zenthra.core.Module.Category
import client.zenthra.core.Setting
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import org.polyfrost.design.ui.components.ArmedConfirmButton
import org.polyfrost.design.ui.components.ColorSwatchButton
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.roundToInt

/** Zenthra's menu (Right Shift): categories, modules, and the settings of the chosen one. */
class ModulesScreen(parent: Screen?, shown: Module? = null) : ZenthraScreen(parent) {
	/** Null: overview. */
	private var category by mutableStateOf(shown?.category())
	private var selected by mutableStateOf(shown)
	private var query by mutableStateOf("")
	private var waiting by mutableStateOf(false)
	private var changes by mutableIntStateOf(0)
	private var typing = false

	override fun blurAlpha() = if (Zenthra.UI.blur.get()) 1f else 0f

	/** The world goes on: changes are seen at once. */
	override fun isPauseScreen() = false

	@Composable
	override fun BoxScope.Content() {
		Backdrop()
		val home = parent as? MainMenu ?: parent as? PauseMenu
		if (home != null) TopBar(Page.MODULES, home) {
			BarButton(icon("settings"), tr("menu.options")) { open(SettingsScreen(home)) }
			FullscreenButton()
		}
		changes.let {
			Row(Modifier.align(Alignment.Center).padding(horizontal = 24.dp).padding(top = if (home != null) Layout.Bar else 24.dp, bottom = 24.dp).widthIn(max = 1280.dp).height(740.dp).panel()) {
				Categories()
				Divider(Modifier.fillMaxHeight(), vertical = true)
				Modules(Modifier.weight(1f))
				selected?.let { module ->
					Divider(Modifier.fillMaxHeight(), vertical = true)
					key(module) { Details(module, changes) }
				}
			}
		}
	}

	private fun edit(change: () -> Unit) {
		change()
		Look.refresh()
		changes++
	}

	@Composable
	private fun Categories() {
		Column(Modifier.width(216.dp).fillMaxHeight().background(PolyTheme.current.sidebarBackground).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
			Line(tr("zenthra.menu"), Modifier.padding(start = 10.dp, top = 8.dp, bottom = 10.dp), style = PolyTheme.current.typography.titleSmall)
			Category(null)
			for (entry in Category.entries) {
				if (entry == Category.SETTINGS) Spacer(Modifier.weight(1f))
				Category(entry)
			}
		}
	}

	@Composable
	private fun Category(entry: Category?) = Rail(icon(ICONS.getValue(entry)), tr("zenthra.category." + (entry?.name?.lowercase() ?: "overview")), entry == category && query.isBlank()) {
		category = entry
		query = ""
		selected = if (entry == Category.SETTINGS) Zenthra.UI else null
	}

	@Composable
	private fun Modules(modifier: Modifier) {
		Column(modifier.fillMaxHeight().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
				SearchField(query, { query = it }, Modifier.weight(1f).onFocusChanged { typing = it.hasFocus }, placeholder = tr("zenthra.search"))
				BarButton("close", tr("gui.done")) { onClose() }
			}
			val wanted = query.trim()
			val shown = Zenthra.modules().all().filter {
				if (wanted.isEmpty()) if (category == null) it.category() != Category.SETTINGS else it.category() == category
				else it.label.contains(wanted, true) || it.about.contains(wanted, true)
			}.sortedWith(compareBy({ !it.favorite() }, { it.label }))
			if (shown.isEmpty()) EmptyState(tr(if (wanted.isEmpty()) "zenthra.empty" else "zenthra.not_found"), Modifier.fillMaxSize(), icon = "search")
			else LazyVerticalGrid(GridCells.Adaptive(250.dp), Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
				items(shown, key = { it.id() }) { Card(it, changes) }
			}
		}
	}

	@Composable
	private fun Card(module: Module, @Suppress("UNUSED_PARAMETER") changes: Int) {
		val hover = rememberHoverState()
		val always = module.category() == Category.SETTINGS
		Column(
			Modifier.fillMaxWidth().height(142.dp).card(module == selected, hover.hovered).hoverable(hover.interactionSource)
				.control(module.label, {
					waiting = false
					selected = module
				}, selected = module == selected, indication = false, interactionSource = hover.interactionSource).padding(16.dp),
		) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				val on = module.enabled()
				Box(Modifier.size(36.dp).background(if (on) PolyTheme.accent.copy(alpha = 0.22f) else PolyTheme.current.componentBackground, PolyTheme.shape(10.dp)), contentAlignment = Alignment.Center) {
					Icon(icon(ICONS.getValue(module.category())), null, Modifier.size(18.dp), if (on) PolyTheme.accent else PolyTheme.current.mutedText)
				}
				Spacer(Modifier.weight(1f))
				if (!always) {
					val star = module.favorite()
					IconButton(if (star) "star-filled" else "star", tr("zenthra.scene.favorite"), { edit { module.setFavorite(!star) } }, tint = if (star) PolyTheme.accent else PolyTheme.current.mutedText)
					Spacer(Modifier.width(6.dp))
					Switch(on, { edit { module.setEnabled(it) } }, label = module.label, stateLabel = false)
				}
			}
			Spacer(Modifier.weight(1f))
			Line(module.label, style = style(15, FontWeight.SemiBold))
			Text(module.about, Modifier.padding(top = 3.dp), PolyTheme.current.mutedText, PolyTheme.current.typography.small, maxLines = 2)
		}
	}

	@Composable
	private fun Details(module: Module, @Suppress("UNUSED_PARAMETER") changes: Int) {
		Column(Modifier.width(440.dp).fillMaxHeight().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Line(module.label, Modifier.weight(1f), style = PolyTheme.current.typography.titleSmall)
				if (module.category() != Category.SETTINGS) IconButton("close", tr("gui.back"), { selected = null }, tooltip = null)
			}
			Text(module.about, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
			ScrollContainer(rememberScrollState(), Modifier.weight(1f).fillMaxWidth(), fadingEdges = true) {
				Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
					for (setting in module.settings()) key(setting) { Row(module, setting) }
					if (module.category() != Category.SETTINGS) SettingRow(tr("zenthra.shortcut"), null, if (module.key() == Module.NO_KEY) null else ({ edit { module.setKey(Module.NO_KEY) } })) {
						val name = if (waiting) tr("zenthra.press_key") else if (module.key() == Module.NO_KEY) tr("zenthra.no_key") else InputConstants.getKey(module.key()).displayName.string
						TextButton(name, { waiting = !waiting }, active = waiting)
					}
				}
			}
			ArmedConfirmButton(tr("zenthra.reset"), { edit { module.reset() } }, armedText = tr("zenthra.settings.confirm"), style = ControlStyle.Secondary)
		}
	}

	@Composable
	private fun Row(module: Module, setting: Setting<*>) {
		val key = "zenthra.module.${module.id()}.${setting.id()}"
		val label = tr(key)
		SettingRow(label, null, if (setting.isInitial) null else ({ edit { setting.reset() } })) {
			when (setting) {
				is Setting.Toggle -> SwitchControl(label, setting.get()) { edit { setting.set(it) } }
				is Setting.Choice -> ChoiceControl(label, setting.options.map { tr("$key.$it") }, setting.options.indexOf(setting.get())) { edit { setting.set(setting.options[it]) } }
				is Setting.Slider -> SliderControl(label, setting.get().toFloat(), setting.min.toFloat()..setting.max.toFloat(), setting.step.toFloat(),
					// The menu would move under the mouse.
					setting !== Zenthra.UI.scale, { number(it, setting.step) }) { edit { setting.set(it.toDouble()) } }
				is Setting.Color -> ColorSwatchButton(Color(setting.get()), { edit { setting.set(it.toArgb()) } }, label = label)
			}
		}
	}

	private fun number(value: Float, step: Double) = if (step >= 1) value.roundToInt().toString() else ((value * 100).roundToInt() / 100f).toString()

	override fun keyPressed(event: KeyEvent): Boolean {
		val module = selected
		if (waiting && module != null) {
			// Escape removes the shortcut.
			edit { module.setKey(if (event.key() == InputConstants.KEY_ESCAPE) Module.NO_KEY else InputConstants.getKey(event).name) }
			waiting = false
			return true
		}
		if (Zenthra.MENU_KEY.matches(event) && !(typing && writes(event.key()))) {
			onClose()
			return true
		}
		return super.keyPressed(event)
	}

	/** Letters, digits, space and punctuation: for the search box first. */
	private fun writes(key: Int): Boolean =
//? if >=26.1 {
		key < InputConstants.KEY_RETURN || key in InputConstants.KEY_SPACE..InputConstants.KEY_SLASH
//?} else {
/*		key in InputConstants.KEY_SPACE..InputConstants.KEY_GRAVE
*///?}

	private companion object {
		val ICONS = mapOf(null to "layout-grid", Category.COMBAT to "swords", Category.HUD to "layout-dashboard", Category.VISUAL to "eye", Category.MOVEMENT to "footprints",
			Category.UTILITY to "wrench", Category.SETTINGS to "settings")

		val Module.label: String get() = tr("zenthra.module.${id()}")
		val Module.about: String get() = tr("zenthra.module.${id()}.about")
	}
}
