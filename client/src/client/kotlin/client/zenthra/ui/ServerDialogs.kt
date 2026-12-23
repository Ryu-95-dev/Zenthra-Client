package client.zenthra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.resolver.ServerAddress
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme

/* The windows over the servers. After PolyPlus' ServerEditDialog and DirectJoinDialog, GPL-3.0, © Polyfrost. */

/** Adds a server, or changes one, and shows at once whether it answers. */
@Composable
internal fun ServerDialog(library: Library, server: ServerData?, close: () -> Unit) {
	var name by remember { mutableStateOf(server?.name.orEmpty()) }
	var address by remember { mutableStateOf(server?.ip.orEmpty()) }
	var packs by remember { mutableStateOf(server?.resourcePackStatus ?: ServerData.ServerPackStatus.PROMPT) }
	val focus = remember { FocusRequester() }
	val target = address.trim()
	val valid = ServerAddress.isValidAddress(target)
	val save = {
		if (valid) {
			library.save(server, name.ifBlank { tr("selectServer.defaultName") }, target, packs)
			close()
		}
	}
	ModalDialog(close, width = 720.dp, dismissOnScrim = false, title = { Line(tr(if (server == null) "manageServer.add.title" else "zenthra.join.edit"), style = PolyTheme.current.typography.title) }, buttons = {
		if (server != null) TextButton(tr("zenthra.menu.delete"), icon("trash"), {
			close()
			library.askDelete(server)
		}, style = ControlStyle.Danger, size = ControlSize.Large)
		Spacer(Modifier.weight(1f))
		TextButton(tr("gui.cancel"), close, size = ControlSize.Large)
		TextButton(tr("selectWorld.edit.save"), save, style = ControlStyle.Primary, size = ControlSize.Large, enabled = valid)
	}) {
		LaunchedEffect(Unit) { focus.requestFocus() }
		Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
			Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
				Field(tr("manageServer.enterName")) { TextField(name, { name = it }, Modifier.fillMaxWidth(), placeholder = tr("selectServer.defaultName"), size = ControlSize.Large, maxLength = 32, focusRequester = focus, onSubmit = save) }
				Field(tr("manageServer.enterIp"), if (target.isNotEmpty() && !valid) tr("zenthra.join.bad_address") else null) {
					TextField(address, { address = it }, Modifier.fillMaxWidth(), placeholder = "play.example.net", size = ControlSize.Large, invalid = target.isNotEmpty() && !valid, maxLength = 128, onSubmit = save)
				}
				Field(tr("manageServer.resourcePack")) {
					Select(packs, ServerData.ServerPackStatus.entries, { packs = it }, Modifier.fillMaxWidth(), label = { it.getName().string }, size = ControlSize.Large, contentDescription = tr("manageServer.resourcePack"))
				}
			}
			Preview(library, name.ifBlank { tr("selectServer.defaultName") }, target.takeIf { valid })
		}
	}
}

@Composable
private fun Field(label: String, error: String? = null, control: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
	Line(label, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.smallMedium)
	control()
	if (error != null) Line(error, color = PolyTheme.current.error, style = PolyTheme.current.typography.caption)
}

/** How the server will look in the list. Asked again once the player stops typing. */
@Composable
private fun Preview(library: Library, name: String, address: String?) {
	var asked by remember { mutableStateOf<ServerData?>(null) }
	LaunchedEffect(address) {
		asked = null
		if (address == null) return@LaunchedEffect
		delay(500)
		asked = ServerData(name, address, ServerData.Type.OTHER).also(library::ping)
	}
	val pings = library.pings
	Column(Modifier.width(268.dp).heightIn(min = 230.dp).card().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
		val server = asked
		Picture(pings.let { server?.iconBytes }, "globe", 72.dp)
		Line(name, style = style(16, FontWeight.Medium))
		if (server != null) {
			Status(server, pings)
			Welcome(if (server.state() == ServerData.State.SUCCESSFUL || server.state() == ServerData.State.INCOMPATIBLE) server.motd else null)
		} else Text(tr(if (address == null) "zenthra.join.type_address" else "multiplayer.status.pinging"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small.copy(textAlign = TextAlign.Center))
	}
}

@Composable
internal fun DirectDialog(library: Library, close: () -> Unit) {
	var address by remember { mutableStateOf(mc.options.lastMpIp) }
	val focus = remember { FocusRequester() }
	val target = address.trim()
	val valid = ServerAddress.isValidAddress(target)
	val go = {
		if (valid) {
			close()
			library.joinAt(target)
		}
	}
	ModalDialog(close, width = 440.dp, dismissOnScrim = false, title = { Line(tr("selectServer.direct"), style = PolyTheme.current.typography.title) }, buttons = {
		TextButton(tr("gui.cancel"), close, size = ControlSize.Large)
		TextButton(tr("zenthra.menu.play"), go, style = ControlStyle.Primary, size = ControlSize.Large, enabled = valid)
	}) {
		LaunchedEffect(Unit) { focus.requestFocus() }
		Field(tr("manageServer.enterIp"), if (target.isNotEmpty() && !valid) tr("zenthra.join.bad_address") else null) {
			TextField(address, { address = it }, Modifier.fillMaxWidth(), placeholder = "play.example.net", size = ControlSize.Large, invalid = target.isNotEmpty() && !valid, maxLength = 128, focusRequester = focus, onSubmit = go)
		}
	}
}
