package client.zenthra.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.pointerInput
import client.zenthra.Zenthra
import client.zenthra.core.Module
import client.zenthra.core.Module.Category
import client.zenthra.hud.Crosshair
import client.zenthra.hud.HudElement
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import org.polyfrost.design.ui.components.ArmedConfirmButton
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
					key(module) { Details(module) }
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
				if (entry == Category.SETTINGS) {
					Spacer(Modifier.weight(1f))
					Rail(icon("pencil"), tr("zenthra.hud.editor"), false) { open(HudEditor(this@ModulesScreen)) }
				}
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
				items(shown, key = { it.id() }) { Card(it) }
			}
		}
	}

	@Composable
	private fun Card(module: Module) {
		changes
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
	private fun Details(module: Module) {
		changes
		Column(Modifier.width(440.dp).fillMaxHeight().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Line(module.label, Modifier.weight(1f), style = PolyTheme.current.typography.titleSmall)
				if (module.category() != Category.SETTINGS) IconButton("close", tr("gui.back"), { selected = null }, tooltip = null)
			}
			Text(module.about, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
			if (module is Crosshair) {
				if (module.custom) Drawing(module)
				else Preview(module)
			}
			if (module is HudElement) TextButton(tr("zenthra.hud.place"), icon("layout-dashboard"), {
				edit { module.setEnabled(true) }
				open(HudEditor(this@ModulesScreen, module))
			}, Modifier.fillMaxWidth(), fillWidth = true)
			ScrollContainer(rememberScrollState(), Modifier.weight(1f).fillMaxWidth(), fadingEdges = true) {
				Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
					SettingRows(module, if (module is Crosshair) module.useful() else module.settings()) { _, change -> edit(change) }
					if (module.category() != Category.SETTINGS) SettingRow(tr("zenthra.shortcut"), null, if (module.key() == Module.NO_KEY) null else ({ edit { module.setKey(Module.NO_KEY) } })) {
						val name = if (waiting) tr("zenthra.press_key") else if (module.key() == Module.NO_KEY) tr("zenthra.no_key") else InputConstants.getKey(module.key()).displayName.string
						TextButton(name, { waiting = !waiting }, active = waiting)
					}
				}
			}
			ArmedConfirmButton(tr("zenthra.reset"), { edit { module.reset() } }, armedText = tr("zenthra.settings.confirm"), style = ControlStyle.Secondary)
		}
	}

	/** The crosshair is behind the menu. */
	@Composable
	private fun Preview(crosshair: Crosshair) = Canvas(Modifier.fillMaxWidth().height(110.dp).background(Color(0xFF5C7A4F), PolyTheme.shape(12.dp))) {
		changes
		for (part in crosshair.shapes(PREVIEW * density, size.width.toInt(), size.height.toInt())) drawRect(Color(part.color), Offset(part.left.toFloat(), part.top.toFloat()), Size((part.right - part.left).toFloat(), (part.bottom - part.top).toFloat()))
	}

	/** The player draws it: the first dot touched decides whether the others are filled or emptied. */
	@Composable
	private fun Drawing(crosshair: Crosshair) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
		val drawing = crosshair.drawing
		changes
		val now = drawing.get()
		val accent = PolyTheme.accent
		Canvas(Modifier.size(195.dp).background(Color(0xFF5C7A4F), PolyTheme.shape(12.dp)).pointerInput(crosshair) {
			awaitEachGesture {
				val dot = size.width / Crosshair.SIDE.toFloat()
				fun column(at: Offset) = (at.x / dot).toInt()
				fun row(at: Offset) = (at.y / dot).toInt()
				val down = awaitFirstDown()
				val fills = !drawing.filled(column(down.position).coerceIn(0, Crosshair.SIDE - 1), row(down.position).coerceIn(0, Crosshair.SIDE - 1))
				edit { drawing.fill(column(down.position), row(down.position), fills) }
				drag(down.id) {
					it.consume()
					edit { drawing.fill(column(it.position), row(it.position), fills) }
				}
			}
		}) {
			val dot = size.width / Crosshair.SIDE
			for (row in 0 until Crosshair.SIDE) for (column in 0 until Crosshair.SIDE) {
				val middle = row == Crosshair.SIDE / 2 && column == Crosshair.SIDE / 2
				val color = if (now[row * Crosshair.SIDE + column] == '#') accent else if (middle) Color(0x66000000) else Color(0x22000000)
				drawRect(color, Offset(column * dot + 1, row * dot + 1), Size(dot - 2, dot - 2))
			}
		}
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			Preview(crosshair)
			TextButton(tr("zenthra.crosshair.clear"), { edit { drawing.set(".".repeat(Crosshair.SIDE * Crosshair.SIDE)) } }, Modifier.fillMaxWidth(), fillWidth = true)
		}
	}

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
		const val PREVIEW = 3f

		val ICONS = mapOf(null to "layout-grid", Category.COMBAT to "swords", Category.HUD to "layout-dashboard", Category.VISUAL to "eye", Category.MOVEMENT to "footprints",
			Category.UTILITY to "wrench", Category.SETTINGS to "settings")

		val Module.label: String get() = tr("zenthra.module.${id()}")
		val Module.about: String get() = tr("zenthra.module.${id()}.about")
	}
}
