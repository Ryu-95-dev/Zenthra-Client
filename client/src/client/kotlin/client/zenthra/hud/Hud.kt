package client.zenthra.hud

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import client.zenthra.core.Module
import client.zenthra.core.Modules
import client.zenthra.core.Setting
import client.zenthra.ui.Engine
import client.zenthra.ui.HudEditor
import client.zenthra.ui.Look
import client.zenthra.ui.mc
import com.google.gson.JsonObject
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement as FabricElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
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

		override fun changed() {
			Hud.scale = scale.get().toFloat()
		}
	}

	private val ID = Identifier.fromNamespaceAndPath("zenthra", "hud")

	internal var scale by mutableFloatStateOf(1f)
	private var revision by mutableIntStateOf(0)

	@JvmField val shared = Shared()
	private val potions = Potions()
	@JvmField val stopwatch = Stopwatch()
	@JvmField val crosshair = Crosshair()
	@JvmField val lyrics = LyricsHud()
	@JvmField val floating = FloatingLyrics()

	@JvmField val elements: List<HudElement> = listOf(Fps(), Ping(), Cps(), Keystrokes(), Armor(), potions, Coordinates(), Direction(), Combo(), Reach(), Clock(), stopwatch, Memory(), Server(), Inventory(), MusicHud(), lyrics)

	/** The ones switched on. Compose state. */
	internal val shown: List<HudElement> get() {
		revision
		return elements.filter { it.enabled() }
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

	internal fun changed() {
		active = elements.filter { it.enabled() }
		revision++
	}

	@JvmStatic
	fun register(modules: Modules) {
		elements.forEach(modules::add)
		modules.add(crosshair)
		modules.add(floating)
		modules.add(shared)
		ClientTickEvents.END_CLIENT_TICK.register {
			// For the editor, which is not drawn here.
			measure()
			Fights.tick()
		}
		Fights.listen()
		// Both versions call it differently.
//? if >=26.1 {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ID) { g -> draw(g) }
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS) { game -> FabricElement { g -> if (!potions.replacesGame()) game.extractRenderState(g) } }
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR) { game -> FabricElement { g -> if (ownCrosshair()) crosshair.draw(g) else game.extractRenderState(g) } }
//?} else {
/*		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ID) { g, _ -> draw(g) }
		HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS) { game -> FabricElement { g, time -> if (!potions.replacesGame()) game.render(g, time) } }
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR) { game -> FabricElement { g, time -> if (ownCrosshair()) crosshair.draw(g) else game.render(g, time) } }
*///?}
	}

	private fun ownCrosshair() = crosshair.enabled() && !mc.debugOverlay.showDebugScreen() && mc.player?.isSpectator == false

	private fun draw(g: GuiGraphicsExtractor) {
		if (active.isEmpty() || hidden() || mc.gui.screen() is HudEditor || shared.debug.get() && mc.debugOverlay.showDebugScreen()) return
		Look.refresh()
		measure()
		for (element in active) element.frame()
		layer.draw(g)
	}

	/** F1. */
	internal fun hidden() =
//? if >=26.1 {
		mc.gui.hud.isHidden
//?} else {
/*		mc.options.hideGui
*///?}

	// ---- Arrangements

	internal fun snapshot() = JsonObject().also { all -> elements.forEach { all.add(it.id(), it.snapshot()) } }

	/** What is missing (saved by an older version) takes its initial value. */
	internal fun restore(all: JsonObject) = elements.forEach { it.restore(all.get(it.id()) as? JsonObject ?: JsonObject()) }
}
