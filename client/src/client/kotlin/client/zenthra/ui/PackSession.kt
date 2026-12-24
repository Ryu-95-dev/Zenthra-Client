package client.zenthra.ui

import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import client.zenthra.mixin.PackSelectionScreenAccessor
import client.zenthra.mixin.PackResourcesAccessor
import client.zenthra.mixin.PackPathSupplierAccessor
import client.zenthra.mixin.PackModelAccessor
import client.zenthra.mixin.PackFileSupplierAccessor
import client.zenthra.mixin.PackEntryAccessor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.Locale
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Consumer
import kotlinx.coroutines.selects.select
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.packs.PackSelectionModel
import net.minecraft.client.gui.screens.packs.PackSelectionScreen
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.server.packs.FilePackResources
import net.minecraft.server.packs.PathPackResources
import net.minecraft.server.packs.repository.Pack
import net.minecraft.server.packs.repository.PackDetector
import net.minecraft.server.packs.repository.PackSource
import net.minecraft.world.level.validation.ContentValidationException
import org.polyfrost.design.ui.components.StatusTone
import org.polyfrost.design.ui.components.Toasts

//? if >=26.4 {
//?} else {
/*import net.minecraft.world.level.validation.ForbiddenSymlinkInfo
*///?}

/* After PolyPlus' packs pages, GPL-3.0, © Polyfrost. */

internal enum class PackSide { Available, Selected }

internal enum class PackSort(private val text: () -> String) {
	Default({ tr("zenthra.packs.sort.default") }),
	NameAsc({ tr("zenthra.packs.sort.a_z") }),
	NameDesc({ tr("zenthra.packs.sort.z_a") }),
	Newest({ tr("zenthra.packs.sort.newest") });

	val label get() = text()
}

internal enum class PackFilter(private val text: () -> String, val foldersOnly: Boolean) {
	All({ tr("zenthra.packs.all") }, false),
	Incompatible({ tr("zenthra.packs.incompatible") }, false),
	Server({ tr("zenthra.packs.server") }, true),
	InFolders({ tr("zenthra.packs.in_folders") }, true);

	val label get() = text()

	fun accepts(item: PackItem): Boolean = when (this) {
		All -> true
		Incompatible -> !item.compatible
		Server -> item.server
		InFolders -> item.folder.isNotEmpty()
	}
}

internal class PackPlacement(val ids: List<String>, val anchor: String?, val positioned: Boolean)

internal sealed interface PackDialog {
	class Incompatible(val items: List<PackItem>, val placement: PackPlacement, val profile: PackProfile? = null) : PackDialog

	class Drop(val files: List<Path>) : PackDialog

	class Notice(val title: String, val message: String) : PackDialog

	object SaveProfile : PackDialog

	class DeleteProfile(val profile: PackProfile) : PackDialog

	class NewFolder(val parent: String, val moving: List<String>) : PackDialog

	class RenameFolder(val path: String) : PackDialog

	class DeleteFolder(val folder: PackFolder) : PackDialog

	class DeletePacks(val items: List<PackItem>) : PackDialog

	class Overwrite(val ids: List<String>, val target: String, val names: List<String>, val skipped: List<String>) : PackDialog

	class HardDelete(val paths: List<Path>) : PackDialog
}

internal class PackMovePlan(val moves: List<Triple<String, Path, Path>>, val skipped: List<Path>) {
	fun skippedNotice(): PackDialog = PackDialog.Notice(
		tr("zenthra.packs.not_moved"),
		tr("zenthra.packs.same_name", PackSession.names(skipped)),
	)

	companion object {
		fun isBlocked(move: Triple<String, Path, Path>): Boolean =
			Files.exists(move.third, LinkOption.NOFOLLOW_LINKS) && !(PackFiles.isPack(move.second) && PackFiles.isPack(move.third))

		fun blockedNotice(blocked: List<Triple<String, Path, Path>>): PackDialog = PackDialog.Notice(
			tr("zenthra.packs.not_moved"),
			blocked.joinToString(" ") {
				val name = it.third.fileName.toString()
				tr("zenthra.packs.already_there", name)
			},
		)

		fun of(ids: List<String>, sourceOf: (String) -> Path?, targetDir: Path): PackMovePlan {
			val planned = ids.distinct().mapNotNull { id ->
				val source = sourceOf(id) ?: return@mapNotNull null
				if (!Files.exists(source, LinkOption.NOFOLLOW_LINKS)) return@mapNotNull null
				val destination = targetDir.resolve(source.fileName)
				if (destination != source && destination.startsWith(source)) null else Triple(id, source, destination)
			}
			val claimed = HashSet<Path>()
			val moves = ArrayList<Triple<String, Path, Path>>()
			val skipped = ArrayList<Path>()
			for (move in planned.sortedBy { !inPlace(it) }) {
				when {
					!claimed.add(move.third) -> skipped.add(move.second)
					!inPlace(move) -> moves.add(move)
				}
			}
			return PackMovePlan(moves, skipped)
		}

		private fun inPlace(move: Triple<String, Path, Path>): Boolean =
			move.second == move.third || runCatching { entryOf(move.second) == entryOf(move.third) }.getOrDefault(false)

		private fun entryOf(path: Path): Path = path.toAbsolutePath().parent.toRealPath().resolve(path.fileName)
	}
}

internal class PackItem(
	val id: String,
	val title: String,
	val description: String,
	val compatible: Boolean,
	val warning: String,
	val confirm: String,
	val selected: Boolean,
	val required: Boolean,
	val fixed: Boolean,
	val canSelect: Boolean,
	val canUnselect: Boolean,
	val canMoveUp: Boolean,
	val canMoveDown: Boolean,
	val server: Boolean,
	val folder: String,
	val file: Path?,
	val pack: Pack,
	val entry: PackSelectionModel.Entry,
) {
	val side: PackSide get() = if (selected) PackSide.Selected else PackSide.Available

	val deletable: Boolean get() = file != null && !required

	fun matches(query: String): Boolean {
		if (query.isBlank()) return true
		val haystack = listOf(id, title, description).map { it.lowercase(Locale.ROOT) }
		val q = query.trim().lowercase(Locale.ROOT)
		if (!q.contains('*')) return haystack.any { it.contains(q) }
		val pattern = Regex(q.split('*').joinToString(".*") { Regex.escape(it) })
		return haystack.any { pattern.containsMatchIn(it) }
	}
}

internal class PackSession(private val screen: PackSelectionScreen) {
	private val access: PackSelectionScreenAccessor get() = screen as Any as PackSelectionScreenAccessor
	private val model: PackSelectionModel get() = access.`zenthra$model`()
	private val modelAccess: PackModelAccessor? get() = model as Any as? PackModelAccessor
	private val icons = ConcurrentHashMap<String, Optional<ImageBitmap>>()
	private val changedAt = ConcurrentHashMap<String, Long>()
	private var closed = false
	private var removing = 0
	private var commitPending = false
	private var forceReload = false
	private val watcher = PackTreeWatcher(packDir)

	val title: String = screen.title.string

	val packDir: Path get() = access.`zenthra$packDir`()

	val resources: Boolean = isResources(screen)

	var revision by mutableIntStateOf(0)
		private set

	var dialog by mutableStateOf<PackDialog?>(null)

	var picked by mutableStateOf<Set<String>>(emptySet())
		private set

	private var anchor: Pair<PackSide, String>? = null

	var folder by mutableStateOf("")

	var flat by mutableStateOf(false)

	var sort by mutableStateOf(PackSort.Default)

	var filter by mutableStateOf(PackFilter.All)

	var busy by mutableStateOf(false)
		private set

	val folders = PackFolders(this)

	val foldersEnabled: Boolean get() = resources

	init {
		prepare()
	}

	fun offers(filter: PackFilter): Boolean = foldersEnabled || !filter.foldersOnly

	fun selected(): List<PackItem> = model.selected.toList().map(::item)

	fun available(): List<PackItem> {
		val items = model.unselected.toList().map(::item)
		return when (sort) {
			PackSort.Default -> items
			PackSort.NameAsc -> items.sortedBy { it.title.lowercase(Locale.ROOT) }
			PackSort.NameDesc -> items.sortedByDescending { it.title.lowercase(Locale.ROOT) }
			PackSort.Newest -> items.sortedByDescending { changed(it) }
		}
	}

	fun select(item: PackItem) = request(PackPlacement(listOf(item.id), null, false))

	fun request(placement: PackPlacement) {
		if (closed) return
		val risky = placement.ids.mapNotNull { id -> entry(id)?.takeIf { !it.isSelected && !it.compatibility.isCompatible }?.let(::item) }
		if (risky.isNotEmpty()) {
			dialog = PackDialog.Incompatible(risky, placement)
			return
		}
		place(placement)
	}

	fun answerIncompatible(dialog: PackDialog.Incompatible, accepted: Boolean) {
		this.dialog = null
		if (!accepted) return
		val profile = dialog.profile
		if (profile != null) applyProfile(profile, true) else place(dialog.placement)
	}

	fun unselect(item: PackItem) = unselect(listOf(item.id))

	fun unselect(ids: Collection<String>) {
		if (closed) return
		for (id in ids) entry(id)?.takeIf { it.isSelected && it.canUnselect() }?.unselect()
		picked = picked - ids.toSet()
		changed()
	}

	fun transfer(side: PackSide, ids: List<String>) {
		if (side == PackSide.Available) request(PackPlacement(ids, null, false)) else unselect(ids)
	}

	fun moveUp(item: PackItem) {
		entry(item.id)?.takeIf { it.isSelected && !it.isFixedPosition && it.canMoveUp() }?.moveUp()
		changed()
	}

	fun moveDown(item: PackItem) {
		entry(item.id)?.takeIf { it.isSelected && !it.isFixedPosition && it.canMoveDown() }?.moveDown()
		changed()
	}

	fun moveToTop(item: PackItem) {
		val current = selectedIds()
		if (item.id !in current || entry(item.id)?.isFixedPosition != false) return
		arrange(listOf(item.id) + current.filter { it != item.id })
		changed()
	}

	fun moveToBottom(item: PackItem) {
		var steps = selectedIds().size
		while (steps-- > 0) {
			val entry = entry(item.id)?.takeIf { it.isSelected && !it.isFixedPosition && it.canMoveDown() } ?: break
			entry.moveDown()
		}
		changed()
	}

	fun toggle(ids: List<String>) {
		val (on, off) = ids.mapNotNull(::entry).partition { it.isSelected }
		if (on.isNotEmpty()) unselect(on.map { it.id })
		if (off.isNotEmpty()) request(PackPlacement(off.map { it.id }, null, false))
	}

	fun pickedItems(): List<PackItem> = picked.mapNotNull { id -> entry(id)?.let(::item) }

	fun refresh() {
		if (closed) return
		reloadKeeping(emptyMap())
	}

	fun showInFolder(item: PackItem) {
		item.file?.let(PackFiles::reveal)
	}

	fun askDelete(items: List<PackItem>) {
		val deletable = items.filter { it.deletable }
		if (deletable.isNotEmpty()) dialog = PackDialog.DeletePacks(deletable)
	}

	fun deletePacks(items: List<PackItem>, accepted: Boolean) {
		dialog = null
		if (!accepted || closed) return
		remove(items.mapNotNull { it.file }, PackFiles.trashSupported)
	}

	fun deleteHard(paths: List<Path>, accepted: Boolean) {
		dialog = null
		if (accepted) remove(paths, false)
	}

	fun movePacks(ids: List<String>, target: String, overwrite: Boolean = false) {
		if (closed || !foldersEnabled) return
		dialog = null
		if (!PackFolders.canHoldPacks(target)) {
			dialog = PackDialog.Notice(tr("zenthra.packs.not_moved"), PackFolders.TOO_DEEP)
			return
		}
		val targetDir = (if (target.isEmpty()) packDir else folders.dir(target)) ?: return
		val plan = PackMovePlan.of(ids, ::fileOfId, targetDir)
		val blocked = plan.moves.filter(PackMovePlan::isBlocked)
		val moves = plan.moves.filter { it !in blocked }
		if (moves.isEmpty()) {
			if (blocked.isNotEmpty()) dialog = PackMovePlan.blockedNotice(blocked)
			else if (plan.skipped.isNotEmpty()) dialog = plan.skippedNotice()
			return
		}
		val conflicts = moves.filter { Files.exists(it.third, LinkOption.NOFOLLOW_LINKS) }
		if (conflicts.isNotEmpty() && !overwrite) {
			dialog = PackDialog.Overwrite(ids, target, conflicts.map { it.third.fileName.toString() }, plan.skipped.map { it.fileName.toString() })
			return
		}
		val replace = conflicts.mapTo(HashSet()) { it.third }
		val enabled = selectedIds().toSet()
		val renames = HashMap<String, String>()
		val failed = ArrayList<Path>()
		for ((id, source, destination) in moves) {
			try {
				PackFiles.move(source, destination, destination in replace, absoluteLink = destination.parent == packDir)
				renames[id] = idOf(destination)
				if (destination in replace && idOf(destination) in enabled) forceReload = true
			} catch (_: Exception) {
				failed.add(source)
			}
		}
		reloadKeeping(renames)
		if (failed.isNotEmpty()) {
			dialog = PackDialog.Notice(
				tr("zenthra.packs.not_moved"),
				tr("zenthra.packs.in_use", names(failed)),
			)
		} else if (blocked.isNotEmpty()) {
			dialog = PackMovePlan.blockedNotice(blocked)
		} else if (plan.skipped.isNotEmpty()) {
			dialog = plan.skippedNotice()
		}
	}

	fun createFolder(parent: String, name: String, moving: List<String>) {
		dialog = null
		if (closed || !foldersEnabled) return
		if (!PackFolders.canAddFolder(parent)) {
			dialog = PackDialog.Notice(tr("zenthra.packs.no_folder"), PackFolders.TOO_DEEP)
			return
		}
		val base = (if (parent.isEmpty()) packDir else folders.dir(parent)) ?: return
		val target = base.resolve(name.trim())
		try {
			Files.createDirectories(target)
		} catch (_: Exception) {
			dialog = PackDialog.Notice(tr("zenthra.packs.no_folder"), tr("zenthra.packs.no_folder_about", name.trim()))
			return
		}
		folders.clear()
		changed()
		if (moving.isNotEmpty()) movePacks(moving, PackFolders.join(parent, name.trim()))
	}

	fun renameFolder(path: String, name: String) {
		dialog = null
		if (closed || !foldersEnabled) return
		val source = folders.dir(path) ?: return
		val target = source.resolveSibling(name.trim())
		if (target == source) return
		val prefix = "file/$path/"
		val affected = (selected() + available()).filter { it.file != null }.map { it.id }.filter { it.startsWith(prefix) }
		try {
			Files.move(source, target)
		} catch (_: Exception) {
			dialog = PackDialog.Notice(tr("zenthra.packs.not_renamed"), tr("zenthra.packs.not_renamed_about"))
			return
		}
		val renamedPath = PackFolders.join(PackFolders.parentOf(path), name.trim())
		val renames = affected.associateWith { "file/$renamedPath/" + it.removePrefix(prefix) }
		if (folder == path || folder.startsWith("$path/")) folder = renamedPath + folder.removePrefix(path)
		reloadKeeping(renames)
	}

	fun deleteFolder(target: PackFolder) {
		if (closed || !foldersEnabled) return
		val dir = folders.dir(target.path) ?: return
		if (PackFiles.isEmptyDir(dir)) {
			runCatching { Files.deleteIfExists(dir) }
			leaveDeleted(target.path)
			refresh()
		} else {
			dialog = PackDialog.DeleteFolder(target)
		}
	}

	fun answerDeleteFolder(target: PackFolder, accepted: Boolean) {
		dialog = null
		if (!accepted || closed) return
		val dir = folders.dir(target.path) ?: return
		leaveDeleted(target.path)
		remove(listOf(dir), PackFiles.trashSupported)
	}

	fun folderNameError(parent: String, name: String, except: String? = null): String? {
		PackFiles.validName(name)?.let { return it }
		val path = PackFolders.join(parent, name.trim())
		if (path == except) return null
		val clash = runCatching { packDir.resolve(path) }.getOrNull()?.let { Files.exists(it, LinkOption.NOFOLLOW_LINKS) } == true
		return if (clash) tr("zenthra.packs.name_taken") else null
	}

	private fun leaveDeleted(path: String) {
		if (folder == path || folder.startsWith("$path/")) folder = PackFolders.parentOf(path)
	}

	private fun remove(paths: List<Path>, trash: Boolean) {
		if (paths.isEmpty()) return
		removing++
		busy = true
		PackFiles.remove(paths, trash) done@{ failed ->
			removing--
			busy = removing > 0
			if ((closed || commitPending) && failed.isNotEmpty()) Toasts.show(tr("zenthra.packs.in_use", names(failed)), StatusTone.Warning)
			if (closed) return@done
			reloadKeeping(emptyMap())
			if (commitPending) {
				if (removing == 0) {
					commitPending = false
					commit()
				}
				return@done
			}
			if (failed.isNotEmpty()) {
				dialog = if (trash) {
					PackDialog.HardDelete(failed)
				} else {
					PackDialog.Notice(tr("zenthra.packs.not_deleted"), tr("zenthra.packs.in_use", names(failed)))
				}
			}
		}
	}

	private fun reloadKeeping(renames: Map<String, String>) {
		val desired = selectedIds().map { renames[it] ?: it }
		rescan()
		for (id in desired) entry(id)?.takeIf { !it.isSelected && it.canSelect() }?.select()
		val current = selectedIds()
		arrange(desired.filter { it in current } + current.filter { it !in desired })
		picked = picked.mapTo(HashSet()) { renames[it] ?: it }
		if (renames.isNotEmpty() && !PackProfiles.rename(renames)) Toasts.show(tr("zenthra.packs.profiles_failed"), StatusTone.Warning)
		refreshCaches()
	}

	private fun idOf(path: Path): String = "file/" + packDir.relativize(path).toString().replace('\\', '/')

	fun click(side: PackSide, id: String, visible: List<String>, toggle: Boolean, range: Boolean) {
		val previous = anchor
		if (range && previous != null && previous.first == side) {
			val from = visible.indexOf(previous.second)
			val to = visible.indexOf(id)
			if (from >= 0 && to >= 0) {
				val span = visible.subList(minOf(from, to), maxOf(from, to) + 1)
				picked = if (toggle) picked + span else span.toSet()
				return
			}
		}
		anchor = side to id
		picked = when {
			toggle -> if (id in picked) picked - id else picked + id
			picked == setOf(id) -> emptySet()
			else -> setOf(id)
		}
	}

	fun clearPicks() {
		picked = emptySet()
		anchor = null
	}

	fun dragIds(side: PackSide, id: String, visible: List<String>): List<String> =
		if (id in picked) visible.filter { it in picked && sideOf(it) == side } else listOf(id)

	fun sideOf(id: String): PackSide? = entry(id)?.let { if (it.isSelected) PackSide.Selected else PackSide.Available }

	fun tick() {
		if (closed) return
		if (access.`zenthra$ticksToReload`() == 1L) {
			rescan()
			refreshCaches()
		}
		if (removing == 0 && watcher.poll()) {
			rescan()
			refreshCaches()
		}
		screen.tick()
	}

	fun openFolder() = openFolder(packDir)

	fun icon(item: PackItem): ImageBitmap? =
		icons.computeIfAbsent(item.id) { Optional.ofNullable(readIcon(item.pack)) }.orElse(null)

	fun cachedIcon(item: PackItem): ImageBitmap? = icons[item.id]?.orElse(null)

	fun folderIcon(path: String): ImageBitmap? =
		icons.computeIfAbsent("folder:$path") { Optional.ofNullable(folders.iconFile(path)?.let(::decode)) }.orElse(null)

	fun cachedFolderIcon(path: String): ImageBitmap? = icons["folder:$path"]?.orElse(null)

	fun commit() {
		if (closed) return
		if (removing > 0) {
			commitPending = true
			dialog = null
			return
		}
		closed = true
		watcher.close()
		dialog = null
		val forced = forceReload
		if (resources && forced) Minecraft.getInstance().options.resourcePacks.clear()
		screen.onClose()
	}

	fun drop(files: List<Path>) {
		if (closed || files.isEmpty()) return
		dialog = PackDialog.Drop(files)
	}

	/** Chosen one by one: nothing more to ask. */
	fun add(file: Path) {
		if (closed) return
		dialog = import(listOf(file))
		if (dialog == null) Toasts.show(tr("zenthra.packs.added", file.fileName), StatusTone.Success)
	}

	fun answerDrop(files: List<Path>, accepted: Boolean) {
		dialog = null
		if (accepted) dialog = import(files)
	}

	fun profiles(): List<PackProfile> = if (resources) PackProfiles.all() else emptyList()

	fun saveProfile(name: String) {
		dialog = null
		val ids = selected().filter { !(it.required && it.fixed) }.map { it.id }
		if (!PackProfiles.save(name, ids)) Toasts.show(tr("zenthra.packs.profiles_failed"), StatusTone.Warning)
		changed()
	}

	fun deleteProfile(profile: PackProfile, accepted: Boolean) {
		dialog = null
		if (accepted && !PackProfiles.delete(profile)) Toasts.show(tr("zenthra.packs.profiles_failed"), StatusTone.Warning)
		changed()
	}

	fun applyProfile(profile: PackProfile, confirmed: Boolean = false) {
		if (closed) return
		val known = profile.packs.filter { entry(it) != null }
		if (!confirmed) {
			val risky = known.mapNotNull { id -> entry(id)?.takeIf { !it.isSelected && it.canSelect() && !it.compatibility.isCompatible }?.let(::item) }
			if (risky.isNotEmpty()) {
				dialog = PackDialog.Incompatible(risky, PackPlacement(known, null, false), profile)
				return
			}
		}
		unselect(selected().filter { it.id !in known && it.canUnselect }.map { it.id })
		for (id in known) entry(id)?.takeIf { it.canSelect() }?.select()
		val current = selectedIds()
		val order = known.distinct().filter { it in current && entry(it)?.isFixedPosition == false }
		val rest = current.filter { it !in order && entry(it)?.isFixedPosition == false }
		val flow = (order + rest).iterator()
		arrange(current.map { id -> if (entry(id)?.isFixedPosition == false) flow.next() else id })
		clearPicks()
		changed()
		val missing = profile.packs.size - known.size
		if (missing > 0) {
			dialog = PackDialog.Notice(tr("zenthra.packs.profile_applied"), tr("zenthra.packs.profile_missing", missing))
		}
	}

	private fun place(placement: PackPlacement) {
		if (closed) return
		for (id in placement.ids) entry(id)?.takeIf { !it.isSelected && it.canSelect() }?.select()
		if (placement.positioned) {
			val current = selectedIds()
			val moving = placement.ids.filter { it in current && entry(it)?.isFixedPosition == false }
			val rest = current.filter { it !in moving }
			val anchor = placement.anchor?.let { id -> if (id in moving) current.dropWhile { it != id }.firstOrNull { it !in moving } else id }
			val at = anchor?.let { rest.indexOf(it) }?.takeIf { it >= 0 } ?: rest.size
			arrange(rest.take(at) + moving + rest.drop(at))
		}
		picked = picked - placement.ids.toSet()
		changed()
	}

	private fun arrange(desired: List<String>) {
		for ((target, id) in desired.withIndex()) {
			var steps = desired.size
			while (steps-- > 0) {
				val index = selectedIds().indexOf(id)
				if (index <= target) break
				val entry = entry(id) ?: break
				if (entry.isFixedPosition || !entry.canMoveUp()) break
				entry.moveUp()
			}
		}
	}

	private fun selectedIds(): List<String> = model.selected.map { it.id }.toList()

	private fun prepare() {
//? if >1.21.1 {
		modelAccess?.`zenthra$setOnListChanged`(Consumer {})
//?} else {
/*		modelAccess?.`zenthra$setOnListChanged` {}
*///?}
		rescan()
	}

	private fun rescan() {
		model.findNewPacks()
		access.`zenthra$setTicksToReload`(0L)
	}

	private fun refreshCaches() {
		icons.clear()
		changedAt.clear()
		folders.clear()
		changed()
	}

	private fun import(files: List<Path>): PackDialog? {
		val mc = Minecraft.getInstance()
		val candidates = ArrayList<Path>(files.size)
		val leftover = LinkedHashSet(files)
//? if >=26.4 {
		var forbidden = false
//?} else {
/*		val issues = ArrayList<ForbiddenSymlinkInfo>()
*///?}
		val detector = object : PackDetector<Path>(mc.directoryValidator()) {
			override fun createZipPack(content: Path): Path = content

			override fun createDirectoryPack(content: Path): Path = content
		}
		for (path in files) {
			try {
//? if >=26.4 {
				val candidate = detector.detectPackResources(path) ?: continue
//?} else {
/*				val candidate = detector.detectPackResources(path, issues) ?: continue
*///?}
				candidates.add(candidate)
				leftover.remove(candidate)
			} catch (_: IOException) {
//? if >=26.4 {
			} catch (_: ContentValidationException) {
				forbidden = true
//?}
			}
		}
//? if >=26.4 {
		if (forbidden) {
//?} else {
/*		if (issues.isNotEmpty()) {
*///?}
			return PackDialog.Notice(tr("zenthra.packs.not_added"), tr("zenthra.packs.links"))
		}
		if (candidates.isNotEmpty()) {
			PackSelectionScreenAccessor.`zenthra$copyPacks`(mc, candidates, packDir)
			rescan()
			refreshCaches()
		}
		if (leftover.isNotEmpty()) {
			return PackDialog.Notice(tr("zenthra.packs.not_added"), tr("zenthra.packs.not_packs", names(leftover)))
		}
		return null
	}

	private fun entry(id: String): PackSelectionModel.Entry? =
		model.selected.filter { it.id == id }.findFirst().orElse(null)
			?: model.unselected.filter { it.id == id }.findFirst().orElse(null)

	private fun changed() {
		revision++
	}

	private fun changed(item: PackItem): Long = changedAt.computeIfAbsent(item.id) {
		item.file?.let { runCatching { Files.getLastModifiedTime(it).toMillis() }.getOrNull() } ?: 0L
	}

	private fun item(entry: PackSelectionModel.Entry): PackItem {
		val compatibility = entry.compatibility
		val pack = (entry as Any as PackEntryAccessor).`zenthra$pack`()
		val file = fileOf(pack)
		return PackItem(
			id = entry.id,
			title = entry.title.string,
			description = entry.extendedDescription.string,
			compatible = compatibility.isCompatible,
			warning = compatibility.description.string,
			confirm = compatibility.confirmation.string,
			selected = entry.isSelected,
			required = entry.isRequired,
			fixed = entry.isFixedPosition,
			canSelect = entry.canSelect(),
			canUnselect = entry.canUnselect(),
			canMoveUp = entry.isSelected && !entry.isFixedPosition && entry.canMoveUp(),
			canMoveDown = entry.isSelected && !entry.isFixedPosition && entry.canMoveDown(),
			server = entry.packSource == PackSource.SERVER,
			folder = if (resources) folderOf(file) else PackFolders.folderOf(entry.id),
			file = file,
			pack = pack,
			entry = entry,
		)
	}

	private fun fileOfId(id: String): Path? = entry(id)?.let { fileOf((it as Any as PackEntryAccessor).`zenthra$pack`()) }

	private fun fileOf(pack: Pack): Path? {
		if (!resources) return null
		val link = PackFolders.relative(pack.id)?.let { runCatching { packDir.resolve(it) }.getOrNull() }
		if (link != null && Files.isSymbolicLink(link)) return link
		val real = PackSources.pathOf(pack) ?: return null
		return real.takeIf { relativeToPackDir(it) != null && Files.exists(it, LinkOption.NOFOLLOW_LINKS) }
	}

	private fun relativeToPackDir(path: Path): Path? = runCatching {
		val base = packDir.toAbsolutePath().normalize()
		val target = path.toAbsolutePath().normalize()
		if (target != base && target.startsWith(base)) base.relativize(target) else null
	}.getOrNull()

	private fun folderOf(file: Path?): String {
		val relative = file?.let(::relativeToPackDir) ?: return ""
		return relative.parent?.toString()?.replace('\\', '/') ?: ""
	}

	private fun readIcon(pack: Pack): ImageBitmap? = runCatching {
//? if >=26.1 {
		pack.openMetadata().use { resources ->
//?} else {
/*		pack.open().use { resources ->
*///?}
			val supplier = resources.getRootResource("pack.png") ?: return@use null
			supplier.get().use { stream -> PolyBitmap.decode(stream.readAllBytes())?.asComposeImageBitmap() }
		}
	}.getOrNull()

	private fun decode(file: Path): ImageBitmap? = runCatching {
		PolyBitmap.decode(Files.readAllBytes(file))?.asComposeImageBitmap()
	}.getOrNull()

	companion object {
		val INCOMPATIBLE_TITLE: String get() = Component.translatable("pack.incompatible.confirm.title").string

		fun names(files: Collection<Path>): String = files.joinToString(", ") { it.fileName.toString() }

		private fun isResources(screen: PackSelectionScreen): Boolean {
			val model = (screen as Any as PackSelectionScreenAccessor).`zenthra$model`()
			val repository = (model as Any as? PackModelAccessor)?.`zenthra$repository`()
			if (repository != null) return repository === Minecraft.getInstance().resourcePackRepository
			return (screen.title.contents as? TranslatableContents)?.key == "resourcePack.title"
		}
	}
}

internal object PackSources {
	fun pathOf(pack: Pack): Path? = runCatching {
		when (val supplier = (pack as Any as PackResourcesAccessor).`zenthra$resources`()) {
			is PathPackResources.PathResourcesSupplier -> (supplier as Any as PackPathSupplierAccessor).`zenthra$content`()
			is FilePackResources.FileResourcesSupplier -> (supplier as Any as PackFileSupplierAccessor).`zenthra$content`()?.toPath()
			else -> null
		}
	}.getOrNull()
}
