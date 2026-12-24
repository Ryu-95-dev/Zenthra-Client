package client.zenthra.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import net.minecraft.client.multiplayer.ServerData
import org.polyfrost.design.ui.components.ControlDefaults
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.TabItem
import org.polyfrost.design.ui.components.TabRow
import org.polyfrost.design.ui.components.TabStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.design.ui.components.selectableCard
import org.polyfrost.design.ui.theme.PolyTheme

/* The block to play, at the bottom right of the main menu. After PolyPlus' LobbyPlayUnit, GPL-3.0, © Polyfrost. */

private val Inside = 12.dp
private const val STEPS = 12

/** Dark in the middle, so that the name stays readable over any picture. */
private val bell = Array(STEPS + 1) { step ->
	val at = step / STEPS.toFloat()
	val height = sin(at * PI.toFloat())
	at to 0.5f * height * height
}

@Composable
internal fun PlayUnit(library: Library, page: Page, go: (Page) -> Unit, modifier: Modifier) {
	val multiplayer = Library.multiplayer
	val world = library.world
	val server = library.server
	val target: Any? = if (multiplayer) server else world
	Box(modifier.size(Layout.Unit, Layout.UnitHeight).panel()) {
		Crossfade(target, Modifier.fillMaxWidth().height(250.dp), tween(220)) { Wash(if (it is World) it.icon else (it as? ServerData)?.iconBytes, Modifier.fillMaxSize()) }
		val shade = if (PolyTheme.current.isLight) Color.White else Color.Black
		Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.verticalGradient(*Array(bell.size) { bell[it].first to shade.copy(alpha = bell[it].second) })))
		Column(Modifier.fillMaxSize()) {
			TabRow(listOf(TabItem(false, tr("menu.singleplayer")), TabItem(true, tr("menu.multiplayer"))), multiplayer, {
				Library.multiplayer = it
				if (page == Page.WORLDS || page == Page.SERVERS) go(if (it) Page.SERVERS else Page.WORLDS)
			}, Modifier.padding(start = Inside, end = Inside, top = Inside).height(34.dp), style = TabStyle.Segmented, slide = true)
			Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = Inside), contentAlignment = Alignment.CenterStart) {
				when {
					target is World -> Hero(target.name, target.icon, "box") {
						Detail(tr("zenthra.menu.played", target.played))
						Detail(target.about)
					}
					target is ServerData -> {
						LaunchedEffect(target) { library.ping(target) }
						Hero(target.name, target.iconBytes, "globe") { Status(target, library.pings) }
					}
					else -> Nothing(library, multiplayer)
				}
			}
			val ready = if (multiplayer) server != null else world?.summary?.primaryActionActive() == true
			PlayButton(tr(if (ready) "zenthra.menu.play" else if (multiplayer) "zenthra.menu.choose_server" else "zenthra.menu.choose_world"), Modifier.fillMaxWidth().padding(horizontal = Inside),
				ready || target != null || page != (if (multiplayer) Page.SERVERS else Page.WORLDS)) {
				if (!ready) go(if (multiplayer) Page.SERVERS else Page.WORLDS)
				else if (multiplayer) library.join(server!!) else library.play(world!!)
			}
			Spacer(Modifier.height(Inside))
			Box(Modifier.fillMaxWidth().height(1.dp).background(PolyTheme.current.borderColor))
			Footer(library, multiplayer, page, go)
		}
	}
}

@Composable
private fun Hero(name: String, picture: ByteArray?, placeholder: String, text: @Composable ColumnScope.() -> Unit) {
	Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
		Picture(picture, placeholder, 96.dp)
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
			Text(name, style = style(22, FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis)
			text()
		}
	}
}

@Composable
private fun Detail(text: String) = Text(text, color = PolyTheme.current.textColor.copy(alpha = 0.82f), style = PolyTheme.current.typography.small, maxLines = 2, overflow = TextOverflow.Ellipsis)

/** {@code pings} only draws this again when a server has answered. */
@Composable
internal fun Status(server: ServerData, pings: Int) {
	if (pings < 0) return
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
private fun Footer(library: Library, multiplayer: Boolean, page: Page, go: (Page) -> Unit) {
	val muted = PolyTheme.current.mutedText
	val small = PolyTheme.current.typography.small
	Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Inside), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
		val count = if (multiplayer) library.servers.size else library.worlds?.size ?: 0
		val target = if (multiplayer) Page.SERVERS else Page.WORLDS
		val stars = if (multiplayer) library.servers.filter(ServerOrder::favorite) else emptyList()
		if (count > 0) Line(tr(if (stars.isEmpty()) "zenthra.menu.recent" else "zenthra.menu.favorites"), Modifier.padding(end = 4.dp), muted, small)
		if (multiplayer) (stars + library.recent + library.servers).distinct().take(3).forEach { server ->
			LaunchedEffect(server) { library.ping(server) }
			Tile(server.name, server == library.server, { Library.chosenServer = server.ip }, { library.actions(server) }) { Picture(server.iconBytes, "globe", 36.dp) }
		} else library.worlds?.take(3)?.forEach { world ->
			Tile(world.name, world == library.world, { Library.chosenWorld = world.id }, { library.actions(world) }) { Picture(world.icon, "box", 36.dp) }
		}
		Spacer(Modifier.weight(1f))
		if (page == target) Line(tr("zenthra.menu.saved", count), color = muted, style = small)
		else TextButton(tr("zenthra.menu.all"), { go(target) }, Modifier.height(36.dp), trailing = {
			if (count > 0) Line("$count", color = muted, style = small)
			Icon("right-arrow", null, Modifier.size(14.dp), PolyTheme.current.textColor)
		})
	}
}

@Composable
private fun Tile(name: String, selected: Boolean, onClick: () -> Unit, actions: () -> List<MenuAction>, picture: @Composable () -> Unit) {
	TooltipBox(name, placement = TooltipPlacement.AboveCenter) {
		Box(Modifier.size(36.dp).contextMenu(entries = actions).selectableCard(selected, onClick, name, PolyTheme.shape(8.dp), recipe = ControlDefaults.Media)) { picture() }
	}
}
