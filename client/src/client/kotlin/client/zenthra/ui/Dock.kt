package client.zenthra.ui

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import net.minecraft.sounds.SoundSource
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.popupSurface
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.theme.PolyTheme

/* The bottom left of the main menu: what is playing, the player, the scenery and the game's music. After PolyPlus' LobbyDock and LobbyMusicButton, GPL-3.0, © Polyfrost. */

/** "2 h 05" or "12 min". */
internal fun duration(millis: Long): String {
	val minutes = millis / 60_000
	return if (minutes >= 60) tr("zenthra.time.hours", minutes / 60, "%02d".format(minutes % 60)) else tr("zenthra.time.minutes", minutes)
}

/** The player and the time played today; opens the statistics. */
@Composable
internal fun PlayerBar(today: Long, modifier: Modifier, onClick: () -> Unit) {
	Row(modifier.height(Layout.BarHeight).panel().control(mc.user.name, onClick, shape = PolyTheme.shape(20.dp)).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
		OwnFace(Modifier.clip(PolyTheme.shape(8.dp)), 32.dp)
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
			Line(mc.user.name, style = style(14, FontWeight.Medium))
			Line(tr("zenthra.menu.today", duration(today)), color = PolyTheme.current.mutedText, style = style(12))
		}
	}
}

@Composable
internal fun Dock(onScenes: () -> Unit) = Row(Modifier.height(Layout.BarHeight).panel().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
	DockTile("image", tr("zenthra.menu.scenes"), onClick = onScenes)
	GameMusic()
}

@Composable
private fun DockTile(icon: String, label: String, active: Boolean = false, faded: Boolean = false, onClick: () -> Unit) {
	val hover = rememberHoverState()
	val shape = PolyTheme.shape(14.dp)
	TooltipBox(label.takeIf { !active }, placement = TooltipPlacement.AboveCenter) {
		Box(
			Modifier.size(40.dp).rowFrame(false, hover.hovered || active, shape).hoverable(hover.interactionSource)
				.control(label, onClick, shape = shape, indication = false, interactionSource = hover.interactionSource),
			contentAlignment = Alignment.Center,
		) { Icon(icon(icon), null, Modifier.size(20.dp), if (faded) PolyTheme.current.mutedText else PolyTheme.current.textColor) }
	}
}

private const val OPEN_AFTER = 250L
private const val CLOSE_AFTER = 220L

/** What the music comes back to after having been muted. */
private var before = 0.5

/** Minecraft's own music: a click mutes it, staying on it shows its volume. */
@Composable
private fun GameMusic() {
	val option = remember { mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC) }
	var volume by remember { mutableDoubleStateOf(option.get()) }
	var dragging by remember { mutableStateOf(false) }
	val tile = rememberHoverState()
	val popup = rememberHoverState()
	val wanted = tile.hovered || popup.hovered || dragging
	var opened by remember { mutableStateOf(false) }
	LaunchedEffect(wanted) {
		delay(if (wanted) OPEN_AFTER else CLOSE_AFTER)
		opened = wanted
	}
	fun set(value: Double) {
		if (volume > 0) before = volume
		volume = value
		option.set(value)
	}
	Box(Modifier.hoverable(tile.interactionSource)) {
		val silent = volume <= 0
		DockTile(if (silent) "volume-x" else "volume-2", tr(if (silent) "zenthra.menu.music_on" else "zenthra.menu.music_off"), opened, silent) {
			set(if (silent) before else 0.0)
			mc.options.save()
		}
		if (opened) Popup(rememberAnchoredPosition(Placement.AboveCenter, 12.dp), properties = PopupProperties(focusable = false)) {
			Column(Modifier.hoverable(popup.interactionSource).width(260.dp).popupSurface().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
				Row(verticalAlignment = Alignment.CenterVertically) {
					Line(tr("zenthra.menu.game_music"), Modifier.weight(1f), style = style(14, FontWeight.Medium))
					Line("${(volume * 100).roundToInt()} %", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				}
				Slider(volume.toFloat(), {
					dragging = true
					set(it.toDouble())
				}, Modifier.fillMaxWidth(), 0f..1f, 0.05f, contentDescription = tr("zenthra.menu.game_music"), onValueChangeFinished = {
					dragging = false
					mc.options.save()
				})
			}
		}
	}
}
