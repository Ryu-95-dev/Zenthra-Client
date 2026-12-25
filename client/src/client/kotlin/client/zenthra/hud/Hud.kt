package client.zenthra.hud

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import client.zenthra.Performance
import client.zenthra.Zenthra
import client.zenthra.core.Module
import client.zenthra.core.Modules
import client.zenthra.core.Setting
import client.zenthra.ui.Engine
import client.zenthra.ui.HudEditor
import client.zenthra.ui.Look
import client.zenthra.ui.mc
import client.zenthra.visual.PlayerList
import com.google.gson.JsonObject
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
//? if >1.21.1 {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement as FabricElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
//?}
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier
import org.polyfrost.compose.minecraft.hud.HudLayer

/** Everything shown while playing. Without any element, nothing is drawn nor computed. */
object Hud {
	/** What all the elements share. */
	class Shared : Module("hud", Category.SETTINGS, true) {
		val scale = add(Setting.Slider("scale", 1.0, 0.5, 2.0, 0.05))
		val grid = add(Setting.Toggle("grid", false))
		val guides = add(Setting.Toggle("guides", true))
		val debug = add(Setting.Toggle("debug", true))
		val servers = add(Setting.Toggle("servers", true))
		val theme = add(Setting.Toggle("theme", false))

		override fun changed() {
			Hud.scale = scale.get().toFloat()
			restyle()
		}
	}

	/** The colours of the menus, for the elements that keep their first colours. */
	class Style(val ink: Int, val paper: Int, val line: Int, val accent: Int)

	private var style: Style? = null
	private var styles by mutableIntStateOf(0)

	/** Null: the HUD keeps its own colours. */
	fun theme(): Style? {
		styles
		if (!shared.theme.get()) return null
		return style ?: Look.sample(Zenthra.UI.theme.get(), 1f).let { theme ->
			val accent = Zenthra.UI.accent.get() and 0xFFFFFF
			Style(theme.textColor.toArgb(), theme.pageBackground.copy(alpha = 0.6f).toArgb(), accent or (0x99 shl 24), accent or (0xE6 shl 24)).also { style = it }
		}
	}

	/** After a change of the theme, its accent or the choice above. */
	@JvmStatic
	fun restyle() {
		style = null
		styles++
	}

	private val ID = Identifier.fromNamespaceAndPath("zenthra", "hud")

	internal var scale by mutableFloatStateOf(1f)
	private var revision by mutableIntStateOf(0)

	@JvmField val shared = Shared()
	private val potions = Potions()
	internal val sidebar = Sidebar()
	@JvmField val stopwatch = Stopwatch()
	@JvmField val crosshair = Crosshair()
	@JvmField val lyrics = LyricsHud()
	@JvmField val floating = FloatingLyrics()

	@JvmField val chat = ChatBox()
	@JvmField val skyblock = SkyBlockHud(sidebar)
	@JvmField val elements: List<HudElement> = listOf(Fps(), Ping(), Cps(), Keystrokes(), Armor(), potions, Coordinates(), Direction(), Combo(), Reach(), Clock(), stopwatch, Memory(), Server(), Inventory(), Minimap(), sidebar, skyblock, MusicHud(), lyrics, chat)

	/** Left out by the minimal mode. */
	private val secondary = setOf("cps", "keystrokes", "combo", "reach", "clock", "memory", "server", "inventory")

	private fun wanted(element: HudElement) = element.enabled() && !(Zenthra.UI.minimal.get() && element.id() in secondary)

	/** The ones switched on. Compose state. */
	internal val shown: List<HudElement> get() {
		revision
		return elements.filter(::wanted)
	}

	/** Those the editor shows. Compose state. */
	internal val movable: List<HudElement> get() {
		revision
		return elements.filter { it.ofGame || wanted(it) }
	}

	/** The same, known without asking Compose. */
	private var active: List<HudElement> = emptyList()

	private val layer = HudLayer("zenthra:hud", Engine) { HudSpace(shown, unit, false) }.apply { acceptsInput = false }

	/** Pixels in one unit of the game's interface: the HUD follows its scale. */
	internal var unit by mutableFloatStateOf(2f)
		private set

	private fun measure() {
		unit = mc.window.guiScale.toFloat()
	}

	@JvmStatic
	fun refresh() = changed()

	internal fun changed() {
		active = elements.filter(::wanted)
		elements.forEach { it.settled = false }
		revision++
	}

	@JvmStatic
	fun register(modules: Modules) {
		elements.forEach(modules::add)
		modules.add(crosshair)
		modules.add(PlayerList.TAB)
		modules.add(floating)
		modules.add(shared)
		ClientTickEvents.END_CLIENT_TICK.register {
			// For the editor, which is not drawn here.
			measure()
			Fights.tick()
		}
		Fights.listen()
		// Both versions call it differently.
//? if >=26.4 {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ID) { g -> draw(g) }
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS) { game -> FabricElement { g -> if (!potions.replacesGame()) game.extractRenderState(g) } }
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR) { game -> FabricElement { g -> if (ownCrosshair()) crosshair.draw(g) else game.extractRenderState(g) } }
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD) { game -> FabricElement { g -> if (!ownSidebar()) game.extractRenderState(g) } }
//?} elif >=26.1 {
/*		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ID) { g, _ -> draw(g) }
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS) { game -> FabricElement { g, time -> if (!potions.replacesGame()) game.extractRenderState(g, time) } }
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR) { game -> FabricElement { g, time -> if (ownCrosshair()) crosshair.draw(g) else game.extractRenderState(g, time) } }
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD) { game -> FabricElement { g, time -> if (!ownSidebar()) game.extractRenderState(g, time) } }
*///?} elif >1.21.1 {
/*		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ID) { g, _ -> draw(g) }
		HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS) { game -> FabricElement { g, time -> if (!potions.replacesGame()) game.render(g, time) } }
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR) { game -> FabricElement { g, time -> if (ownCrosshair()) crosshair.draw(g) else game.render(g, time) } }
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD) { game -> FabricElement { g, time -> if (!ownSidebar()) game.render(g, time) } }
*///?}
	}

	/** The editor shows its own, even switched off. */
	@JvmStatic
	fun ownSidebar() = sidebar.enabled() || mc.gui.screen() is HudEditor

	private fun ownCrosshair() = crosshair.enabled() && !mc.debugOverlay.showDebugScreen() && mc.player?.isSpectator == false

//? if <1.21.2 {
/*	/^* Fabric cannot replace a part of the game's HUD yet: OldHudMixin asks here. ^/
	@JvmStatic fun beforeChat(g: GuiGraphicsExtractor) = draw(g)
	@JvmStatic fun ownEffects() = potions.replacesGame()
	@JvmStatic fun ownCrosshair(g: GuiGraphicsExtractor) = ownCrosshair().also { if (it) crosshair.draw(g) }
*///?}

	private fun draw(g: GuiGraphicsExtractor) {
		Performance.frame()
		if (active.isEmpty() || hidden() || mc.gui.screen() is HudEditor || shared.debug.get() && mc.debugOverlay.showDebugScreen()) return
		Look.refresh()
		measure()
		for (element in active) element.frame()
		for (element in active) element.under(g)
		layer.draw(g)
		for (element in active) element.over(g)
	}

	/** F1. */
	internal fun hidden() =
//? if >=26.2 {
		mc.gui.hud.isHidden
//?} else {
/*		mc.options.hideGui
*///?}

	// ---- Arrangements

	/** The address of the server being played on: neither a world of one's own nor one opened to the local network. */
	internal fun server(): String? = mc.currentServer?.takeIf { !it.isLan }?.ip?.trim()?.lowercase()?.removeSuffix(":25565")?.takeIf { it.isNotEmpty() }

	@JvmStatic fun perServer(): String? = if (shared.servers.get()) server() else null

	internal fun snapshot() = JsonObject().also { all -> elements.forEach { all.add(it.id(), it.snapshot()) } }

	/** What is missing (saved by an older version) takes its initial value. */
	internal fun restore(all: JsonObject) = elements.forEach { it.restore(all.get(it.id()) as? JsonObject ?: JsonObject()) }
}
