package client.zenthra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.core.Place
import client.zenthra.core.Setting
import client.zenthra.core.Snap
import client.zenthra.hud.Hud
import client.zenthra.hud.HudElement
import client.zenthra.hud.HudSpace
import client.zenthra.hud.Presets
import com.google.gson.JsonObject
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.abs
import kotlin.math.max

/** Moves and resizes what is shown while playing, right on the game. */
class HudEditor @JvmOverloads constructor(parent: Screen?, shown: HudElement? = null) : ZenthraScreen(parent) {
	private enum class Panel { NONE, LIST, DETAILS, PRESETS }

	private var selected by mutableStateOf(shown?.takeIf { it.enabled() || it.ofGame })
	private var hovered by mutableStateOf<HudElement?>(null)
	/** The list would hide the server's scoreboard, on the right. */
	private var panel by mutableStateOf(if (Hud.elements.none { it.enabled() } && Hud.sidebar.apply { tick() }.empty) Panel.LIST else Panel.NONE)
	private var pulling by mutableStateOf(false)
	private var guideX by mutableStateOf(Double.NaN)
	private var guideY by mutableStateOf(Double.NaN)
	private var changes by mutableIntStateOf(0)
	private var name by mutableStateOf("")
	private var typing = false

	/** Whole arrangements: small, and nothing can be forgotten. */
	private val undone = ArrayDeque<JsonObject>()
	private val done = ArrayDeque<JsonObject>()
	private var lastEdit: Any? = null
	private var lastTime = 0L

	override fun blurAlpha() = 0f

	override fun isPauseScreen() = false

	/** Off, they are not told of the time: the server's scoreboard is shown rather than an example. */
	override fun tick() {
		super.tick()
		for (element in Hud.elements) if (element.ofGame && !element.enabled()) element.tick()
	}

	// ---- Changes

	/** Quick changes of the same thing count as one. */
	private fun edit(what: Any, change: () -> Unit) {
		val now = System.nanoTime()
		if (what != lastEdit || now - lastTime > 800_000_000) remember()
		lastEdit = what
		lastTime = now
		change()
		changes++
	}

	private fun remember() {
		done.addLast(Hud.snapshot())
		if (done.size > 100) done.removeFirst()
		undone.clear()
	}

	private fun travel(from: ArrayDeque<JsonObject>, to: ArrayDeque<JsonObject>) {
		val before = from.removeLastOrNull() ?: return
		to.addLast(Hud.snapshot())
		Hud.restore(before)
		lastEdit = null
		if (selected?.enabled() == false) select(null)
		changes++
	}

	private fun select(element: HudElement?) {
		selected = element
		if (element == null && panel == Panel.DETAILS) panel = Panel.NONE
	}

	// ---- Mouse

	private fun units(pixels: Float) = pixels / Hud.unit.toDouble()

	private fun at(position: Offset) = Hud.movable.lastOrNull { it.bounds.inflate(1f).contains(position) }

	/** In the bottom-left corner, as large on any screen. */
	private fun handle(element: HudElement, side: Float) = Rect(Offset(element.bounds.left, element.bounds.bottom), side / 2)

	private fun move(element: HudElement, start: Rect, by: Offset, screen: Size, reach: Float) {
		val width = units(start.width)
		val height = units(start.height)
		val others = Hud.movable.filter { it !== element }.map(HudElement::bounds)
		// Shift: free.
		val near = if (Hud.shared.guides.get() && !mc.hasShiftDown()) units(reach) else 0.0
		val grid = if (Hud.shared.grid.get() && !mc.hasShiftDown()) GRID else 0.0
		val x = Snap.to(units(start.left + by.x), width, units(screen.width), others.map { Snap.Span(units(it.left), units(it.right)) }, near, grid)
		val y = Snap.to(units(start.top + by.y), height, units(screen.height), others.map { Snap.Span(units(it.top), units(it.bottom)) }, near, grid)
		guideX = x.guide()
		guideY = y.guide()
		put(element, x.start(), y.start(), width, height, screen)
	}

	private fun put(element: HudElement, left: Double, top: Double, width: Double, height: Double, screen: Size) {
		val w = units(screen.width)
		val h = units(screen.height)
		element.place.set(Place.of(left.coerceIn(0.0, max(0.0, w - width)), top.coerceIn(0.0, max(0.0, h - height)), width, height, w, h))
	}

	/** The top-right corner stays where it is, and the proportions as they are. */
	private fun resize(element: HudElement, start: Rect, size: Double, by: Offset, screen: Size) {
		val wanted = 1 + (by.y * start.height - by.x * start.width) / (start.width * start.width + start.height * start.height)
		val largest = minOf(start.right / start.width, (screen.height - start.top) / start.height)
		element.size.set(size * minOf(wanted, largest).coerceAtLeast(0.01f))
		val ratio = element.size.get() / size
		val width = units(start.width) * ratio
		put(element, units(start.right) - width, units(start.top), width, units(start.height) * ratio, screen)
	}

	private fun nudge(element: HudElement, x: Int, y: Int) {
		if (element.locked.get()) return
		val screen = Size(mc.window.width.toFloat(), mc.window.height.toFloat())
		val step = if (mc.hasShiftDown()) 10 else 1
		val at = element.bounds
		edit(element to "nudge") {
			element.adopt()
			put(element, units(at.left) + x * step, units(at.top) + y * step, units(at.width), units(at.height), screen)
		}
	}

	@Composable
	private fun Mouse() = Box(Modifier.fillMaxSize().pointerInput(Unit) {
		val side = HANDLE.toPx()
		awaitEachGesture {
			val down = awaitFirstDown()
			val screen = Size(size.width.toFloat(), size.height.toFloat())
			val pulled = listOfNotNull(selected, hovered).firstOrNull { !it.locked.get() && it in Hud.movable && handle(it, side * 1.5f).contains(down.position) }
			val element = pulled ?: at(down.position)
			select(element)
			if (element == null) {
				panel = Panel.NONE
				return@awaitEachGesture
			}
			val start = element.bounds
			val startSize = element.zoom
			var moved = false
			while (true) {
				val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
				if (!change.pressed) break
				val by = change.position - down.position
				if (element.locked.get() || !moved && by.getDistance() < 3.dp.toPx()) continue
				if (!moved) {
					moved = true
					pulling = true
					remember()
					element.adopt()
					lastEdit = null
				}
				change.consume()
				if (pulled != null) resize(element, start, startSize, by, screen) else move(element, start, by, screen, 6.dp.toPx())
			}
			pulling = false
			guideX = Double.NaN
			guideY = Double.NaN
			changes++
			if (!moved) panel = Panel.DETAILS
		}
	}.pointerInput(Unit) {
		val side = HANDLE.toPx()
		awaitPointerEventScope {
			while (true) {
				val event = awaitPointerEvent()
				val position = event.changes.first().position
				if (event.type == PointerEventType.Exit) hovered = null
				else if (!pulling && hovered?.let { handle(it, side * 1.5f).contains(position) } != true) hovered = at(position)
			}
		}
	})

	private fun DrawScope.frames(accent: Color) {
		val thin = 1.dp.toPx()
		if (Hud.shared.grid.get()) {
			val step = (GRID * Hud.unit).toFloat()
			val line = Color.White.copy(alpha = 0.07f)
			var x = step
			while (x < size.width) {
				drawLine(line, Offset(x, 0f), Offset(x, size.height), thin)
				x += step
			}
			var y = step
			while (y < size.height) {
				drawLine(line, Offset(0f, y), Offset(size.width, y), thin)
				y += step
			}
		}
		if (!guideX.isNaN()) (guideX * Hud.unit).toFloat().let { drawLine(accent, Offset(it, 0f), Offset(it, size.height), 1.5f * thin) }
		if (!guideY.isNaN()) (guideY * Hud.unit).toFloat().let { drawLine(accent, Offset(0f, it), Offset(size.width, it), 1.5f * thin) }
		for (element in Hud.movable) {
			val strong = element === selected || element === hovered
			val at = element.bounds
			drawRect(if (strong) accent else Color.White.copy(alpha = 0.28f), at.topLeft, at.size, style = Stroke(if (strong) 2 * thin else thin))
			if (!strong || element.locked.get()) continue
			val handle = handle(element, HANDLE.toPx())
			drawRect(Color.White, handle.topLeft, handle.size)
			drawRect(accent, handle.topLeft, handle.size, style = Stroke(2 * thin))
		}
	}

	// ---- Screen

	@Composable
	override fun BoxScope.Content() {
		changes
		Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
		HudSpace(Hud.movable, Hud.unit, true)
		val accent = PolyTheme.accent
		Box(Modifier.fillMaxSize().drawBehind {
			changes
			frames(accent)
		})
		Mouse()
		val at = selected?.bounds
		// Never over what is being changed.
		val middle = mc.window.width / 2f
		val left = panel == Panel.DETAILS && at != null && at.center.x > middle
		if (panel != Panel.NONE && !pulling) key(panel, selected) {
			Column(Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd).padding(20.dp).width(400.dp).heightIn(max = 760.dp).panel().clickable(null, null) {}.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
				when (panel) {
					Panel.LIST -> Elements()
					Panel.PRESETS -> Arrangements()
					else -> selected?.let { Details(it) }
				}
			}
		}
		val below = at != null && at.center.y > mc.window.height * 0.6f && abs(at.center.x - middle) < middle / 2
		Tools(Modifier.align(if (below) Alignment.TopCenter else Alignment.BottomCenter).padding(vertical = if (below) 24.dp else 96.dp).graphicsLayer { alpha = if (pulling) 0f else 1f })
	}

	@Composable
	private fun Tools(modifier: Modifier) = Row(modifier.panel(16.dp).clickable(null, null) {}.padding(10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
		changes
		TextButton(tr("zenthra.hud.elements"), icon("layout-dashboard"), { toggle(Panel.LIST) }, active = panel == Panel.LIST)
		TextButton(tr("zenthra.hud.presets"), icon("bookmark"), { toggle(Panel.PRESETS) }, active = panel == Panel.PRESETS)
		Divider(Modifier.height(24.dp), vertical = true)
		IconButton(icon("undo-2"), tr("zenthra.hud.undo"), { travel(done, undone) }, enabled = done.isNotEmpty())
		IconButton(icon("redo-2"), tr("zenthra.hud.redo"), { travel(undone, done) }, enabled = undone.isNotEmpty())
		Divider(Modifier.height(24.dp), vertical = true)
		Choice("magnet", "zenthra.hud.guides", Hud.shared.guides)
		Choice("grid-3x3", "zenthra.hud.grid", Hud.shared.grid)
		Divider(Modifier.height(24.dp), vertical = true)
		TextButton(tr("gui.done"), { onClose() }, style = ControlStyle.Primary)
	}

	@Composable
	private fun Choice(icon: String, label: String, setting: Setting.Toggle) = IconButton(icon(icon), tr(label), {
		setting.set(!setting.get())
		changes++
	}, selected = setting.get())

	private fun toggle(wanted: Panel) {
		panel = if (panel == wanted) Panel.NONE else wanted
	}

	@Composable
	private fun Title(text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
		Line(text, Modifier.weight(1f), style = PolyTheme.current.typography.titleSmall)
		IconButton("close", tr("gui.back"), { panel = Panel.NONE }, tooltip = null)
	}

	@Composable
	private fun ColumnScope.Elements() {
		changes
		Title(tr("zenthra.hud.elements"))
		ScrollContainer(rememberScrollState(), Modifier.weight(1f, false).fillMaxWidth(), fadingEdges = true) {
			Column {
				for (element in Hud.elements) {
					val on = element.enabled()
					SettingRow(tr("zenthra.module.${element.id()}"), null, null) {
						if (on) IconButton(icon("settings"), tr("zenthra.hud.settings_of", tr("zenthra.module.${element.id()}")), {
							selected = element
							panel = Panel.DETAILS
						}, tooltip = null)
						SwitchControl(tr("zenthra.module.${element.id()}"), on) { wanted ->
							edit(element to "enabled") { element.setEnabled(wanted) }
							select(element.takeIf { wanted })
						}
					}
				}
			}
		}
	}

	@Composable
	private fun ColumnScope.Details(element: HudElement) {
		changes
		element.version
		Title(tr("zenthra.module.${element.id()}"))
		ScrollContainer(rememberScrollState(), Modifier.weight(1f, false).fillMaxWidth(), fadingEdges = true) {
			Column { SettingRows(element, element.useful()) { setting, change ->
				edit(setting) {
					element.adopt()
					change()
				}
			} }
		}
		Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			// The chat keeps the game's look.
			if (element !== Hud.chat) TextButton(tr("zenthra.hud.style_for_all"), { edit("style") { Hud.elements.forEach { it.styleOf(element) } } }, style = ControlStyle.Secondary)
			Spacer(Modifier.weight(1f))
			TextButton(tr("zenthra.reset"), {
				edit("reset") {
					element.reset()
					element.setEnabled(!element.ofGame)
				}
			}, style = ControlStyle.Secondary)
			if (!element.ofGame) IconButton(icon("trash"), tr("zenthra.hud.remove"), { remove(element) }, danger = true)
		}
	}

	private fun remove(element: HudElement) {
		edit("remove") { element.setEnabled(false) }
		select(null)
	}

	@Composable
	private fun ColumnScope.Arrangements() {
		changes
		Title(tr("zenthra.hud.presets"))
		ScrollContainer(rememberScrollState(), Modifier.weight(1f, false).fillMaxWidth(), fadingEdges = true) {
			Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
				for (ready in Presets.READY.keys) MenuRow(icon("layout-dashboard"), tr("zenthra.hud.preset.$ready")) { use(ready) { Presets.apply(ready) } }
				if (Presets.mine.isNotEmpty()) SectionHeader(tr("zenthra.hud.mine"), Modifier.padding(top = 10.dp))
				for (mine in Presets.mine) Row(verticalAlignment = Alignment.CenterVertically) {
					Box(Modifier.weight(1f)) { MenuRow(icon("bookmark"), mine) { use(mine) { Presets.applyMine(mine) } } }
					ArmedConfirmButton(tr("zenthra.menu.delete"), {
						Presets.delete(mine)
						changes++
					}, armedText = tr("zenthra.hud.sure"), style = ControlStyle.Ghost)
				}
				Servers()
			}
		}
		Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			TextField(name, { name = it.take(32) }, Modifier.weight(1f).onFocusChanged { typing = it.hasFocus }, placeholder = tr("zenthra.hud.preset_name"))
			val written = name.trim()
			TextButton(tr(if (written in Presets.mine) "zenthra.hud.replace" else "zenthra.hud.save"), {
				Presets.save(written)
				name = ""
				changes++
			}, enabled = written.isNotEmpty())
		}
		Text(tr("zenthra.hud.preset_hint"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
	}

	/** Settings of its own for the server being played on, and the servers that already have some. */
	@Composable
	private fun Servers() {
		if (!Hud.shared.servers.get()) return
		val config = Zenthra.config()
		val here = Hud.server()
		val others = config.servers().filter { it != here }
		if (here == null && others.isEmpty()) return
		SectionHeader(tr("zenthra.hud.servers"), Modifier.padding(top = 10.dp))
		if (here != null) SettingRow(here, tr("zenthra.hud.servers.about"), null) {
			SwitchControl(tr("zenthra.hud.servers"), config.hasOwnSettings(here)) { wanted ->
				edit("server") {
					config.setOwnSettings(here, wanted)
					config.at(here)
				}
				select(null)
			}
		}
		for (server in others) SettingRow(server, null, null) {
			ArmedConfirmButton(tr("zenthra.menu.delete"), {
				config.forget(server)
				changes++
			}, armedText = tr("zenthra.hud.sure"), style = ControlStyle.Ghost)
		}
	}

	private fun use(what: String, apply: () -> Unit) {
		edit("preset $what", apply)
		selected = null
	}

	// ---- Keyboard

	override fun keyPressed(event: KeyEvent): Boolean {
		if (!typing) {
			val key = event.key()
			// By its name: the place of Z depends on the keyboard.
			if (mc.hasControlDown()) when (InputConstants.getKey(event).displayName.string.lowercase()) {
				"z" -> return true.also { if (mc.hasShiftDown()) travel(undone, done) else travel(done, undone) }
				"y" -> return true.also { travel(undone, done) }
			}
			if (Zenthra.MENU_KEY.matches(event)) return true.also { onClose() }
			selected?.let {
				when (key) {
					InputConstants.KEY_LEFT -> nudge(it, -1, 0)
					InputConstants.KEY_RIGHT -> nudge(it, 1, 0)
					InputConstants.KEY_UP -> nudge(it, 0, -1)
					InputConstants.KEY_DOWN -> nudge(it, 0, 1)
					InputConstants.KEY_DELETE -> remove(it)
					else -> return super.keyPressed(event)
				}
				return true
			}
		}
		return super.keyPressed(event)
	}

	private companion object {
		val HANDLE = 14.dp
		/** In units of the game's interface. */
		const val GRID = 8.0
	}
}
