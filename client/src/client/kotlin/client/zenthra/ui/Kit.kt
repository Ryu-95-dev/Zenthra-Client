package client.zenthra.ui

import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import client.zenthra.Zenthra
import client.zenthra.ui.Tour.tourStop
import client.zenthra.lobby.Lobby
//? if <1.21.2
/*import net.minecraft.client.gui.GuiGraphicsExtractor*/
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.options.OptionsScreen
import org.polyfrost.compose.composables.align
//? if >1.21.10 || <1.21.2
import org.polyfrost.compose.host.LocalMaxDensity
import org.polyfrost.compose.minecraft.screen.ComposeScreen
import org.polyfrost.compose.text.MinecraftFontFamily
import org.polyfrost.design.ui.components.ButtonDefaults
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.ProvideThemeVariant
import org.polyfrost.design.ui.components.TabActivation
import org.polyfrost.design.ui.components.TabItem
import org.polyfrost.design.ui.components.TabRow
import org.polyfrost.design.ui.components.TabStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.theme.PolyTheme

/*
 * Pieces shared by Zenthra's screens. The layout, sizes and gradients are adapted from PolyPlus' lobby
 * (LobbyKit, LobbyChrome, LobbyPageKit, PauseKit), GPL-3.0, © Polyfrost.
 */

internal object Layout {
	const val WIDTH = 1600f
	const val HEIGHT = 900f
	const val SMALLEST = 0.6f
	val Margin = 28.dp
	val Gap = 16.dp
	val Bar = 64.dp
	val Top = 72.dp
	/** The player's bar and the column above it, at the bottom left. */
	val Left = 340.dp
	val BarHeight = 52.dp
	/** The block to play, at the bottom right. */
	val Unit = 350.dp
	val UnitHeight = 340.dp
	val PageBottom = Margin + BarHeight + Gap
	val RightBottom = Margin + UnitHeight + Gap
	val PageGap = 12.dp
}

/** Zenthra's own icons (Lucide), or one of the components' by its name. */
internal fun icon(name: String) = "assets/zenthra/icons/$name.svg"

internal fun open(screen: Screen?) = mc.gui.setScreen(screen)

/** The options, Zenthra's or the game's. */
internal fun options(from: Screen?) = open(if (Zenthra.UI.settings.get()) SettingsScreen(from) else OptionsScreen(from!!, mc.options))

/** A screen drawn by the engine, in 1600 × 900 units whatever the window and the game's interface scale. */
abstract class ZenthraScreen(protected val parent: Screen?) : ComposeScreen(RenderMode.ON_DEMAND, Engine) {
	init {
		Look.refresh()
	}

	@Composable
	protected abstract fun BoxScope.Content()

	@Composable
	final override fun compose() {
		Scaled {
			if (mc.level != null) Content()
			else {
				// The camera rushes away: nothing is left but the scenery.
				var left by remember { mutableFloatStateOf(Lobby.leaving()) }
				LaunchedEffect(Unit) { while (true) withFrameNanos { left = Lobby.leaving() } }
				Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (hold) 1f else (1 - left * 2).coerceIn(0f, 1f) }) { Content() }
				Veil()
			}
		}
	}

	/** Stays while the camera leaves. */
	protected open val hold: Boolean get() = false

	override fun onClose() = open(parent)

//? if <1.21.2 {
/*	/^* The newer engine asks for it by itself. ^/
	protected open fun extractBeneathBlur(ctx: GuiGraphicsExtractor): Boolean = false

	override fun renderBackground(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, tickDelta: Float) {
		super.renderBackground(ctx, mouseX, mouseY, tickDelta)
		extractBeneathBlur(ctx)
	}
*///?}
}

@Composable
internal fun Scaled(content: @Composable BoxScope.() -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
	// A window put away has no size, and most of what we draw cannot do without one.
	if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight) return@BoxWithConstraints
	val outer = LocalDensity.current
	val fitted = minOf(constraints.maxWidth / Layout.WIDTH, constraints.maxHeight / Layout.HEIGHT
//? if >1.21.10 || <1.21.2
		, LocalMaxDensity.current
	)
	val scale = maxOf(fitted, Layout.SMALLEST) * Zenthra.UI.scale.get().toFloat()
	CompositionLocalProvider(LocalDensity provides Density(scale, outer.fontScale)) { Box(Modifier.fillMaxSize(), content = content) }
}

/** The white the camera rushes into, over everything. */
@Composable
internal fun Veil() {
	var white by remember { mutableFloatStateOf(Lobby.veil()) }
	LaunchedEffect(Unit) { while (true) withFrameNanos { white = Lobby.veil() } }
	if (white > 0) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = white)))
}

@Composable
internal fun style(size: Int, weight: FontWeight = FontWeight.Normal): TextStyle = PolyTheme.current.typography.body.copy(fontSize = size.sp, fontWeight = weight)

/** For letters that the interface's own fonts do not have: the computer's font, or the game's for Hebrew and Arabic. Null: nothing special. */
internal fun foreignFont(text: String): FontFamily? = when {
	text.none { it > '\u024F' && it !in '\u2000'..'\u22FF' } -> null
	text.any { it in '\u0590'..'\u08FF' || it in '\uFB1D'..'\uFDFF' || it in '\uFE70'..'\uFEFC' } -> MinecraftFontFamily
	else -> FontFamily.SansSerif
}

/** One line, cut with dots when it is too long. */
@Composable
internal fun Line(text: String, modifier: Modifier = Modifier, color: Color = PolyTheme.current.textColor, style: TextStyle = PolyTheme.current.typography.body) {
	Text(text, modifier, color, foreignFont(text)?.let { style.copy(fontFamily = it) } ?: style, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
}

@Composable
internal fun Modifier.panel(radius: Dp = 20.dp): Modifier {
	val shape = PolyTheme.shape(radius)
	return clip(shape).background(PolyTheme.current.pageBackground).border(1.dp, PolyTheme.current.borderColor, shape)
}

@Composable
internal fun Modifier.card(selected: Boolean = false, hovered: Boolean = false, radius: Dp = 14.dp): Modifier {
	val shape = PolyTheme.shape(radius)
	val theme = PolyTheme.current
	val line = if (selected) PolyTheme.accent else if (hovered) theme.textColor.copy(alpha = 0.35f) else theme.borderColor
	return clip(shape).background(theme.modCardBackground).border(1.dp, line, shape)
}

@Composable
internal fun Modifier.rowFrame(selected: Boolean, hovered: Boolean, shape: Shape = PolyTheme.shapes.medium): Modifier =
	clip(shape).background(if (selected) PolyTheme.accent else Color.Transparent).border(1.dp, if (hovered && !selected) PolyTheme.current.borderColor else Color.Transparent, shape)

/** Everything drawn right over the world is always on a dark shade, even with the light theme. */
@Composable
internal fun OverWorld(content: @Composable () -> Unit) = ProvideThemeVariant(dark = true, keepAccent = true, content = content)

@Composable
internal fun ink(): Color = PolyTheme.current.pageBackground.copy(alpha = 1f)

/** Shades at the top and at the bottom, so that the bar stays readable over any scenery. */
@Composable
internal fun BoxScope.Shades() = OverWorld {
	val ink = ink()
	Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.verticalGradient(0f to ink.copy(alpha = 0.92f), 0.42f to ink.copy(alpha = 0.74f), 1f to ink.copy(alpha = 0f))))
	Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(200.dp).background(Brush.verticalGradient(listOf(ink.copy(alpha = 0f), ink.copy(alpha = 0.6f)))))
}

@Composable
internal fun PlayButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
	val shape = if (Look.round) PolyTheme.current.buttonShape else PolyTheme.shape(12.dp)
	val faded = PolyTheme.current.disabledAlpha
	val source = remember { MutableInteractionSource() }
	val pressed by source.collectIsPressedAsState()
	Box(
		modifier.height(60.dp).graphicsLayer { alpha = if (enabled) 1f else faded }.clip(shape).background(PolyTheme.current.accentBrush, shape).then(if (enabled) Modifier.shaded(shape, pressed) else Modifier)
			.control(label, onClick, enabled = enabled, shape = shape, recipe = ButtonDefaults.Lift, interactionSource = source),
		contentAlignment = Alignment.Center,
	) { Line(label, color = ButtonDefaults.contentColor(ControlStyle.Primary), style = style(22, FontWeight.Medium)) }
}

@Composable
internal fun MenuRow(icon: String, label: String, height: Dp = 44.dp, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
	val hover = rememberHoverState()
	val lit = hover.hovered && enabled
	val ink = if (danger) PolyTheme.current.error else PolyTheme.current.textColor
	val faded = PolyTheme.current.disabledAlpha
	val shape = PolyTheme.shapes.medium
	Row(
		Modifier.fillMaxWidth().height(height).background(if (danger) ink.copy(alpha = if (lit) 0.2f else 0.1f) else if (lit) ink.copy(alpha = 0.07f) else Color.Transparent, shape)
			.rowFrame(false, lit, shape).graphicsLayer { alpha = if (enabled) 1f else faded }.hoverable(hover.interactionSource)
			.control(label, onClick, enabled = enabled, indication = false, interactionSource = hover.interactionSource).padding(horizontal = 12.dp),
		verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
	) {
		Icon(icon, null, Modifier.size(18.dp), ink)
		Line(label, Modifier.weight(1f), ink, style(16, FontWeight.Medium))
	}
}

@Composable
internal fun BarButton(icon: String, label: String, modifier: Modifier = Modifier, active: Boolean = false, onClick: () -> Unit) {
	IconButton(icon, label, onClick, modifier, style = IconButtonStyle.Hairline, tooltip = if (active) null else label, tooltipPlacement = TooltipPlacement.BelowCenter,
		restTint = PolyTheme.current.textColor, active = active, frameSize = 34.dp)
}

@Composable
internal fun FullscreenButton() = BarButton(icon("maximize"), tr("options.fullscreen")) { mc.options.fullscreen().set(!mc.options.fullscreen().get()) }

/** Where the player is. */
internal enum class Page(val key: String) {
	HOME("zenthra.menu.play"), WORLDS("zenthra.menu.play"), SERVERS("zenthra.menu.play"), GAME("zenthra.menu.game"),
	WARDROBE("zenthra.menu.wardrobe"), STATS("zenthra.menu.stats"),
	MODULES("zenthra.menu.modules"), MODS("zenthra.menu.mods"), SCENES("zenthra.menu.scenes")
}

/** The top bar. {@code home}: the main or Escape menu every page comes back to. */
@Composable
internal fun BoxScope.TopBar(page: Page, home: Screen?, tools: @Composable RowScope.() -> Unit) = OverWorld {
	val tabs = if (mc.level != null) listOf(Page.GAME, Page.MODULES, Page.MODS, Page.SCENES) else listOf(Page.HOME, Page.WARDROBE, Page.STATS, Page.MODULES, Page.MODS)
	Row(Modifier.align(Alignment.TopStart).fillMaxWidth().height(Layout.Bar).padding(horizontal = Layout.Margin), verticalAlignment = Alignment.CenterVertically) {
		Brand(Modifier.weight(1f))
		TabRow(tabs.map { TabItem(it, tr(it.key)) }, page.takeIf { it in tabs } ?: tabs.first(), { wanted ->
			when {
				wanted == page -> Unit
				wanted == Page.MODULES -> open(ModulesScreen(home))
				wanted == Page.MODS -> open(ModsScreen(home))
				wanted == Page.SCENES -> open(ScenesScreen(home))
				else -> {
					if (home is MainMenu) home.page = wanted
					if (mc.gui.screen() !== home) open(home)
				}
			}
		}, Modifier.tourStop(Tour.Stop.PAGES), style = TabStyle.Underline, size = ControlSize.Large, fill = false, track = false, underlineWidth = 28.dp, underlineThickness = 3.dp, activation = TabActivation.Manual)
		Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
			Row(Modifier.tourStop(Tour.Stop.TOOLS), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { tools() }
			if (mc.level != null) {
				Spacer(Modifier.width(2.dp))
				Line(mc.user.name, style = style(14, FontWeight.Medium))
				OwnFace(Modifier.clip(PolyTheme.shape(8.dp)), 32.dp)
			}
		}
	}
}

/** While the game starts, the brand is still on its way here. */
@Composable
internal fun Brand(modifier: Modifier) = Row(modifier.alpha(if (Startup.active) 0f else 1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
	Mark(28.dp)
	Text("ZENTHRA", style = style(20, FontWeight.Bold).copy(letterSpacing = 2.5.sp), maxLines = 1, softWrap = false)
}

/** Zenthra's sign, with nothing behind it. */
@Composable
internal fun Mark(size: Dp) {
	val accent = PolyTheme.accent
	Box(Modifier.size(size).drawBehind {
		val unit = this.size.width / 32
		val path = Path().apply {
			for (shape in Sign) {
				shape.forEachIndexed { at, (x, y) -> if (at == 0) moveTo(x * unit, y * unit) else lineTo(x * unit, y * unit) }
				close()
			}
		}
		drawPath(path, Brush.linearGradient(listOf(lerp(accent, Color.White, 0.6f), accent), Offset.Zero, Offset(this.size.width, this.size.height)))
	})
}

/** The outline of icons/logo.svg, straight lines only, in a square of 32. */
private val Sign: List<List<Pair<Float, Float>>> by lazy {
	val svg = ZenthraScreen::class.java.getResourceAsStream("/" + icon("logo"))!!.use { it.readBytes().decodeToString() }
	svg.substringAfter(" d=\"").substringBefore('"').split('Z').filter { it.isNotBlank() }.map { shape ->
		shape.trim().removePrefix("M").split('L').map { point -> point.trim().split(' ').let { (x, y) -> x.toFloat() to y.toFloat() } }
	}
}

/** From 0 to 1 when the screen opens. */
@Composable
internal fun reveal(millis: Int = 200): Float {
	var shown by remember { mutableStateOf(false) }
	LaunchedEffect(Unit) { shown = true }
	val amount by animateFloatAsState(if (shown || !Zenthra.UI.shows(Zenthra.UI.animations)) 1f else 0f, tween(millis, easing = FastOutSlowInEasing))
	return amount
}

@Composable
internal fun Dot(color: Color, size: Dp = 8.dp) = Box(Modifier.size(size).clip(PolyTheme.current.circleShape).background(color))

/** The scenery goes into the dark, and comes back out of it. */
@Composable
internal fun Dark(on: Boolean) {
	val dark by animateFloatAsState(if (on) 1f else 0f, tween(if (Zenthra.UI.shows(Zenthra.UI.animations)) 320 else 0, easing = FastOutSlowInEasing))
	if (dark > 0) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dark)))
}

/** One after the other, from below, as [come] goes from 0 to 1. */
internal fun Modifier.arriving(index: Int, come: () -> Float) = graphicsLayer {
	val here = (come() * 1.6f - index.coerceAtMost(6) * 0.1f).coerceIn(0f, 1f)
	alpha = here
	translationY = (1 - here) * 48.dp.toPx()
}

/** Milliseconds between two looks at values the game does not announce. */
internal const val WATCH = 500L


/** Behind the panels in the middle of the screen. */
@Composable
internal fun BoxScope.Backdrop() = OverWorld { Box(Modifier.fillMaxSize().background(ink().copy(alpha = 0.4f))) }
