package client.zenthra.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import client.zenthra.Zenthra
import client.zenthra.core.ModChanges
import client.zenthra.core.ModChanges.Change
import client.zenthra.core.ModChanges.State
import client.zenthra.core.ModInfo
import client.zenthra.core.ModSet
import client.zenthra.core.ModSet.Problem
import client.zenthra.core.ModSet.Trouble
import client.zenthra.core.Modrinth
import client.zenthra.core.Modrinth.Release
import client.zenthra.hot.HotMods
import com.google.gson.JsonParser
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.ModContainer
import net.minecraft.client.Minecraft
import net.minecraft.util.Util
import org.polyfrost.design.ui.components.StatusTone
import org.polyfrost.design.ui.components.Toasts

/** [on]: it was there when the game started. [kept]: switched off in the launcher, which holds its file elsewhere. */
internal class InstalledMod(val info: ModInfo, val on: Boolean, val kept: Boolean) {
	val id: String get() = info.id
	val file: Path get() = info.file
}

/** Something the player has to know or to decide before a change. */
internal class ModQuestion(val title: String, val text: String, val lines: List<String> = emptyList(), val yes: (() -> Unit)? = null)

/** The mods of this version of the game, and what the player wants of them. Everything here belongs to the game's thread, except what [work] does. */
internal object ModLibrary {
	val modrinth by lazy { Modrinth() }
	val game: String = version("minecraft")

	/** The launcher that started the game makes the changes. Without it, only what works at once can be changed. */
	val managed get() = System.getProperty("zenthra.changes") == "true"
	private val folder: Path = System.getProperty("fabric.modsFolder")?.let(Path::of) ?: FabricLoader.getInstance().gameDir.resolve("mods")

	val changes: ModChanges? by lazy { runCatching { ModChanges(folder) }.onFailure { Zenthra.LOG.warn("Changements de mods illisibles", it) }.getOrNull() }

	/** Whether the game draws with Vulkan, where the launcher can change it. Null: there is no such choice. */
	val vulkan: Boolean? by lazy {
		val file = folder.toAbsolutePath().normalize().parent.resolve(ModChanges.FOLDER).resolve("renderer.json")
		if (!managed || !Files.isRegularFile(file)) null else runCatching { JsonParser.parseString(Files.readString(file)).asJsonObject.get("vulkan").asBoolean }.getOrNull()
	}

	/** Null while they are being read. */
	var mods by mutableStateOf<List<InstalledMod>?>(null)
		private set

	/** Zenthra does not start without these. */
	var needed by mutableStateOf<Set<String>>(emptySet())
		private set

	/** By file. Null: not asked yet. */
	var updates by mutableStateOf<Map<Path, Release>?>(null)
		private set
	var searching by mutableStateOf(false)
		private set
	/** The projects of Modrinth that are here. */
	private var projects by mutableStateOf<Map<Path, Release>>(emptyMap())

	/** Being downloaded: from 0 to 1, by project. */
	var downloads by mutableStateOf<Map<String, Float>>(emptyMap())
		private set
	var question by mutableStateOf<ModQuestion?>(null)
	/** Grows with each change. */
	var revision by mutableIntStateOf(0)
		private set

	private class Read(val size: Long, val time: Long, val info: ModInfo?)

	private val files = ConcurrentHashMap<Path, Read>()
	/** One thing at a time: two installs may want the same dependency. */
	private val oneByOne = ReentrantLock()

	// ---- What is there

	fun refresh() = work({
		val all = scan()
		val set = set(all.filter { it.on }.map { it.info })
		val needed = all.filter { mod -> mod.on && (mod.id == ZENTHRA || set.relying(mod.info).any { it.id == ZENTHRA }) }.map { it.id }.toSet()
		all to needed
	}) { (all, wanted) ->
		mods = all
		needed = wanted
		revision++
	}

	private fun scan(): List<InstalledMod> {
		val here = if (!Files.isDirectory(folder)) emptyList() else Files.list(folder).use { it.toList() }.mapNotNull { file ->
			val name = file.fileName.toString()
			val off = name.endsWith(".jar" + ModChanges.OFF)
			if (off || name.endsWith(".jar")) read(file)?.let { InstalledMod(it, !off, false) } else null
		}
		val ids = here.map { it.id }.toSet()
		val list = folder.toAbsolutePath().normalize().parent.resolve(ModChanges.FOLDER).resolve("launcher.json")
		val kept = if (!Files.isRegularFile(list)) emptyList() else runCatching {
			JsonParser.parseString(Files.readString(list)).asJsonObject.getAsJsonArray("off").map { Path.of(it.asJsonObject.get("path").asString) }.filter(Files::isRegularFile)
				.mapNotNull(::read).filter { it.id !in ids }.distinctBy { it.id }.map { InstalledMod(it, false, true) }
		}.onFailure { Zenthra.LOG.warn("Mods du launcher illisibles", it) }.getOrDefault(emptyList())
		return (here + kept).sortedBy { it.info.name.lowercase() }
	}

	/** Read again only when the file has changed. Null: not a mod for Fabric. */
	private fun read(file: Path): ModInfo? = runCatching {
		val size = Files.size(file)
		val time = Files.getLastModifiedTime(file).toMillis()
		val known = files[file]
		if (known != null && known.size == size && known.time == time) return known.info
		ModInfo.read(file).also { files[file] = Read(size, time, it) }
	}.onFailure { Zenthra.LOG.warn("Mod illisible : {}", file.fileName, it) }.getOrNull()

	/** The mods as they will be at the next start. */
	fun coming(): List<ModInfo> {
		val now = mods.orEmpty().filter { !it.kept }.map { it.file }
		val next = changes?.next(now) ?: now.associateWith { it }
		return next.filterKeys { it.toString().endsWith(".jar") }.values.mapNotNull(::read)
	}

	/** With what is always there: the game, Java, and in a development game the mods that have no file. */
	fun set(mods: List<ModInfo>): ModSet {
		val here = ModSet(this.mods.orEmpty().map { it.info } + mods, emptyMap())
		return ModSet(mods, FabricLoader.getInstance().allMods.filter { it.metadata.id in ALWAYS || !here.has(root(it).metadata.id) }.associate { it.metadata.id to it.metadata.version.friendlyString })
	}

	private fun root(mod: ModContainer): ModContainer {
		var at = mod
		while (at.containingMod.isPresent) at = at.containingMod.get()
		return at
	}

	private fun version(id: String) = FabricLoader.getInstance().getModContainer(id).orElseThrow().metadata.version.friendlyString

	fun mod(id: String) = mods.orEmpty().firstOrNull { it.id == id && it.on } ?: mods.orEmpty().firstOrNull { it.id == id }

	fun loaded(mod: InstalledMod) = mod.on && FabricLoader.getInstance().isModLoaded(mod.id)

	fun hot(mod: InstalledMod) = loaded(mod) && HotMods.can(mod.id)

	// ---- On and off

	/** At once when the mod allows it, or else at the next start. */
	fun turn(mod: InstalledMod, on: Boolean) = attempt {
		if (hot(mod) && changes?.waiting(mod.id) == null) {
			HotMods.set(mod.id, on)
			revision++
			return@attempt
		}
		if (coming().any { it.id == mod.id } == on) return@attempt
		if (on) enable(listOf(mod)) else leave(mod, false)
	}

	fun remove(mod: InstalledMod) = attempt { leave(mod, true) }

	/** Those that need it go too, once the player agrees. */
	private fun leave(mod: InstalledMod, forGood: Boolean) {
		val coming = coming()
		val info = coming.firstOrNull { it.id == mod.id }
		val others = if (info == null) emptyList() else set(coming).relying(info)
		val act = {
			for (other in others) mod(other.id)?.let { drop(it, false) } ?: cancel(other.id)
			drop(mod, forGood)
			revision++
		}
		if (others.isEmpty()) act()
		else question = ModQuestion(tr("zenthra.mods.needed", mod.info.name), tr(if (forGood) "zenthra.mods.needed.remove" else "zenthra.mods.needed.off"), others.map { it.name }) { attempt { act() } }
	}

	private fun drop(mod: InstalledMod, forGood: Boolean) {
		cancel(mod.id)
		val changes = changes!!
		if (mod.kept) return
		if (forGood) changes.remove(mod.info) else if (mod.on) changes.setEnabled(mod.info, false)
	}

	private fun cancel(id: String) {
		changes!!.waiting(id)?.let(changes!!::cancel)
	}

	private fun enable(wanted: List<InstalledMod>) {
		val coming = coming()
		val all = withHelp(coming, wanted.map { it.info })
		if (stopped(all.first().name, coming, all)) return
		for (info in all) {
			val mod = mods.orEmpty().first { it.info === info }
			cancel(mod.id)
			if (mod.on) continue
			if (mod.kept) {
				val copy = Files.createDirectory(changes!!.incoming().resolve(UUID.randomUUID().toString())).resolve(mod.file.fileName.toString())
				Files.copy(mod.file, copy)
				changes!!.bringBack(read(copy) ?: throw IOException("Mod illisible"))
			} else changes!!.setEnabled(mod.info, true)
		}
		revision++
	}

	/** With the mods switched off that these ones need. */
	private fun withHelp(coming: List<ModInfo>, wanted: List<ModInfo>): List<ModInfo> {
		val all = wanted.toMutableList()
		val before = set(coming)
		while (true) {
			val missing = set(coming.filter { now -> all.none { it.id == now.id } } + all).since(before).filter { it.trouble == Trouble.MISSING }
			val help = missing.firstNotNullOfOrNull { problem -> mods.orEmpty().firstOrNull { !it.on && it.info !in all && (it.id == problem.other || problem.other in it.info.provides) } } ?: return all
			all += help.info
		}
	}

	/** Tells why it cannot be, if so. */
	private fun stopped(name: String, coming: List<ModInfo>, arriving: List<ModInfo>): Boolean {
		val after = set(coming.filter { now -> arriving.none { it.id == now.id } } + arriving)
		val problems = after.since(set(coming)).filter { it.trouble.stops }
		if (problems.isEmpty()) return false
		question = ModQuestion(tr("zenthra.mods.blocked", name), tr("zenthra.mods.blocked.text"), problems.map { say(it, after) }.distinct())
		return true
	}

	fun say(problem: Problem, among: ModSet): String =
		tr("zenthra.mods.trouble.${problem.trouble.name.lowercase()}", among.name(problem.mod), if (problem.other == "minecraft") "Minecraft" else among.name(problem.other), problem.wanted, problem.found)

	// ---- What waits, and what is done

	/** Not when the others that wait rely on it. */
	fun cancel(change: Change) = attempt {
		val before = coming()
		val mod = change.mod
		val now = mods.orEmpty().firstOrNull { it.id == mod && it.on }?.info
		val after = before.filter { it.id != mod } + listOfNotNull(now)
		if (change.kind != ModChanges.Kind.UNDO && broken(change.name, before, after)) return@attempt
		changes!!.cancel(change)
		revision++
	}

	private fun broken(name: String, before: List<ModInfo>, after: List<ModInfo>): Boolean {
		val set = set(after)
		val problems = set.since(set(before)).filter { it.trouble.stops }
		if (problems.isNotEmpty()) question = ModQuestion(tr("zenthra.mods.blocked", name), tr("zenthra.mods.blocked.text"), problems.map { say(it, set) }.distinct())
		return problems.isNotEmpty()
	}

	/** Back to what the game runs with. */
	fun cancelAll() = attempt {
		changes!!.`in`(State.WAITING).forEach(changes!!::cancel)
		if (changes!!.renderer() != null) changes!!.renderer(null)
		revision++
	}

	fun undo(change: Change) = attempt {
		val before = coming()
		changes!!.undo(change)
		if (broken(change.name, before, coming())) changes!!.waiting(change.mod)?.let(changes!!::cancel)
		revision++
	}

	fun retry(change: Change) = attempt {
		changes!!.retry(change)
		revision++
	}

	fun dismiss(change: Change) = attempt {
		changes!!.dismiss(change)
		revision++
	}

	fun renderer(vulkan: Boolean?) = attempt {
		changes!!.renderer(vulkan)
		revision++
	}

	val waiting: Int get() = changes?.let { it.`in`(State.WAITING).size + if (it.renderer() != null) 1 else 0 } ?: 0

	/** Closes the game as its own button does: the world is saved. The launcher starts it again. */
	fun relaunch() = attempt {
		changes!!.relaunch()
		mc.stop()
	}

	// ---- Modrinth

	fun has(project: String): Boolean {
		val gone = mods.orEmpty().filter { !it.on }.map { it.file }.toSet()
		return projects.any { (file, release) -> release.project == project && file !in gone } || project in asked
	}

	/** Installed since the game started. */
	private var asked by mutableStateOf<Set<String>>(emptySet())

	fun lookForUpdates() {
		if (searching) return
		searching = true
		val all = mods.orEmpty().filter { !it.kept }
		val on = all.filter { it.on }.map { it.file }.toSet()
		work({
			val hashes = all.associate { it.file to Modrinth.sha1(it.file) }
			if (hashes.isEmpty()) return@work emptyMap<Path, Release>() to emptyMap()
			val known = modrinth.known(hashes.values)
			val latest = modrinth.updates(hashes.values, game, LOADER)
			val here = hashes.mapNotNull { (file, hash) -> known[hash]?.let { file to it } }.toMap()
			here to hashes.mapNotNull { (file, hash) ->
				val now = known[hash]
				val next = latest[hash]
				if (now == null || file !in on || next?.file() == null || next.id == now.id || next.file().hashes[SHA1] == hash || now.type == "release" && next.type != "release") null else file to next
			}.toMap()
		}, { searching = false }) { (here, next) ->
			searching = false
			projects = here
			updates = next
		}
	}

	/** The best one for this game. */
	fun install(project: String, name: String) = fetch(project, name) { modrinth.best(project, game, LOADER) ?: throw IOException(tr("zenthra.mods.none_for", name, game)) }

	fun install(release: Release, name: String) = fetch(release.project, name) { release }

	private fun fetch(project: String, name: String, find: () -> Release) {
		if (project in downloads || changes == null) return
		downloads += project to 0f
		val already = projects.values.map { it.project }.toSet() + asked
		val coming = coming()
		work({
			oneByOne.withLock {
				val got = LinkedHashMap<ModInfo, String>()
				val seen = HashSet(already - project)
				val queue = ArrayDeque(listOf(find()))
				try {
					while (queue.isNotEmpty()) {
						val release = queue.removeFirst()
						if (!seen.add(release.project)) continue
						val into = Files.createDirectory(changes!!.incoming().resolve(UUID.randomUUID().toString()))
						val file = modrinth.download(release.file(), into) { done -> mc.execute { if (release.project == project && project in downloads) downloads += project to done.toFloat() } }
						val info = read(file)
						if (info == null) {
							changes!!.discard(file)
							throw IOException(tr("zenthra.mods.not_fabric", file.fileName))
						}
						// Already there under another project, such as a copy hosted elsewhere
						if (got.isNotEmpty() && coming.any { it.id == info.id }) {
							changes!!.discard(file)
							continue
						}
						got[info] = release.project
						for (need in release.dependencies.orEmpty()) if (need.required() && need.project !in seen) {
							// Many authors ask for one exact version long after newer ones have come: the mod's own file says what it accepts.
							(need.project?.let { modrinth.best(it, game, LOADER) } ?: need.version?.let(modrinth::release))?.let(queue::add)
						}
					}
				} catch (e: Exception) {
					for (info in got.keys) changes!!.discard(info.file)
					throw e
				}
				got
			}
		}, { downloads -= project }) { got ->
			downloads -= project
			attempt { arrive(name, got) }
		}
	}

	/** One from the PC: copied, and checked like the others. */
	fun add(file: Path) {
		if (changes == null) {
			Toasts.show(tr("zenthra.mods.no_launcher"), StatusTone.Danger)
			return
		}
		work({
			val copy = Files.createDirectory(changes!!.incoming().resolve(UUID.randomUUID().toString())).resolve(file.fileName.toString())
			Files.copy(file, copy)
			read(copy) ?: run {
				changes!!.discard(copy)
				throw IOException(tr("zenthra.mods.not_fabric", file.fileName))
			}
		}) { attempt { arrive(it.name, mapOf(it to "")) } }
	}

	private fun arrive(name: String, got: Map<ModInfo, String>) {
		val coming = coming()
		val all = withHelp(coming, got.keys.toList())
		if (stopped(name, coming, all)) {
			for (info in got.keys) changes!!.discard(info.file)
			return
		}
		for (info in got.keys) {
			cancel(info.id)
			val old = mod(info.id)?.takeIf { !it.kept }
			if (old != null) changes!!.update(old.info, info) else changes!!.install(info)
		}
		val help = all.filter { it !in got.keys }.mapNotNull { info -> mods.orEmpty().firstOrNull { it.info === info } }
		if (help.isNotEmpty()) enable(help)
		asked += got.values
		revision++
		Toasts.show(tr(if (got.size > 1) "zenthra.mods.ready_with" else "zenthra.mods.ready", name, got.size - 1), StatusTone.Success)
	}

	// ---- The start that worked

	private var ticks = 0

	/** Called at each tick: once the menu or a world is there, the changes of the launcher are good. */
	fun watch(client: Minecraft) {
		if (ticks > CALM || client.gui.overlay() != null || client.gui.screen() == null && client.level == null) return
		if (++ticks == CALM) confirm()
	}

	fun confirm() {
		if (ticks > 0) runCatching { changes?.confirm() }.onFailure { Zenthra.LOG.warn("Changements non confirmés", it) }
	}

	// ---- Threads

	private fun <T> work(slow: () -> T, failed: () -> Unit = {}, then: (T) -> Unit) = Util.nonCriticalIoPool().execute {
		val result = runCatching(slow)
		mc.execute { result.onSuccess(then).onFailure { failed(); report(it) } }
	}

	private fun attempt(change: () -> Unit) {
		try {
			change()
		} catch (e: IOException) {
			report(e)
			refresh()
		}
	}

	fun report(problem: Throwable) {
		Zenthra.LOG.warn("Mods", problem)
		val offline = problem is java.net.ConnectException || problem is java.net.http.HttpTimeoutException || problem.cause is java.nio.channels.UnresolvedAddressException
		Toasts.show(if (offline) tr("zenthra.mods.offline") else tr("zenthra.mods.failed", problem.message ?: problem.javaClass.simpleName), StatusTone.Danger)
	}

	private const val ZENTHRA = "zenthra"
	const val LOADER = "fabric"
	private const val SHA1 = "sha1"
	private const val CALM = 60
	private val ALWAYS = setOf("minecraft", "java", "fabricloader", "mixinextras")
}
