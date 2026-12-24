package client.zenthra.hud

import client.zenthra.Zenthra
import client.zenthra.core.Lyrics
import client.zenthra.core.LyricsService
import client.zenthra.ui.Music
import client.zenthra.ui.mc
import java.io.IOException
import java.util.concurrent.Executors

/** The words of the song playing on the computer, for the HUD and the world. Nothing is asked to anyone while both are off. */
internal object Singer {
	private data class Wanted(val title: String, val artist: String, val album: String)

	/** Songs skipped quickly are not looked for, and the length comes a little after the title. */
	private const val SETTLED = 1000

	/** Replaced by the tests. */
	@JvmField
	var service = LyricsService()
	private val searcher by lazy { Executors.newSingleThreadExecutor { Thread(it, "Zenthra Lyrics").apply { isDaemon = true } } }

	/** The last songs, those without words too: they are not asked again. */
	private val known = object : LinkedHashMap<Wanted, Lyrics?>(16, 0.75f, true) {
		override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Wanted, Lyrics?>?) = size > 50
	}
	private var wanted: Wanted? = null
	private var since = 0L
	private var asked = false

	/** Nobody listens any more. */
	fun forget() {
		wanted = null
	}

	/** Looked at on each tick. Null: no song, or no words for it. */
	fun lyrics(): Lyrics? {
		val track = Music.track()
		// Velora's own words, those written by the player too: nothing to look for.
		track?.lyrics?.let { return it }
		val info = track?.info
		val song = info?.let { Wanted(it.displayTitle, it.artist.trim(), it.album.trim()) }
		if (song != wanted) {
			wanted = song
			since = System.currentTimeMillis()
			asked = false
		}
		if (song == null) return null
		if (!asked && song !in known && System.currentTimeMillis() - since >= SETTLED) {
			asked = true
			search(song, info.lengthMs)
		}
		return known[song]
	}

	/** Milliseconds from the start of the song, {@code shift} seconds later. */
	fun position(shift: Double): Long = (Music.track()?.info?.positionAt(System.currentTimeMillis()) ?: 0) + (shift * 1000).toLong()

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
}
