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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import client.zenthra.core.Area
import client.zenthra.core.Module
import client.zenthra.core.Modules
import client.zenthra.core.Place
import client.zenthra.core.Setting
import client.zenthra.ui.foreignFont
import client.zenthra.ui.tr
import net.minecraft.client.gui.GuiGraphicsExtractor
import org.polyfrost.compose.text.MinecraftFontFamily
import org.polyfrost.compose.text.minecraftFontSize
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.roundToInt

/**
 * One thing shown while playing. What it shows is Compose state, looked up 20 times per second at most:
 * nothing is drawn again as long as it stays the same.
 */
abstract class HudElement(id: String, private val start: Place, font: String = "modern") : Module(id, Category.HUD, false), Modules.Ticking {
	val place = add(Setting.Spot("place", start))
	val size = add(Setting.Slider("size", 1.0, 0.5, 4.0, 0.01))
	private val font = add(Setting.Choice("font", *(listOf(font) + (listOf("modern", "minecraft", "mono") - font)).toTypedArray()))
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

	/** What is drawn: a colour the player did not choose follows the theme, when asked to. */
	val ink: Int get() = if (color.isInitial) Hud.theme()?.ink ?: color.get() else color.get()
	val paper: Int get() = if (background.isInitial) Hud.theme()?.paper ?: background.get() else background.get()
	val line: Int get() = if (border.isInitial) Hud.theme()?.line ?: border.get() else border.get()

	/** Bright colours are made for a dark background: darker next to a dark text, whose background is light. */
	protected fun readable(color: Color): Color = if (Color(ink).luminance() < 0.3f) lerp(color, Color.Black, 0.45f) else color

	/** Changes with the settings, which are not Compose state. */
	var version by mutableIntStateOf(0)
		private set

	/** Where it was last drawn, in pixels. */
	var bounds by mutableStateOf(Rect.Zero)
		internal set

	/** False: the player never moved it, and it may still come over another one. */
	internal var settled = false

	/** The game draws its own while this one is off: the editor shows it all the same, and moving it switches it on. */
	open val ofGame: Boolean get() = false

	/** While off, where the game has it. */
	internal val shownAt: Place get() = if (ofGame && !enabled()) start else place.get()

	internal val zoom: Double get() = if (ofGame && !enabled()) 1.0 else size.get()

	/** The player changes it in the editor. */
	open fun adopt() {
		if (!ofGame || enabled()) return
		place.reset()
		size.reset()
		setEnabled(true)
	}

	/** Nothing to show for now. */
	open val empty: Boolean get() = false

	/** False: draws its own backgrounds. */
	protected open val framed: Boolean get() = true

	/** {@code demo}: in the editor, examples replace what is missing. */
	@Composable
	protected abstract fun Content(demo: Boolean)

	/** Called for every frame, for what cannot wait. */
	open fun frame() {}

	/** Called for every frame before the interface is drawn, for what goes behind it. */
	open fun under(g: GuiGraphicsExtractor) {}

	/** Called for every frame once the interface is drawn, for what only the game can draw. */
	open fun over(g: GuiGraphicsExtractor) {}

	override fun changed() {
		version++
	}

	override fun started() = Hud.changed()

	override fun stopped() = Hud.changed()

	@Composable
	fun Show(demo: Boolean) {
		version
		val outer = LocalDensity.current
		CompositionLocalProvider(LocalDensity provides Density(outer.density * zoom.toFloat() * Hud.scale, 1f)) {
			if (!framed) Box { Content(demo) }
			else Box(Modifier.frame().padding(horizontal = (padding.get() + 2).dp, vertical = padding.get().dp)) { Content(demo) }
		}
	}

	protected fun Modifier.frame(fill: Color = Color(paper)): Modifier {
		val shape = RoundedCornerShape(radius.get().dp)
		val line = Color(this@HudElement.line)
		return background(fill, shape).then(if (line.alpha > 0) Modifier.border(0.75.dp, line, shape) else Modifier)
	}

	/** In the font and colour of the element. */
	@Composable
	protected fun Words(text: String, modifier: Modifier = Modifier, color: Color = Color(ink), scale: Float = 1f, middle: Boolean = false) = Words(AnnotatedString(text), modifier, color, scale, middle)

	/** Where the lines are put: 0 left, 1 in the middle, 2 right. */
	protected open val side: Int get() = when (align.get()) {
		"left" -> 0
		"center" -> 1
		"right" -> 2
		else -> place.get().h
	}

	/** The colours of the text itself come first. */
	@Composable
	protected fun Words(text: AnnotatedString, modifier: Modifier = Modifier, color: Color = Color(ink), scale: Float = 1f, middle: Boolean = false, line: Int = 12) {
		val side = if (middle) 1 else side
		val foreign = foreignFont(text.text)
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
			lineHeight = (line * scale).sp,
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
			// A window put away has no size: nothing to place.
			if (!space.hasBoundedWidth || !space.hasBoundedHeight) return@Layout layout(0, 0) {}
			val drawn = measurables.map { it.measure(Constraints()) }
			settle(shown, drawn.map { it.width / unit.toDouble() to it.height / unit.toDouble() }, space.maxWidth / unit.toDouble(), space.maxHeight / unit.toDouble())
			layout(space.maxWidth, space.maxHeight) {
				drawn.forEachIndexed { i, it ->
					val element = shown[i]
					element.version
					val place = element.shownAt
					val left = (place.left(it.width / unit.toDouble(), space.maxWidth / unit.toDouble()) * unit).roundToInt()
					val top = (place.top(it.height / unit.toDouble(), space.maxHeight / unit.toDouble()) * unit).roundToInt()
					it.place(left, top)
					element.bounds = Rect(Offset(left.toFloat(), top.toFloat()), Size(it.width.toFloat(), it.height.toFloat()))
				}
			}
		}
	}
}

/** Finds room, once, for the elements that would come over another one at their first place. */
private fun settle(shown: List<HudElement>, sizes: List<Pair<Double, Double>>, width: Double, height: Double) {
	if (shown.all { it.settled }) return
	fun area(at: Int): Area = shown[at].shownAt.let { Area(it.left(sizes[at].first, width), it.top(sizes[at].second, height), sizes[at].first, sizes[at].second) }
	// The game's own bar and the middle of the view.
	val avoided = listOf(Area(width / 2 - 95, height - 54, 190.0, 54.0), Area(width / 2 - 30, height / 2 - 30, 60.0, 60.0))
	val (moving, still) = shown.indices.partition { !shown[it].settled && shown[it].place.isInitial && !shown[it].ofGame }
	val taken = still.map(::area).toMutableList()
	// The effects come and go: the others first.
	for (at in moving.sortedBy { listOf("minimap", "potions").indexOf(shown[it].id()).let { rank -> if (rank < 0) 0.5 else rank.toDouble() } }) {
		val first = area(at)
		val free = first.apart(taken, avoided, width, height)
		if (free != first) shown[at].place.set(Place.of(free.left, free.top, free.width, free.height, width, height))
		taken += free
	}
	shown.forEach { it.settled = true }
}
