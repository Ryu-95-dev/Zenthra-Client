package client.zenthra.ui

import net.minecraft.client.server.IntegratedServer
//? if <26.2 {
/*import net.minecraft.world.level.LevelSettings
*///?}
import client.zenthra.mixin.PrimaryLevelDataAccessor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.protocol.game.ServerboundChangeDifficultyPacket
import net.minecraft.network.protocol.game.ServerboundLockDifficultyPacket
import net.minecraft.server.MinecraftServer
//? if >=1.21.11
import net.minecraft.server.permissions.Permissions
import net.minecraft.util.HttpUtil
import net.minecraft.world.Difficulty
import net.minecraft.world.level.GameType
import net.minecraft.world.level.gamerules.GameRules
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.StatusTone
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.Toasts
import org.polyfrost.design.ui.theme.PolyTheme

/* After PolyPlus' world options, GPL-3.0, © Polyfrost. */

/** The world being played: its modes, its difficulty, its rules, and opening it to the network. Nothing changes before "Apply". */
internal class WorldOptionsPage(parent: Screen?) : ZenthraScreen(parent) {
	private val level = mc.level!!
	private val player = mc.player!!
	/** Null in someone else's world. */
	private val server = mc.singleplayerServer?.takeIf { it.isSingleplayerOwner(player.nameAndId()) }
//? if >=1.21.11 {
	private val allowed = server != null || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
//?} else {
/*	private val allowed = server != null || player.hasPermissions(2)
*///?}
	private val hardcore = level.levelData.isHardcore
	private val lockedBefore = level.levelData.isDifficultyLocked || hardcore
	private val commandsBefore = server?.worldData?.isAllowCommands ?: allowed
	private val worldModeBefore = server?.worldData?.gameType ?: GameType.SURVIVAL
	private val myModeBefore = mc.gameMode?.playerMode ?: GameType.SURVIVAL
	private val openBefore = server?.isPublished == true
	private val guestsBefore = server?.let(::guestsAllowed) ?: false
	private val rules = server?.let { Rules(rulesOf(it).copy(it.worldData.enabledFeatures())) }
	private val freePort = HttpUtil.getAvailablePort()

	private var difficulty by mutableStateOf(level.difficulty)
	private var locked by mutableStateOf(lockedBefore)
	private var commands by mutableStateOf(commandsBefore)
	private var worldMode by mutableStateOf(worldModeBefore)
	private var myMode by mutableStateOf(myModeBefore)
	private var opened by mutableStateOf(openBefore)
	private var port by mutableStateOf(if (openBefore) server!!.port.toString() else "")
	private var guests by mutableStateOf(guestsBefore)
	private val wrong = mutableStateMapOf<String, String>()

	private val modesFree get() = server != null && !hardcore && commands
	private val chosenPort get() = port.ifEmpty { null }?.toIntOrNull() ?: freePort
	private val portWrong get() = opened && !openBefore && port.isNotEmpty() && (chosenPort !in 1024..65535 || !HttpUtil.isPortAvailable(chosenPort))

	private fun apply() {
		if (locked && !lockedBefore) Confirm.ask(tr("zenthra.here.lock_title"), tr("zenthra.here.lock_warning", difficulty.displayName.string), tr("zenthra.here.lock"), ::send)
		else send()
	}

	private fun send() {
		val connection = mc.connection
		if (difficulty != level.difficulty) connection?.send(ServerboundChangeDifficultyPacket(difficulty))
		if (locked && !lockedBefore) connection?.send(ServerboundLockDifficultyPacket(true))
		if (server != null) {
			if (commands != commandsBefore) allow(server, commands)
//? if >=26.3 {
			if (worldMode != worldModeBefore) server.setWorldGameType(worldMode)
			if (myMode != myModeBefore) server.setPersonalGameType(myMode)
//?} elif >=26.2 {
/*			val mine = myMode
			if (worldMode != worldModeBefore) server.setWorldGameType(worldMode)
			if (mine != myModeBefore) server.execute { server.playerList.getPlayer(player.uuid)?.setGameMode(mine) }
*///?} else {
/*			val mode = worldMode
			val mine = myMode
			if (mode != worldModeBefore) server.execute { server.setDefaultGameType(mode) }
			if (mine != myModeBefore) server.execute { server.playerList.getPlayer(player.uuid)?.setGameMode(mine) }
*///?}
			if (rules != null && modesFree) server.execute { rules.apply(rulesOf(server), server) }
			if (opened && !openBefore) publish(server)
//? if >=26.2 {
			else if (!opened && openBefore) server.unpublishServer()
//?}
			else if (opened && guests != guestsBefore) letGuests(server, guests)
		}
		onClose()
	}

	private fun publish(server: IntegratedServer) {
//? if >=26.3 {
		val done = server.publishServer(MinecraftServer.MultiplayerScope.LAN, guests && commands, chosenPort)
//?} elif >=26.2 {
/*		val done = server.publishServer(MinecraftServer.MultiplayerScope.LAN, worldMode, guests && commands, chosenPort)
*///?} else {
/*		val done = server.publishServer(worldMode, guests && commands, chosenPort)
*///?}
		if (done) Toasts.show(tr("zenthra.here.opened", server.port), StatusTone.Success) else Toasts.show(tr("commands.publish.failed"), StatusTone.Danger)
	}

	@Composable
	override fun BoxScope.Content() {
		val ready = !portWrong && (wrong.isEmpty() || !modesFree)
		WorldFrame(tr("zenthra.here.title"), ::onClose, {
			TextButton(tr("gui.cancel"), ::onClose, style = ControlStyle.Ghost, size = ControlSize.Large)
			if (ready) Spacer(Modifier.weight(1f)) else Line(tr(if (portWrong) "zenthra.here.bad_port" else "zenthra.world.fix_rules"), Modifier.weight(1f), PolyTheme.current.error, PolyTheme.current.typography.small)
			TextButton(tr("zenthra.here.apply"), ::apply, style = ControlStyle.Primary, size = ControlSize.Large, enabled = ready && allowed)
		}) {
			Box(Modifier.weight(1f).fillMaxWidth()) {
				Scrolling {
					Modes()
					if (server != null) Network(server)
					if (rules != null) if (modesFree) RulesBlock(rules, wrong) else Block(tr("selectWorld.gameRules"), modeProblem())
				}
			}
		}
	}

	private fun modeProblem() = tr(if (hardcore) "zenthra.here.hardcore" else "zenthra.here.commands_first")

	@Composable
	private fun Modes() {
		val modes = listOf(GameType.SURVIVAL, GameType.CREATIVE, GameType.ADVENTURE, GameType.SPECTATOR)
		if (server != null) {
			Sheet { ToggleLine(tr("selectWorld.allowCommands"), commands, tr(if (hardcore) "zenthra.here.hardcore" else "zenthra.here.commands_about"), !hardcore) { on ->
				commands = on
				if (!on) {
					worldMode = worldModeBefore
					myMode = myModeBefore
				}
			} }
			Block(tr("zenthra.here.my_mode"), if (modesFree) null else modeProblem()) { Segmented(modes, myMode, { it.shortDisplayName.string }, modesFree) { myMode = it } }
			Block(tr("zenthra.here.world_mode"), if (modesFree) tr("zenthra.here.world_mode_about") else modeProblem()) { Segmented(modes, worldMode, { it.shortDisplayName.string }, modesFree) { worldMode = it } }
		}
		val free = allowed && !lockedBefore
		Block(tr("options.difficulty"), when {
			!allowed -> tr("zenthra.here.not_allowed")
			hardcore -> tr("zenthra.world.hardcore_difficulty")
			lockedBefore -> tr("zenthra.here.locked")
			else -> difficulty.info.string
		}) {
			Segmented(Difficulty.entries, difficulty, { it.displayName.string }, free) { difficulty = it }
			if (free) Sheet { ToggleLine(tr("zenthra.here.lock"), locked, tr("zenthra.here.lock_about")) { locked = it } }
		}
	}

	@Composable
	private fun Network(server: IntegratedServer) = Block(tr("zenthra.here.network"), if (openBefore) tr("zenthra.here.opened", server.port) else tr("zenthra.here.network_about")) {
//? if >=26.1 {
		val stuck = false
//?} else {
/*		val stuck = openBefore
*///?}
		Sheet {
			ToggleLine(tr("zenthra.here.open"), opened, tr(if (stuck) "zenthra.here.stuck" else "zenthra.here.open_about"), !stuck) { opened = it }
			Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
				Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
					Line(tr("zenthra.here.port"))
					Text(tr("zenthra.here.port_about"), color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
				}
				TextField(port, { text -> port = text.filter(Char::isDigit).take(5) }, Modifier.width(110.dp), enabled = opened && !openBefore, placeholder = "$freePort", invalid = portWrong, maxLength = 5)
			}
			ToggleLine(tr("zenthra.here.guests"), guests && commands && opened, tr("zenthra.here.guests_about"), opened && commands) { guests = it }
		}
	}

	private companion object {
//? if >=26.3 {
		fun rulesOf(server: MinecraftServer): GameRules = server.gameRules
		fun allow(server: IntegratedServer, on: Boolean) = server.setWorldAllowCommands(on)
		fun guestsAllowed(server: IntegratedServer): Boolean = server.guestCommandAccess
		fun letGuests(server: IntegratedServer, on: Boolean) = server.setGuestCommandAccess(on)
//?} elif >=26.2 {
/*		fun rulesOf(server: MinecraftServer): GameRules = server.gameRules
		fun allow(server: IntegratedServer, on: Boolean) = server.setWorldAllowCommands(on)
		fun guestsAllowed(server: IntegratedServer): Boolean = server.commandsAllowedForOtherPlayers()
		fun letGuests(server: IntegratedServer, on: Boolean) = server.setCommandsAllowedForOtherPlayers(on)
*///?} else {
/*		fun rulesOf(server: MinecraftServer): GameRules = server.overworld().gameRules
		fun guestsAllowed(server: IntegratedServer): Boolean = server.playerList.isAllowCommandsForAllPlayers

		fun letGuests(server: IntegratedServer, on: Boolean) = server.execute {
			server.playerList.setAllowCommandsForAllPlayers(on)
			tell(server)
		}

		fun allow(server: IntegratedServer, on: Boolean) = server.execute {
			val data = server.worldData as PrimaryLevelDataAccessor
			val old = data.`zenthra$settings`()
//? if >=26.1 {
/^			data.`zenthra$settings`(LevelSettings(old.levelName(), old.gameType(), old.difficultySettings(), on, old.dataConfiguration))
^///?} else {
			data.`zenthra$settings`(LevelSettings(old.levelName(), old.gameType(), old.hardcore(), old.difficulty(), on, old.gameRules(), old.dataConfiguration))
//?}
			tell(server)
		}

		fun tell(server: IntegratedServer) = server.playerList.players.forEach {
			server.playerList.sendPlayerPermissionLevel(it)
			server.commands.sendCommands(it)
		}
*///?}
	}
}
