package client.zenthra.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import kotlin.math.roundToInt
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.popupSurface
import org.polyfrost.design.ui.theme.PolyTheme

/** The first visit of the main menu: each part lit in turn, with a word about it. After PolyPlus' LobbyTour, GPL-3.0, © Polyfrost. */
internal object Tour {
	enum class Stop { PLAY, PAGES, PLAYER, TOOLS }

	private const val APPEAR = 450
	private val spots = mutableStateMapOf<Stop, Rect>()
	var shown by mutableStateOf(false)
		private set
	private var index by mutableIntStateOf(0)

	fun start() {
		index = 0
		shown = true
	}

	fun end() {
		shown = false
		Zenthra.UI.tour.set(false)
	}

	fun Modifier.tourStop(stop: Stop): Modifier = onGloballyPositioned { spots[stop] = it.boundsInRoot() }

	@Composable
	fun Layer() {
		val stop = Stop.entries[index]
		val spot = spots[stop] ?: return
		val density = LocalDensity.current
		val pad = with(density) { 8.dp.toPx() }
		val gap = with(density) { 16.dp.toPx() }
		val hole = Rect(spot.left - pad, spot.top - pad, spot.right + pad, spot.bottom + pad)
		val appear = remember { Animatable(0f) }
		LaunchedEffect(Unit) { appear.animateTo(1f, tween(if (Zenthra.UI.animations.get()) APPEAR else 0)) }
		val shape = PolyTheme.shape(16.dp)
		val scrim = PolyTheme.current.scrimColor
		BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = appear.value }.pointerInput(Unit) { detectTapGestures { } }) {
			val across = constraints.maxWidth.toFloat()
			val down = constraints.maxHeight.toFloat()
			Box(Modifier.fillMaxSize().drawBehind {
				val cut = Path().apply {
					addOutline(shape.createOutline(hole.size, layoutDirection, this@drawBehind))
					translate(hole.topLeft)
				}
				drawPath(Path().apply {
					fillType = PathFillType.EvenOdd
					addRect(Rect(0f, 0f, size.width, size.height))
					addPath(cut)
				}, scrim)
			})
			Box(Modifier.offset { IntOffset(hole.left.roundToInt(), hole.top.roundToInt()) }.size(with(density) { hole.width.toDp() }, with(density) { hole.height.toDp() }).border(1.dp, PolyTheme.accent, shape))
			Column(
				Modifier.layout { measurable, limits ->
					val card = measurable.measure(limits.copy(minWidth = 0, minHeight = 0))
					val x = when (stop) {
						Stop.PLAY -> hole.left - gap - card.width
						Stop.PLAYER -> hole.right + gap
						Stop.PAGES -> hole.center.x - card.width / 2f
						Stop.TOOLS -> hole.right - card.width
					}
					val y = if (stop == Stop.PLAY || stop == Stop.PLAYER) hole.bottom - card.height else hole.bottom + gap
					layout(limits.maxWidth, limits.maxHeight) { card.place(x.coerceIn(gap, maxOf(gap, across - card.width - gap)).roundToInt(), y.coerceIn(gap, maxOf(gap, down - card.height - gap)).roundToInt()) }
				}.width(340.dp).popupSurface().padding(16.dp),
				verticalArrangement = Arrangement.spacedBy(10.dp),
			) {
				val name = stop.name.lowercase()
				Line(tr("zenthra.tour.step", index + 1, Stop.entries.size), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				Line(tr("zenthra.tour.$name"), style = PolyTheme.current.typography.titleSmall)
				Text(tr("zenthra.tour.$name.text"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					TextButton(tr("zenthra.tour.skip"), ::end, size = ControlSize.Large)
					Spacer(Modifier.weight(1f))
					val last = index == Stop.entries.lastIndex
					TextButton(tr(if (last) "zenthra.tour.done" else "zenthra.tour.next"), { if (last) end() else index++ }, size = ControlSize.Large, style = ControlStyle.Primary)
				}
			}
		}
	}
}
