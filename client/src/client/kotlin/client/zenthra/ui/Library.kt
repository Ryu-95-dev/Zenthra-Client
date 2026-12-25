package client.zenthra.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import client.zenthra.PlayTime
import client.zenthra.Zenthra
import client.zenthra.core.PlayLog
import client.zenthra.lobby.Lobby
import com.mojang.realmsclient.RealmsMainScreen
import java.net.UnknownHostException
import java.nio.file.Files
import java.text.DateFormat
import java.util.Date
import net.minecraft.SharedConstants
import net.minecraft.client.gui.screens.AlertScreen
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.ServerList
import net.minecraft.client.multiplayer.ServerStatusPinger
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
//? if >=1.21.11
import net.minecraft.server.network.EventLoopGroupHolder
import net.minecraft.util.Util
import net.minecraft.world.level.GameType
import net.minecraft.world.level.storage.LevelResource
import net.minecraft.world.level.storage.LevelStorageException
import net.minecraft.world.level.storage.LevelSummary
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.design.ui.components.MenuAction

/** One world of the player, with its picture. */
internal class World(val summary: LevelSummary, val icon: ByteArray?) {
	val id: String = summary.levelId
	val name: String = summary.levelName
	val played: String = dates.format(Date(summary.lastPlayed))
	val about: String = summary.info.string
	/** A damaged world has no settings to read. */
	private val readable = summary.javaClass == LevelSummary::class.java
	val mode: GameType? = if (readable) summary.gameMode else null
	val hardcore = readable && summary.isHardcore
	val cheats = readable && summary.hasCommands()
	val version: String = summary.worldVersionName.string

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
	/** Time played, by place. */
	var log by mutableStateOf(PlayTime.LOG.of(PlayTime.player()))
		private set
	private var list: ServerList? = null
	private val pinger = ServerStatusPinger()
	private val waiting = HashMap<ServerData, Long>()

	val world: World? get() = worlds?.let { all -> all.firstOrNull { it.id == chosenWorld } ?: all.firstOrNull() }
	fun spot(world: World): PlayLog.Spot? = log.spots()[PlayLog.WORLD + world.id]
	fun spot(server: ServerData): PlayLog.Spot? = log.spots()[PlayLog.SERVER + server.ip.trim().lowercase()]
	/** The servers played, the last one first. */
	val recent: List<ServerData> get() = servers.filter { spot(it) != null }.sortedByDescending { spot(it)!!.last }
	val server: ServerData? get() = if (mc.allowsMultiplayer()) servers.firstOrNull { it.ip == chosenServer } ?: servers.firstOrNull() else null

	fun load() {
		log = PlayTime.LOG.of(PlayTime.player())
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

	fun refresh() {
		pinger.removeAll()
		waiting.clear()
		load()
	}

	private fun picture(world: LevelSummary): ByteArray? = runCatching { world.icon?.takeIf { Files.isRegularFile(it) }?.let(Files::readAllBytes) }.getOrNull()

	private fun show() {
		servers = list!!.let { all -> List(all.size()) { all.get(it) } }
	}

	// ---- Worlds

	fun play(world: World) = Lobby.depart { mc.createWorldOpenFlows().openWorld(world.id) { open(screen) } }

//? if >1.21.1 {
	fun create() = CreateWorldScreen.openFresh(mc) { open(screen) }
//?} else {
/*	fun create() = CreateWorldScreen.openFresh(mc, screen)
*///?}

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

	fun backup(world: World) {
		try {
			val access = mc.levelSource.validateAndCreateAccess(world.id)
//? if >=26.1 {
			EditWorldScreen.makeBackupAndShowToast(access).whenCompleteAsync({ _, _ -> access.safeClose() }, mc)
//?} else {
/*			access.use { EditWorldScreen.makeBackupAndShowToast(it) }
*///?}
		} catch (e: Exception) {
			Zenthra.LOG.warn("Monde impossible à sauvegarder", e)
		}
	}

	/** The game's creation page, filled with the settings of this world. */
	fun recreate(world: World) {
		val back = Runnable { open(screen) }
		try {
			mc.levelSource.validateAndCreateAccess(world.id).use { access ->
				val recreated = mc.createWorldOpenFlows().recreateWorldData(access)
				val packs = CreateWorldScreen.createTempDataPackDirFromExistingWorld(access.getLevelPath(LevelResource.DATAPACK_DIR), mc)
				recreated.second.validate()
//? if >1.21.1 {
				val from = back
//?} else {
/*				val from = screen
*///?}
				val next = { open(CreateWorldScreen.createFromExisting(mc, from, recreated.first, recreated.second, packs)) }
				if (!recreated.second.options().isOldCustomizedWorld) next()
				else open(ConfirmScreen({ yes -> if (yes) next() else back.run() }, Component.translatable("selectWorld.recreate.customized.title"),
					Component.translatable("selectWorld.recreate.customized.text"), CommonComponents.GUI_PROCEED, CommonComponents.GUI_CANCEL))
			}
		} catch (e: Exception) {
			Zenthra.LOG.warn("Monde impossible à recréer", e)
			open(AlertScreen(back, Component.translatable("selectWorld.recreate.error.title"), Component.translatable("selectWorld.recreate.error.text")))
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

	/** At once, as in PolyPlus: the game's warning about online play would lead to its own list instead of the server. */
	fun join(server: ServerData) = Lobby.depart { ConnectScreen.startConnecting(screen, mc, ServerAddress.parseString(server.ip), server, false, null) }

	/** The game's own list: local network, direct connection. Not exactly a JoinMultiplayerScreen: Zenthra leaves this one alone. */
	fun more() = open(object : JoinMultiplayerScreen(screen) {})

	/** A window of Zenthra over the menu. */
	var dialog by mutableStateOf<(@Composable () -> Unit)?>(null)
		private set

	fun direct() {
		dialog = { DirectDialog(this) { dialog = null } }
	}

	/** Like the game: the address is remembered among the hidden servers. */
	fun joinAt(address: String) {
		mc.options.lastMpIp = address
		mc.options.save()
		join(list!!.get(address) ?: ServerData(tr("selectServer.defaultName"), address, ServerData.Type.OTHER).also {
			list!!.add(it, true)
			list!!.save()
		})
	}

	fun realms() = open(RealmsMainScreen(screen))

	fun add() {
		dialog = { ServerDialog(this, null) { dialog = null } }
	}

	fun edit(server: ServerData) {
		dialog = { ServerDialog(this, server) { dialog = null } }
	}

	/** {@code server}: null for a new one. */
	fun save(server: ServerData?, name: String, address: String, packs: ServerData.ServerPackStatus) {
		val saved = server ?: ServerData(name, address, ServerData.Type.OTHER)
		if (saved.ip != address) saved.setState(ServerData.State.INITIAL)
		ServerOrder.moved(saved.ip, address)
		saved.name = name
		saved.ip = address
		saved.resourcePackStatus = packs
		if (server == null) list!!.add(saved, false)
		list!!.save()
		chosenServer = address
		show()
		ping(saved)
	}

	fun delete(server: ServerData) {
		list!!.apply {
			remove(server)
			save()
		}
		show()
	}

	/** One place up or down among the servers shown next to it: the favourites stay together. */
	fun move(server: ServerData, by: Int) {
		val other = neighbour(server, by) ?: return
		list!!.apply {
			swap(servers.indexOf(server), servers.indexOf(other))
			save()
		}
		show()
	}

	fun neighbour(server: ServerData, by: Int): ServerData? {
		if (ServerOrder.sort != ServerSort.MINE) return null
		val shown = ServerOrder.sorted(servers)
		return shown.getOrNull(shown.indexOf(server) + by)?.takeIf { ServerOrder.favorite(it) == ServerOrder.favorite(server) }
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
//? if >=1.21.11 {
				}, EventLoopGroupHolder.remote(mc.options.useNativeTransport()))
//?} else {
/*				})
*///?}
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

internal fun Library.askDelete(world: World) =
	Confirm.ask(tr("zenthra.menu.delete_world", world.name), tr("zenthra.menu.delete_warning"), tr("zenthra.menu.delete"), { delete(world) }, icon = icon("trash"))

internal fun Library.askDelete(server: ServerData) =
	Confirm.ask(tr("zenthra.menu.delete_server", server.name), server.ip, tr("zenthra.menu.delete"), { delete(server) }, icon = icon("trash"))

internal fun Library.actions(world: World): List<MenuAction> = listOf(
	MenuAction(tr("zenthra.menu.play"), { play(world) }, icon = icon("play"), enabled = world.summary.primaryActionActive()),
	MenuAction(tr("zenthra.menu.edit"), { edit(world) }, icon = icon("pencil"), enabled = world.summary.canEdit()),
	MenuAction(tr("zenthra.menu.backup"), { backup(world) }, icon = "copy", enabled = world.summary.canEdit()),
	MenuAction(tr("zenthra.menu.recreate"), { recreate(world) }, icon = "refresh", enabled = world.summary.canRecreate()),
	MenuAction(tr("zenthra.menu.delete"), { askDelete(world) }, icon = icon("trash"), enabled = world.summary.canDelete(), danger = true),
)

internal fun Library.actions(server: ServerData): List<MenuAction> = listOf(
	MenuAction(tr("zenthra.menu.play"), { join(server) }, icon = icon("play")),
	ServerOrder.favorite(server).let { MenuAction(tr(if (it) "zenthra.servers.unstar" else "zenthra.servers.star"), { ServerOrder.toggle(server) }, icon = if (it) "star-filled" else "star") },
	MenuAction(tr("zenthra.servers.up"), { move(server, -1) }, icon = "up", enabled = neighbour(server, -1) != null),
	MenuAction(tr("zenthra.servers.down"), { move(server, 1) }, icon = "down", enabled = neighbour(server, 1) != null),
	MenuAction(tr("zenthra.menu.edit"), { edit(server) }, icon = icon("pencil")),
	MenuAction(tr("zenthra.menu.delete"), { askDelete(server) }, icon = icon("trash"), danger = true),
)
