package client.zenthra.ui

import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import client.zenthra.Zenthra
import client.zenthra.core.Modrinth
import client.zenthra.gui.FilePicker
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import net.minecraft.util.Util
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import net.minecraft.client.gui.screens.packs.PackSelectionScreen
import org.polyfrost.compose.composables.align
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.DropdownMenu
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuEntry
import org.polyfrost.design.ui.components.MenuHeading
import org.polyfrost.design.ui.components.MenuSeparator
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextPromptDialog
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.design.ui.theme.PolyTheme

/* After PolyPlus' packs pages, GPL-3.0, © Polyfrost. */

/** The game's page of resource or data packs: on the left those at hand, on the right those in use, from the strongest to the weakest. */
internal class PackPage(game: PackSelectionScreen) : ZenthraScreen(null) {
	private val session = PackSession(game)

	/** Modrinth, in place of the packs. */
	private var shop by mutableStateOf<PackShop?>(null)

	/** The game applies the packs and goes back by itself. */
	override fun onClose() = if (session.dialog != null) session.dialog = null else if (shop != null) shop = null else session.commit()

	override fun onFilesDrop(files: List<Path>) = session.drop(files)

	@Composable
	override fun BoxScope.Content() {
		Backdrop()
		Column(Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 1180.dp).fillMaxWidth().heightIn(max = 800.dp).fillMaxHeight().panel().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Column(Modifier.weight(1f)) {
					Line(if (shop == null) session.title else tr("zenthra.packs.shop"), style = PolyTheme.current.typography.titleLarge)
					Line(tr(if (shop == null) "zenthra.packs.about" else "zenthra.packs.shop.about"), color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
				}
				if (shop == null) Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					TextButton(tr("zenthra.packs.from_file"), "folder", { FilePicker.zip(tr("zenthra.packs.from_file")) { session.add(it) } }, size = ControlSize.Large)
					if (session.resources) TextButton(tr("zenthra.packs.from_modrinth"), icon("globe"), { shop = PackShop(session) }, style = ControlStyle.Primary, size = ControlSize.Large)
				} else TextButton(tr("zenthra.packs.mine"), "left-arrow", { shop = null }, Modifier.padding(end = 8.dp), size = ControlSize.Large)
				BarButton("close", tr("gui.done")) { onClose() }
			}
			val shop = shop
			if (shop != null) ModrinthBrowser(Modrinth.RESOURCES, null, Modifier.weight(1f).fillMaxWidth(), { it.id in shop.here }, { shop.downloads[it.id] }, shop::get)
			else PackBody(session, Modifier.weight(1f)) { TextButton(tr("gui.done"), { onClose() }, style = ControlStyle.Primary, size = ControlSize.Large) }
		}
	}
}

/** The packs of Modrinth, into the folder of the game: they can be turned on at once. */
private class PackShop(private val session: PackSession) {
	var here by mutableStateOf<Set<String>>(emptySet())
		private set
	var downloads by mutableStateOf<Map<String, Float>>(emptyMap())
		private set

	init {
		Util.ioPool().execute {
			runCatching {
				val files = Files.list(session.packDir).use { it.toList() }.filter { it.toString().endsWith(".zip") }
				if (files.isEmpty()) emptySet() else ModLibrary.modrinth.known(files.map(Modrinth::sha1)).values.map { it.project }.toSet()
			}.onSuccess { mc.execute { here += it } }.onFailure { Zenthra.LOG.warn("Modrinth", it) }
		}
	}

	fun get(pack: Modrinth.Found) {
		if (pack.id in downloads) return
		downloads += pack.id to 0f
		Util.ioPool().execute {
			val result = runCatching {
				val release = ModLibrary.modrinth.best(pack.id, ModLibrary.game, null) ?: throw IOException(tr("zenthra.mods.none_for", pack.title, ModLibrary.game))
				ModLibrary.modrinth.download(release.file(), Files.createTempDirectory("zenthra-pack")) { done -> mc.execute { if (pack.id in downloads) downloads += pack.id to done.toFloat() } }
			}
			mc.execute {
				downloads -= pack.id
				result.onSuccess {
					session.add(it)
					here += pack.id
					Files.deleteIfExists(it)
					Files.deleteIfExists(it.parent)
				}.onFailure(ModLibrary::report)
			}
		}
	}
}

private val PackIconSize = 36.dp
private val PackRowHeight = 52.dp
private val RowSpacing = 2.dp
private const val PACK_TICK_MILLIS = 50L
private const val EDGE_SCROLL_MILLIS = 16L
private const val LIFT_SCALE = 0.03f

private sealed interface PackLine {
	val key: String

	class Folder(val folder: PackFolder) : PackLine {
		override val key: String get() = "folder:${folder.path}"
	}

	class Item(val item: PackItem) : PackLine {
		override val key: String get() = item.id
	}
}

private class PackView(
	val session: PackSession,
	val drag: PackDragState,
	val focus: FocusRequester,
	val everything: List<PackItem>,
	val foldered: Boolean,
	val captions: Boolean,
)

@Composable
internal fun PackBody(session: PackSession, modifier: Modifier = Modifier, trailing: @Composable RowScope.(hasSelection: Boolean) -> Unit) {
	LaunchedEffect(session) {
		while (true) {
			delay(PACK_TICK_MILLIS)
			session.tick()
		}
	}
	val drag = remember(session) { PackDragState() }
	drag.folderDrops = session.foldersEnabled
	drag.spacing = with(LocalDensity.current) { RowSpacing.toPx() }
	LaunchedEffect(drag) {
		while (true) {
			delay(EDGE_SCROLL_MILLIS)
			drag.edgeScroll()?.let { (scroll, by) -> scroll.scrollBy(by) }
		}
	}
	val focus = remember { FocusRequester() }
	val revision = session.revision
	var query by remember(session) { mutableStateOf("") }
	val selected = remember(session, revision) { session.selected() }
	val available = remember(session, revision, session.sort) { session.available() }
	val everything = remember(selected, available) { selected + available }
	val filter = session.filter
	val filtering = query.isNotBlank() || filter != PackFilter.All
	val foldered = session.foldersEnabled && !session.flat && !filtering
	val path = if (foldered && session.folders.exists(session.folder)) session.folder else ""
	val counts = remember(everything) { PackFilter.entries.associateWith { f -> everything.count { f.accepts(it) } } }
	val availableLines = remember(available, everything, query, filter, foldered, path) {
		if (!foldered) {
			available.filter { filter.accepts(it) && it.matches(query) }.map<PackItem, PackLine> { PackLine.Item(it) }
		} else {
			buildList<PackLine> {
				session.folders.children(everything, path).forEach { add(PackLine.Folder(it)) }
				session.folders.directPacks(available, path).forEach { add(PackLine.Item(it)) }
			}
		}
	}
	val selectedLines = remember(selected, query, filter) { selected.filter { filter.accepts(it) && it.matches(query) }.map { PackLine.Item(it) } }
	val view = PackView(session, drag, focus, everything, foldered, !foldered || session.foldersEnabled)
	var origin by remember { mutableStateOf(Offset.Zero) }
	Box(modifier.fillMaxSize().onGloballyPositioned { origin = it.localToRoot(Offset.Zero) }) {
		Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
			PackToolbar(session, query, { query = it }, counts)
			Row(
				Modifier
					.weight(1f)
					.fillMaxWidth()
					.focusRequester(focus)
					.focusable()
					.onKeyEvent { event ->
						if (event.type != KeyEventType.KeyDown || session.dialog != null || session.picked.isEmpty()) return@onKeyEvent false
						when (event.key) {
							Key.Enter, Key.NumPadEnter -> {
								session.toggle(session.picked.toList())
								true
							}
							Key.Delete -> {
								session.askDelete(session.pickedItems())
								true
							}
							else -> false
						}
					},
				horizontalArrangement = Arrangement.spacedBy(12.dp),
			) {
				PackColumn(
					PackSide.Available,
					path,
					availableLines,
					when {
						filtering -> tr("zenthra.packs.no_match")
						path.isNotEmpty() -> tr("zenthra.packs.empty_folder")
						else -> tr("zenthra.packs.all_on")
					},
					view,
					Modifier.weight(1f),
				)
				PackColumn(
					PackSide.Selected,
					"",
					selectedLines,
					if (filtering) tr("zenthra.packs.no_match") else tr("zenthra.packs.none_on"),
					view,
					Modifier.weight(1f),
				)
			}
			Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
				Spacer(Modifier.weight(1f))
				trailing(selected.isNotEmpty())
			}
		}
		PackGhost(view, origin)
	}
	PackDialogs(session)
}

@Composable
private fun PackColumn(side: PackSide, path: String, lines: List<PackLine>, empty: String, view: PackView, modifier: Modifier) {
	val session = view.session
	val drag = view.drag
	val theme = PolyTheme.current
	val accent = PolyTheme.accent
	val scroll = rememberScrollState()
	val items = lines.mapNotNull { (it as? PackLine.Item)?.item }
	val visible = items.map { it.id }
	val movableIds = items.filter { if (side == PackSide.Available) it.canSelect || it.file != null else !it.fixed || it.canUnselect }.map { it.id }.toSet()
	val pickedHere = visible.filter { it in session.picked }
	val showGapAtEnd = drag.gapBefore(side, null)
	Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
		Row(Modifier.fillMaxWidth().padding(start = 4.dp).height(ControlSize.Compact.height), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
			if (side == PackSide.Available && view.foldered) {
				if (path.isNotEmpty()) {
					IconButton("left-arrow", tr("zenthra.packs.back"), { session.folder = PackFolders.parentOf(path) }, size = ControlSize.Compact)
				}
				Breadcrumbs(path, view, Modifier.weight(1f))
			} else {
				Text(if (side == PackSide.Available) tr("zenthra.packs.available") else tr("zenthra.packs.selected"), Modifier.weight(1f), color = theme.textColor, style = theme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
			}
			if (pickedHere.isNotEmpty()) {
				Text(tr("zenthra.packs.picked", pickedHere.size), color = theme.mutedText, style = theme.typography.small, maxLines = 1, softWrap = false)
				if (side == PackSide.Available) {
					IconButton("right-arrow", tr("zenthra.packs.on_picked"), { session.transfer(side, pickedHere) }, size = ControlSize.Compact)
				} else {
					IconButton("left-arrow", tr("zenthra.packs.off_picked"), { session.transfer(side, pickedHere) }, size = ControlSize.Compact)
				}
			} else {
				Text(items.size.toString(), color = theme.mutedText, style = theme.typography.small, maxLines = 1, softWrap = false)
			}
			if (side == PackSide.Available) {
				if (view.foldered && PackFolders.canAddFolder(path)) {
					IconButton("plus", tr("zenthra.packs.new_folder"), { session.dialog = PackDialog.NewFolder(path, emptyList()) }, size = ControlSize.Compact)
				}
				IconButton("select-all", tr("zenthra.packs.on_all"), { session.transfer(side, items.filter { it.canSelect }.map { it.id }) }, size = ControlSize.Compact, enabled = items.any { it.canSelect })
			} else {
				IconButton("x-circle", tr("zenthra.packs.off_all"), { session.transfer(side, items.filter { it.canUnselect }.map { it.id }) }, size = ControlSize.Compact, enabled = items.any { it.canUnselect })
			}
		}
		val shape = PolyTheme.shape(14.dp)
		Box(
			Modifier
				.weight(1f)
				.fillMaxWidth()
				.card()
				.then(if (drag.columnTargeted(side)) Modifier.border(2.dp, accent, shape) else Modifier)
				.onGloballyPositioned { drag.column(side, it, scroll) }
				.padding(6.dp),
		) {
			if (lines.isEmpty() && !showGapAtEnd) {
				Text(empty, Modifier.align(Alignment.Center).padding(horizontal = 12.dp), color = theme.textColorSecondary, style = theme.typography.small)
			} else {
				ScrollContainer(scroll, Modifier.fillMaxSize(), fadingEdges = true) {
					Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(RowSpacing)) {
						lines.forEach { line ->
							if (line is PackLine.Item && drag.gapBefore(side, line.item.id)) key("gap") { DropGap(drag) }
							key(line.key) {
								when (line) {
									is PackLine.Folder -> PackFolderRow(line.folder, side, view)
									is PackLine.Item -> PackRow(line.item, side, visible, { it in movableIds }, view)
								}
							}
						}
						if (showGapAtEnd) key("gap") { DropGap(drag) }
					}
				}
			}
		}
	}
}

@Composable
private fun Breadcrumbs(path: String, view: PackView, modifier: Modifier) {
	val theme = PolyTheme.current
	val parts = if (path.isEmpty()) emptyList() else path.split('/')
	val crumbs = listOf("" to tr("zenthra.packs.available")) + parts.indices.map { i -> parts.take(i + 1).joinToString("/") to parts[i] }
	Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
		crumbs.forEachIndexed { index, (crumb, label) ->
			val last = index == crumbs.lastIndex
			if (index > 0) Text("/", color = theme.mutedText, style = theme.typography.small, maxLines = 1, softWrap = false)
			val targeted = view.drag.folderTargeted(crumb)
			val key = "crumb:$crumb"
			DisposableEffect(key) { onDispose { view.drag.forgetFolder(key) } }
			Box(
				Modifier
					.then(if (last) Modifier.weight(1f, fill = false) else Modifier)
					.clip(PolyTheme.shape(6.dp))
					.then(if (targeted) Modifier.background(PolyTheme.accent.copy(alpha = 0.22f)) else Modifier)
					.onGloballyPositioned { if (!last) view.drag.folderSpot(key, crumb, it) else view.drag.forgetFolder(key) }
					.clickable(enabled = !last) { view.session.folder = crumb }
					.padding(horizontal = 4.dp, vertical = 2.dp),
			) {
				Text(
					label,
					color = if (last) theme.textColor else theme.textColorSecondary,
					style = theme.typography.bodyMedium,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
					softWrap = false,
				)
			}
		}
	}
}

@Composable
private fun DropGap(drag: PackDragState) {
	val accent = PolyTheme.accent
	val height = with(LocalDensity.current) { drag.cardSize.height.toDp() }
	val shape = PolyTheme.shape(10.dp)
	val shown = remember { Animatable(0f) }
	LaunchedEffect(Unit) { shown.animateTo(1f, tween(Motion.fast)) }
	Box(
		Modifier
			.fillMaxWidth()
			.height(height)
			.graphicsLayer { alpha = shown.value }
			.clip(shape)
			.background(accent.copy(alpha = 0.08f))
			.border(1.dp, accent.copy(alpha = 0.5f), shape),
	)
}

private fun handleDrop(view: PackView) {
	val session = view.session
	val (payload, target) = view.drag.finish() ?: return
	when (target) {
		is PackDropTarget.Folder -> session.movePacks(payload.ids, target.path)
		is PackDropTarget.Column -> when (target.side) {
			PackSide.Selected -> session.request(PackPlacement(payload.ids.filter { session.sideOf(it) != null }, target.anchor, true))
			PackSide.Available -> if (payload.from == PackSide.Selected) session.unselect(payload.ids)
		}
		null -> {}
	}
}

@Composable
private fun PackRow(item: PackItem, side: PackSide, visible: List<String>, movable: (String) -> Boolean, view: PackView) {
	val session = view.session
	val drag = view.drag
	val accent = PolyTheme.accent
	val picked = item.id in session.picked
	val hidden = drag.hidden(item.id)
	val landing = drag.landingHides(item.id)
	DisposableEffect(side, item.id) { onDispose { drag.forget(side, item.id) } }
	val shape = PolyTheme.shape(10.dp)
	Box(
		Modifier
			.fillMaxWidth()
			.collapsedWhen(hidden)
			.onGloballyPositioned { drag.row(side, item.id, item.selected && item.fixed, it) }
			.animatePlacement(hidden || landing)
			.alpha(if (hidden || landing) 0f else 1f)
			.contextMenu(entries = { packMenu(item, side, visible, view) })
			.clip(shape)
			.rowHover(drag.payload == null && !hidden)
			.then(if (picked) Modifier.background(accent.copy(alpha = 0.16f)) else Modifier)
			.packGesture(
				drag,
				item.id,
				payload = {
					val ids = session.dragIds(side, item.id, visible).filter(movable)
					if (!movable(item.id) || ids.isEmpty()) {
						null
					} else {
						val sources = ids.mapNotNull { id -> view.everything.firstOrNull { it.id == id }?.folder }.toSet()
						val filed = ids.all { id -> view.everything.firstOrNull { it.id == id }?.file != null }
						PackDragPayload(side, ids, item, null, sources, filed)
					}
				},
				onClick = { click ->
					runCatching { view.focus.requestFocus() }
					if (click.double) {
						session.transfer(side, session.dragIds(side, item.id, visible))
					} else {
						session.click(side, item.id, visible, click.toggle, click.range)
					}
				},
				onDrop = { handleDrop(view) },
			),
	) {
		PackCard(item, side, visible, view, true)
	}
}

@Composable
private fun PackCard(item: PackItem, side: PackSide, visible: List<String>, view: PackView, interactive: Boolean) {
	val session = view.session
	val theme = PolyTheme.current
	Row(
		Modifier.fillMaxWidth().heightIn(min = PackRowHeight).padding(horizontal = 6.dp, vertical = 6.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(10.dp),
	) {
		PackIcon(item, session)
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
				Text(item.title, Modifier.weight(1f, fill = false), color = theme.textColor, style = theme.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
				if (item.selected && (item.required || item.fixed)) {
					TooltipBox(if (item.required) tr("zenthra.packs.needed") else tr("zenthra.packs.fixed"), placement = TooltipPlacement.AboveCenter) {
						Icon("lock", null, Modifier.size(12.dp), theme.mutedText)
					}
				}
			}
			if (item.description.isNotBlank()) {
				Text(item.description, color = theme.textColorSecondary, style = theme.typography.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
			}
			if (item.folder.isNotEmpty() && (side == PackSide.Selected || !view.foldered)) {
				Text(tr("zenthra.packs.in", item.folder), color = theme.mutedText, style = theme.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
			}
			if (item.server || !item.compatible) {
				Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
					if (item.server) Badge(tr("zenthra.packs.server"))
					if (!item.compatible) Badge(item.warning, tone = BadgeTone.Warning)
				}
			}
		}
		PackActions(item, side, visible, view, interactive)
	}
}

@Composable
private fun PackActions(item: PackItem, side: PackSide, visible: List<String>, view: PackView, interactive: Boolean) {
	val session = view.session
	var open by remember { mutableStateOf(false) }
	Row(verticalAlignment = Alignment.CenterVertically) {
		if (item.selected) {
			IconButton("minus", tr("zenthra.packs.off"), { if (interactive) session.unselect(item) }, enabled = item.canUnselect)
		} else {
			IconButton("plus", tr("zenthra.packs.on"), { if (interactive) session.select(item) }, enabled = item.canSelect)
		}
		Box {
			IconButton("dots-vertical", tr("zenthra.packs.more"), { if (interactive) open = !open }, active = open, tooltip = if (open || !interactive) null else tr("zenthra.packs.more"))
			if (interactive) {
				DropdownMenu(open, { open = false }, if (open) packMenu(item, side, visible, view) else emptyList(), placement = Placement.BelowEnd)
			}
		}
	}
}

private val OUTSIDE_REASON get() = tr("zenthra.packs.outside")

internal val PackItem.external: Boolean get() = file == null && !required && !server && id.startsWith("file/")

private fun packMenu(item: PackItem, side: PackSide, visible: List<String>, view: PackView): List<MenuEntry> {
	val session = view.session
	val group = if (item.id in session.picked) session.dragIds(side, item.id, visible) else listOf(item.id)
	val groupItems = group.mapNotNull { id -> view.everything.firstOrNull { it.id == id } }.ifEmpty { listOf(item) }
	val many = groupItems.size > 1
	return buildList {
		if (item.selected) {
			add(MenuAction(tr("zenthra.packs.off"), { session.unselect(groupItems.map { it.id }) }, icon = "minus", enabled = groupItems.any { it.canUnselect }, shortcutHint = tr("zenthra.packs.enter")))
			if (!many) {
				add(MenuAction(tr("zenthra.packs.top"), { session.moveToTop(item) }, icon = "up", enabled = item.canMoveUp))
				add(MenuAction(tr("zenthra.packs.bottom"), { session.moveToBottom(item) }, icon = "down", enabled = item.canMoveDown))
			}
		} else {
			add(MenuAction(tr("zenthra.packs.on"), { session.request(PackPlacement(groupItems.map { it.id }, null, false)) }, icon = "plus", enabled = groupItems.any { it.canSelect }, shortcutHint = tr("zenthra.packs.enter")))
		}
		val files = groupItems.filter { it.file != null }
		val outside = session.foldersEnabled && files.isEmpty() && groupItems.any { it.external }
		if (outside) {
			add(MenuSeparator)
			add(MenuAction(tr("zenthra.packs.show"), {}, icon = "external-link", enabled = false, disabledReason = OUTSIDE_REASON))
			add(MenuAction(tr("zenthra.packs.move"), {}, icon = "move", enabled = false, disabledReason = OUTSIDE_REASON))
			add(MenuSeparator)
			add(MenuAction(tr("zenthra.packs.delete"), {}, icon = "trash", danger = true, enabled = false, disabledReason = OUTSIDE_REASON))
		}
		if (session.foldersEnabled && files.isNotEmpty()) {
			add(MenuSeparator)
			if (!many) add(MenuAction(tr("zenthra.packs.show"), { session.showInFolder(item) }, icon = "external-link"))
			val ids = files.map { it.id }
			val here = files.map { it.folder }.toSet()
			val destinations = buildList<MenuEntry> {
				if (here != setOf("")) add(MenuAction(tr("zenthra.packs.main_folder"), { session.movePacks(ids, "") }, icon = "folder"))
				session.folders.allPaths(view.everything).filter { here != setOf(it) && PackFolders.canHoldPacks(it) }.forEach { path ->
					add(MenuAction(path, { session.movePacks(ids, path) }, icon = "folder"))
				}
				if (isNotEmpty()) add(MenuSeparator)
				add(MenuAction(tr("zenthra.packs.new_folder"), { session.dialog = PackDialog.NewFolder(session.folder, ids) }, icon = "plus", enabled = PackFolders.canAddFolder(session.folder), disabledReason = PackFolders.TOO_DEEP))
			}
			add(MenuAction(tr("zenthra.packs.move"), {}, icon = "move", children = destinations))
		}
		val deletable = groupItems.filter { it.deletable }
		if (deletable.isNotEmpty()) {
			add(MenuSeparator)
			add(MenuAction(tr("zenthra.packs.delete"), { session.askDelete(deletable) }, icon = "trash", danger = true, shortcutHint = tr("zenthra.packs.del")))
		}
	}
}

private fun folderMenu(folder: PackFolder, view: PackView): List<MenuEntry> {
	val session = view.session
	val ids = folder.packs.filter { it.canSelect }.map { it.id }
	return buildList {
		add(MenuAction(tr("zenthra.packs.open"), { session.folder = folder.path }, icon = "folder"))
		add(MenuAction(tr("zenthra.packs.on_folder"), { session.transfer(PackSide.Available, ids) }, icon = "plus", enabled = ids.isNotEmpty()))
		add(MenuSeparator)
		add(MenuAction(tr("zenthra.packs.new_inside"), { session.dialog = PackDialog.NewFolder(folder.path, emptyList()) }, icon = "plus", enabled = PackFolders.canAddFolder(folder.path), disabledReason = PackFolders.TOO_DEEP))
		add(MenuAction(tr("zenthra.packs.rename"), { session.dialog = PackDialog.RenameFolder(folder.path) }, icon = "text-input"))
		session.folders.dir(folder.path)?.let { dir -> add(MenuAction(tr("zenthra.packs.show"), { PackFiles.reveal(dir) }, icon = "external-link")) }
		add(MenuSeparator)
		add(MenuAction(tr("zenthra.packs.delete"), { session.deleteFolder(folder) }, icon = "trash", danger = true))
	}
}

@Composable
private fun PackFolderRow(folder: PackFolder, side: PackSide, view: PackView) {
	val session = view.session
	val drag = view.drag
	val accent = PolyTheme.accent
	val ids = folder.packs.filter { it.canSelect }.map { it.id }
	val key = "folder:${folder.path}"
	val targeted = drag.folderTargeted(folder.path)
	val hidden = drag.payload?.folder?.path == folder.path
	DisposableEffect(key) { onDispose { drag.forgetFolder(key) } }
	val shape = PolyTheme.shape(10.dp)
	Box(
		Modifier
			.fillMaxWidth()
			.onGloballyPositioned { drag.folderSpot(key, folder.path, it, side) }
			.animatePlacement(false)
			.alpha(if (hidden) 0.4f else 1f)
			.contextMenu(entries = { folderMenu(folder, view) })
			.clip(shape)
			.rowHover(drag.payload == null)
			.then(if (targeted) Modifier.background(accent.copy(alpha = 0.22f)).border(2.dp, accent, shape) else Modifier)
			.packGesture(
				drag,
				key,
				payload = { if (ids.isEmpty()) null else PackDragPayload(PackSide.Available, ids, null, folder, setOf(folder.path)) },
				onClick = { session.folder = folder.path },
				onDrop = { handleDrop(view) },
			),
	) {
		FolderCard(folder, view, true)
	}
}

private fun Modifier.rowHover(active: Boolean): Modifier = composed {
	val theme = PolyTheme.current
	val source = remember { MutableInteractionSource() }
	val hovered by source.collectIsHoveredAsState()
	val on = hovered && active
	val fill by animateColorAsState(if (on) theme.textColor.copy(alpha = theme.hoverOverlayAlpha) else Color.Transparent, tween(Motion.standard))
	val edge by animateColorAsState(if (on) theme.borderColor else Color.Transparent, tween(Motion.standard))
	val shape = PolyTheme.shape(10.dp)
	this
		.hoverable(source)
		.pointerHoverIcon(PointerIcon.Hand)
		.background(fill)
		.border(1.dp, edge, shape)
}

@Composable
private fun FolderCard(folder: PackFolder, view: PackView, interactive: Boolean) {
	val session = view.session
	val theme = PolyTheme.current
	var open by remember { mutableStateOf(false) }
	Row(
		Modifier.fillMaxWidth().heightIn(min = PackRowHeight).padding(horizontal = 6.dp, vertical = 6.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(10.dp),
	) {
		FolderIcon(folder, session)
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
			Text(folder.name, color = theme.textColor, style = theme.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
			val enabled = folder.enabled
			val summary = when {
				folder.packs.isEmpty() -> tr("zenthra.packs.empty")
				enabled == 0 -> packCount(folder.packs.size)
				else -> tr("zenthra.packs.count_on", packCount(folder.packs.size), enabled)
			}
			Text(
				if (folder.description.isBlank()) summary else "${folder.description} - $summary",
				color = theme.textColorSecondary,
				style = theme.typography.small,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
			)
		}
		Box {
			IconButton("dots-vertical", tr("zenthra.packs.more"), { if (interactive) open = !open }, active = open, tooltip = if (open || !interactive) null else tr("zenthra.packs.more"))
			if (interactive) DropdownMenu(open, { open = false }, if (open) folderMenu(folder, view) else emptyList(), placement = Placement.BelowEnd)
		}
		Box(Modifier.size(PackIconSize - 8.dp), contentAlignment = Alignment.Center) {
			Icon(icon("chevron-right"), null, Modifier.size(14.dp), theme.mutedText)
		}
	}
}

@Composable
private fun PackIcon(item: PackItem, session: PackSession) {
	val icon by produceState(session.cachedIcon(item), item.id, session.revision) {
		value = withContext(Dispatchers.IO) { session.icon(item) }
	}
	IconFrame(icon, icon("package"))
}

@Composable
private fun FolderIcon(folder: PackFolder, session: PackSession) {
	val icon by produceState(session.cachedFolderIcon(folder.path), folder.path, session.revision) {
		value = withContext(Dispatchers.IO) { session.folderIcon(folder.path) }
	}
	IconFrame(icon, "folder")
}

@Composable
private fun IconFrame(bitmap: ImageBitmap?, fallback: String) {
	val theme = PolyTheme.current
	Box(Modifier.size(PackIconSize).clip(PolyTheme.shape(8.dp)).background(theme.componentBackground), contentAlignment = Alignment.Center) {
		if (bitmap != null) {
			Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.None)
		} else Icon(fallback, null, Modifier.size(18.dp), theme.mutedText)
	}
}

@Composable
private fun PackGhost(view: PackView, origin: Offset) {
	val drag = view.drag
	val payload = drag.payload
	val landing = drag.landing
	if (payload == null && landing == null) return
	val item = payload?.item ?: landing?.item
	val folder = payload?.folder ?: landing?.folder
	val count = payload?.count ?: landing?.count ?: 1
	val theme = PolyTheme.current
	val density = LocalDensity.current
	val position = remember { Animatable(drag.cardTopLeft, Offset.VectorConverter) }
	val lift = remember { Animatable(if (Motion.reduced) 1f else 0f) }
	val shrink = remember { Animatable(1f) }
	var synced by remember(landing) { mutableStateOf(false) }
	LaunchedEffect(payload) {
		if (payload == null) return@LaunchedEffect
		shrink.snapTo(1f)
		if (Motion.reduced) lift.snapTo(1f) else lift.animateTo(1f, tween(Motion.fast))
	}
	LaunchedEffect(landing) {
		val land = landing ?: return@LaunchedEffect
		position.snapTo(land.from)
		synced = true
		if (Motion.reduced) {
			drag.landed(land)
			return@LaunchedEffect
		}
		var dest: Rect? = null
		repeat(3) {
			withFrameNanos { }
			dest = (land.into?.let(drag::folderRect) ?: drag.rowRect(land.ids.first(), null))?.takeIf(drag::onScreen) ?: dest
		}
		val target = dest
		coroutineScope {
			when {
				target == null -> launch { shrink.animateTo(0f, tween(Motion.standard)) }
				land.into != null -> {
					val center = target.center - Offset(drag.cardSize.width / 2f, drag.cardSize.height / 2f)
					launch { position.animateTo(center, tween(Motion.standard + 60)) }
					launch { shrink.animateTo(0f, tween(Motion.standard + 60)) }
				}
				else -> {
					launch { position.animateTo(target.topLeft, tween(Motion.standard + 60)) }
					launch { lift.animateTo(0f, tween(Motion.standard + 60)) }
				}
			}
		}
		drag.landed(land)
	}
	val at = when {
		payload != null -> drag.cardTopLeft
		synced -> position.value
		else -> landing?.from ?: position.value
	}
	val width = with(density) { drag.cardSize.width.toDp() }
	val shape = PolyTheme.shape(10.dp)
	Box(
		Modifier
			.offset { (at - origin).round() }
			.zIndex(10f)
			.width(width)
			.graphicsLayer {
				val scale = (1f + LIFT_SCALE * lift.value) * (0.6f + 0.4f * shrink.value)
				scaleX = scale
				scaleY = scale
				alpha = shrink.value
			},
	) {
		if (count > 2) StackedCard(Modifier.matchParentSize().offset(8.dp, 8.dp), shape)
		if (count > 1) StackedCard(Modifier.matchParentSize().offset(4.dp, 4.dp), shape)
		Box(
			Modifier
				.then(if (theme.shadowEnabled) Modifier.shadow((14f * lift.value).dp, shape, ambientColor = theme.shadowColor, spotColor = theme.shadowColor) else Modifier)
				.card(selected = true, radius = 10.dp),
		) {
			when {
				item != null -> PackCard(item, item.side, emptyList(), view, false)
				folder != null -> FolderCard(folder, view, false)
			}
		}
		if (count > 1) {
			Box(Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp)) {
				Badge(count.toString(), tone = BadgeTone.Accent)
			}
		}
	}
}

@Composable
private fun StackedCard(modifier: Modifier, shape: Shape) {
	Box(modifier.clip(shape).card(radius = 10.dp))
}

@Composable
private fun PackDialogs(session: PackSession) {
	var replacing by remember { mutableStateOf<String?>(null) }
	val current = session.dialog
	if (current !is PackDialog.SaveProfile && replacing != null) replacing = null
	val pendingReplace = replacing
	if (current is PackDialog.SaveProfile && pendingReplace != null) {
		ConfirmDialog(
			DialogSpec(tr("zenthra.packs.replace_profile"), tr("zenthra.packs.already_there", pendingReplace), tr("zenthra.packs.replace"), tr("gui.cancel"), true),
		) { accepted ->
			replacing = null
			if (accepted) session.saveProfile(pendingReplace) else session.dialog = null
		}
		return
	}
	when (val dialog = session.dialog) {
		is PackDialog.Incompatible -> ConfirmDialog(
			DialogSpec(
				PackSession.INCOMPATIBLE_TITLE,
				tr("zenthra.packs.other_version", dialog.items.joinToString(", ") { it.title }),
				tr("zenthra.packs.on_anyway"),
				tr("gui.cancel"),
				false,
			),
		) { session.answerIncompatible(dialog, it) }
		is PackDialog.Drop -> ConfirmDialog(
			DialogSpec(tr("zenthra.packs.add_title"), PackSession.names(dialog.files), tr("zenthra.packs.add"), tr("gui.cancel"), false),
		) { session.answerDrop(dialog.files, it) }
		is PackDialog.Notice -> ConfirmDialog(
			DialogSpec(dialog.title, dialog.message, tr("gui.ok"), null, false),
		) { session.dialog = null }
		is PackDialog.SaveProfile -> TextPromptDialog(
			tr("zenthra.packs.save_profile"),
			"",
			{ name -> if (PackProfiles.exists(name)) replacing = name.trim() else session.saveProfile(name) },
			{ session.dialog = null },
			subtitle = tr("zenthra.packs.save_profile_about"),
			placeholder = tr("zenthra.packs.profile_name"),
			maxLength = 32,
			validate = { if (it.isBlank()) tr("zenthra.packs.profile_no_name") else null },
			confirmLabel = tr("zenthra.packs.save"),
		)
		is PackDialog.DeleteProfile -> ConfirmDialog(
			DialogSpec(tr("zenthra.packs.delete_title", dialog.profile.name), tr("zenthra.packs.delete_profile_about"), "Delete", tr("gui.cancel"), true),
		) { session.deleteProfile(dialog.profile, it) }
		is PackDialog.NewFolder -> TextPromptDialog(
			tr("zenthra.packs.new_folder"),
			"",
			{ session.createFolder(dialog.parent, it, dialog.moving) },
			{ session.dialog = null },
			subtitle = tr("zenthra.packs.folder_in", if (dialog.parent.isEmpty()) tr("zenthra.packs.main_folder") else PackFolders.nameOf(dialog.parent)),
			placeholder = tr("zenthra.packs.folder_name"),
			maxLength = 64,
			validate = { session.folderNameError(dialog.parent, it) },
			confirmLabel = tr("zenthra.packs.create"),
		)
		is PackDialog.RenameFolder -> TextPromptDialog(
			tr("zenthra.packs.rename"),
			PackFolders.nameOf(dialog.path),
			{ session.renameFolder(dialog.path, it) },
			{ session.dialog = null },
			placeholder = tr("zenthra.packs.folder_name"),
			maxLength = 64,
			validate = { session.folderNameError(PackFolders.parentOf(dialog.path), it, dialog.path) },
			confirmLabel = tr("zenthra.packs.rename"),
		)
		is PackDialog.DeleteFolder -> ConfirmDialog(
			DialogSpec(
				tr("zenthra.packs.delete_title", dialog.folder.name),
				packCount(dialog.folder.packs.size) + ". " + trashText(),
				tr("zenthra.packs.delete"),
				tr("gui.cancel"),
				true,
			),
		) { session.answerDeleteFolder(dialog.folder, it) }
		is PackDialog.DeletePacks -> ConfirmDialog(
			DialogSpec(
				tr("zenthra.packs.delete_title", if (dialog.items.size == 1) dialog.items.first().title else packCount(dialog.items.size)),
				trashText(),
				tr("zenthra.packs.delete"),
				tr("gui.cancel"),
				true,
			),
		) { session.deletePacks(dialog.items, it) }
		is PackDialog.Overwrite -> ConfirmDialog(
			DialogSpec(
				tr("zenthra.packs.replace_title"),
				tr("zenthra.packs.replace_about", dialog.names.joinToString(", ")),
				tr("zenthra.packs.replace"),
				tr("gui.cancel"),
				true,
			),
		) { accepted -> if (accepted) session.movePacks(dialog.ids, dialog.target, true) else session.dialog = null }
		is PackDialog.HardDelete -> ConfirmDialog(
			DialogSpec(
				tr("zenthra.packs.no_trash"),
				tr("zenthra.packs.for_good", PackSession.names(dialog.paths)),
				tr("zenthra.packs.delete"),
				tr("gui.cancel"),
				true,
			),
		) { session.deleteHard(dialog.paths, it) }
		null -> {}
	}
}

private fun trashText() = tr(if (PackFiles.trashSupported) "zenthra.packs.to_trash" else "zenthra.packs.gone")

internal class DialogSpec(val title: String, val message: String, val confirmLabel: String, val dismissLabel: String?, val danger: Boolean)

@Composable
internal fun ConfirmDialog(spec: DialogSpec, onResult: (Boolean) -> Unit) = ModalDialog(
	onDismiss = { onResult(false) },
	width = 440.dp,
	dismissOnScrim = false,
	title = { DialogTitle(spec.title) },
	buttons = {
		spec.dismissLabel?.let { TextButton(it, { onResult(false) }) }
		TextButton(spec.confirmLabel, { onResult(true) }, style = if (spec.danger) ControlStyle.Danger else ControlStyle.Primary)
	},
) { if (spec.message.isNotBlank()) Text(spec.message, color = PolyTheme.current.textColorSecondary) }

@Composable
internal fun PackToolbar(session: PackSession, query: String, onQuery: (String) -> Unit, counts: Map<PackFilter, Int>) {
	val theme = PolyTheme.current
	Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
		Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
			SearchField(query, onQuery, Modifier.weight(1f), placeholder = tr("zenthra.packs.search"), size = ControlSize.Regular)
			Spacer(Modifier.widthIn(min = 2.dp))
			Select(session.sort, PackSort.entries, { session.sort = it }, Modifier.widthIn(min = 150.dp, max = 170.dp), label = { it.label }, size = ControlSize.Regular)
			IconButton("folder", tr("zenthra.packs.open_folder"), session::openFolder)
			PackOverflow(session)
		}
		Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
			PackFilter.entries.filter(session::offers).forEach { filter ->
				val count = counts[filter] ?: 0
				val label = if (filter == PackFilter.All || count == 0) filter.label else "${filter.label} $count"
				Chip(label, session.filter == filter, { session.filter = filter }, size = ControlSize.Compact)
			}
			Spacer(Modifier.weight(1f))
			if (session.busy) Text(tr("zenthra.packs.busy"), color = theme.mutedText, style = theme.typography.small, maxLines = 1, softWrap = false)
		}
	}
}

@Composable
private fun PackOverflow(session: PackSession) {
	var open by remember { mutableStateOf(false) }
	val entries = if (!open) emptyList() else buildList<MenuEntry> {
		add(MenuAction(tr("zenthra.packs.refresh"), session::refresh, icon = "refresh"))
		if (session.resources) add(MenuAction(tr("zenthra.packs.profiles"), {}, icon = "profiles", children = profileEntries(session)))
		if (session.foldersEnabled) {
			add(MenuSeparator)
			add(MenuAction(tr("zenthra.packs.new_folder"), { session.dialog = PackDialog.NewFolder(session.folder, emptyList()) }, icon = "plus", enabled = PackFolders.canAddFolder(session.folder), disabledReason = PackFolders.TOO_DEEP))
			add(MenuAction(tr("zenthra.packs.flat"), { session.flat = !session.flat }, checked = session.flat))
		}
		add(MenuSeparator)
		add(MenuAction(tr("zenthra.packs.clear"), session::clearPicks, enabled = session.picked.isNotEmpty()))
	}
	Box {
		IconButton("dots-vertical", tr("zenthra.packs.more"), { open = !open }, active = open, tooltip = if (open) null else tr("zenthra.packs.more"))
		DropdownMenu(open, { open = false }, entries, placement = Placement.BelowEnd)
	}
}

private fun profileEntries(session: PackSession): List<MenuEntry> {
	return buildList {
		val profiles = session.profiles()
		val own = profiles
		if (profiles.isEmpty()) add(MenuHeading(tr("zenthra.packs.no_profile")))
		own.forEach { profile -> add(MenuAction(profile.name, { session.applyProfile(profile) }, detail = packCount(profile.packs.size))) }
		add(MenuSeparator)
		add(MenuAction(tr("zenthra.packs.save_profile"), { session.dialog = PackDialog.SaveProfile }, icon = "plus"))
		if (own.isNotEmpty()) {
			add(
				MenuAction(
					tr("zenthra.packs.delete_profile"),
					{},
					icon = "trash",
					children = own.map { profile -> MenuAction(profile.name, { session.dialog = PackDialog.DeleteProfile(profile) }) },
				),
			)
		}
	}
}

internal fun packCount(count: Int): String = tr(if (count == 1) "zenthra.packs.one" else "zenthra.packs.many", count)
