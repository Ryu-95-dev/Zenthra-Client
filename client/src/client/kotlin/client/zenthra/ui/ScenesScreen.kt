package client.zenthra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.lobby.Lobby
import client.zenthra.lobby.Scenes
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.ButtonDefaults
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.theme.PolyTheme

/** The library of sceneries, docked beside the player: the one behind it changes at once. After PolyPlus' LobbySceneBrowser, GPL-3.0, © Polyfrost. */
class ScenesScreen(parent: Screen?) : ZenthraScreen(parent) {
	private var changes by mutableIntStateOf(0)
	private var renamed by mutableStateOf<String?>(null)

	private fun edit(change: () -> Unit) {
		change()
		changes++
	}

	@Composable
	override fun BoxScope.Content() {
		if (mc.level == null) {
			Box(Modifier.fillMaxSize().turning())
			Shades()
			Tag()
		} else Backdrop()
		TopBar(Page.SCENES, parent) {
			BarButton(icon("settings"), tr("menu.options")) { open(SettingsScreen(this@ScenesScreen)) }
			FullscreenButton()
		}
		val shown = reveal(240)
		Column(
			Modifier.align(Alignment.TopEnd).padding(top = Layout.Top, end = Layout.Margin, bottom = Layout.Margin).width(400.dp).fillMaxHeight()
				.graphicsLayer { alpha = shown; translationX = (1 - shown) * 60.dp.toPx() }.panel().padding(18.dp),
			verticalArrangement = Arrangement.spacedBy(14.dp),
		) {
			val scenes = remember(changes) { Scenes.all() }
			val chosen = remember(changes) { Scenes.chosen().id() }
			Row(verticalAlignment = Alignment.CenterVertically) {
				Line(tr("zenthra.menu.scenes"), Modifier.weight(1f), style = PolyTheme.current.typography.titleLarge)
				BarButton("close", tr("gui.done")) { onClose() }
			}
			ScrollContainer(rememberScrollState(), Modifier.weight(1f).fillMaxWidth(), fadingEdges = true) {
				Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
					for (scene in scenes) key(scene.id()) { if (scene.id() == renamed) Rename(scene) else Entry(scene, scene.id() == chosen) }
					Text(tr("zenthra.scene.hint"), Modifier.padding(6.dp), PolyTheme.current.mutedText, PolyTheme.current.typography.small)
				}
			}
			changes.let {
				Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
					val on = Zenthra.UI.scene
					val time = Zenthra.UI.sceneTime
					SettingRow(tr("zenthra.module.interface.scene"), null, null) { SwitchControl(tr("zenthra.module.interface.scene"), on.get()) { edit { on.set(it) } } }
					if (on.get()) SettingRow(tr("zenthra.module.interface.scene_time"), null, null) {
						ChoiceControl(tr("zenthra.module.interface.scene_time"), time.options.map { tr("zenthra.module.interface.scene_time.$it") }, time.options.indexOf(time.get())) { edit { time.set(time.options[it]) } }
					}
				}
			}
		}
	}

	@Composable
	private fun Entry(scene: Scenes.Entry, chosen: Boolean) {
		val hover = rememberHoverState()
		val ink = if (chosen) ButtonDefaults.contentColor(ControlStyle.Primary) else PolyTheme.current.textColor
		Row(
			Modifier.fillMaxWidth().rowFrame(chosen, hover.hovered).hoverable(hover.interactionSource).control(scene.name(), {
				edit {
					Scenes.choose(scene)
					Zenthra.UI.scene.set(true)
					Lobby.reload()
				}
			}, selected = chosen, indication = false, interactionSource = hover.interactionSource).heightIn(min = 48.dp).padding(start = 14.dp, end = 6.dp),
			verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
		) {
			Icon(icon(if (scene.mine()) "camera" else "image"), null, Modifier.size(18.dp), ink)
			Line(scene.name(), Modifier.weight(1f).padding(start = 10.dp), ink, style(15, FontWeight.Medium))
			IconButton(if (scene.favorite()) "star-filled" else "star", tr("zenthra.scene.favorite"), { edit { Scenes.favorite(scene, !scene.favorite()) } }, tint = ink)
			if (scene.mine()) {
				IconButton(icon("pencil"), tr("zenthra.scene.rename"), { renamed = scene.id() }, tint = ink)
				IconButton(icon("trash"), tr("zenthra.scene.delete"), {
					Confirm.ask(tr("zenthra.scene.delete_question", scene.name()), tr("zenthra.scene.delete_warning"), tr("zenthra.scene.delete"), {
						edit {
							Scenes.delete(scene)
							Lobby.reload()
						}
					}, icon = icon("trash"))
				}, tint = ink)
			}
		}
	}

	@Composable
	private fun Rename(scene: Scenes.Entry) {
		var name by remember { mutableStateOf(scene.name()) }
		val focus = remember { FocusRequester() }
		LaunchedEffect(Unit) { focus.requestFocus() }
		EscapeCloses { renamed = null }
		fun done() {
			if (name.isNotBlank()) Scenes.rename(scene, name.trim())
			renamed = null
			changes++
		}
		Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
			TextField(name, { name = it }, Modifier.weight(1f), maxLength = 40, focusRequester = focus, onSubmit = ::done)
			IconButton("tick", tr("gui.done"), ::done)
			IconButton("close", tr("gui.cancel"), { renamed = null })
		}
	}
}
