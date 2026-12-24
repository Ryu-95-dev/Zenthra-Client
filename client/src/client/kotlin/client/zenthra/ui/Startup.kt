package client.zenthra.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import client.zenthra.Zenthra
import client.zenthra.lobby.Lobby
import com.mojang.blaze3d.platform.NativeImage
import java.util.concurrent.CompletableFuture
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.gui.GuiGraphicsExtractor
//? if >1.21.1
import net.minecraft.client.gui.GuiPipeline
//? if >=1.21.11
import net.minecraft.client.renderer.texture.MipmapStrategy
//? if >=26.4 {
//?} elif <1.21.2 {
/*import client.zenthra.old.Old
import net.minecraft.client.renderer.texture.SimpleTexture
*///?} else {
/*import net.minecraft.client.renderer.texture.ReloadableTexture
*///?}
//? if >1.21.1
import net.minecraft.client.renderer.texture.TextureContents
//? if >=26.4 {
import net.minecraft.client.renderer.texture.TextureProvider2d
//?}
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection
import net.minecraft.resources.Identifier
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.util.Util

/**
 * The game starting: the brand and its line in the middle, which then go to their place at the top of the menu while the scenery appears.
 * After PolyPlus' StartupOverlay and StartupCanvas, GPL-3.0, © Polyfrost.
 */
object Startup {
	private const val DARK = 0x0B0B0F
	private const val WHITE = 0xFFFFFF
	private const val MARK = 28f
	private const val GAP = 10.8f
	private const val WORD = 14.04f
	private const val ASPECT = 7.528f
	private const val HOLD_LIMIT = 15.0
	private const val FADE = 0.5f
	private const val RISE = 1.15f
	private const val LOAD_SHARE = 0.72f
	private const val HOLD_SHARE = 0.26f
	private const val RELOAD_FADE = 0.3f

	class Spot(val x: Float, val y: Float, val w: Float, val h: Float) {
		internal fun mix(to: Spot, t: Float) = Spot(lerp(x, to.x, t), lerp(y, to.y, t), lerp(w, to.w, t), lerp(h, to.h, t))
	}

	private class Lockup(val mark: Spot, val word: Spot) {
		val left get() = mark.x
		val width get() = word.x + word.w - mark.x
	}

	/** While it lasts, the menu is there but nobody sees it. */
	@JvmStatic
	var active by mutableStateOf(false)
		private set
	private var shown = 0f
	private var hold = 0L
	private var started = 0L
	private var fallback = 0L

	/** The menu is still behind it: nothing to click yet. */
	@JvmStatic
	val hiding get() = active && (started == 0L || since(started) < 0.6)

	/** The first load of the game. */
	@JvmStatic
	fun begin(fadeIn: Boolean, loaded: Boolean): Boolean = !fadeIn && !loaded && Zenthra.UI.startup.get().also { if (it) play() }

	/** From the beginning, even once the game has loaded. */
	@JvmStatic
	fun play() {
		active = true
		shown = 0f
		hold = 0
		started = 0
		fallback = 0
	}

	/** Something else wants to draw the loading of the game. */
	@JvmStatic
	fun abandon() = finished()

	/** Instead of Mojang's screen. */
	@JvmStatic
	fun frame(g: GuiGraphicsExtractor, partial: Float, reload: Float, holding: Boolean) {
		val canvas = Canvas(g)
		if (!holding) {
			draw(canvas, reload, false)
			return
		}
		canvas.below(partial)
		if (mc.gui.screen() is MainMenu) {
			// The scenery only loads once this screen is gone: the menu draws what follows.
			draw(canvas, 1f, true)
			mc.gui.setOverlay(null)
		} else if (draw(canvas, 1f, true)) {
			finished()
			mc.gui.setOverlay(null)
		}
	}

	/** Over the menu, until the brand is in its place. */
	internal fun over(g: GuiGraphicsExtractor) {
		if (!active || mc.gui.overlay() != null) return
		val canvas = Canvas(g)
		canvas.raise()
		if (draw(canvas, 1f, true)) finished()
	}

	class Reload {
		internal val start = Util.getNanos()
		internal var end = 0L
		internal var shown = 0f
	}

	/** The resources loaded again from one of our menus. */
	@JvmStatic
	fun reload(fadeIn: Boolean): Reload? = if (fadeIn && !active && Zenthra.UI.startup.get() && mc.gui.screen() is ZenthraScreen && (mc.connection == null || mc.isLocalServer)) Reload() else null

	/** True once it is over. */
	@JvmStatic
	fun reloading(g: GuiGraphicsExtractor, partial: Float, state: Reload, progress: Float, finished: Boolean): Boolean {
		if (finished && state.end == 0L) state.end = Util.getNanos()
		val moves = Zenthra.UI.shows(Zenthra.UI.animations)
		val enter = if (moves) clamp(since(state.start) / RELOAD_FADE) else 1f
		val leave = if (state.end == 0L) 0f else if (moves) clamp(since(state.end) / RELOAD_FADE) else 1f
		val canvas = Canvas(g)
		val alpha = min(enter, 1 - leave)
		if (alpha < 1) canvas.below(partial)
		if (leave >= 1) return true
		state.shown = clamp(max(state.shown, state.shown * 0.88f + (if (finished) 1f else progress) * 0.12f))
		canvas.rect(0f, 0f, canvas.width, canvas.height, tint(DARK, alpha))
		val hero = hero(canvas)
		canvas.brand(hero.mark, hero.word, alpha)
		val line = line(canvas, hero)
		canvas.rect(line.x, line.y, line.w, line.h, tint(WHITE, 0.1f * alpha))
		canvas.rect(line.x, line.y, line.w * state.shown, line.h, tint(accent(), alpha))
		return false
	}

	private fun draw(canvas: Canvas, reload: Float, holding: Boolean): Boolean {
		if (holding && hold == 0L) hold = Util.getNanos()
		val scenery = mc.gui.screen() is MainMenu && Zenthra.UI.shows(Zenthra.UI.scene) && !Lobby.failed()
		val late = holding && since(hold) > HOLD_LIMIT
		if (holding && started == 0L && (!scenery || late) || started != 0L && !Zenthra.UI.shows(Zenthra.UI.animations)) return fade(canvas)
		if (holding && started == 0L && Lobby.opening() > 0) started = Util.getNanos()
		val t = if (started == 0L) 0f else since(started)
		val target = when {
			started != 0L -> 1f
			!holding -> reload * LOAD_SHARE
			else -> LOAD_SHARE + HOLD_SHARE * (1 - exp(-since(hold) * 0.9f))
		}
		shown = clamp(max(shown, shown * 0.88f + target * 0.12f))
		return rise(canvas, t)
	}

	private fun fade(canvas: Canvas): Boolean {
		if (fallback == 0L) fallback = Util.getNanos()
		val t = since(fallback) / FADE
		val hero = hero(canvas)
		canvas.rect(0f, 0f, canvas.width, canvas.height, tint(DARK, 1 - t))
		canvas.brand(hero.mark, hero.word, 1 - clamp(t))
		return t >= 1
	}

	private fun rise(canvas: Canvas, t: Float): Boolean {
		val from = hero(canvas)
		val to = place(canvas)
		val moved = cubic((t - 0.08f) / 1.0f)
		canvas.rect(0f, 0f, canvas.width, canvas.height, tint(DARK, 1 - smooth(0.04f, 0.92f, t)))
		canvas.brand(from.mark.mix(to.mark, moved), from.word.mix(to.word, moved), 1f)
		val line = line(canvas, from)
		val left = 1 - cubic(t / 0.5f)
		canvas.rect(line.x + line.w * (1 - left) / 2, line.y, line.w * left, line.h, tint(WHITE, 0.1f * left))
		canvas.rect(line.x + line.w * (1 - left) / 2, line.y, line.w * left * (if (t > 0) 1f else shown), line.h, tint(accent(), left))
		return t >= RISE
	}

	/** In the middle. */
	private fun hero(canvas: Canvas): Lockup {
		val scale = min(canvas.width * 0.36f, canvas.height * 0.62f) / (MARK + GAP + WORD * ASPECT)
		return lockup((canvas.width - (MARK + GAP + WORD * ASPECT) * scale) / 2, canvas.height * 0.47f, scale)
	}

	/** Where the bar of the menu shows it. */
	private fun place(canvas: Canvas) = lockup(Layout.Margin.value * canvas.unit, Layout.Bar.value / 2 * canvas.unit, canvas.unit)

	private fun lockup(left: Float, middle: Float, scale: Float) = Lockup(
		Spot(left, middle - MARK * scale / 2, MARK * scale, MARK * scale),
		Spot(left + (MARK + GAP) * scale, middle - WORD * scale / 2, WORD * ASPECT * scale, WORD * scale),
	)

	private fun line(canvas: Canvas, hero: Lockup) = Spot(hero.left, hero.mark.y + hero.mark.h + 72 * canvas.unit, hero.width, canvas.thin)

	private fun finished() {
		active = false
		Art.release()
	}

	private fun accent() = Zenthra.UI.accent.get() and WHITE
	private fun since(moment: Long) = ((Util.getNanos() - moment) / 1e9).toFloat()
	private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
	private fun clamp(value: Float) = value.coerceIn(0f, 1f)
	private fun smooth(from: Float, to: Float, value: Float) = clamp((value - from) / (to - from)).let { it * it * (3 - 2 * it) }
	private fun cubic(value: Float) = clamp(value).let { if (it < 0.5f) 4 * it * it * it else (2 - 2 * it).let { u -> 1 - u * u * u / 2 } }
	private fun tint(rgb: Int, alpha: Float) = ((clamp(alpha) * 255).toInt() shl 24) or (rgb and WHITE)

	private class Canvas(private val g: GuiGraphicsExtractor) {
		val width = g.guiWidth().toFloat()
		val height = g.guiHeight().toFloat()
		private val pixels = mc.window.width / max(width, 1f)
		val thin = max(2 / pixels, 1f)
		/** One unit of our menus. */
		val unit = min(width / 1600, height / 900) * Zenthra.UI.scale.get().toFloat()

		fun below(partial: Float) {
			val screen = mc.gui.screen() ?: return
//? if >=26.4 {
			g.extractWithoutMouse { screen.extractRenderStateWithTooltipAndSubtitles(g) }
//?} elif >=26.1 {
/*			screen.extractRenderStateWithTooltipAndSubtitles(g, 0, 0, partial)
*///?} elif <1.21.2 {
/*			screen.renderWithTooltip(g, 0, 0, partial)
*///?} else {
/*			screen.renderWithTooltipAndSubtitles(g, 0, 0, partial)
*///?}
			raise()
		}

//? if >1.21.1 {
		fun raise() = g.nextStratum()
//?} else {
/*		fun raise() = Old.overScreen(g)
*///?}

		fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) = quad(Art.pixel, x, y, w, h, color)

		fun brand(mark: Spot, word: Spot, alpha: Float) {
			quad(Art.of(Art.mark, mark.h * pixels), mark.x, mark.y, mark.w, mark.h, tint(accent(), alpha))
			quad(Art.of(Art.letter, mark.h * pixels), mark.x, mark.y, mark.w, mark.h, tint(WHITE, alpha))
			quad(Art.of(Art.word, word.h * pixels), word.x, word.y, word.w, word.h, tint(WHITE, alpha))
		}

		private fun quad(art: Art, x: Float, y: Float, w: Float, h: Float, color: Int) {
			if (w <= 0 || h <= 0 || color ushr 24 == 0) return
			art.load()
			g.pose().pushMatrix()
			g.pose().translate(x, y)
			g.pose().scale(w / art.width, h / art.height)
//? if >1.21.1 {
			g.blit(GuiPipeline.TEXTURED, art.id, 0, 0, 0f, 0f, art.width, art.height, art.width, art.height, art.width, art.height, color)
//?} else {
/*			Old.picture(g, art.id, 0, 0, art.width, art.height, color)
*///?}
			g.pose().popMatrix()
		}
	}

	/** Read from the mod itself: the resources of the game are not there yet. */
	private class Art(name: String, val width: Int, val height: Int) {
		val id: Identifier = Identifier.fromNamespaceAndPath("zenthra", "startup/$name")
		private val path = "/assets/zenthra/startup/$name.png"
		private var loaded = false

		private fun image() = (Startup::class.java.getResourceAsStream(path) ?: error("Image absente : $path")).use { NativeImage.read(it) }
//? if >=1.21.11
		private fun read() = TextureContents(image(), TextureMetadataSection(true, true, MipmapStrategy.MEAN, 0f))
//? if >1.21.1 && <1.21.11
//		private fun read() = TextureContents(image(), TextureMetadataSection(true, true))

		fun load() {
			if (loaded) return
			loaded = true
//? if >=26.4 {
			mc.textureManager.registerProvider(id, object : TextureProvider2d() {
				override fun prepareState(resources: ResourceManager, id: Identifier) = read()
			})
			mc.textureManager.getTexture(id)
//?} elif <1.21.2 {
/*			mc.textureManager.register(id, object : SimpleTexture(id) {
				override fun getTextureImage(resources: ResourceManager) = TextureImage(TextureMetadataSection(true, true), image())
			})
*///?} else {
/*			mc.textureManager.registerAndLoad(id, object : ReloadableTexture(id) {
				override fun loadContents(resources: ResourceManager) = read()
			})
*///?}
		}

		companion object {
			val mark = listOf(64, 128, 256).map { Art("mark_$it", it, it) }
			val letter = listOf(64, 128, 256).map { Art("letter_$it", it, it) }
			val word = listOf(32 to 241, 64 to 482, 128 to 964, 256 to 1927).map { (h, w) -> Art("word_$h", w, h) }
			val pixel = Art("pixel", 1, 1)

			fun of(sizes: List<Art>, pixels: Float) = sizes.firstOrNull { it.height >= pixels } ?: sizes.last()

			fun release() = (mark + letter + word + pixel).filter { it.loaded }.forEach {
				it.loaded = false
				mc.textureManager.release(it.id)
			}
		}
	}
}
