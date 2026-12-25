package client.zenthra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import client.zenthra.core.PlayLog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.network.chat.Component
import net.minecraft.world.level.GameType
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeStyle
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.ControlDefaults
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.KeyValueRow
import org.polyfrost.design.ui.components.MenuItemSize
import org.polyfrost.design.ui.components.MenuList
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.TabItem
import org.polyfrost.design.ui.components.TabRow
import org.polyfrost.design.ui.components.TabStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.components.selectableCard
import org.polyfrost.design.ui.theme.PolyTheme

/*
 * The pages of the main menu: every world, every server. After PolyPlus' LobbyPageScaffold, SingleplayerPage, SingleplayerCards
 * and LobbyMultiplayerPage, GPL-3.0, © Polyfrost.
 */

private const val DOUBLE_CLICK = 250L

/** Title, search and buttons at the top of a page. */
@Composable
internal fun PageHeader(title: String, query: String, onQuery: (String) -> Unit, back: () -> Unit, actions: @Composable RowScope.() -> Unit) {
	Row(Modifier.fillMaxWidth().height(54.dp).panel(16.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		IconButton("left-arrow", tr("gui.back"), back, tooltipPlacement = TooltipPlacement.BelowStart)
		Line(title, style = style(24, FontWeight.Medium))
		SearchField(query, { onQuery(it.take(64)) }, Modifier.weight(1f).padding(start = 2.dp), placeholder = tr("zenthra.search"), size = ControlSize.Large)
		actions()
	}
}

/** The words that filter a page. */
@Composable
internal fun <T> Filters(all: List<Pair<T, String>>, chosen: T, choose: (T) -> Unit) =
	TabRow(all.map { TabItem(it.first, it.second) }, chosen, choose, style = TabStyle.Underline, size = ControlSize.Large, fill = false)

/** A dark veil over the scenery (none when it is hidden already), the page on the left and its panel above the block to play. */
@Composable
internal fun BoxScope.PageFrame(scrim: Boolean = true, bottom: Dp = Layout.RightBottom, page: @Composable ColumnScope.() -> Unit, side: @Composable ColumnScope.() -> Unit) {
	if (scrim) Box(Modifier.fillMaxSize().background(PolyTheme.current.scrimColor))
	Row(Modifier.fillMaxSize().padding(start = Layout.Margin, end = Layout.Margin, top = Layout.Top), horizontalArrangement = Arrangement.spacedBy(Layout.Gap)) {
		Column(Modifier.weight(1f).fillMaxHeight().padding(bottom = Layout.PageBottom), verticalArrangement = Arrangement.spacedBy(Layout.PageGap), content = page)
		Column(Modifier.width(Layout.Unit).fillMaxHeight().padding(bottom = bottom).panel().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = side)
	}
}

/** One click chooses, two play. */
@Composable
internal fun choosing(twice: () -> Unit, once: () -> Unit): () -> Unit {
	val last = remember { longArrayOf(0) }
	return {
		val now = System.currentTimeMillis()
		if (now - last[0] < DOUBLE_CLICK) twice() else once()
		last[0] = now
	}
}

@Composable
private fun PanelName(name: String, detail: String) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
	Line(name, style = PolyTheme.current.typography.title)
	Line(detail, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
}

@Composable
private fun RowScope.Action(label: String, icon: String, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) =
	TextButton(label, icon, onClick, Modifier.weight(1f), style = if (danger) ControlStyle.Danger else ControlStyle.Secondary, size = ControlSize.Large, enabled = enabled)

/** When it was last played, in words. */
internal fun ago(millis: Long): String {
	val zone = ZoneId.systemDefault()
	val days = ChronoUnit.DAYS.between(Instant.ofEpochMilli(millis).atZone(zone).toLocalDate(), LocalDate.now(zone))
	return when {
		days <= 0 -> tr("zenthra.time.today")
		days == 1L -> tr("zenthra.time.yesterday")
		days < 60 -> tr("zenthra.time.days", days)
		days < 730 -> tr("zenthra.time.months", days / 30)
		else -> tr("zenthra.time.years", days / 365)
	}
}

@Composable
private fun PlayedRows(spot: PlayLog.Spot?) {
	if (spot == null) return
	KeyValueRow(tr("zenthra.menu.time"), duration(spot.millis()))
	KeyValueRow(tr("zenthra.menu.sessions"), "${spot.sessions()}")
}

// ---- Worlds

private enum class Kind(val key: String, val fits: (World) -> Boolean) {
	ALL("zenthra.menu.all", { true }),
	SURVIVAL("selectWorld.gameMode.survival", { it.mode == GameType.SURVIVAL && !it.hardcore }),
	CREATIVE("selectWorld.gameMode.creative", { it.mode == GameType.CREATIVE }),
	HARDCORE("selectWorld.gameMode.hardcore", { it.hardcore }),
}

@Composable
internal fun BoxScope.WorldsPage(library: Library, back: () -> Unit) {
	var query by remember { mutableStateOf("") }
	var kind by remember { mutableStateOf(Kind.ALL) }
	val come = reveal(420)
	PageFrame(false, page = {
		PageHeader(tr("zenthra.menu.worlds"), query, { query = it }, back) {
			TextButton(tr("zenthra.menu.new_world"), "plus", library::create, size = ControlSize.Large)
		}
		val worlds = library.worlds
		if (!worlds.isNullOrEmpty()) OverWorld { Filters(Kind.entries.map { it to tr(it.key) }, kind) { kind = it } }
		val shown = worlds.orEmpty().filter { kind.fits(it) && (it.name.contains(query.trim(), true) || it.id.contains(query.trim(), true)) }
		val whole = Modifier.weight(1f).fillMaxWidth()
		when {
			worlds == null -> EmptyState(tr("zenthra.menu.loading"), whole.panel())
			worlds.isEmpty() -> EmptyState(tr("zenthra.menu.no_world"), whole.panel(), icon = icon("box"), action = { TextButton(tr("zenthra.menu.new_world"), "plus", library::create, style = ControlStyle.Primary, size = ControlSize.Large) })
			shown.isEmpty() -> EmptyState(tr("zenthra.menu.nothing"), whole.panel(), icon = "search")
			else -> BoxWithConstraints(whole) {
				val height = (maxHeight - Layout.PageGap) / 2
				val state = rememberLazyGridState()
				ScrollContainer(state, Modifier.fillMaxSize(), scrollbar = false) {
					LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize(), state, horizontalArrangement = Arrangement.spacedBy(Layout.PageGap), verticalArrangement = Arrangement.spacedBy(Layout.PageGap)) {
						itemsIndexed(shown, key = { _, it -> it.id }) { at, it -> WorldCard(library, it, it === worlds.first(), Modifier.arriving(at) { come }.fillMaxWidth().height(height.coerceAtLeast(250.dp))) }
					}
				}
			}
		}
	}, side = { WorldDetails(library) })
}

@Composable
private fun WorldCard(library: Library, world: World, last: Boolean, modifier: Modifier) {
	val shape = PolyTheme.shape(16.dp)
	val banner = 104.dp
	val tile = 52.dp
	val under = 12.dp
	Box(modifier.clip(shape).background(PolyTheme.current.pageBackground).border(1.dp, PolyTheme.current.borderColor, shape).contextMenu(entries = { library.actions(world) })
		.selectableCard(world == library.world, choosing({ if (world.summary.primaryActionActive()) library.play(world) }) { Library.chosenWorld = world.id }, world.name, shape, recipe = ControlDefaults.Media)) {
		Column(Modifier.fillMaxSize()) {
			Banner(world.icon, Modifier.fillMaxWidth().height(banner))
			Column(Modifier.fillMaxWidth().weight(1f).padding(start = 12.dp, end = 12.dp, top = under + 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.SpaceBetween) {
				Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
					Line(world.name, style = style(16, FontWeight.Medium))
					Text(world.about, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
				}
				TextButton(tr("zenthra.menu.play"), { library.play(world) }, style = ControlStyle.Primary, size = ControlSize.Large, enabled = world.summary.primaryActionActive())
			}
		}
		Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
			if (last) Badge(tr("zenthra.menu.last_played").uppercase(), tone = BadgeTone.Accent, style = BadgeStyle.Solid)
			if (world.hardcore) Badge(tr("selectWorld.gameMode.hardcore").uppercase(), tone = BadgeTone.Danger, overImage = true, style = BadgeStyle.Hairline)
		}
		Box(Modifier.offset(12.dp, banner - tile + under)) { Picture(world.icon, "box", tile) }
	}
}

@Composable
private fun ColumnScope.WorldDetails(library: Library) {
	val world = library.world
	if (world == null) {
		EmptyState(tr("zenthra.menu.choose_world"), Modifier.fillMaxSize())
		return
	}
	PanelName(world.name, world.id)
	ScrollContainer(rememberScrollState(), Modifier.weight(1f).fillMaxWidth()) {
		Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
			world.mode?.let { KeyValueRow(tr("selectWorld.gameMode"), if (world.hardcore) tr("selectWorld.gameMode.hardcore") else it.longDisplayName.string) }
			KeyValueRow(tr("zenthra.menu.last_played"), world.played)
			KeyValueRow(tr("zenthra.menu.version"), world.version)
			if (world.mode != null) KeyValueRow(tr("selectWorld.allowCommands"), tr(if (world.cheats) "options.on" else "options.off"))
			PlayedRows(library.spot(world))
		}
	}
	Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		Action(tr("zenthra.menu.edit"), icon("pencil"), world.summary.canEdit()) { library.edit(world) }
		Action(tr("zenthra.menu.backup"), "copy", world.summary.canEdit()) { library.backup(world) }
	}
	Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		Action(tr("zenthra.menu.recreate"), "refresh", world.summary.canRecreate()) { library.recreate(world) }
		Action(tr("zenthra.menu.delete"), icon("trash"), world.summary.canDelete(), danger = true) { library.askDelete(world) }
	}
}

// ---- Servers

@Composable
internal fun BoxScope.ServersPage(library: Library, bottom: Dp = Layout.RightBottom, back: () -> Unit) {
	var query by remember { mutableStateOf("") }
	var filter by remember { mutableStateOf("all") }
	val come = reveal(420)
	PageFrame(false, bottom, {
		PageHeader(tr("zenthra.menu.servers"), query, { query = it }, back) {
			TextButton(tr("zenthra.menu.add_server"), "plus", library::add, style = ControlStyle.Primary, size = ControlSize.Large)
			TextButton(tr("selectServer.direct"), { library.direct() }, size = ControlSize.Large)
			BarButton(icon("globe"), tr("zenthra.menu.realms")) { library.realms() }
			BarButton("refresh", tr("selectServer.refresh")) { library.refresh() }
		}
		Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
			OverWorld { Filters(listOf("all", "favorites", "recent").map { it to tr("zenthra.menu.$it") }, filter) { filter = it } }
			// The recent ones have their own order.
			if (filter != "recent") Select(ServerOrder.sort, ServerSort.entries, { ServerOrder.sort = it }, Modifier.widthIn(min = 150.dp, max = 190.dp), label = { it.label }, contentDescription = tr("zenthra.servers.sort"))
		}
		val wanted = query.trim()
		// Sorted again when a server has answered.
		val sorted = remember(library.servers, library.pings, ServerOrder.sort, library.servers.map(ServerOrder::favorite)) { ServerOrder.sorted(library.servers) }
		val shown = (if (filter == "recent") library.recent else if (filter == "favorites") sorted.filter(ServerOrder::favorite) else sorted).filter { it.name.contains(wanted, true) || !mc.options.hideServerAddress && it.ip.contains(wanted, true) }
		val whole = Modifier.weight(1f).fillMaxWidth()
		if (shown.isEmpty()) EmptyState(tr(if (wanted.isEmpty() && filter == "favorites" && library.servers.isNotEmpty()) "zenthra.servers.no_star" else if (wanted.isNotEmpty() || library.servers.isNotEmpty()) "zenthra.menu.nothing" else "zenthra.menu.no_server"), whole.panel(), icon = icon("globe"))
		else {
			val state = rememberLazyGridState()
			ScrollContainer(state, whole, scrollbar = false) {
				LazyVerticalGrid(GridCells.Adaptive(320.dp), Modifier.fillMaxSize(), state, horizontalArrangement = Arrangement.spacedBy(Layout.PageGap), verticalArrangement = Arrangement.spacedBy(Layout.PageGap)) {
					itemsIndexed(shown, key = { _, it -> System.identityHashCode(it) }) { at, it -> Box(Modifier.arriving(at) { come }) { ServerCard(library, it) } }
				}
			}
		}
	}) { ServerDetails(library) }
}

@Composable
private fun ServerCard(library: Library, server: ServerData) {
	val hover = rememberHoverState()
	val shape = PolyTheme.shape(16.dp)
	val selected = server == library.server
	val pings = library.pings
	val theme = PolyTheme.current
	LaunchedEffect(server) { library.ping(server) }
	Row(
		Modifier.fillMaxWidth().clip(shape).background(theme.pageBackground).border(1.dp, if (selected) PolyTheme.accent else if (hover.hovered) theme.textColor.copy(alpha = 0.35f) else theme.borderColor, shape)
			.contextMenu(entries = { library.actions(server) }).hoverable(hover.interactionSource)
			.control(server.name, choosing({ library.join(server) }) { Library.chosenServer = server.ip }, selected = selected, shape = shape)
			.background(Brush.horizontalGradient(listOf(tint(pings.let { server.iconBytes }).copy(alpha = 0.35f), Color.Transparent)))
			.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
		verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
	) {
		Picture(server.iconBytes, "globe", 56.dp)
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
			Line(server.name, style = theme.typography.heading.copy(fontWeight = FontWeight.Medium))
			Status(server, pings)
			Welcome(if (server.state() == ServerData.State.SUCCESSFUL || server.state() == ServerData.State.INCOMPATIBLE) server.motd else null)
		}
		val star = ServerOrder.favorite(server)
		if (star || hover.hovered) IconButton(if (star) "star-filled" else "star", tr(if (star) "zenthra.servers.unstar" else "zenthra.servers.star"), { ServerOrder.toggle(server) }, tint = if (star) PolyTheme.accent else theme.mutedText)
		AnchoredPopupButton("dots-vertical", tr("zenthra.menu.more")) { close -> MenuList(library.actions(server), close, size = MenuItemSize.Regular) }
	}
}

private const val SMALL = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘʀꜱᴛᴜᴠᴡʏᴢ"
private const val CAPITALS = "ABCDEFGHIJKLMNOPRSTUVWYZ"

/** The two lines a server shows, in its colours. */
@Composable
internal fun Welcome(text: Component?) {
	val muted = PolyTheme.current.mutedText
	val light = PolyTheme.current.isLight
	val lines = remember(text, muted) {
		val read = if (text == null) emptyList() else mc.font.split(text, 270).take(2).map { line ->
			buildAnnotatedString {
				line.accept { _, look, code ->
					val color = look.color?.value?.let { Color(0xFF000000.toInt() or it) } ?: muted
					// The font of the interface has no small capitals.
					val capital = SMALL.indexOf(code.toChar()).takeIf { code < 0x10000 && it >= 0 }
					withStyle(SpanStyle(if (light) lerp(color, Color.Black, 0.45f) else color, fontWeight = if (look.isBold) FontWeight.Bold else null)) {
						append(if (capital != null) CAPITALS[capital].toString() else String(Character.toChars(code)))
					}
					true
				}
			}
		}
		read + List(2 - read.size) { AnnotatedString("") }
	}
	Column { for (line in lines) BasicText(line, style = style(11).copy(color = muted), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun ColumnScope.ServerDetails(library: Library) {
	val server = library.server
	val pings = library.pings
	if (server == null) {
		EmptyState(tr("zenthra.menu.choose_server"), Modifier.fillMaxSize())
		return
	}
	PanelName(server.name, if (mc.options.hideServerAddress) tr("selectServer.hiddenAddress") else server.ip)
	ScrollContainer(rememberScrollState(), Modifier.weight(1f).fillMaxWidth()) {
		Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
			Status(server, pings)
			if (server.state() == ServerData.State.SUCCESSFUL) KeyValueRow(tr("zenthra.menu.version"), server.version.string)
			val spot = library.spot(server)
			if (spot != null) KeyValueRow(tr("zenthra.menu.last_played"), ago(spot.last()))
			PlayedRows(spot)
			for (name in server.playerList.take(8)) Line(name.string, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
		}
	}
	Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		Action(tr("zenthra.menu.edit"), icon("pencil")) { library.edit(server) }
		Action(tr("zenthra.menu.delete"), icon("trash"), danger = true) { library.askDelete(server) }
	}
}
