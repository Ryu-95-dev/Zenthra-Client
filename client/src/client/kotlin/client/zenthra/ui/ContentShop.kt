package client.zenthra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.core.Modrinth
import client.zenthra.gui.FilePicker
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.packs.PackSelectionScreen
import net.minecraft.network.chat.Component
import net.minecraft.util.Util
import net.minecraft.world.level.storage.LevelSummary
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.StatusTone
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.Toasts
import org.polyfrost.design.ui.theme.PolyTheme

/** What can be added to the game besides mods. [project] and [loader]: their names on Modrinth; [inside]: what such a zip has in it. */
internal enum class Content(val project: String, val loader: String?, private val inside: String) {
	PACKS(Modrinth.RESOURCES, null, "pack.mcmeta"), SHADERS("shader", "iris", "shaders/"), DATA("datapack", "datapack", "data/");

	/** A shader pack may be one folder deeper. */
	fun fits(file: Path): Boolean = runCatching {
		ZipFile(file.toFile()).use { zip -> zip.stream().anyMatch { if (this == PACKS) it.name == inside else it.name.startsWith(inside) || this == SHADERS && "/$inside" in it.name } }
	}.getOrDefault(false)
}

/** Zips from Modrinth, into one folder of the game. [then] is given the file, still elsewhere, and puts it there. */
internal class Shop(private val folder: Path, private val loader: String?, private val then: (Path) -> Unit) {
	var here by mutableStateOf<Set<String>>(emptySet())
		private set
	var downloads by mutableStateOf<Map<String, Float>>(emptyMap())
		private set

	init {
		Util.ioPool().execute {
			runCatching {
				val files = if (Files.isDirectory(folder)) Files.list(folder).use { it.toList() }.filter { it.toString().endsWith(".zip") } else emptyList()
				if (files.isEmpty()) emptySet() else ModLibrary.modrinth.known(files.map(Modrinth::sha1)).values.map { it.project }.toSet()
			}.onSuccess { mc.execute { here += it } }.onFailure { Zenthra.LOG.warn("Modrinth", it) }
		}
	}

	fun get(pack: Modrinth.Found) {
		if (pack.id in downloads) return
		downloads += pack.id to 0f
		Util.ioPool().execute {
			val result = runCatching {
				val release = ModLibrary.modrinth.best(pack.id, ModLibrary.game, loader) ?: throw IOException(tr("zenthra.mods.none_for", pack.title, ModLibrary.game))
				ModLibrary.modrinth.download(release.file(), Files.createTempDirectory("zenthra-pack")) { done -> mc.execute { if (pack.id in downloads) downloads += pack.id to done.toFloat() } }
			}
			mc.execute {
				downloads -= pack.id
				result.mapCatching {
					try {
						then(it)
					} finally {
						Files.deleteIfExists(it)
						Files.deleteIfExists(it.parent)
					}
					here += pack.id
				}.onFailure(ModLibrary::report)
			}
		}
	}
}

/** Never over a file that is already there. */
internal fun put(file: Path, folder: Path, kind: Content) {
	try {
		Files.createDirectories(folder)
		Files.copy(file, folder.resolve(file.fileName.toString()))
		Toasts.show(tr("zenthra.content.${kind.name.lowercase()}.added", file.fileName), StatusTone.Success)
	} catch (_: FileAlreadyExistsException) {
		throw IOException(tr("zenthra.packs.already_there", file.fileName))
	}
}

/** From the PC, by the button or dropped on the window. */
internal fun bring(file: Path, folder: Path, kind: Content) {
	runCatching {
		if (!kind.fits(file)) throw IOException(tr("zenthra.content.${kind.name.lowercase()}.not", file.fileName))
		put(file, folder, kind)
	}.onFailure(ModLibrary::report)
}

/** Resource packs, shaders and data packs: from Modrinth or from the PC. [dropped]: tells where a file dropped on the window goes. */
@Composable
internal fun ContentShelf(kind: Content, from: Screen, modifier: Modifier, dropped: ((Path) -> Unit) -> Unit) {
	val worlds by produceState<List<LevelSummary>?>(null, kind) {
		if (kind == Content.DATA) runCatching { mc.levelSource.run { loadLevelSummaries(findLevelCandidates()) }.whenCompleteAsync({ found, _ -> value = found.orEmpty().sorted() }, mc) }.onFailure { value = emptyList() }
	}
	var chosen by remember { mutableStateOf<LevelSummary?>(null) }
	val world = chosen ?: worlds?.firstOrNull()
	val folder = when (kind) {
		Content.PACKS -> mc.resourcePackDirectory
		Content.SHADERS -> FabricLoader.getInstance().gameDir.resolve("shaderpacks")
		Content.DATA -> world?.let { mc.levelSource.baseDir.resolve(it.levelId).resolve("datapacks") }
	}
	dropped { file -> if (folder != null) bring(file, folder, kind) }
	Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
		val name = kind.name.lowercase()
		Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			Text(tr(if (kind == Content.SHADERS && !Shaders.there) "zenthra.content.shaders.off" else "zenthra.content.$name.about"), Modifier.weight(1f), PolyTheme.current.mutedText, PolyTheme.current.typography.small)
			if (kind == Content.DATA && world != null) Select(world, worlds.orEmpty(), { chosen = it }, Modifier.widthIn(min = 150.dp, max = 240.dp), label = { it.levelName }, contentDescription = tr("zenthra.content.world"))
			if (kind == Content.PACKS) TextButton(tr("zenthra.packs.mine"), icon("layers"), { open(resourcePacks(from)) })
			if (kind == Content.SHADERS && Shaders.there) TextButton(tr("zenthra.content.shaders.mine"), icon("layers"), { Shaders.open(from) })
			if (folder != null) TextButton(tr("zenthra.packs.from_file"), "folder", { FilePicker.zip(tr("zenthra.packs.from_file")) { bring(it, folder, kind) } })
		}
		if (folder == null) {
			if (worlds != null) Text(tr("zenthra.menu.no_world"))
			Spacer(Modifier.weight(1f))
			return@Column
		}
		val shop = remember(folder) { Shop(folder, kind.loader) { put(it, folder, kind) } }
		// Those of Modrinth's data packs say they are for the server, as they are.
		ModrinthBrowser(kind.project, kind.loader.takeIf { kind == Content.SHADERS }, Modifier.weight(1f).fillMaxWidth(), { it.id in shop.here }, { shop.downloads[it.id] }, shop::get)
	}
}

/** The game's page of resource packs, which Zenthra's replaces: the packs are applied when it is left. */
private fun resourcePacks(from: Screen) = PackSelectionScreen(mc.resourcePackRepository, { packs ->
	mc.options.updateResourcePacks(packs)
	open(from)
}, mc.resourcePackDirectory, Component.translatable("resourcePack.title"))

/** Iris, when it is there: with Vulkan it is not. */
private object Shaders {
	val there: Boolean get() = FabricLoader.getInstance().isModLoaded("iris")

	fun open(from: Screen) {
		runCatching {
			val api = Class.forName("net.irisshaders.iris.api.v0.IrisApi")
			open(api.getMethod("openMainIrisScreenObj", Any::class.java).invoke(api.getMethod("getInstance").invoke(null), from) as Screen)
		}.onFailure(ModLibrary::report)
	}
}
