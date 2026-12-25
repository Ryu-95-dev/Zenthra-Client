package client.zenthra.hud

import client.zenthra.Zenthra
import com.google.gson.JsonObject

/** Ready-made arrangements, and the player's own. */
internal object Presets {
	val READY: Map<String, List<String>> = linkedMapOf(
		"minimal" to listOf("fps", "coordinates"),
		"pvp" to listOf("fps", "ping", "cps", "keystrokes", "armor", "potions", "combo", "reach"),
		"competitive" to listOf("fps", "ping", "cps", "keystrokes", "armor", "potions"),
		"clean" to listOf("fps", "ping", "coordinates", "direction", "clock", "armor"),
		// The words are looked for online: only the player switches them on.
		"full" to Hud.elements.map { it.id() } - "lyrics" - "minimap" - "skyblock" - "chat_box",
	)

	fun apply(name: String) {
		val chosen = READY.getValue(name)
		for (element in Hud.elements) {
			element.reset()
			when (name) {
				// Only words on the game.
				"minimal" -> {
					element.background.set(0)
					element.shadow.set(true)
				}
				"competitive" -> {
					element.size.set(0.85)
					element.background.set(0x59101013)
					element.radius.set(2.0)
				}
				"clean" -> {
					element.background.set(0xB3101013.toInt())
					element.border.set(0x26FFFFFF)
					element.radius.set(8.0)
				}
			}
			element.setEnabled(element.id() in chosen)
		}
	}

	val mine: List<String> get() = Zenthra.presets().keySet().toList()

	fun save(name: String) {
		Zenthra.presets().add(name, Hud.snapshot())
		Zenthra.changed()
	}

	fun applyMine(name: String) {
		(Zenthra.presets().get(name) as? JsonObject)?.let(Hud::restore)
	}

	fun delete(name: String) {
		Zenthra.presets().remove(name)
		Zenthra.changed()
	}
}
