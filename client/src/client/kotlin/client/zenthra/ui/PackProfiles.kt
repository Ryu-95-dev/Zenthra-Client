package client.zenthra.ui

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Locale
import net.fabricmc.loader.api.FabricLoader

/* After PolyPlus' PackProfiles, GPL-3.0, © Polyfrost. */

internal class PackProfile(val name: String, val packs: List<String>)

internal object PackProfiles {
	private val gson = GsonBuilder().setPrettyPrinting().create()

	private val file: Path get() = FabricLoader.getInstance().gameDir.resolve("config").resolve("zenthra").resolve("pack-profiles.json")

	fun all(): List<PackProfile> = own()

	fun save(name: String, packs: List<String>): Boolean {
		val trimmed = name.trim()
		if (trimmed.isEmpty()) return true
		return write(own().filter { !it.name.equals(trimmed, ignoreCase = true) } + PackProfile(trimmed, packs))
	}

	fun exists(name: String): Boolean {
		val trimmed = name.trim()
		return own().any { it.name.equals(trimmed, ignoreCase = true) }
	}

	fun delete(profile: PackProfile): Boolean {
		return write(own().filter { it.name != profile.name })
	}

	fun rename(renames: Map<String, String>): Boolean {
		var ok = true
		val profiles = own()
		if (profiles.any { profile -> profile.packs.any { it in renames } }) {
			ok = write(profiles.map { profile -> PackProfile(profile.name, profile.packs.map { renames[it] ?: it }) })
		}
		return ok
	}

	private fun own(): List<PackProfile> {
		val root = runCatching { Files.newBufferedReader(file).use { JsonParser.parseReader(it) } }.getOrNull() as? JsonObject ?: return emptyList()
		val list = root.get("profiles") as? JsonArray ?: return emptyList()
		return list.mapNotNull { element ->
			val obj = element as? JsonObject ?: return@mapNotNull null
			val name = obj.get("name")?.takeIf { it.isJsonPrimitive }?.asString ?: return@mapNotNull null
			PackProfile(name, ids(obj.get("packs") as? JsonArray))
		}.sortedBy { it.name.lowercase(Locale.ROOT) }
	}

	private fun write(profiles: List<PackProfile>): Boolean {
		val list = JsonArray()
		for (profile in profiles) {
			val obj = JsonObject()
			obj.addProperty("name", profile.name)
			obj.add("packs", JsonArray().also { array -> profile.packs.forEach(array::add) })
			list.add(obj)
		}
		val root = JsonObject().also { it.add("profiles", list) }
		return writeJson(file, root)
	}

	private fun writeJson(target: Path, element: JsonElement): Boolean {
		var temp: Path? = null
		return try {
			val dir = target.toAbsolutePath().parent
			Files.createDirectories(dir)
			val created = Files.createTempFile(dir, target.fileName.toString(), ".tmp")
			temp = created
			Files.newBufferedWriter(created).use { gson.toJson(element, it) }
			try {
				Files.move(created, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
			} catch (_: AtomicMoveNotSupportedException) {
				Files.move(created, target, StandardCopyOption.REPLACE_EXISTING)
			}
			true
		} catch (_: Exception) {
			temp?.let { runCatching { Files.deleteIfExists(it) } }
			false
		}
	}

	private fun ids(array: JsonArray?): List<String> =
		array?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString }.orEmpty()
}
