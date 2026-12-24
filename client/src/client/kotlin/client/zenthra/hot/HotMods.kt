package client.zenthra.hot

import client.zenthra.Zenthra
import client.zenthra.ui.OtherMods
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import net.fabricmc.fabric.impl.base.event.EventFactoryImpl
import net.fabricmc.loader.api.FabricLoader

/**
 * The mods that can be switched off and on while the game runs. Two ways, both without unloading anything, which no Fabric mod can do:
 * [Gates] keep its code from doing anything, or the mod has a setting for it. All the others wait for the next start.
 */
internal object HotMods {
	private val file = FabricLoader.getInstance().configDir.resolve("zenthra/mods.json")
	/** With what to come back to: the value of the mod's own setting. */
	private val off = LinkedHashMap<String, Int>()

	/** To be called once the game has started: the mods have read their settings. */
	fun start() {
		if (Files.isRegularFile(file)) runCatching {
			for ((id, value) in JsonParser.parseString(Files.readString(file)).asJsonObject.getAsJsonObject("off").entrySet()) off[id] = value.asInt
		}.onFailure { Zenthra.LOG.warn("mods.json illisible", it) }
		for (id in off.keys) if (gated(id)) Gates.set(id, true)
		if (off.keys.any(::gated)) EventFactoryImpl.invalidate()
	}

	private fun gated(id: String) = FabricLoader.getInstance().isModLoaded(id) && Gates.has(id)

	fun can(id: String) = gated(id) || OtherMods.of(id) != null

	/** For those that [can]. */
	fun isOn(id: String) = if (gated(id)) id !in off else OtherMods.of(id)?.now != 0

	fun set(id: String, on: Boolean) {
		if (!can(id) || isOn(id) == on) return
		if (gated(id)) {
			if (on) off.remove(id) else off[id] = 1
			Gates.set(id, !on)
			EventFactoryImpl.invalidate()
		} else {
			val setting = OtherMods.of(id)!!
			if (on) setting.choose(off.remove(id) ?: setting.full)
			else {
				off[id] = setting.now
				setting.choose(0)
			}
		}
		save()
	}

	private fun save() {
		runCatching {
			val json = JsonObject().apply { add("off", JsonObject().apply { off.forEach(::addProperty) }) }
			Files.createDirectories(file.parent)
			Files.writeString(file, json.toString())
		}.onFailure { Zenthra.LOG.warn("mods.json non écrit", it) }
	}

}
