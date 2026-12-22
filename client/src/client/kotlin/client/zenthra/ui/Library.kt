package client.zenthra.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import client.zenthra.Zenthra
import com.mojang.realmsclient.RealmsMainScreen
import net.minecraft.SharedConstants
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.ManageServerScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.ServerList
import net.minecraft.client.multiplayer.ServerStatusPinger
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.network.chat.Component
import net.minecraft.server.network.EventLoopGroupHolder
import net.minecraft.util.Util
import net.minecraft.world.level.storage.LevelStorageException
import net.minecraft.world.level.storage.LevelSummary
import java.net.UnknownHostException
import java.nio.file.Files
import java.text.DateFormat
import java.util.Date

/** One world of the player, with its picture. */
internal class World(val summary: LevelSummary, val icon: ByteArray?) {
	val id: String = summary.levelId
	val name: String = summary.levelName
	val played: String = dates.format(Date(summary.lastPlayed))
	val about: String = summary.info.string

	private companion object {
		val dates: DateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
	}
}

/** The worlds and servers of the player. Reading, pinging and joining are those of the game. */
internal class Library(private val screen: Screen) {
	/** Null: being read. */
	var worlds by mutableStateOf<List<World>?>(null)
		private set
	var servers by mutableStateOf<List<ServerData>>(emptyList())
		private set
	/** Changes with the state of the servers, which the game's own object does not announce. */
	var pings by mutableIntStateOf(0)
		private set
	private var list: ServerList? = null
	private val pinger = ServerStatusPinger()
	private val waiting = HashMap<ServerData, Long>()

	val world: World? get() = worlds?.let { all -> all.firstOrNull { it.id == chosenWorld } ?: all.firstOrNull() }
	val server: ServerData? get() = if (mc.allowsMultiplayer()) servers.firstOrNull { it.ip == chosenServer } ?: servers.firstOrNull() else null

	fun load() {
		list = ServerList(mc).also { it.load() }
		show()
		worlds = null
		try {
			val source = mc.levelSource
			source.loadLevelSummaries(source.findLevelCandidates()).thenApplyAsync({ found ->
				found.sorted().map { World(it, picture(it)) }
			}, Util.ioPool()).whenCompleteAsync({ found, error ->
				if (error != null) Zenthra.LOG.warn("Mondes illisibles", error)
				worlds = found ?: emptyList()
			}, mc)
		} catch (e: LevelStorageException) {
			Zenthra.LOG.warn("Mondes illisibles", e)
			worlds = emptyList()
		}
	}

	private fun picture(world: LevelSummary): ByteArray? = runCatching { world.icon?.takeIf { Files.isRegularFile(it) }?.let(Files::readAllBytes) }.getOrNull()

	private fun show() {
		servers = list!!.let { all -> List(all.size()) { all.get(it) } }
	}

	// ---- Worlds

	fun play(world: World) = mc.createWorldOpenFlows().openWorld(world.id) { open(screen) }

	fun create() = CreateWorldScreen.openFresh(mc) { open(screen) }

	/** The game's page: name, backup, optimisation… */
	fun edit(world: World) {
		try {
			val access = mc.levelSource.validateAndCreateAccess(world.id)
			open(EditWorldScreen.create(mc, access) {
				access.safeClose()
				open(screen)
			})
		} catch (e: Exception) {
			Zenthra.LOG.warn("Monde impossible à modifier", e)
		}
	}

	fun delete(world: World) {
		try {
			mc.levelSource.createAccess(world.id).use { it.deleteLevel() }
		} catch (e: Exception) {
			Zenthra.LOG.warn("Monde impossible à supprimer", e)
		}
		load()
	}

	// ---- Servers

	fun join(server: ServerData) {
		// The game's warning about online play, until the player has accepted it.
		if (!mc.options.skipMultiplayerWarning) open(SafetyScreen(screen))
		else ConnectScreen.startConnecting(screen, mc, ServerAddress.parseString(server.ip), server, false, null)
	}

	/** The game's own list: local network, direct connection. */
	fun more() = open(if (mc.options.skipMultiplayerWarning) JoinMultiplayerScreen(screen) else SafetyScreen(screen))

	fun realms() = open(RealmsMainScreen(screen))

	fun add() {
		val server = ServerData("", "", ServerData.Type.OTHER)
		open(ManageServerScreen(screen, Component.translatable("manageServer.add.title"), { yes ->
			if (yes) list!!.apply {
				add(server, false)
				save()
				chosenServer = server.ip
			}
			open(screen)
		}, server))
	}

	fun edit(server: ServerData) {
		val copy = ServerData(server.name, server.ip, ServerData.Type.OTHER).also { it.copyFrom(server) }
		open(ManageServerScreen(screen, Component.translatable("manageServer.edit.title"), { yes ->
			if (yes) {
				server.name = copy.name
				server.ip = copy.ip
				server.copyFrom(copy)
				list!!.save()
			}
			open(screen)
		}, copy))
	}

	fun delete(server: ServerData) {
		list!!.apply {
			remove(server)
			save()
		}
		show()
	}

	/** Same steps as the game's own server list. */
	fun ping(server: ServerData) {
		if (server.state() != ServerData.State.INITIAL) return
		server.setState(ServerData.State.PINGING)
		waiting[server] = Util.getMillis()
		Util.ioPool().execute {
			try {
				pinger.pingServer(server, {}, {
					val same = server.protocol == SharedConstants.getCurrentVersion().protocolVersion()
					state(server, if (same) ServerData.State.SUCCESSFUL else ServerData.State.INCOMPATIBLE)
				}, EventLoopGroupHolder.remote(mc.options.useNativeTransport()))
			} catch (e: UnknownHostException) {
				state(server, ServerData.State.UNREACHABLE)
			} catch (e: Exception) {
				state(server, ServerData.State.UNREACHABLE)
				Zenthra.LOG.warn("Serveur injoignable : {}", e.javaClass.simpleName)
			}
		}
	}

	private fun state(server: ServerData, state: ServerData.State) = mc.execute {
		server.setState(state)
		pings++
	}

	fun tick() {
		pinger.tick()
		// The game never says when a server that accepted the connection then stays silent.
		waiting.entries.removeIf { (server, since) ->
			val silent = server.state() == ServerData.State.PINGING && Util.getMillis() - since > SILENCE
			if (silent) state(server, ServerData.State.UNREACHABLE)
			silent || server.state() != ServerData.State.PINGING
		}
	}

	fun close() = pinger.removeAll()

	/** Kept between two visits. */
	companion object {
		private const val SILENCE = 15_000L
		var multiplayer by mutableStateOf(false)
		var chosenWorld by mutableStateOf("")
		var chosenServer by mutableStateOf("")
	}
}
