package client.zenthra.ui

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.minecraft.client.multiplayer.ServerData
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuItemSize
import org.polyfrost.design.ui.components.MenuList
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.theme.PolyTheme

/* The play panel once opened: every world or server, searched, launched and managed without leaving the menu. */

internal fun Library.actions(world: World): List<MenuAction> = listOf(
	MenuAction(tr("zenthra.menu.play"), { play(world) }, icon = icon("play"), enabled = world.summary.primaryActionActive()),
	MenuAction(tr("zenthra.menu.edit"), { edit(world) }, icon = icon("pencil"), enabled = world.summary.canEdit()),
	MenuAction(tr("zenthra.menu.delete"), {
		Confirm.ask(tr("zenthra.menu.delete_world", world.name), tr("zenthra.menu.delete_warning"), tr("zenthra.menu.delete"), { delete(world) }, icon = icon("trash"))
	}, icon = icon("trash"), enabled = world.summary.canDelete(), danger = true),
)

internal fun Library.actions(server: ServerData): List<MenuAction> = listOf(
	MenuAction(tr("zenthra.menu.play"), { join(server) }, icon = icon("play")),
	MenuAction(tr("zenthra.menu.edit"), { edit(server) }, icon = icon("pencil")),
	MenuAction(tr("zenthra.menu.delete"), {
		Confirm.ask(tr("zenthra.menu.delete_server", server.name), server.ip, tr("zenthra.menu.delete"), { delete(server) }, icon = icon("trash"))
	}, icon = icon("trash"), danger = true),
)

@Composable
internal fun Everything(library: Library, multiplayer: Boolean, modifier: Modifier) {
	var query by remember(multiplayer) { mutableStateOf("") }
	Column(modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
		Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			SearchField(query, { query = it }, Modifier.weight(1f), placeholder = tr("zenthra.search"), size = ControlSize.Regular)
			IconButton("plus", tr(if (multiplayer) "zenthra.menu.add_server" else "zenthra.menu.new_world"), if (multiplayer) library::add else library::create, style = IconButtonStyle.Framed)
		}
		val wanted = query.trim()
		val servers = library.servers.filter { it.name.contains(wanted, true) || it.ip.contains(wanted, true) }
		val worlds = library.worlds.orEmpty().filter { it.name.contains(wanted, true) || it.id.contains(wanted, true) }
		if (if (multiplayer) servers.isEmpty() else worlds.isEmpty()) {
			EmptyState(tr("zenthra.menu.nothing"), Modifier.fillMaxSize(), icon = "search")
			return@Column
		}
		val state = rememberLazyListState()
		ScrollContainer(state, Modifier.fillMaxSize(), fadingEdges = true) {
			LazyColumn(Modifier.fillMaxSize(), state, verticalArrangement = Arrangement.spacedBy(4.dp)) {
				if (multiplayer) items(servers) { server ->
					LaunchedEffect(server) { library.ping(server) }
					Entry(server.name, server == library.server, { Library.chosenServer = server.ip }, { library.join(server) }, { library.actions(server) }, { Picture(server.iconBytes, "globe", 40.dp) }) {
						Status(server, library.pings)
					}
				} else items(worlds) { world ->
					Entry(world.name, world == library.world, { Library.chosenWorld = world.id }, { library.play(world) }, { library.actions(world) }, { Picture(world.icon, "box", 40.dp) }) {
						Line(world.played, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
					}
				}
			}
		}
	}
}

/** A click chooses, a second one plays. */
@Composable
private fun Entry(name: String, selected: Boolean, choose: () -> Unit, play: () -> Unit, actions: () -> List<MenuAction>, picture: @Composable () -> Unit, detail: @Composable () -> Unit) {
	val hover = rememberHoverState()
	Row(
		Modifier.fillMaxWidth().contextMenu(entries = actions).card(selected, hover.hovered, 12.dp).hoverable(hover.interactionSource)
			.control(name, { if (selected) play() else choose() }, selected = selected, shape = PolyTheme.shape(12.dp)).padding(8.dp),
		verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
	) {
		picture()
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
			Line(name, style = style(14, FontWeight.Medium))
			detail()
		}
		AnchoredPopupButton("dots-vertical", tr("zenthra.menu.more")) { close ->
			Box { MenuList(actions(), close, size = MenuItemSize.Regular) }
		}
	}
}
