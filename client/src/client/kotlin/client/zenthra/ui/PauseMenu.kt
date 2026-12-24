package client.zenthra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.gui.PlayerView
import client.zenthra.lobby.Scenes
import client.zenthra.lobby.StepBack
import client.zenthra.visual.PhotoCamera
import kotlinx.coroutines.delay
import net.minecraft.client.gui.GuiGraphicsExtractor
//? if <1.21.2 {
/*import com.mojang.realmsclient.RealmsMainScreen
import net.minecraft.client.gui.screens.GenericMessageScreen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.chat.Component
*///?}
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.achievement.StatsScreen
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.CommonComponents
import org.polyfrost.compose.composables.align
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.theme.PolyTheme

//? if >=26.1 {
//?} else {
/*import net.minecraft.client.gui.screens.ShareToLanScreen
*///?}

/**
 * Escape menu: the camera steps in front of the player, on the left; the actions are on the right.
 * Layout adapted from PolyPlus' StepBackScreen, GPL-3.0, © Polyfrost.
 */
class PauseMenu : ZenthraScreen(null) {
	private enum class Saving { NO, RUNNING, DONE, FAILED }

	private var outside by mutableStateOf(false)
	private var saving by mutableStateOf(Saving.NO)
	private var details by mutableStateOf("")
	private var player: PlayerView? = null

	override fun added() {
		super.added()
		outside = StepBack.enter()
	}

	override fun isPauseScreen() = true

	override fun blurAlpha() = if (!outside && Zenthra.UI.shows(Zenthra.UI.blur)) 1f else 0f

	override val underlay: ((GuiGraphicsExtractor) -> Unit)
		get() = { g -> if (!outside && width > height * 13 / 10) (player ?: PlayerView().also { player = it }).draw(g, width * 15 / 100, height * 18 / 100, width * 55 / 100, height * 88 / 100) }

	@Composable
	override fun BoxScope.Content() {
		LaunchedEffect(Unit) {
			while (true) {
				details = details()
				delay(WATCH)
			}
		}
		OverWorld {
			val ink = ink()
			if (outside) Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0.5f to ink.copy(alpha = 0f), 0.66f to ink.copy(alpha = 0.72f), 0.8f to ink.copy(alpha = 0.92f), 1f to ink.copy(alpha = 0.96f))))
			else Box(Modifier.fillMaxSize().background(ink.copy(alpha = 0.45f)))
		}
		Shades()
		TopBar(Page.GAME, this@PauseMenu) {
			BarButton(icon("settings"), tr("menu.options")) { options(this@PauseMenu) }
			FullscreenButton()
		}
		if (Zenthra.UI.shows(Zenthra.UI.media)) Box(Modifier.align(Alignment.BottomStart).padding(Layout.Margin)) { MediaCard(Modifier.width(Layout.Left), always = false) }
		BoxWithConstraints(Modifier.fillMaxSize()) {
			val narrow = maxWidth < 1300.dp
			val shown = reveal(160)
			Box(Modifier.align(Alignment.CenterEnd).padding(top = Layout.Bar, end = if (narrow) Layout.Margin else 72.dp).width(if (narrow) 340.dp else 400.dp).graphicsLayer { alpha = shown }) { OverWorld { Actions() } }
		}
	}

	@Composable
	private fun Actions() = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
		SectionHeader(tr(if (online()) "zenthra.menu.is_online" else "zenthra.menu.paused"), color = PolyTheme.accent)
		Line(place(), style = style(26, FontWeight.Medium))
		Line(details, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
		PlayButton(tr("menu.returnToGame"), Modifier.fillMaxWidth().padding(top = 14.dp).height(60.dp)) { onClose() }
		Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
			MenuRow(icon("settings"), tr("menu.options")) { options(this@PauseMenu) }
			MenuRow(icon("map"), tr("zenthra.here.title")) { open(WorldOptionsPage(this@PauseMenu)) }
			MenuRow(icon("trophy"), tr("gui.advancements")) { open(AdvancementsScreen(mc.player!!.connection.advancements, this@PauseMenu)) }
			MenuRow(icon("chart-no-axes-column"), tr("gui.stats")) { open(StatsScreen(this@PauseMenu, mc.player!!.stats)) }
			MenuRow(icon("server"), tr("zenthra.menu.servers"), enabled = mc.allowsMultiplayer()) { open(JoinMultiplayerScreen(this@PauseMenu)) }
			MenuRow(icon("users"), tr("zenthra.menu.others"), enabled = online()) { open(SocialInteractionsScreen(this@PauseMenu)) }
			if (PhotoCamera.allowed()) MenuRow(icon("image"), tr("zenthra.photo")) { open(PhotoMode(this@PauseMenu)) }
			MenuRow(icon("layout-grid"), tr("zenthra.gallery")) { open(GalleryScreen(this@PauseMenu)) }
			MenuRow(icon("camera"), tr(when (saving) {
				Saving.DONE -> "zenthra.scene.saved"
				Saving.FAILED -> "zenthra.scene.not_saved"
				else -> "zenthra.scene.save"
			}), enabled = saving == Saving.NO) { save() }
			// Not exactly a PauseScreen: Zenthra leaves this one alone.
			MenuRow(icon("box"), tr("zenthra.menu.classic")) { open(object : PauseScreen(true) {}) }
		}
		Divider(Modifier.fillMaxWidth().padding(vertical = 8.dp))
//? if >1.21.1 {
		MenuRow(icon("log-out"), CommonComponents.disconnectButtonLabel(mc.isLocalServer).string, danger = true) { disconnect() }
//?} else {
/*		MenuRow(icon("log-out"), (if (mc.isLocalServer) Component.translatable("menu.returnToMenu") else CommonComponents.GUI_DISCONNECT).string, danger = true) { disconnect() }
*///?}
	}

	/** Makes this place the scenery of the main menu. */
	private fun save() {
		saving = Saving.RUNNING
		Scenes.save(place()).whenCompleteAsync({ _, error ->
			if (error != null) Zenthra.LOG.warn("Décor non enregistré", error)
			saving = if (error == null) Saving.DONE else Saving.FAILED
		}, mc)
	}

	/** Like the game: an unfinished report is offered first. */
//? if >1.21.1 {
	private fun disconnect() = mc.reportingContext.draftReportHandled(mc, this, { mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE) }, true)
//?} else {
/*	private fun disconnect() = mc.reportingContext.draftReportHandled(mc, this, ::leave, true)

	/^* Same steps as the game's own menu. ^/
	private fun leave() {
		val alone = mc.isLocalServer
		val realm = mc.currentServer?.isRealm == true
		mc.level?.disconnect()
		if (alone) mc.disconnect(GenericMessageScreen(Component.translatable("menu.savingLevel"))) else mc.disconnect()
		val title = TitleScreen()
		open(if (alone) title else if (realm) RealmsMainScreen(title) else JoinMultiplayerScreen(title))
	}
*///?}

	/** On a server, or in a world opened to friends. */
	private fun online() = mc.singleplayerServer?.isPublished ?: true

	/** Name of the world or of the server. */
	private fun place(): String = mc.singleplayerServer?.worldData?.levelName ?: mc.currentServer?.name ?: tr("menu.multiplayer")

	private fun details(): String {
		val line = mutableListOf("${mc.fps} FPS")
		val connection = mc.connection
		if (online() && connection != null) {
			line += tr("zenthra.menu.online", connection.onlinePlayers.size)
			val latency = mc.player?.let { connection.getPlayerInfo(it.uuid) }?.latency ?: 0
			if (latency > 0) line += "$latency ms"
		}
		return line.joinToString(" · ")
	}
}
