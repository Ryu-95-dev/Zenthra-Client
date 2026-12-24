package client.zenthra.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.core.Model
import client.zenthra.cosmetics.Cosmetics
import client.zenthra.cosmetics.Models
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.roundToInt

/** How one of the player's 3D models is worn: every change is seen at once on the player beside. */
@Composable
internal fun AdjustModel(id: String, place: Cosmetics.Place, modifier: Modifier, close: () -> Unit) {
	val model = remember(id) { Models.model(id) } ?: return
	var fit by remember(id) { mutableStateOf(model.fit()) }
	fun change(to: Model.Fit, keep: Boolean) {
		fit = to
		runCatching { Models.adjust(id, to, keep) }.onFailure { Zenthra.LOG.warn("Modèle 3D : {}", it.javaClass.simpleName) }
	}
	Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
		Text(tr("zenthra.wardrobe.model.adjust_hint"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
		Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
			@Composable
			fun Dial(key: String, value: Float, range: ClosedFloatingPointRange<Float>, turn: Boolean, with: (Float) -> Model.Fit) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
				val label = tr("zenthra.wardrobe.model.$key")
				val said = { it: Float -> if (turn) "${it.roundToInt()}°" else "${(it * 100).roundToInt()} %" }
				Row(Modifier.fillMaxWidth()) {
					Line(label, Modifier.weight(1f), style = PolyTheme.current.typography.small)
					Line(said(value), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				}
				Slider(value, { change(with(it), false) }, Modifier.fillMaxWidth(), range, if (turn) 1f else 0.01f, contentDescription = label, valueDescription = said, onValueChangeFinished = { change(fit, true) })
			}
			val far = -Model.Fit.FAR..Model.Fit.FAR
			val around = -180f..180f
			Dial("size", fit.size(), Model.Fit.SMALLEST..Model.Fit.BIGGEST, false) { Model.Fit(it, fit.x(), fit.y(), fit.z(), fit.yaw(), fit.pitch(), fit.roll()) }
			Dial("height", fit.y(), far, false) { Model.Fit(fit.size(), fit.x(), it, fit.z(), fit.yaw(), fit.pitch(), fit.roll()) }
			Dial("side", fit.x(), far, false) { Model.Fit(fit.size(), it, fit.y(), fit.z(), fit.yaw(), fit.pitch(), fit.roll()) }
			Dial("depth", fit.z(), far, false) { Model.Fit(fit.size(), fit.x(), fit.y(), it, fit.yaw(), fit.pitch(), fit.roll()) }
			Dial("yaw", fit.yaw(), around, true) { Model.Fit(fit.size(), fit.x(), fit.y(), fit.z(), it, fit.pitch(), fit.roll()) }
			Dial("pitch", fit.pitch(), around, true) { Model.Fit(fit.size(), fit.x(), fit.y(), fit.z(), fit.yaw(), it, fit.roll()) }
			Dial("roll", fit.roll(), around, true) { Model.Fit(fit.size(), fit.x(), fit.y(), fit.z(), fit.yaw(), fit.pitch(), it) }
		}
		Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			TextButton(tr("zenthra.reset"), "undo", { change(Models.first(model, place), true) }, Modifier.weight(1f), size = ControlSize.Large, fillWidth = true)
			TextButton(tr("gui.done"), "check", close, Modifier.weight(1f), style = ControlStyle.Primary, size = ControlSize.Large, fillWidth = true)
		}
	}
}

@Composable
internal fun ModelArt(id: String, modifier: Modifier) {
	val bytes = remember(id) { Models.art(id) }
	picture(bytes)?.let { Image(it, null, modifier, contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium) }
}
