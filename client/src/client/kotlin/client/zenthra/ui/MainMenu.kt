package client.zenthra.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.ui.Tour.tourStop
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.fabricmc.loader.api.FabricLoader
import client.zenthra.gui.PlayerView
import client.zenthra.lobby.Lobby
import java.nio.file.Path
import kotlin.math.abs
import kotlin.math.roundToInt
import net.minecraft.SharedConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.TitleScreen
import org.polyfrost.compose.composables.align
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.KeyValueRow
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuItemSize
import org.polyfrost.design.ui.components.MenuList
import org.polyfrost.design.ui.components.popupSurface
import org.polyfrost.design.ui.theme.PolyTheme

/**
 * Main menu: the 3D scenery with the player in it, a bar at the top, the music and the player on the left, one block to play on the right.
 * Layout adapted from PolyPlus' lobby (LobbyChrome, LobbyPlayUnit), GPL-3.0, © Polyfrost.
 */
class MainMenu : ZenthraScreen(null) {
	private val library = Library(this)
	private var player: PlayerView? = null

	/** Kept while a page of the game is open over this one. */
	internal var page by mutableStateOf(Page.HOME)

	override fun added() {
		super.added()
		library.load()
		if (page == Page.HOME) Welcome.startIfNew()
	}

	override fun removed() {
		super.removed()
		library.close()
	}

	override fun tick() {
		super.tick()
		library.tick()
	}

	/** Like typing this address. */
	fun join(address: String) = library.joinAt(address)

	/** From a page, Escape comes back to the first one. */
	override fun shouldCloseOnEsc() = Welcome.shown || Tour.shown || page != Page.HOME

	override fun onClose() {
		if (Welcome.shown) return Welcome.back()
		if (Tour.shown) return Tour.end()
		page = Page.HOME
	}

	/** A skin, a cape or a 3D model dropped on the window. */
	override fun onFilesDrop(files: List<Path>) {
		if (page == Page.WARDROBE) Closet.dropped = files.firstOrNull { Closet.picture(it) || Closet.model(it) }
	}

	/** Under the interface: the scenery comes out of the dark. */
	override fun extractBeneathBlur(ctx: GuiGraphicsExtractor): Boolean {
		if (Startup.active) return true
		val shown = if (Zenthra.UI.shows(Zenthra.UI.scene) && !Lobby.failed()) Lobby.opening() else 1f
		if (shown < 1) ctx.fill(0, 0, width, height, ((1 - shown) * 255).toInt() shl 24)
		return true
	}

	/** The brand comes from the loading of the game to its place in the bar. */
//? if >=26.4 {
	override fun extractRenderState(ctx: GuiGraphicsExtractor) {
		super.extractRenderState(ctx)
		Startup.over(ctx)
	}
//?} elif >=26.1 {
/*	override fun extractRenderState(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, tickDelta: Float) {
		super.extractRenderState(ctx, mouseX, mouseY, tickDelta)
		Startup.over(ctx)
	}
*///?} else {
/*	override fun render(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, tickDelta: Float) {
		super.render(ctx, mouseX, mouseY, tickDelta)
		Startup.over(ctx)
	}
*///?}

	override fun handleMouseClicked(button: Int) = Startup.hiding

	override val underlay: ((GuiGraphicsExtractor) -> Unit)
		get() = { g -> if (!Zenthra.UI.shows(Zenthra.UI.scene) || Lobby.failed()) {
			val from = if (Welcome.shown) 62 else 28
			(player ?: PlayerView().also { player = it }).draw(g, width * from / 100, height * 14 / 100, width * (from + 32) / 100, height * 88 / 100)
		} }

	@Composable
	override fun BoxScope.Content() {
		DisposableEffect(Unit) { onDispose(Lobby::release) }
		Box(Modifier.fillMaxSize().turning({ page == Page.HOME && !Welcome.shown }) { player?.turn(it) }.pointerInput(Unit) {
			// A click on the player opens their wardrobe, and the camera comes closer.
			detectTapGestures { if (Lobby.poke(it.x / size.width, it.y / size.height) && page == Page.HOME && !Welcome.shown) page = Page.WARDROBE }
		})
		Shades()
		if (Welcome.shown) {
			OverWorld { Brand(Modifier.align(Alignment.TopStart).height(Layout.Bar).padding(horizontal = Layout.Margin)) }
			with(Welcome) { Layer(this@MainMenu) }
		} else Home()
	}

	@Composable
	private fun BoxScope.Home() {
		val away by animateFloatAsState(if (page == Page.WARDROBE) 1f else 0f, tween(if (Zenthra.UI.shows(Zenthra.UI.animations)) 320 else 0, easing = FastOutSlowInEasing))
		fun Modifier.leaving(side: Int) = graphicsLayer {
			translationX = side * away * (Layout.Unit + Layout.Margin).toPx()
			alpha = 1 - away
		}
		if (page == Page.HOME) Tag()
		val back = { page = Page.HOME }
		Dark(page == Page.WORLDS || page == Page.SERVERS)
		when (page) {
			Page.WORLDS -> WorldsPage(library, back)
			Page.SERVERS -> ServersPage(library, back = back)
			Page.WARDROBE -> WardrobePage(back)
			Page.STATS -> StatsPage(library, back)
			else -> Unit
		}
		TopBar(page, this@MainMenu) {
			BarButton(icon("settings"), tr("menu.options")) { options(this@MainMenu) }
			More()
			FullscreenButton()
			Quit()
		}
		if (away < 1) Column(Modifier.align(Alignment.BottomStart).leaving(-1).padding(Layout.Margin).width(Layout.Left).tourStop(Tour.Stop.PLAYER), verticalArrangement = Arrangement.spacedBy(Layout.Gap)) {
			if (page == Page.HOME && Zenthra.UI.shows(Zenthra.UI.media) && Music.supported()) MediaCard(Modifier.fillMaxWidth())
			Row(horizontalArrangement = Arrangement.spacedBy(Layout.Gap)) {
				PlayerBar(library.log.today(), Modifier.weight(1f)) { page = Page.STATS }
				if (page == Page.HOME) Dock { open(ScenesScreen(this@MainMenu)) }
			}
		}
		library.dialog?.invoke()
		if (away < 1) PlayUnit(library, page, { page = it }, Modifier.align(Alignment.BottomEnd).leaving(1).padding(end = Layout.Margin, bottom = Layout.Margin).tourStop(Tour.Stop.PLAY))
		OverWorld {
			Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(Layout.Margin).padding(horizontal = Layout.Margin), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
				val muted = PolyTheme.current.mutedText
				Line("Zenthra ${Zenthra.VERSION} · Minecraft ${SharedConstants.getCurrentVersion().name()} · Fabric", color = muted, style = style(11))
				Line(tr("zenthra.menu.legal"), color = muted, style = style(11))
			}
		}
		LaunchedEffect(Unit) {
			// Once the brand has reached its place and the player has come. Never by itself while developing: the tests click everywhere.
			if (!Zenthra.UI.tour.get() || Tour.shown || FabricLoader.getInstance().isDevelopmentEnvironment) return@LaunchedEffect
			while (Startup.active) delay(WATCH)
			delay(4 * WATCH)
			if (page == Page.HOME) Tour.start()
		}
		if (Tour.shown && page == Page.HOME) Tour.Layer()
	}

	@Composable
	private fun More() = AnchoredPopupButton(tr("zenthra.menu.more"), { opened, toggle, modifier -> BarButton("dots-vertical", tr("zenthra.menu.more"), modifier, opened, toggle) }) { close ->
		fun entry(label: String, icon: String, action: () -> Unit) = MenuAction(label, { close(); action() }, icon = icon, size = MenuItemSize.Regular)
		MenuList(listOfNotNull(
			if (mc.allowsMultiplayer()) entry(tr("zenthra.menu.realms"), icon("globe")) { library.realms() } else null,
			entry(tr("zenthra.gallery"), icon("image")) { open(GalleryScreen(this@MainMenu)) },
			entry(tr("zenthra.welcome"), icon("wrench")) { page = Page.HOME; Welcome.start() },
			entry(tr("zenthra.tour"), icon("sparkles")) { page = Page.HOME; Tour.start() },
			entry(tr("zenthra.menu.network"), icon("server")) { library.more() },
			// Not exactly a TitleScreen: Zenthra leaves this one alone.
			entry(tr("zenthra.menu.classic"), icon("box")) { open(object : TitleScreen() {}) },
		), {}, Modifier.width(350.dp), MenuItemSize.Regular)
	}

	@Composable
	private fun Quit() = if (Zenthra.UI.quitAtOnce.get()) BarButton(icon("x"), tr("menu.quit")) { mc.stop() } else AnchoredPopupButton(tr("menu.quit"), { opened, toggle, modifier -> BarButton(icon("x"), tr("menu.quit"), modifier, opened, toggle) }) { close ->
		Column(Modifier.width(330.dp).popupSurface().padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
				OwnFace(Modifier.clip(PolyTheme.shape(8.dp)), 52.dp)
				Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
					Line(tr("zenthra.menu.quit_question"), style = PolyTheme.current.typography.titleSmall)
					Line(mc.user.name, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				}
			}
			Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
				KeyValueRow(tr("zenthra.menu.played_today"), duration(library.log.today()))
				library.log.spots().values.maxByOrNull { it.last() }?.let { KeyValueRow(tr("zenthra.menu.last_place"), it.name()) }
			}
			SettingRow(tr("zenthra.menu.quit_at_once"), null, null) {
				var once by remember { mutableStateOf(false) }
				SwitchControl(tr("zenthra.menu.quit_at_once"), once) {
					once = it
					Zenthra.UI.quitAtOnce.set(it)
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
internal fun Modifier.turning(grabs: () -> Boolean = { false }, also: (Float) -> Unit = {}) = pointerInput(Unit) { coroutineScope {
	var held = false
	// A quick hand is already far from the player when the drag is recognised.
	var pressed = Offset.Zero
	launch { awaitEachGesture { pressed = awaitFirstDown(false).position } }
	detectDragGestures({ held = grabs() && Lobby.grab(pressed.x / size.width, pressed.y / size.height) }, Lobby::release, Lobby::release) { change, drag ->
		change.consume()
		if (held) {
			Lobby.drag(change.position.x / size.width, change.position.y / size.height)
			return@detectDragGestures
		}
		val degrees = drag.x / size.width * 800
		Lobby.turn(-degrees)
		also(degrees)
	}
} }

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
