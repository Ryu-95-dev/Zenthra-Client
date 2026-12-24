package client.zenthra.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.core.Lyrics
import client.zenthra.core.Velora
import java.io.IOException
import java.nio.file.Paths
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.delay
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.mediasession.MediaCommand
import org.polyfrost.mediasession.MediaInfo
import org.polyfrost.mediasession.MediaService
import org.polyfrost.mediasession.MediaWatcher
import org.polyfrost.mediasession.averageColor
import org.polyfrost.mediasession.vividColor

/*
 * The music playing on the computer (Spotify, a browser…), read from Windows by Polyfrost's MediaSession library.
 * Velora does not tell Windows: read from its own file.
 * Ported from PolyPlus (SystemMedia, PauseMediaWidget, MediaCardWidget), GPL-3.0, © Polyfrost.
 */

internal object Music {
	private val watcher by lazy { MediaWatcher() }
	private val decoder by lazy { Executors.newSingleThreadExecutor { Thread(it, "Zenthra Media Art").apply { isDaemon = true } } }

	@Volatile
	private var failed = false

	@Volatile
	private var decoding: ByteArray? = null

	@Volatile
	private var decoded: Pair<ByteArray, Art?>? = null

	/** Replaces what the computer plays, in the tests. */
	@JvmField
	@Volatile
	var pretend: MediaInfo? = null

	class Art(val image: ImageBitmap, val accent: Int, val average: Int?)

	/** {@code lyrics}: the player's own, when it gives them. */
	class Track(val info: MediaInfo, val art: Art?, val lyrics: Lyrics? = null)

	fun supported(): Boolean = safely(false) { MediaService.isSupported() }

	fun acquire() {
		VeloraPlayer.acquire()
		safely(Unit) { watcher.acquire() }
	}

	fun release() {
		VeloraPlayer.release()
		safely(Unit) { watcher.release() }
	}

	fun send(command: MediaCommand) = if (fromVelora) VeloraPlayer.send(command) else safely(Unit) { watcher.send(command) }

	/** Where the music shown comes from: a paused song stays there, so that its button starts it again. */
	@Volatile
	private var fromVelora = false

	fun track(): Track? {
		pretend?.let { return Track(it, null) }
		val velora = VeloraPlayer.track
		val other = safely(null) { watcher.current }
		fromVelora = velora != null && (velora.info.playing || other == null || !other.playing && fromVelora)
		return if (fromVelora) velora else other?.let { Track(it, art()) }
	}

	private fun art(): Art? {
		val bytes = safely(null) { watcher.art } ?: return null
		decoded?.let { if (it.first === bytes) return it.second }
		if (decoding !== bytes) {
			decoding = bytes
			decoder.execute {
				val art = picture(bytes)
				if (decoding === bytes) decoded = bytes to art
			}
		}
		return null
	}

	fun picture(bytes: ByteArray): Art? = runCatching { PolyBitmap.decode(bytes)?.let { Art(it.asComposeImageBitmap(), vividColor(it.pixels, it.width, it.height), averageColor(it.pixels)) } }.getOrNull()

	/** A computer without this service must not lose its menu. */
	private inline fun <T> safely(fallback: T, block: () -> T): T {
		if (failed) return fallback
		return try {
			block()
		} catch (e: Throwable) {
			failed = true
			Zenthra.LOG.warn("Musique de l'ordinateur illisible", e)
			fallback
		}
	}
}

/** Its file is looked at four times a second, on another thread, and only while something shows the music. */
internal object VeloraPlayer {
	/** Replaced by the tests. */
	@JvmField
	@Volatile
	var source = Velora(Paths.get(System.getenv("APPDATA") ?: System.getProperty("user.home"), "Velora"))

	@Volatile
	var track: Music.Track? = null
		private set
	private val worker by lazy { Executors.newSingleThreadScheduledExecutor { Thread(it, "Zenthra Velora").apply { isDaemon = true } } }
	private var listeners = 0
	private var reading: ScheduledFuture<*>? = null
	private var seen: Pair<Velora, Long>? = null
	private var now: Velora.Now? = null
	private var cover: Pair<String, Music.Art?>? = null
	private var words: Pair<String, Lyrics?>? = null

	@Synchronized
	fun acquire() {
		if (listeners++ == 0) reading = worker.scheduleWithFixedDelay(::read, 0, READ_MILLIS, TimeUnit.MILLISECONDS)
	}

	@Synchronized
	fun release() {
		if (listeners == 0 || --listeners > 0) return
		reading?.cancel(false)
		reading = null
	}

	fun send(command: MediaCommand) {
		val code = when (command) {
			MediaCommand.Next -> Velora.NEXT
			MediaCommand.Previous -> Velora.PREVIOUS
			else -> Velora.TOGGLE
		}
		worker.execute {
			try {
				Velora.send(code)
			} catch (e: IOException) {
				Zenthra.LOG.info("Velora ne répond pas : {}", e.javaClass.simpleName)
			}
		}
	}

	private fun read() {
		try {
			val source = source
			val version = source to source.changed()
			if (version == seen) {
				if (now?.let { !Velora.running(it) } == true) show(source, null)
				return
			}
			show(source, source.read())
			seen = version
		} catch (e: Exception) {
			// Being replaced at this very moment, most often: read again the next time.
			Zenthra.LOG.debug("Velora illisible", e)
		}
	}

	private fun show(source: Velora, song: Velora.Now?) {
		now = song
		track = song?.let {
			if (it.cover != null && cover?.first != it.cover) cover = it.cover to Music.picture(source.cover())
			if (it.lyrics != null && words?.first != it.lyrics) words = it.lyrics to Lyrics.parse(it.lyrics).takeIf { read -> read.lines.isNotEmpty() }
			Music.Track(VeloraInfo.of(it), if (it.cover == null) null else cover?.second, if (it.lyrics == null) null else words?.second)
		}
	}
}

private const val READ_MILLIS = 250L
private const val TONE_MILLIS = 450
private val DARK_INK = Color(0xFF101114)

private class Tone(val accent: Color, val average: Color, val presence: Float)

private enum class Glyph { PREVIOUS, NEXT, PLAY, PAUSE }

@Composable
private fun rememberTrack(): Music.Track? {
	DisposableEffect(Unit) {
		Music.acquire()
		onDispose { Music.release() }
	}
	var track by remember { mutableStateOf(Music.track(), object : SnapshotMutationPolicy<Music.Track?> {
		// The interface is only drawn again when something changed.
		override fun equivalent(a: Music.Track?, b: Music.Track?) = a === b || a != null && b != null && a.info == b.info && a.art === b.art && a.lyrics === b.lyrics
	}) }
	LaunchedEffect(Unit) {
		while (true) {
			delay(READ_MILLIS)
			track = Music.track()
		}
	}
	return track
}

@Composable
private fun rememberTone(track: Music.Track?): Tone {
	val accent = track?.art?.accent?.let(::Color) ?: PolyTheme.accent
	val average = track?.art?.average?.let(::Color) ?: accent
	val shownAccent by animateColorAsState(accent, tween(TONE_MILLIS))
	val shownAverage by animateColorAsState(average, tween(TONE_MILLIS))
	val presence by animateFloatAsState(if (track != null) 1f else 0f, tween(TONE_MILLIS))
	return Tone(shownAccent, shownAverage, presence)
}

@Composable
private fun rememberNow(playing: Boolean): State<Long> {
	val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
	LaunchedEffect(playing) {
		now.longValue = System.currentTimeMillis()
		while (playing) {
			delay(READ_MILLIS)
			now.longValue = System.currentTimeMillis()
		}
	}
	return now
}

/** What is playing, with its picture and its colours, and the three buttons. {@code always}: also when nothing plays. */
@Composable
internal fun MediaCard(modifier: Modifier, always: Boolean = true) {
	val track = rememberTrack()
	if (track == null && !always) return
	val tone = rememberTone(track)
	val accent = vivid(tone.accent, PolyTheme.accent)
	val hover = rememberHoverState()
	val moving = Zenthra.UI.shows(Zenthra.UI.animations)
	Box(modifier.height(124.dp).panel().hoverable(hover.interactionSource)) {
		PanelWash(tone)
		Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
			Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
				Artwork(track?.art, tone)
				Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
					val muted = PolyTheme.current.mutedText
					if (track == null) {
						Line(tr("zenthra.music.nothing"), color = muted, style = style(14, FontWeight.Medium))
						Line(tr("zenthra.music.nothing_hint"), color = muted, style = style(12))
					} else {
						Title(track.info.displayTitle, hover.hovered && moving)
						val meta = listOf(track.info.artist.trim(), track.info.appName).filter { it.isNotBlank() }.distinct().joinToString(" · ")
						Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
							if (meta.isNotEmpty()) Line(meta, Modifier.weight(1f, fill = false), muted, style(12))
							if (track.info.playing) Equalizer(accent, moving)
						}
					}
				}
				Toggle(track, tone)
			}
			Row(Modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically) {
				Skip(Glyph.PREVIOUS, tr("zenthra.music.previous"), track?.info?.canPrevious == true) { Music.send(MediaCommand.Previous) }
				Progress(track, accent, Modifier.weight(1f).padding(horizontal = 8.dp))
				Skip(Glyph.NEXT, tr("zenthra.music.next"), track?.info?.canNext == true) { Music.send(MediaCommand.Next) }
			}
		}
	}
}

@Composable
private fun Title(text: String, scroll: Boolean) {
	if (scroll) Text(text, Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 700, velocity = 22.dp), style = style(14, FontWeight.Medium).let { style -> foreignFont(text)?.let { style.copy(fontFamily = it) } ?: style }, maxLines = 1, softWrap = false)
	else Line(text, style = style(14, FontWeight.Medium))
}

@Composable
private fun Artwork(art: Music.Art?, tone: Tone) {
	val shape = PolyTheme.shape(12.dp)
	if (art == null) {
		Box(Modifier.size(64.dp).background(PolyTheme.current.textColor.copy(alpha = 0.05f), shape).border(1.dp, PolyTheme.current.borderColor, shape), contentAlignment = Alignment.Center) {
			Icon(icon("headphones"), null, Modifier.size(27.dp), PolyTheme.current.mutedText)
		}
		return
	}
	val glow = tone.accent.copy(alpha = 0.45f * tone.presence)
	Box(Modifier.size(64.dp).drawBehind {
		val center = Offset(size.width / 2, size.height * 0.58f)
		val reach = size.minDimension * 0.78f
		drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), center, reach), reach, center)
	}) { Image(art.image, null, Modifier.matchParentSize().clip(shape), contentScale = ContentScale.Crop) }
}

@Composable
private fun Equalizer(color: Color, moving: Boolean) {
	val frame = if (moving) produceState(0L) { while (true) withFrameNanos { value = it } } else null
	Canvas(Modifier.size(10.dp, 9.dp)) {
		val seconds = (frame?.value ?: 0L) / 1e9
		val bar = size.width / 4.2f
		val gap = (size.width - bar * 3) / 2
		for (i in 0 until 3) {
			val level = if (frame == null) STILL[i] else 0.25f + 0.75f * abs(sin(seconds * SPEEDS[i] + i * 1.2)).toFloat()
			drawRoundRect(color, Offset(i * (bar + gap), size.height * (1 - level)), Size(bar, size.height * level), CornerRadius(bar / 2))
		}
	}
}

private val STILL = floatArrayOf(0.55f, 0.9f, 0.7f)
private val SPEEDS = doubleArrayOf(5.1, 6.7, 4.3)

@Composable
private fun Progress(track: Music.Track?, accent: Color, modifier: Modifier) {
	val now = rememberNow(track?.info?.playing == true)
	val at = track?.info?.positionAt(now.value) ?: 0
	val length = track?.info?.lengthMs ?: 0
	Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		Time(at)
		ProgressBar(if (length > 0) (at.toFloat() / length).coerceIn(0f, 1f) else 0f, Modifier.weight(1f), tint = accent, thickness = 4.dp)
		if (track == null || length > 0) Time(length)
	}
}

@Composable
private fun Time(ms: Long) {
	val seconds = (ms / 1000).coerceAtLeast(0)
	val text = if (seconds >= 3600) "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60) else "%d:%02d".format(seconds / 60, seconds % 60)
	Line(text, color = PolyTheme.current.mutedText, style = style(10).copy(fontFeatureSettings = "tnum"))
}

@Composable
private fun Skip(glyph: Glyph, label: String, enabled: Boolean, onClick: () -> Unit) {
	IconButton(label, onClick, enabled = enabled, tooltip = label.takeIf { enabled }, tooltipPlacement = TooltipPlacement.AboveCenter, shape = PolyTheme.shape(8.dp), frameSize = 28.dp) { tint -> Drawn(glyph, tint, 12.dp) }
}

@Composable
private fun Toggle(track: Music.Track?, tone: Tone) {
	val hover = rememberHoverState()
	val enabled = track?.info?.canToggle == true
	val playing = track?.info?.playing == true
	val lit = hover.hovered && enabled
	val base = if (track != null) vivid(tone.accent, PolyTheme.accent) else PolyTheme.current.textColor.copy(alpha = 0.08f)
	val fill = if (lit) lerp(base, Color.White, 0.16f) else base
	val ink = if (track == null) PolyTheme.current.mutedText else if (fill.luminance() > 0.45f) DARK_INK else Color.White
	val faded = PolyTheme.current.disabledAlpha
	val label = tr(if (playing) "zenthra.music.pause" else "zenthra.music.play")
	TooltipBox(label.takeIf { enabled }, placement = TooltipPlacement.AboveCenter) {
		Box(
			Modifier.size(36.dp).graphicsLayer {
				alpha = if (enabled) 1f else faded
				scaleX = if (lit) 1.06f else 1f
				scaleY = scaleX
			}.background(fill, PolyTheme.current.circleShape).hoverable(hover.interactionSource)
				.control(label, { Music.send(MediaCommand.Toggle) }, enabled = enabled, indication = false, interactionSource = hover.interactionSource),
			contentAlignment = Alignment.Center,
		) { Drawn(if (playing) Glyph.PAUSE else Glyph.PLAY, ink, 14.dp) }
	}
}

@Composable
private fun Drawn(glyph: Glyph, color: Color, size: Dp) = Canvas(Modifier.size(size)) {
	when (glyph) {
		Glyph.PLAY -> triangle(color, 0.22f, 0.86f, 0.1f, 0.9f)
		Glyph.PAUSE -> {
			pill(color, 0.2f, 0.1f, 0.22f, 0.8f)
			pill(color, 0.58f, 0.1f, 0.22f, 0.8f)
		}
		Glyph.NEXT -> {
			triangle(color, 0.08f, 0.66f, 0.14f, 0.86f)
			pill(color, 0.72f, 0.14f, 0.16f, 0.72f)
		}
		Glyph.PREVIOUS -> {
			pill(color, 0.12f, 0.14f, 0.16f, 0.72f)
			triangle(color, 0.92f, 0.34f, 0.14f, 0.86f)
		}
	}
}

/** Its point is at {@code tip}, on either side. */
private fun DrawScope.triangle(color: Color, base: Float, tip: Float, top: Float, bottom: Float) = drawPath(Path().apply {
	moveTo(base * size.width, top * size.height)
	lineTo(tip * size.width, (top + bottom) / 2 * size.height)
	lineTo(base * size.width, bottom * size.height)
	close()
}, color)

private fun DrawScope.pill(color: Color, left: Float, top: Float, width: Float, height: Float) =
	drawRoundRect(color, Offset(left * size.width, top * size.height), Size(width * size.width, height * size.height), CornerRadius(width * size.width / 2.5f))

// ---- Colours of the picture

@Composable
private fun BoxScope.PanelWash(tone: Tone) {
	if (tone.presence <= 0f) return
	val light = PolyTheme.current.isLight
	fun wash(color: Color, alpha: Float) = readable(color, light).copy(alpha = alpha * tone.presence)
	Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to wash(tone.accent, 0.42f), 0.45f to wash(lerp(tone.accent, tone.average, 0.5f), 0.2f), 1f to wash(tone.average, 0.06f))))
}

private fun readable(color: Color, light: Boolean): Color {
	val shine = color.luminance()
	return if (light) lerp(color, Color.White, ((0.65f - shine) / 0.65f).coerceIn(0f, 1f) * 0.55f) else lerp(color, Color.Black, ((shine - 0.35f) / 0.65f).coerceIn(0f, 1f) * 0.55f)
}

private fun hsl(color: Color): FloatArray {
	val max = maxOf(color.red, color.green, color.blue)
	val min = minOf(color.red, color.green, color.blue)
	val lightness = (max + min) / 2
	val delta = max - min
	if (delta <= 0) return floatArrayOf(0f, 0f, lightness)
	val hue = when (max) {
		color.red -> 60 * ((color.green - color.blue) / delta).mod(6f)
		color.green -> 60 * ((color.blue - color.red) / delta + 2)
		else -> 60 * ((color.red - color.green) / delta + 4)
	}
	return floatArrayOf(hue, (delta / (1 - abs(2 * lightness - 1))).coerceIn(0f, 1f), lightness)
}

/** The picture's colour, bright enough for a button; the accent instead of a grey. */
private fun vivid(color: Color, fallback: Color): Color {
	val own = hsl(color)
	val source = if (own[1] < 0.08f) hsl(fallback) else own
	return Color.hsl(source[0], source[1].coerceAtLeast(0.45f), own[2].coerceIn(0.42f, 0.66f), color.alpha)
}
