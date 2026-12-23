package client.zenthra.hud

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.core.Lyrics
import client.zenthra.core.LyricsService
import client.zenthra.core.Place
import client.zenthra.core.Setting
import client.zenthra.ui.Music
import client.zenthra.ui.icon
import client.zenthra.ui.mc
import client.zenthra.ui.tr
import java.io.IOException
import java.util.concurrent.Executors
import org.polyfrost.design.ui.components.Icon

/** The song playing on the computer. Paused for a while, it leaves the screen. */
class MusicHud : HudElement("music", Place(2, 1, -4.0, -60.0)) {
	private val cover = add(Setting.Toggle("cover", true))
	private val progress = add(Setting.Toggle("progress", true))
	private val paused = add(Setting.Toggle("paused", true))

	private data class Song(val title: String, val artist: String, val art: Music.Art?, val filled: Int)

	private var song by mutableStateOf<Song?>(null)

	override val empty get() = song == null

	override fun started() {
		Music.acquire()
		super.started()
	}

	override fun stopped() {
		Music.release()
		song = null
		super.stopped()
	}

	override fun tick() {
		val track = Music.track()
		val info = track?.info
		song = if (info == null || !info.playing && !paused.get()) null
			else Song(short(info.displayTitle), short(info.artist.trim()), track.art, if (info.lengthMs > 0) (BAR * info.positionAt(System.currentTimeMillis()) / info.lengthMs).toInt().coerceIn(0, BAR) else -1)
	}

	@Composable
	override fun Content(demo: Boolean) {
		val song = song ?: if (demo) Song(tr("zenthra.module.music.title"), tr("zenthra.module.music.artist"), null, BAR * 2 / 5) else return
		val ink = Color(color.get())
		Row(Modifier.padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
			if (cover.get()) {
				val shape = RoundedCornerShape(radius.get().coerceAtMost(8.0).dp)
				if (song.art != null) Image(song.art.image, null, Modifier.size(30.dp).clip(shape))
				else Box(Modifier.size(30.dp).background(ink.copy(alpha = 0.12f), shape), contentAlignment = Alignment.Center) { Icon(icon("headphones"), null, Modifier.size(14.dp), ink) }
			}
			Column {
				Words(song.title)
				if (song.artist.isNotEmpty()) Words(song.artist, color = ink.copy(alpha = ink.alpha * 0.65f), scale = 0.85f)
				if (progress.get() && song.filled >= 0) Box(Modifier.padding(top = 3.dp, bottom = 1.dp).size(BAR.dp, 2.dp).background(ink.copy(alpha = 0.2f), PILL)) {
					Box(Modifier.width(song.filled.dp).height(2.dp).background(song.art?.accent?.let(::Color) ?: Color(Zenthra.UI.accent.get()), PILL))
				}
			}
		}
	}

	private fun short(text: String) = if (text.length <= LONGEST) text else text.take(LONGEST - 1).trimEnd() + "…"

	private companion object {
		const val BAR = 100
		const val LONGEST = 32
		val PILL = RoundedCornerShape(1.dp)
	}
}

/** The words of that song, at the right moment. Nothing is asked to anyone while this is off. */
class LyricsHud : HudElement("lyrics", Place(1, 2, 0.0, -72.0)) {
	private val around = add(Setting.Toggle("around", true))
	private val offset = add(Setting.Slider("offset", 0.0, -5.0, 5.0, 0.1))

	private data class Wanted(val title: String, val artist: String, val album: String)

	private data class Shown(val before: String, val now: String, val after: String)

	/** Replaced by the tests. */
	@JvmField
	var service = LyricsService()
	private val searcher by lazy { Executors.newSingleThreadExecutor { Thread(it, "Zenthra Lyrics").apply { isDaemon = true } } }

	/** The last songs, those without words too: they are not asked again. */
	private val known = object : LinkedHashMap<Wanted, Lyrics?>(16, 0.75f, true) {
		override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Wanted, Lyrics?>?) = size > 50
	}
	private var wanted: Wanted? = null
	private var since = 0
	private var shown by mutableStateOf<Shown?>(null)

	override val empty get() = shown == null

	override fun started() {
		Music.acquire()
		super.started()
	}

	override fun stopped() {
		Music.release()
		wanted = null
		shown = null
		super.stopped()
	}

	override fun tick() {
		val info = Music.track()?.info
		val song = info?.let { Wanted(it.displayTitle, it.artist.trim(), it.album.trim()) }
		if (song != wanted) {
			wanted = song
			since = 0
		}
		// Songs skipped quickly are not looked for, and the length comes a little after the title.
		if (song != null && ++since == SETTLED && song !in known) search(song, info.lengthMs)
		val lyrics = song?.let { known[it] }
		shown = if (info == null || lyrics == null) null else {
			val line = lyrics.at(info.positionAt(System.currentTimeMillis()) + (offset.get() * 1000).toLong())
			Shown(lyrics.text(line - 1), lyrics.text(line).ifEmpty { "…" }, lyrics.text(line + 1))
		}
	}

	private fun search(song: Wanted, length: Long) = searcher.execute {
		val found = try {
			service.find(song.title, song.artist, song.album, length)
		} catch (e: IOException) {
			// Not remembered: asked again the next time this song starts.
			Zenthra.LOG.info("Paroles impossibles à chercher : {}", e.javaClass.simpleName)
			return@execute
		}
		mc.execute { known[song] = found }
	}

	@Composable
	override fun Content(demo: Boolean) {
		val words = shown ?: if (demo) Shown(tr("zenthra.module.lyrics.before"), tr("zenthra.module.lyrics.now"), tr("zenthra.module.lyrics.after")) else return
		val ink = Color(color.get())
		val faded = ink.copy(alpha = ink.alpha * 0.5f)
		Column(horizontalAlignment = when (place.get().h) { 0 -> Alignment.Start; 1 -> Alignment.CenterHorizontally; else -> Alignment.End }) {
			// Empty lines keep their height: the words do not jump.
			if (around.get()) Words(words.before.ifEmpty { " " }, color = faded, scale = 0.9f)
			Words(words.now, scale = 1.15f)
			if (around.get()) Words(words.after.ifEmpty { " " }, color = faded, scale = 0.9f)
		}
	}

	private companion object {
		const val SETTLED = 20
	}
}
