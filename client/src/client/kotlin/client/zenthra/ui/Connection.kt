package client.zenthra.ui

import client.zenthra.mixin.DisconnectedScreenAccessor
import client.zenthra.mixin.ConnectScreenAccessor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.lobby.Lobby
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.DisconnectedScreen
import net.minecraft.client.gui.screens.GenericMessageScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.util.Util
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.minecraft.hud.HudLayer
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme

/* Going into a world or onto a server. After PolyPlus' ConnectingScreen, ConnectionCard, StatusMessageScreen and DisconnectedShellScreen, GPL-3.0, © Polyfrost. */

/** Behind the loading cards, once the scenery is gone. */
private const val NIGHT = 0xFF0B1013.toInt()
/** Connecting, encrypting, joining, landing, terrain. */
private const val STEPS = 5

/** Nothing behind, unless the scenery is kept for a server. */
private fun Screen.night(ctx: GuiGraphicsExtractor): Boolean {
	if (!Lobby.held()) ctx.fill(0, 0, width, height, NIGHT)
	return true
}

/** Where the player is going. {@code server}: null for a world. */
internal class Place(val title: String, val address: String?, val server: ServerData?)

/** The server the game was last asked to join. */
object Destination {
	private var server: ServerData? = null
	private var address = ""

	@JvmStatic
	fun note(server: ServerData?, address: ServerAddress) {
		this.server = server
		this.address = server?.ip ?: if (address.port == 25565) address.host else "${address.host}:${address.port}"
	}

	/** The connection screen is already open. */
	@JvmStatic
	fun connecting(): Boolean = mc.gui.screen() is ConnectingPage

	internal fun server() = server

	internal fun place(): Place {
		val hidden = mc.options.hideServerAddress
		val name = server?.name?.trim().orEmpty()
		val named = name.isNotEmpty() && name != tr("selectServer.defaultName") && !name.equals(address, true)
		return Place(if (named) name else if (hidden) tr("zenthra.join.server") else address, address.takeIf { named && !hidden }, server)
	}
}

@Composable
private fun BoxScope.Card(place: Place, content: @Composable ColumnScope.() -> Unit, actions: (@Composable ColumnScope.() -> Unit)? = null) {
	Column(Modifier.align(Alignment.Center).padding(24.dp).width(420.dp).panel().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
		if (place.server?.iconBytes != null) {
			Picture(place.server.iconBytes, "globe", 64.dp)
			Spacer(Modifier.height(16.dp))
		}
		Text(place.title, style = PolyTheme.current.typography.titleMedium.copy(textAlign = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
		if (place.address != null) Line(place.address, Modifier.padding(top = 4.dp), PolyTheme.current.mutedText, PolyTheme.current.typography.small)
		Spacer(Modifier.height(20.dp))
		content()
		if (actions != null) {
			Spacer(Modifier.height(24.dp))
			Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), content = actions)
		}
	}
}

/** {@code progress}: of this step, null when nobody knows it. */
@Composable
private fun Progress(label: String, step: Int, total: Int, progress: Float?) {
	val theme = PolyTheme.current
	val shape = PolyTheme.shape(2.dp)
	val motion = Zenthra.UI.animations.get()
	Text(label, color = theme.textColorSecondary, style = theme.typography.body.copy(textAlign = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
	Spacer(Modifier.height(12.dp))
	val fill by animateFloatAsState(((step + (progress ?: 1f)) / total).coerceIn(0f, 1f), tween(if (motion) 300 else 0))
	val done by animateFloatAsState((step.toFloat() / total).coerceIn(0f, 1f), tween(if (motion) 300 else 0))
	Box(Modifier.fillMaxWidth().height(3.dp).clip(shape).background(theme.componentBackground)) {
		val pulse = if (progress != null || !motion) 1f else rememberInfiniteTransition().animateFloat(1f, 0.35f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse)).value
		Box(Modifier.fillMaxHeight().fillMaxWidth(fill).graphicsLayer { alpha = pulse }.background(theme.accentBrush, shape))
		if (progress == null) Box(Modifier.fillMaxHeight().fillMaxWidth(done).background(theme.accentBrush, shape))
	}
}

/** The scenery held under a card: a little darker, and a card that rises. */
@Composable
private fun BoxScope.Held(landing: Boolean, card: @Composable BoxScope.() -> Unit) {
	val shown = reveal(300)
	val covered by animateFloatAsState(if (landing) 1f else 0f, tween(400))
	OverWorld { Box(Modifier.fillMaxSize().background(ink().copy(alpha = maxOf(shown * 0.22f, covered)))) }
	Box(Modifier.fillMaxSize().graphicsLayer {
		val risen = ((shown - 0.35f) / 0.65f).coerceIn(0f, 1f)
		alpha = risen
		translationY = (1 - risen) * 14.dp.toPx()
	}, content = card)
}

/** The game connects; this shows how far it is. */
internal class ConnectingPage(private val game: ConnectScreen) : ZenthraScreen(null) {
	private val access = game as ConnectScreenAccessor
	val place = Destination.place()
	private var step by mutableIntStateOf(0)
	private var label by mutableStateOf("")
	private var landing by mutableStateOf(false)
	private var leaving = false
	private var said = 0L

	init {
		read()
	}

	override val hold get() = true

	override fun shouldCloseOnEsc() = false

	override fun extractBeneathBlur(ctx: GuiGraphicsExtractor) = night(ctx)

	override fun tick() {
		super.tick()
		if (leaving) {
			if (Lobby.whitedOut()) open(access.`zenthra$parent`())
			return
		}
		game.tick()
		read()
		if (Util.getMillis() - said > 2000) {
			said = Util.getMillis()
			mc.narrator.saySystemNow(Component.translatable("narrator.joining"))
		}
	}

	private fun read() {
		val status = access.`zenthra$status`()
		when ((status.contents as? TranslatableContents)?.key) {
			"connect.connecting", "connect.transferring" -> step = if (access.`zenthra$connection`() != null || access.`zenthra$channel`() != null) 1 else 0
			"connect.authorizing", "connect.encrypting", "connect.negotiating" -> step = 2
			"connect.joining" -> {
				step = 3
				if (access.`zenthra$connection`()?.packetListener is ClientConfigurationPacketListenerImpl) landing = true
			}
		}
		label = status.string.ifBlank { label }
	}

	/** Same steps as the game's button. */
	private fun cancel() {
		if (leaving) return
		synchronized(game) {
			access.`zenthra$abort`(true)
			access.`zenthra$channel`()?.cancel(true)
			access.`zenthra$channel`(null)
			access.`zenthra$connection`()?.disconnect(ConnectScreen.ABORT_CONNECTION)
		}
		leaving = true
		Lobby.whiteOut()
	}

	@Composable
	override fun BoxScope.Content() = Held(landing) {
		Card(place, { Progress(label, step, STEPS, null) }) { TextButton(tr("gui.cancel"), ::cancel, style = ControlStyle.Secondary, size = ControlSize.Large, fillWidth = true) }
	}
}

/** The connection was refused or lost. */
internal class DisconnectedPage(private val game: DisconnectedScreen) : ZenthraScreen(null) {
	private val access = game as DisconnectedScreenAccessor
	private val server = Destination.server()
	private var leaving = false

	override val hold get() = true

	override fun shouldCloseOnEsc() = false

	override fun tick() {
		super.tick()
		if (leaving && Lobby.whitedOut()) open(if (mc.allowsMultiplayer()) access.`zenthra$parent`() else TitleScreen())
	}

	private fun leave() {
		leaving = true
		Lobby.whiteOut()
	}

	@Composable
	override fun BoxScope.Content() = Held(false) {
		val details = access.`zenthra$details`()
		Card(Place(game.title.string, server?.let { Destination.place().title }, server), {
			ScrollContainer(rememberScrollState(), Modifier.heightIn(max = 300.dp)) { Text(details.reason().string, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.body.copy(textAlign = TextAlign.Center)) }
		}) {
			details.bugReportLink().orElse(null)?.let { link -> Action(tr("gui.report_to_server")) { ConfirmLinkScreen.confirmLinkNow(this@DisconnectedPage, link, false) } }
			details.report().orElse(null)?.let { report -> Action(tr("gui.open_report_dir")) { openFolder(report.parent) } }
			if (server != null) Action(tr("zenthra.join.again")) { ConnectScreen.startConnecting(access.`zenthra$parent`(), mc, ServerAddress.parseString(server.ip), server, false, null) }
			Action(if (mc.allowsMultiplayer()) access.`zenthra$button`().string else tr("gui.toTitle"), true, ::leave)
		}
	}

	@Composable
	private fun Action(label: String, main: Boolean = false, onClick: () -> Unit) =
		TextButton(label, onClick, style = if (main) ControlStyle.Primary else ControlStyle.Secondary, size = ControlSize.Large, fillWidth = true)
}

/** The game is busy: reading a world, preparing it, saving it. */
internal class StatusPage(private val game: GenericMessageScreen) : ZenthraScreen(null) {
	private val world = LoadingCard.preparing()

	override val hold get() = true

	override fun shouldCloseOnEsc() = false

	override fun extractBeneathBlur(ctx: GuiGraphicsExtractor) = night(ctx)

	@Composable
	override fun BoxScope.Content() = Card(world ?: Place(game.title.string, null, null), {
		if (world != null) Progress(game.title.string, 0, 1, null) else ProgressBar(null, Modifier.fillMaxWidth())
	})
}

/** The same card over the game's loading screen, which the game itself must keep open. */
object LoadingCard {
	private var world: Place? = null
	private var shown by mutableStateOf<Pair<Place, Float?>?>(null)
	private var layer: HudLayer? = null

	/** A world is about to be loaded. */
	@JvmStatic
	fun world(name: String) {
		if (Zenthra.UI.mainMenu.get()) world = Place(name, null, null)
	}

	@JvmStatic
	fun waiting(): Boolean = world != null

	internal fun preparing(): Place? = world

	/** For a new loading screen: what its card says, or null to leave it to the game (portals, other worlds of a server). */
	@JvmStatic
	fun claim(): Any? = (world ?: (mc.gui.screen() as? ConnectingPage)?.place).also { world = null }

	@JvmStatic
	fun draw(graphics: GuiGraphicsExtractor, claimed: Any, progress: Float): Boolean {
		val place = claimed as Place
		val known = progress.takeIf { it >= 0 }
		if (shown?.first !== place || shown?.second != known) shown = place to known
		Snapshot.sendApplyNotifications()
		graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), NIGHT)
		return (layer ?: HudLayer("zenthra:loading", Engine) { Content() }.apply { acceptsInput = false }.also { layer = it }).draw(graphics)
	}

	internal fun forget() {
		world = null
	}

	internal fun release() {
		val closing = layer ?: return
		layer = null
		shown = null
		Snapshot.sendApplyNotifications()
		runCatching { closing.close() }
	}

	@Composable
	private fun Content() {
		val (place, progress) = shown ?: return
		Scaled {
			Card(place, { if (place.server != null) Progress(tr("zenthra.join.terrain"), STEPS - 1, STEPS, progress) else Progress(tr("zenthra.join.terrain"), 0, 1, progress) })
			Veil()
		}
	}
}
