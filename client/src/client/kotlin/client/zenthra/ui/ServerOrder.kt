package client.zenthra.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import client.zenthra.Zenthra
import client.zenthra.core.Json
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.multiplayer.ServerData

/** How the servers are sorted; {@code MINE} is the order of the game's own list. */
internal enum class ServerSort {
	MINE, NAME, PLAYERS, PING;

	val label get() = tr("zenthra.servers.sort." + name.lowercase())
}

/** The favourite servers, by address, and the order of the list. The game's own file has no room for them. */
internal object ServerOrder {
	private val file = FabricLoader.getInstance().configDir.resolve("zenthra/servers.json")
	private var favorites by mutableStateOf(emptySet<String>())
	private var chosen by mutableStateOf(ServerSort.MINE)

	init {
		try {
			val json = JsonParser.parseString(Files.readString(file)).asJsonObject
			favorites = json.getAsJsonArray("favorites").map { it.asString }.toSet()
			chosen = ServerSort.entries.firstOrNull { it.name == Json.text(json, "sort", "") } ?: ServerSort.MINE
		} catch (first: NoSuchFileException) {
			// No favourite yet.
		} catch (e: Exception) {
			Zenthra.LOG.warn("Serveurs favoris illisibles", e)
		}
	}

	var sort: ServerSort
		get() = chosen
		set(value) {
			chosen = value
			save()
		}

	private fun key(address: String) = address.trim().lowercase()

	fun favorite(server: ServerData) = key(server.ip) in favorites

	fun toggle(server: ServerData) {
		val key = key(server.ip)
		favorites = if (key in favorites) favorites - key else favorites + key
		save()
	}

	/** The star follows a server whose address was corrected. */
	fun moved(from: String, to: String) {
		if (key(from) == key(to) || key(from) !in favorites) return
		favorites = favorites - key(from) + key(to)
		save()
	}

	/** The favourites first. Servers that did not answer go last where the order needs their answer. */
	fun sorted(servers: List<ServerData>): List<ServerData> {
		fun answered(server: ServerData) = server.state() == ServerData.State.SUCCESSFUL
		val order: Comparator<ServerData>? = when (sort) {
			ServerSort.MINE -> null
			ServerSort.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
			ServerSort.PLAYERS -> compareByDescending { if (answered(it)) it.players?.online() ?: 0 else -1 }
			ServerSort.PING -> compareBy { if (answered(it)) it.ping else Long.MAX_VALUE }
		}
		return (if (order == null) servers else servers.sortedWith(order)).sortedByDescending(::favorite)
	}

	private fun save() {
		runCatching {
			Files.createDirectories(file.parent)
			Files.writeString(file, JsonObject().apply {
				add("favorites", JsonArray().apply { favorites.sorted().forEach { add(it) } })
				addProperty("sort", chosen.name)
			}.toString())
		}.onFailure { Zenthra.LOG.warn("Serveurs favoris non enregistrés", it) }
	}
}
