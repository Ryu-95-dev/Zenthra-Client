package client.zenthra.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import com.google.gson.JsonArray
import com.mojang.blaze3d.platform.InputConstants
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Screenshot
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme

/** The game's own pictures: by month, with favourites. Nothing is copied, a picture taken away goes to the recycle bin. */
class GalleryScreen(parent: Screen?) : ZenthraScreen(parent) {
	private class Shot(val path: Path, val time: Instant) {
		val name: String = path.fileName.toString()
		private val day = time.atZone(ZoneId.systemDefault())
		val month: String = MONTH.format(day).replaceFirstChar { it.titlecase(Locale.getDefault()) }
		val date: String = DATE.format(day)
	}

	/** Null: being read. */
	private var shots by mutableStateOf<List<Shot>?>(null)
	private var loved by mutableStateOf(emptySet<String>())
	private var onlyLoved by mutableStateOf(false)
	private var large by mutableStateOf<Shot?>(null)

	private val shown get() = shots.orEmpty().filter { !onlyLoved || it.name in loved }

	private fun read(): List<Shot> = runCatching {
		Files.list(folder()).use { files ->
			files.filter { it.toString().endsWith(".png", true) }.toList().map { Shot(it, Files.getLastModifiedTime(it).toInstant()) }.sortedByDescending { it.time }
		}
	}.getOrDefault(emptyList())

	private fun love(shot: Shot) {
		loved = if (shot.name in loved) loved - shot.name else loved + shot.name
		runCatching {
			Files.createDirectories(LOVED.parent)
			Files.writeString(LOVED, JsonArray().apply { loved.sorted().forEach { add(JsonPrimitive(it)) } }.toString())
		}.onFailure { Zenthra.LOG.warn("Favoris des captures non enregistrés", it) }
	}

	private fun delete(shot: Shot) = Confirm.ask(tr("zenthra.gallery.delete_question"), tr("zenthra.gallery.delete_warning", shot.date), tr("zenthra.gallery.delete"), {
		PackFiles.remove(listOf(shot.path), true) { failed ->
			if (failed.isEmpty()) {
				// The next one takes its place.
				val at = shown.indexOf(shot)
				shots = shots.orEmpty() - shot
				if (large === shot) large = shown.getOrNull(at.coerceAtMost(shown.lastIndex))
			}
		}
	}, icon = icon("trash"))

	private fun step(by: Int) {
		large = shown.getOrNull(shown.indexOf(large) + by) ?: large
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		if (large != null) when (event.key()) {
			InputConstants.KEY_ESCAPE -> return true.also { large = null }
			InputConstants.KEY_LEFT -> return true.also { step(-1) }
			InputConstants.KEY_RIGHT -> return true.also { step(1) }
		}
		return super.keyPressed(event)
	}

	@Composable
	override fun BoxScope.Content() {
		LaunchedEffect(Unit) {
			withContext(Dispatchers.IO) { runCatching { JsonParser.parseString(Files.readString(LOVED)).asJsonArray.map { it.asString }.toSet() }.getOrDefault(emptySet()) to read() }.let { (names, found) ->
				loved = names
				shots = found
			}
		}
		Backdrop()
		val picture = large
		if (picture != null) return Large(picture)
		Column(Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 1300.dp).fillMaxSize().panel().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				Line(tr("zenthra.gallery"), Modifier.weight(1f), style = PolyTheme.current.typography.titleLarge)
				Chip(tr("zenthra.gallery.all"), !onlyLoved, { onlyLoved = false })
				Chip(tr("zenthra.gallery.loved"), onlyLoved, { onlyLoved = true })
				TextButton(tr("zenthra.photo.folder"), { openFolder(folder()) })
				BarButton("close", tr("gui.done")) { onClose() }
			}
			val whole = Modifier.weight(1f).fillMaxWidth()
			when {
				shots == null -> EmptyState(tr("zenthra.menu.loading"), whole)
				shown.isEmpty() -> EmptyState(tr(if (onlyLoved) "zenthra.gallery.none_loved" else "zenthra.gallery.none"), whole, icon = icon("image"))
				else -> {
					val state = rememberLazyGridState()
					ScrollContainer(state, whole, fadingEdges = true) {
						LazyVerticalGrid(GridCells.Adaptive(260.dp), Modifier.fillMaxSize().padding(end = 12.dp), state, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
							for ((month, those) in shown.groupBy { it.month }) {
								item(month, { GridItemSpan(maxLineSpan) }) { SectionHeader(month) }
								items(those, { it.name }) { Tile(it) }
							}
						}
					}
				}
			}
		}
	}

	@Composable
	private fun Tile(shot: Shot) {
		val shape = PolyTheme.shape(12.dp)
		Box(Modifier.fillMaxWidth().aspectRatio(16f / 9).clip(shape).background(PolyTheme.current.componentBackground).border(1.dp, PolyTheme.current.borderColor, shape).control(shot.date, { large = shot }, shape = shape)) {
			small(shot)?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium) }
			if (shot.name in loved) OverWorld { IconButton("star-filled", tr("zenthra.scene.favorite"), { love(shot) }, Modifier.align(Alignment.TopEnd).padding(6.dp), tint = Color.White) }
		}
	}

	@Composable
	private fun BoxScope.Large(shot: Shot) = Column(Modifier.align(Alignment.Center).fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
		Row(Modifier.fillMaxWidth().panel().padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
			Line(shot.date, Modifier.weight(1f), style = PolyTheme.current.typography.titleSmall)
			Line("${shown.indexOf(shot) + 1} / ${shown.size}", color = PolyTheme.current.mutedText)
			BarButton("left-arrow", tr("zenthra.gallery.before")) { step(-1) }
			BarButton("right-arrow", tr("zenthra.gallery.after")) { step(1) }
			BarButton(if (shot.name in loved) "star-filled" else "star", tr("zenthra.scene.favorite"), active = shot.name in loved) { love(shot) }
			BarButton(icon("folder-open"), tr("zenthra.gallery.reveal")) { PackFiles.reveal(shot.path) }
			BarButton(icon("trash"), tr("zenthra.gallery.delete")) { delete(shot) }
			BarButton("close", tr("gui.back")) { large = null }
		}
		val image by produceState<ImageBitmap?>(null, shot) {
			value = null
			value = withContext(Dispatchers.IO) { runCatching { PolyBitmap.decode(Files.readAllBytes(shot.path))?.asComposeImageBitmap() }.getOrNull() }
		}
		Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
			image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.High) }
		}
	}

	@Composable
	private fun small(shot: Shot): ImageBitmap? {
		val image by produceState(synchronized(SMALL) { SMALL[shot.path] }, shot) {
			if (value == null) value = withContext(DECODING) { runCatching { PolyBitmap.decode(Files.readAllBytes(shot.path))?.let(::shrunk)?.asComposeImageBitmap() }.getOrNull() }?.also { synchronized(SMALL) { SMALL[shot.path] = it } }
		}
		return image
	}

	private companion object {
		val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy")
		val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm")
		val LOVED: Path = FabricLoader.getInstance().configDir.resolve("zenthra/pictures.json")
		/** A whole picture weighs several megabytes: two at a time, and only the small ones are kept. */
		val DECODING = Dispatchers.IO.limitedParallelism(2)
		const val KEPT = 80
		const val WIDE = 480

		val SMALL = object : LinkedHashMap<Path, ImageBitmap>(KEPT, 0.75f, true) {
			override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Path, ImageBitmap>) = size > KEPT
		}

		fun folder(): Path = mc.gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR).also(Files::createDirectories)

		/** Each point is the average of those it replaces. */
		fun shrunk(source: PolyBitmap): PolyBitmap {
			val by = (source.width + WIDE - 1) / WIDE
			if (by <= 1) return source
			val width = source.width / by
			val height = source.height / by
			val pixels = ByteArray(width * height * 4)
			for (y in 0 until height) for (x in 0 until width) for (c in 0 until 4) {
				var sum = 0
				for (dy in 0 until by) for (dx in 0 until by) sum += source.pixels[((y * by + dy) * source.width + x * by + dx) * 4 + c].toInt() and 255
				pixels[(y * width + x) * 4 + c] = (sum / (by * by)).toByte()
			}
			return PolyBitmap(width, height, pixels)
		}
	}
}
