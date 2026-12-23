package client.zenthra.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import client.zenthra.core.Module
import client.zenthra.core.Modules
import client.zenthra.core.Place
import client.zenthra.core.Setting
import client.zenthra.ui.foreignFont
import client.zenthra.ui.tr
import org.polyfrost.compose.text.MinecraftFontFamily
import org.polyfrost.compose.text.minecraftFontSize
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.roundToInt

/**
 * One thing shown while playing. What it shows is Compose state, looked up 20 times per second at most:
 * nothing is drawn again as long as it stays the same.
 */
abstract class HudElement(id: String, start: Place) : Module(id, Category.HUD, false), Modules.Ticking {
	val place = add(Setting.Spot("place", start))
	val size = add(Setting.Slider("size", 1.0, 0.5, 4.0, 0.01))
	private val font = add(Setting.Choice("font", "modern", "minecraft", "mono"))
	val color = add(Setting.Color("color", 0xFFFFFFFF.toInt()))
	val background = add(Setting.Color("background", 0x8C101013.toInt()))
	val border = add(Setting.Color("border", 0x00FFFFFF))
	val radius = add(Setting.Slider("radius", 4.0, 0.0, 12.0, 1.0))
	val padding = add(Setting.Slider("padding", 2.0, 0.0, 10.0, 1.0))
	private val align = add(Setting.Choice("align", "auto", "left", "center", "right"))
	val shadow = add(Setting.Toggle("shadow", false))
	val locked = add(Setting.Toggle("locked", false))

	/** The settings every element has. */
	val common: List<Setting<*>> = settings().toList()

	/** The same look as another one: everything but its place, its size and its lock. */
	fun styleOf(other: HudElement) {
		if (other === this) return
		font.set(other.font.get())
		color.set(other.color.get())
		background.set(other.background.get())
		border.set(other.border.get())
		radius.set(other.radius.get())
		padding.set(other.padding.get())
		shadow.set(other.shadow.get())
	}

	/** Changes with the settings, which are not Compose state. */
	var version by mutableIntStateOf(0)
		private set

	/** Where it was last drawn, in pixels. */
	var bounds by mutableStateOf(Rect.Zero)
		internal set

	/** Nothing to show for now. */
	open val empty: Boolean get() = false

	/** False: draws its own backgrounds. */
	protected open val framed: Boolean get() = true

	/** {@code demo}: in the editor, examples replace what is missing. */
	@Composable
	protected abstract fun Content(demo: Boolean)

	/** Called for every frame, for what cannot wait. */
	open fun frame() {}

	override fun changed() {
		version++
	}

	override fun started() = Hud.changed()

	override fun stopped() = Hud.changed()

	@Composable
	fun Show(demo: Boolean) {
		version
		val outer = LocalDensity.current
		CompositionLocalProvider(LocalDensity provides Density(outer.density * size.get().toFloat() * Hud.scale, 1f)) {
			if (!framed) Box { Content(demo) }
			else Box(Modifier.frame().padding(horizontal = (padding.get() + 2).dp, vertical = padding.get().dp)) { Content(demo) }
		}
	}

	protected fun Modifier.frame(fill: Color = Color(background.get())): Modifier {
		val shape = RoundedCornerShape(radius.get().dp)
		val line = Color(border.get())
		return background(fill, shape).then(if (line.alpha > 0) Modifier.border(0.75.dp, line, shape) else Modifier)
	}

	/** In the font and colour of the element. */
	@Composable
	protected fun Words(text: String, modifier: Modifier = Modifier, color: Color = Color(this.color.get()), scale: Float = 1f, middle: Boolean = false) {
		val side = if (middle) 1 else when (align.get()) {
			"left" -> 0
			"center" -> 1
			"right" -> 2
			else -> place.get().h
		}
		val foreign = foreignFont(text)
		val minecraft = font.get() == "minecraft" || foreign == MinecraftFontFamily
		BasicText(text, modifier, TextStyle(
			color = color,
			fontFamily = when {
				minecraft -> MinecraftFontFamily
				foreign != null -> foreign
				font.get() == "mono" -> FontFamily.Monospace
				else -> PolyTheme.POLYFROSTED_DARK.fontFamily
			},
			fontSize = if (minecraft) minecraftFontSize(scale) else (9.5f * scale).sp,
			lineHeight = (12 * scale).sp,
			fontWeight = if (minecraft) FontWeight.Normal else FontWeight.Medium,
			textAlign = when (side) {
				0 -> TextAlign.Start
				1 -> TextAlign.Center
				else -> TextAlign.End
			},
			shadow = if (shadow.get()) Shadow(Color.Black.copy(alpha = 0.6f * color.alpha), Offset(LocalDensity.current.density * 0.8f, LocalDensity.current.density * 0.8f)) else null,
		), softWrap = false)
	}
}

/** One short text. */
abstract class TextElement(id: String, start: Place, private val example: String, labelled: Boolean = true) : HudElement(id, start) {
	private val label = if (labelled) add(Setting.Toggle("label", true)) else null
	private var text by mutableStateOf<String?>(null)

	override val empty get() = text == null

	/** Null: nothing to show. */
	protected abstract fun value(): String?

	override fun tick() {
		text = value()
	}

	@Composable
	override fun Content(demo: Boolean) {
		val shown = text ?: if (demo) example else return
		Words(if (label?.get() == true) tr("zenthra.hud.text.${id()}", shown) else shown)
	}
}

/** Puts each element at its place, never outside of the screen. {@code unit}: pixels in one unit of the game's interface. */
@Composable
internal fun HudSpace(elements: List<HudElement>, unit: Float, demo: Boolean) {
	val shown = elements.filter { demo || !it.empty }
	CompositionLocalProvider(LocalDensity provides Density(unit, 1f)) {
		Layout({ for (element in shown) key(element.id()) { Box { element.Show(demo) } } }, Modifier.fillMaxSize()) { measurables, space ->
			val drawn = measurables.map { it.measure(Constraints()) }
			layout(space.maxWidth, space.maxHeight) {
				drawn.forEachIndexed { i, it ->
					val element = shown[i]
					element.version
					val place = element.place.get()
					val left = (place.left(it.width / unit.toDouble(), space.maxWidth / unit.toDouble()) * unit).roundToInt()
					val top = (place.top(it.height / unit.toDouble(), space.maxHeight / unit.toDouble()) * unit).roundToInt()
					it.place(left, top)
					element.bounds = Rect(Offset(left.toFloat(), top.toFloat()), Size(it.width.toFloat(), it.height.toFloat()))
				}
			}
		}
	}
}
