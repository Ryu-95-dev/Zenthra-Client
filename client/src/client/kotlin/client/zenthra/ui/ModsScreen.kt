package client.zenthra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.core.ModChanges.Change
import client.zenthra.core.ModChanges.Kind
import client.zenthra.core.ModChanges.State
import client.zenthra.core.ModInfo
import client.zenthra.core.Modrinth
import client.zenthra.gui.FilePicker
import client.zenthra.hot.HotMods
import java.nio.file.Path
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.KeyValueRow
import org.polyfrost.design.ui.components.LoadState
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.theme.PolyTheme

/** The mods of the game: on and off, new ones, newer ones, and what the next start will change. */
class ModsScreen(parent: Screen?) : ZenthraScreen(parent) {
	private enum class Part(val icon: String) { INSTALLED("package"), UPDATES("refresh-cw"), DISCOVER("globe"), CHANGES("layers") }

	/** Null: mods. */
	private var content by mutableStateOf<Content?>(null)

	private var dropped: (Path) -> Unit = {}

	/** What is being looked at decides where a zip goes. */
	override fun onFilesDrop(files: List<Path>) {
		for (file in files) if (file.toString().endsWith(".jar", true)) ModLibrary.add(file) else if (part == Part.DISCOVER && content != null) dropped(file)
	}

	private enum class Kinds { MODS, OFF, LIBRARIES }

	private var part by mutableStateOf(Part.INSTALLED)
	private var kinds by mutableStateOf(Kinds.MODS)
	private var query by mutableStateOf("")
	private var selected by mutableStateOf<String?>(null)

	init {
		ModLibrary.refresh()
	}

	override fun blurAlpha() = if (Zenthra.UI.shows(Zenthra.UI.blur)) 1f else 0f

	/** The world goes on: what is switched at once is seen at once. */
	override fun isPauseScreen() = false

	override fun onClose() = if (ModLibrary.question != null) ModLibrary.question = null else super.onClose()

	@Composable
	override fun BoxScope.Content() {
		Backdrop()
		val home = parent as? MainMenu ?: parent as? PauseMenu
		if (home != null) TopBar(Page.MODS, home) {
			BarButton(icon("settings"), tr("menu.options")) { options(home) }
			FullscreenButton()
		}
		val revision = ModLibrary.revision
		val mods = ModLibrary.mods
		LaunchedEffect(mods != null) { if (mods != null && ModLibrary.updates == null) ModLibrary.lookForUpdates() }
		val coming = remember(revision, mods) { ModLibrary.coming() }
		Row(Modifier.align(Alignment.Center).padding(horizontal = 24.dp).padding(top = if (home != null) Layout.Bar else 24.dp, bottom = 24.dp).widthIn(max = 1280.dp).height(740.dp).panel()) {
			Parts()
			Divider(Modifier.fillMaxHeight(), vertical = true)
			Column(Modifier.weight(1f).fillMaxHeight()) {
				key(part) {
					Column(Modifier.weight(1f).fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
						Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
							Line(tr("zenthra.mods.part.${part.name.lowercase()}"), Modifier.weight(1f), style = PolyTheme.current.typography.titleLarge)
							if (part == Part.UPDATES) BarButton("refresh", tr("zenthra.mods.look")) { ModLibrary.lookForUpdates() }
							BarButton("close", tr("gui.done")) { onClose() }
						}
						if (!ModLibrary.managed) Text(tr("zenthra.mods.no_launcher"), color = PolyTheme.current.warning, style = PolyTheme.current.typography.small)
						if (mods == null) EmptyState(tr("zenthra.menu.loading"), Modifier.weight(1f).fillMaxWidth(), state = LoadState.Loading)
						else when (part) {
							Part.INSTALLED -> Installed(mods, coming, Modifier.weight(1f))
							Part.UPDATES -> Updates(mods, Modifier.weight(1f))
							Part.DISCOVER -> Discover(Modifier.weight(1f).fillMaxWidth())
							Part.CHANGES -> Changes(revision, Modifier.weight(1f))
						}
					}
				}
				Relaunch(revision)
			}
			val mod = selected?.let(ModLibrary::mod)
			if (mod != null && part == Part.INSTALLED) {
				Divider(Modifier.fillMaxHeight(), vertical = true)
				key(mod.file) { Details(mod, coming, revision) }
			}
		}
		ModLibrary.question?.let { Question(it) }
	}

	@Composable
	private fun Parts() {
		Column(Modifier.width(216.dp).fillMaxHeight().background(PolyTheme.current.sidebarBackground).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
			Line(tr("zenthra.menu.mods"), Modifier.padding(start = 10.dp, top = 8.dp, bottom = 10.dp), style = PolyTheme.current.typography.titleSmall)
			for (entry in Part.entries) {
				val count = when (entry) {
					Part.UPDATES -> ModLibrary.updates?.size ?: 0
					Part.CHANGES -> ModLibrary.revision.let { ModLibrary.waiting }
					else -> 0
				}
				Rail(icon(entry.icon), tr("zenthra.mods.part.${entry.name.lowercase()}") + if (count > 0) "  ·  $count" else "", entry == part) {
					part = entry
					query = ""
				}
			}
			Spacer(Modifier.weight(1f))
			Text(tr("zenthra.mods.hint"), Modifier.padding(10.dp), PolyTheme.current.mutedText, PolyTheme.current.typography.small)
		}
	}

	// ---- New ones

	@Composable
	private fun Discover(modifier: Modifier) {
		Filters(listOf<Content?>(null, Content.PACKS, Content.SHADERS, Content.DATA).map { it to tr("zenthra.content.${it?.name?.lowercase() ?: "mods"}") }, content) { content = it }
		val kind = content
		if (kind != null) key(kind) { ContentShelf(kind, this@ModsScreen, modifier) { dropped = it } }
		else {
			if (ModLibrary.managed) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				Text(tr("zenthra.content.mods.about"), Modifier.weight(1f), PolyTheme.current.mutedText, PolyTheme.current.typography.small)
				TextButton(tr("zenthra.packs.from_file"), "folder", { FilePicker.jar(tr("zenthra.packs.from_file"), ModLibrary::add) })
			}
			ModrinthBrowser(Modrinth.MOD, ModLibrary.LOADER, modifier, { !ModLibrary.managed || ModLibrary.has(it.id) }, { ModLibrary.downloads[it.id] }) { ModLibrary.install(it.id, it.title) }
		}
	}

	// ---- The installed ones

	@Composable
	private fun Installed(mods: List<InstalledMod>, coming: List<ModInfo>, modifier: Modifier) {
		Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			SearchField(query, { query = it }, Modifier.weight(1f), placeholder = tr("zenthra.search"))
			Filters(Kinds.entries.map { it to tr("zenthra.mods.kind.${it.name.lowercase()}") }, kinds) { kinds = it }
		}
		val wanted = query.trim()
		val shown = mods.filter { mod ->
			if (wanted.isNotEmpty()) mod.info.name.contains(wanted, true) || mod.id.contains(wanted, true)
			else when (kinds) {
				Kinds.MODS -> !mod.info.library && mod.on
				Kinds.OFF -> !works(mod, coming)
				Kinds.LIBRARIES -> mod.info.library
			}
		}
		if (shown.isEmpty()) return EmptyState(tr(if (kinds == Kinds.OFF && wanted.isEmpty()) "zenthra.mods.none_off" else "zenthra.menu.nothing"), modifier.fillMaxWidth(), icon = icon("package"))
		val state = rememberLazyListState()
		ScrollContainer(state, modifier.fillMaxWidth(), fadingEdges = true) {
			LazyColumn(Modifier.fillMaxSize().padding(end = 12.dp), state, verticalArrangement = Arrangement.spacedBy(8.dp)) { items(shown, key = { it.file.toString() }) { Installed(it, coming) } }
		}
	}

	/** Now for those that change at once, at the next start for the others. */
	private fun works(mod: InstalledMod, coming: List<ModInfo>): Boolean {
		// Read here, for the switch to follow: a mod changed at once leaves the list as it was.
		ModLibrary.revision
		return coming.any { it.id == mod.id } && (!ModLibrary.hot(mod) || HotMods.isOn(mod.id))
	}

	@Composable
	private fun Installed(mod: InstalledMod, coming: List<ModInfo>) {
		val hover = rememberHoverState()
		val on = works(mod, coming)
		Row(
			Modifier.fillMaxWidth().card(mod.id == selected, hover.hovered).hoverable(hover.interactionSource)
				.control(mod.info.name, { selected = if (selected == mod.id) null else mod.id }, selected = mod.id == selected, indication = false, interactionSource = hover.interactionSource).padding(12.dp),
			verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
		) {
			Picture(mod.info.icon, "package", 40.dp)
			Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
					Line(mod.info.name, Modifier.weight(1f, fill = false), style = style(15, FontWeight.SemiBold))
					Line(mod.info.version, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				}
				Line(mod.info.about.replace('\n', ' '), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
			}
			When(mod)
			if (mod.id !in ModLibrary.needed) Switch(on, { ModLibrary.turn(mod, it) }, label = mod.info.name, stateLabel = false, enabled = ModLibrary.managed || ModLibrary.hot(mod))
		}
	}

	/** When a change of this mod is seen. */
	@Composable
	private fun When(mod: InstalledMod) {
		val waiting = ModLibrary.changes?.waiting(mod.id)
		when {
			waiting != null -> Badge(tr("zenthra.mods.waiting.${waiting.kind.name.lowercase()}"), tone = BadgeTone.Warning)
			mod.id in ModLibrary.needed -> Badge(tr("zenthra.mods.protected"))
			ModLibrary.hot(mod) -> Badge(tr("zenthra.mods.hot"), tone = BadgeTone.Success)
			else -> Badge(tr("zenthra.mods.restart"))
		}
	}

	@Composable
	private fun Details(mod: InstalledMod, coming: List<ModInfo>, revision: Int) {
		val info = mod.info
		val set = remember(revision, coming) { ModLibrary.set(coming) }
		Column(Modifier.width(380.dp).fillMaxHeight().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
				Picture(info.icon, "package", 52.dp)
				Column(Modifier.weight(1f)) {
					Line(info.name, style = PolyTheme.current.typography.titleSmall)
					Line(info.authors.joinToString(", "), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				}
				IconButton("close", tr("gui.back"), { selected = null }, tooltip = null)
			}
			ScrollContainer(rememberScrollState(), Modifier.weight(1f).fillMaxWidth(), fadingEdges = true) {
				Column(Modifier.fillMaxWidth().padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
					if (info.about.isNotBlank()) Text(info.about, style = PolyTheme.current.typography.small)
					Column(Modifier.fillMaxWidth().card().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
						KeyValueRow(tr("zenthra.menu.version"), info.version)
						if (info.licenses.isNotEmpty()) KeyValueRow(tr("zenthra.mods.license"), info.licenses.joinToString(", "))
						KeyValueRow(tr("zenthra.mods.file"), mod.file.fileName.toString())
					}
					Text(tr(when {
						mod.id in ModLibrary.needed -> "zenthra.mods.protected.text"
						ModLibrary.hot(mod) -> "zenthra.mods.hot.text"
						else -> "zenthra.mods.restart.text"
					}), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
					Names("zenthra.mods.needs", info.needs.filter { it.kind == ModInfo.Kind.DEPENDS && it.id !in GAME }.map { set.name(it.id) })
					Names("zenthra.mods.used_by", coming.filter { other -> other.needs.any { it.kind == ModInfo.Kind.DEPENDS && (it.id == mod.id || it.id in info.provides) } }.map { it.name })
					val problems = remember(set) { set.problems().filter { it.mod == mod.id } }
					if (problems.isNotEmpty()) {
						SectionHeader(tr("zenthra.mods.problems"))
						for (problem in problems) Text(ModLibrary.say(problem, set), color = if (problem.trouble.stops) PolyTheme.current.error else PolyTheme.current.warning, style = PolyTheme.current.typography.small)
					}
				}
			}
			val waiting = ModLibrary.changes?.waiting(mod.id)
			val done = remember(revision) { ModLibrary.changes?.run { all().lastOrNull { it.mod == mod.id && canUndo(it) } } }
			if (waiting != null) TextButton(tr("zenthra.mods.cancel"), "undo", { ModLibrary.cancel(waiting) }, Modifier.fillMaxWidth(), fillWidth = true)
			else if (ModLibrary.managed) {
				ModLibrary.updates?.get(mod.file)?.let { Get(tr("zenthra.mods.update", it.number), it, info.name, Modifier.fillMaxWidth()) }
				if (done != null) TextButton(tr("zenthra.mods.undo"), "undo", { ModLibrary.undo(done) }, Modifier.fillMaxWidth(), fillWidth = true)
				if (mod.id !in ModLibrary.needed && !mod.kept) ArmedConfirmButton(tr("zenthra.mods.remove"), { ModLibrary.remove(mod) }, Modifier.fillMaxWidth(), armedText = tr("zenthra.settings.confirm"))
			}
		}
	}

	@Composable
	private fun Names(title: String, names: List<String>) {
		if (names.isEmpty()) return
		Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
			SectionHeader(tr(title))
			Text(names.distinct().joinToString(", "), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
		}
	}

	@Composable
	private fun Get(label: String, release: Modrinth.Release, name: String, modifier: Modifier = Modifier) {
		val progress = ModLibrary.downloads[release.project]
		if (progress != null) Box(modifier.width(120.dp).height(32.dp), contentAlignment = Alignment.Center) { ProgressBar(progress.takeIf { it > 0 }, Modifier.fillMaxWidth()) }
		else TextButton(label, { ModLibrary.install(release, name) }, modifier, style = ControlStyle.Primary, fillWidth = modifier != Modifier)
	}

	// ---- Newer versions

	@Composable
	private fun Updates(mods: List<InstalledMod>, modifier: Modifier) {
		val updates = ModLibrary.updates
		if (ModLibrary.searching || updates == null) return if (ModLibrary.searching) EmptyState(tr("zenthra.mods.looking"), modifier.fillMaxWidth(), state = LoadState.Loading)
		else EmptyState(tr("zenthra.modrinth.offline"), modifier.fillMaxWidth(), icon = icon("globe"), action = { TextButton(tr("zenthra.modrinth.again"), { ModLibrary.lookForUpdates() }) })
		val shown = mods.filter { it.file in updates }
		if (shown.isEmpty()) return EmptyState(tr("zenthra.mods.up_to_date"), modifier.fillMaxWidth(), icon = icon("check"))
		ScrollContainer(rememberScrollState(), modifier.fillMaxWidth(), fadingEdges = true) {
			Column(Modifier.fillMaxWidth().padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
				Text(tr("zenthra.mods.updates.text"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				for (mod in shown) key(mod.file) {
					val release = updates.getValue(mod.file)
					Row(Modifier.fillMaxWidth().card().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
						Picture(mod.info.icon, "package", 40.dp)
						Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
							Line(mod.info.name, style = style(15, FontWeight.SemiBold))
							Line("${mod.info.version}  →  ${release.number}", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
						}
						if (ModLibrary.changes?.waiting(mod.id) != null) When(mod)
						else if (ModLibrary.managed) Get(tr("zenthra.mods.update.short"), release, mod.info.name)
					}
				}
			}
		}
	}

	// ---- Changes

	@Composable
	private fun Changes(revision: Int, modifier: Modifier) {
		val changes = ModLibrary.changes
		val all = remember(revision) { changes?.all().orEmpty().sortedByDescending { it.at } }
		val vulkan = remember(revision) { changes?.renderer() }
		if (all.isEmpty() && vulkan == null) return EmptyState(tr("zenthra.mods.no_change"), modifier.fillMaxWidth(), icon = icon("layers"), text = tr("zenthra.mods.no_change.text"))
		ScrollContainer(rememberScrollState(), modifier.fillMaxWidth(), fadingEdges = true) {
			Column(Modifier.fillMaxWidth().padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
				Group("zenthra.mods.group.wrong", all.filter { it.state == State.REVERTED || it.state == State.FAILED }) {
					Badge(tr(if (it.state == State.REVERTED) "zenthra.mods.reverted" else "zenthra.mods.not_done"), tone = BadgeTone.Danger)
					TextButton(tr("zenthra.modrinth.again"), { ModLibrary.retry(it) })
					IconButton("close", tr("zenthra.mods.dismiss"), { ModLibrary.dismiss(it) })
				}
				Group("zenthra.mods.group.waiting", all.filter { it.state == State.WAITING }, vulkan?.let { {
					Change(tr("zenthra.settings.renderer"), if (it) "Vulkan" else "OpenGL") { TextButton(tr("zenthra.mods.cancel"), "undo", { ModLibrary.renderer(null) }) }
				} }) { TextButton(tr("zenthra.mods.cancel"), "undo", { ModLibrary.cancel(it) }) }
				Group("zenthra.mods.group.done", all.filter { it.state == State.CONFIRMED || it.state == State.APPLIED }) {
					if (it.kind != Kind.UNDO && changes!!.canUndo(it)) TextButton(tr("zenthra.mods.undo"), "undo", { ModLibrary.undo(it) })
				}
			}
		}
	}

	@Composable
	private fun Group(title: String, changes: List<Change>, first: (@Composable () -> Unit)? = null, buttons: @Composable (Change) -> Unit) {
		if (changes.isEmpty() && first == null) return
		Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
			SectionHeader(tr(title))
			first?.invoke()
			for (change in changes) key(change.id) {
				Change(change.name, tr("zenthra.mods.did.${change.kind.name.lowercase()}", change.version)) { buttons(change) }
			}
		}
	}

	@Composable
	private fun Change(name: String, what: String, buttons: @Composable () -> Unit) {
		Row(Modifier.fillMaxWidth().card().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			Column(Modifier.weight(1f)) {
				Line(name, style = style(15, FontWeight.Medium))
				Line(what, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
			}
			buttons()
		}
	}

	/** Reminds that something waits, from every part. */
	@Composable
	private fun Relaunch(revision: Int) {
		val count = remember(revision) { ModLibrary.waiting }
		if (count == 0) return
		Divider(Modifier.fillMaxWidth())
		Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			Text(tr(if (count == 1) "zenthra.mods.count.one" else "zenthra.mods.count", count), Modifier.weight(1f), style = style(14, FontWeight.Medium))
			TextButton(tr("zenthra.mods.cancel_all"), { ModLibrary.cancelAll() })
			RelaunchButton()
		}
	}

	private companion object {
		val GAME = setOf("minecraft", "java", "fabricloader", "mixinextras")
	}
}

/** Closes the game: asked twice. */
@Composable
internal fun RelaunchButton() = ArmedConfirmButton(tr("zenthra.mods.relaunch"), { ModLibrary.relaunch() }, armedText = tr("zenthra.mods.relaunch.sure"), style = ControlStyle.Primary)

@Composable
private fun Question(question: ModQuestion) {
	val close = { ModLibrary.question = null }
	ModalDialog(close, width = 520.dp, title = { Text(question.title, style = PolyTheme.current.typography.title) }, buttons = {
		TextButton(tr(if (question.yes == null) "gui.ok" else "gui.cancel"), close, size = ControlSize.Large)
		if (question.yes != null) TextButton(tr("gui.yes"), {
			close()
			question.yes.invoke()
		}, style = ControlStyle.Primary, size = ControlSize.Large)
	}) {
		Text(question.text, color = PolyTheme.current.mutedText)
		for (line in question.lines) Text("•  $line", style = PolyTheme.current.typography.small)
	}
}
