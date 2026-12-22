package client.zenthra.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.gui.PlayerView
import client.zenthra.lobby.Lobby
import net.minecraft.SharedConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.multiplayer.ServerData
import org.polyfrost.compose.minecraft.mc.McPlayerFace
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.ControlDefaults
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuItemSize
import org.polyfrost.design.ui.components.MenuList
import org.polyfrost.design.ui.components.TabItem
import org.polyfrost.design.ui.components.TabRow
import org.polyfrost.design.ui.components.TabStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.design.ui.components.popupSurface
import org.polyfrost.design.ui.components.selectableCard
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Main menu: the 3D scenery with the player in it, a bar at the top and one panel to play.
 * Layout adapted from PolyPlus' lobby (LobbyChrome, LobbyPlayUnit), GPL-3.0, © Polyfrost.
 */
class MainMenu : ZenthraScreen(null) {
	private val library = Library(this)
	private var player: PlayerView? = null

	override fun added() {
		super.added()
		library.load()
	}

	override fun removed() {
		super.removed()
		library.close()
	}

	override fun tick() {
		super.tick()
		library.tick()
	}

	override fun shouldCloseOnEsc() = false

	/** Under the interface: the scenery comes out of the dark. */
	override fun extractBeneathBlur(ctx: GuiGraphicsExtractor): Boolean {
		val shown = if (Zenthra.UI.scene.get() && !Lobby.failed()) Lobby.opening() else 1f
		if (shown < 1) ctx.fill(0, 0, width, height, ((1 - shown) * 255).toInt() shl 24)
		return true
	}

	override val underlay: ((GuiGraphicsExtractor) -> Unit)
		get() = { g -> if (!Zenthra.UI.scene.get() || Lobby.failed()) (player ?: PlayerView().also { player = it }).draw(g, width * 28 / 100, height * 14 / 100, width * 60 / 100, height * 88 / 100) }

	@Composable
	override fun BoxScope.Content() {
		Box(Modifier.fillMaxSize().turning { player?.turn(it) })
		Shades()
		Tag()
		TopBar(Page.HOME, this@MainMenu) {
			BarButton(icon("settings"), tr("menu.options")) { open(SettingsScreen(this@MainMenu)) }
			More()
			FullscreenButton()
			Quit()
		}
		PlayPanel(library, Modifier.align(Alignment.BottomEnd).padding(Layout.Margin))
		OverWorld {
			Row(Modifier.align(Alignment.BottomStart).padding(horizontal = Layout.Margin, vertical = 10.dp)) {
				Line("Minecraft ${SharedConstants.getCurrentVersion().name()} · Fabric · Zenthra ${Zenthra.VERSION}", color = PolyTheme.current.mutedText, style = style(12))
			}
		}
	}

	@Composable
	private fun More() = AnchoredPopupButton(tr("zenthra.menu.more"), { opened, toggle, modifier -> BarButton("dots-vertical", tr("zenthra.menu.more"), modifier, opened, toggle) }) { close ->
		fun entry(label: String, icon: String, action: () -> Unit) = MenuAction(label, { close(); action() }, icon = icon, size = MenuItemSize.Regular)
		MenuList(listOfNotNull(
			if (mc.allowsMultiplayer()) entry(tr("zenthra.menu.realms"), icon("globe")) { library.realms() } else null,
			entry(tr("zenthra.menu.network"), icon("server")) { library.more() },
			// Not exactly a TitleScreen: Zenthra leaves this one alone.
			entry(tr("zenthra.menu.classic"), icon("box")) { open(object : TitleScreen() {}) },
		), {}, Modifier.width(350.dp), MenuItemSize.Regular)
	}

	@Composable
	private fun Quit() = AnchoredPopupButton(tr("menu.quit"), { opened, toggle, modifier -> BarButton(icon("x"), tr("menu.quit"), modifier, opened, toggle) }) { close ->
		Column(Modifier.width(330.dp).popupSurface().padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
				McPlayerFace(mc.user.profileId, Modifier.clip(PolyTheme.shape(8.dp)), 52.dp)
				Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
					Line(tr("zenthra.menu.quit_question"), style = PolyTheme.current.typography.titleSmall)
					Line(mc.user.name, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				}
			}
			Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
				TextButton(tr("gui.cancel"), close, Modifier.weight(1f), size = ControlSize.Large)
				TextButton(tr("zenthra.menu.quit"), { mc.stop() }, Modifier.weight(1f), style = ControlStyle.DangerFilled, size = ControlSize.Large)
			}
		}
	}
}

/** Dragging the empty part of the screen turns the player. */
internal fun Modifier.turning(also: (Float) -> Unit = {}) = pointerInput(Unit) {
	detectDragGestures { change, drag ->
		change.consume()
		val degrees = drag.x / size.width * 800
		Lobby.turn(-degrees)
		also(degrees)
	}
}

/** The player's name, above their head in the scenery. */
@Composable
internal fun BoxScope.Tag() {
	var spot by remember { mutableStateOf<Offset?>(null) }
	LaunchedEffect(Unit) {
		while (true) withFrameNanos {
			val head = Lobby.head()
			val now = head?.let { Offset(((it.x + 1) / 2).toFloat(), ((1 - it.y) / 2).toFloat()) }
			val before = spot
			// The scene is only drawn again when the name really moved.
			if (now == null || before == null || abs(now.x - before.x) > 0.0004f || abs(now.y - before.y) > 0.0004f) spot = now
		}
	}
	if (spot == null) return
	OverWorld {
		Row(Modifier.align(Alignment.TopStart).layout { measurable, constraints ->
			val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
			layout(0, 0) {
				spot?.let { at -> placeable.place((at.x * constraints.maxWidth - placeable.width / 2f).roundToInt(), ((at.y * constraints.maxHeight).roundToInt() - placeable.height).coerceAtLeast(Layout.Bar.roundToPx())) }
			}
		}.panel(10.dp).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			Dot(PolyTheme.accent)
			Line(mc.user.name, style = style(15, FontWeight.Medium))
		}
	}
}

private val Inside = 12.dp

@Composable
private fun PlayPanel(library: Library, modifier: Modifier) {
	var all by remember { mutableStateOf(false) }
	val multiplayer = Library.multiplayer
	if (all) EscapeCloses { all = false }
	val pings = library.pings
	val world = library.world
	val server = library.server
	val target: Any? = if (multiplayer) server else world
	val empty = !all && target == null
	Box(modifier.width(370.dp).then(if (all) Modifier.padding(top = Layout.Top - Layout.Margin) else Modifier.height(if (empty) 285.dp else 346.dp)).panel()) {
		Crossfade(target, Modifier.fillMaxWidth().height(250.dp), tween(220)) { Wash(if (it is World) it.icon else (it as? ServerData)?.iconBytes, Modifier.fillMaxSize()) }
		Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.verticalGradient(0f to Color.Transparent, 0.5f to PolyTheme.current.pageBackground.copy(alpha = 0.55f), 1f to Color.Transparent)))
		Column(Modifier.fillMaxWidth().then(if (all) Modifier.fillMaxSize() else Modifier)) {
			TabRow(listOf(TabItem(false, tr("menu.singleplayer")), TabItem(true, tr("menu.multiplayer"))), multiplayer, { Library.multiplayer = it },
				Modifier.padding(start = Inside, end = Inside, top = Inside).height(34.dp), style = TabStyle.Segmented, slide = true)
			Box(Modifier.fillMaxWidth().height(158.dp).padding(horizontal = Inside + 4.dp), contentAlignment = Alignment.CenterStart) {
				when {
					target is World -> Hero(target.name, target.icon, "box") {
						Detail(tr("zenthra.menu.played", target.played))
						Detail(target.about)
					}
					target is ServerData -> {
						LaunchedEffect(target) { library.ping(target) }
						Hero(target.name, target.iconBytes, "globe") { Status(target, pings) }
					}
					else -> Nothing(library, multiplayer)
				}
			}
			val ready = if (multiplayer) server != null else world?.summary?.primaryActionActive() == true
			PlayButton(tr("zenthra.menu.play"), Modifier.fillMaxWidth().padding(horizontal = Inside), ready) {
				if (multiplayer) library.join(server!!) else library.play(world!!)
			}
			if (all) Everything(library, multiplayer, Modifier.weight(1f))
			else Spacer(Modifier.height(Inside))
			if (!empty) {
				Box(Modifier.fillMaxWidth().height(1.dp).background(PolyTheme.current.borderColor))
				Footer(library, multiplayer, all) { all = !all }
			}
		}
	}
}

@Composable
private fun Hero(name: String, picture: ByteArray?, placeholder: String, text: @Composable ColumnScope.() -> Unit) {
	Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
		Picture(picture, placeholder, 96.dp)
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
			Text(name, style = style(22, FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis)
			text()
		}
	}
}

@Composable
private fun Detail(text: String) = Text(text, color = PolyTheme.current.textColor.copy(alpha = 0.82f), style = PolyTheme.current.typography.small, maxLines = 2, overflow = TextOverflow.Ellipsis)

@Composable
internal fun Status(server: ServerData, @Suppress("UNUSED_PARAMETER") pings: Int) {
	val theme = PolyTheme.current
	val (color, text) = when (server.state()) {
		ServerData.State.UNREACHABLE -> theme.error to tr("zenthra.menu.unreachable")
		ServerData.State.INCOMPATIBLE -> theme.warning to tr("zenthra.menu.other_version", server.version.string)
		ServerData.State.SUCCESSFUL -> theme.success to ((server.players?.let { tr("zenthra.menu.players", it.online(), it.max()) + " · " } ?: "") + "${server.ping} ms")
		else -> theme.mutedText to tr("multiplayer.status.pinging")
	}
	Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
		Dot(color)
		Line(text, color = theme.textColor.copy(alpha = 0.82f), style = theme.typography.small)
	}
}

/** No world or no server yet: how to get one. */
@Composable
private fun Nothing(library: Library, multiplayer: Boolean) {
	val loading = !multiplayer && library.worlds == null
	Hero(tr(if (loading) "zenthra.menu.loading" else if (multiplayer) "zenthra.menu.no_server" else "zenthra.menu.no_world"), null, if (multiplayer) "globe" else "box") {
		if (multiplayer && !mc.allowsMultiplayer()) Detail(tr("title.multiplayer.disabled"))
		else if (!loading) TextButton(tr(if (multiplayer) "zenthra.menu.add_server" else "zenthra.menu.new_world"), "plus", if (multiplayer) library::add else library::create)
	}
}

@Composable
private fun Footer(library: Library, multiplayer: Boolean, all: Boolean, toggle: () -> Unit) {
	Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = Inside), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
		val count = if (multiplayer) library.servers.size else library.worlds?.size ?: 0
		if (all) Line(tr("zenthra.menu.saved", count), Modifier.weight(1f), PolyTheme.current.mutedText, PolyTheme.current.typography.small)
		else {
			if (multiplayer) library.servers.take(4).forEach { server ->
				LaunchedEffect(server) { library.ping(server) }
				Tile(server.name, server == library.server, { Library.chosenServer = server.ip }, { library.actions(server) }) { Picture(server.iconBytes, "globe", 36.dp) }
			} else library.worlds?.take(4)?.forEach { world ->
				Tile(world.name, world == library.world, { Library.chosenWorld = world.id }, { library.actions(world) }) { Picture(world.icon, "box", 36.dp) }
			}
			Spacer(Modifier.weight(1f))
		}
		if (count > 0) TextButton(tr(if (all) "zenthra.menu.less" else "zenthra.menu.all"), toggle, Modifier.height(36.dp), trailing = {
			if (!all) Line("$count", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
			Icon(if (all) "down" else "up", null, Modifier.size(14.dp), PolyTheme.current.textColor)
		})
	}
}

@Composable
private fun Tile(name: String, selected: Boolean, onClick: () -> Unit, actions: () -> List<MenuAction>, picture: @Composable () -> Unit) {
	TooltipBox(name, placement = TooltipPlacement.AboveCenter) {
		Box(Modifier.size(36.dp).contextMenu(entries = actions).selectableCard(selected, onClick, name, PolyTheme.shape(8.dp), recipe = ControlDefaults.Media)) { picture() }
	}
}
