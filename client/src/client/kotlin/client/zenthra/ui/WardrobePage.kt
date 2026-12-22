package client.zenthra.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.core.MinecraftServices.Cape
import client.zenthra.core.WardrobeStore
import client.zenthra.core.WardrobeStore.Outfit
import client.zenthra.core.WardrobeStore.Skin
import client.zenthra.gui.FilePicker
import client.zenthra.lobby.Lobby
import client.zenthra.lobby.Looks
import java.nio.file.Path
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.minecraft.mc.McPlayerFace
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuItemSize
import org.polyfrost.design.ui.components.MenuList
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SelectionDefaults
import org.polyfrost.design.ui.components.TabItem
import org.polyfrost.design.ui.components.TabRow
import org.polyfrost.design.ui.components.TabStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.TextPromptDialog
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.components.selectableRow
import org.polyfrost.design.ui.theme.PolyTheme

/*
 * The skins, outfits and Minecraft capes, tried on the player standing in the scenery.
 * After PolyPlus' MenuWardrobePage, its panels, drawer and library, and WardrobeGrid, GPL-3.0, © Polyfrost.
 */

private const val FRONT = -16f
private const val BACK = 165f
private const val STATUS_MILLIS = 4000L
private val Rail = 232.dp
private val Drawer = 350.dp
private val WideDrawer = 560.dp
private val SideShade = Color(0xFF0B1013)

private enum class Part(val key: String, val title: String, val icon: String) {
	OUTFITS("zenthra.wardrobe.outfit", "zenthra.wardrobe.outfits", "sparkles"),
	SKINS("zenthra.wardrobe.skin", "zenthra.wardrobe.skins", "shirt"),
	CAPES("zenthra.wardrobe.cape", "zenthra.wardrobe.capes", "bookmark"),
}

@Composable
internal fun BoxScope.WardrobePage(back: () -> Unit) {
	var part by remember { mutableStateOf<Part?>(null) }
	var tried by remember(part) { mutableStateOf<Any?>(null) }
	var adding by remember(part) { mutableStateOf(false) }
	LaunchedEffect(Unit) { Closet.refresh() }
	LaunchedEffect(Closet.dropped) {
		if (Closet.dropped == null) return@LaunchedEffect
		part = Part.SKINS
		withFrameNanos {}
		adding = true
	}
	LaunchedEffect(Closet.status, Closet.busy) {
		if (Closet.status == null || Closet.busy) return@LaunchedEffect
		delay(STATUS_MILLIS)
		Closet.status = null
	}
	val look = look(tried)
	SideEffect { Looks.preview(look) }
	DisposableEffect(Unit) {
		onDispose {
			Looks.preview(null)
			Lobby.stage(null)
			Closet.dropped = null
		}
	}
	BoxWithConstraints(Modifier.fillMaxSize()) {
		val wanted = if (part == Part.CAPES) WideDrawer.coerceAtMost(maxWidth * 0.4f).coerceAtLeast(Drawer) else Drawer
		val width by animateDpAsState(wanted, tween(if (Zenthra.UI.animations.get()) 220 else 0))
		val stage = Lobby.Stage((Layout.Margin + Rail + Layout.Gap) / maxWidth, Layout.Top / maxHeight, 1 - (Layout.Margin + wanted + Layout.Gap) / maxWidth, 1 - Layout.Margin * 1.6f / maxHeight, if (part == Part.CAPES) BACK else FRONT)
		SideEffect { Lobby.stage(stage) }
		Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to SideShade.copy(alpha = 0.62f), 0.3f to Color.Transparent, 0.7f to Color.Transparent, 1f to SideShade.copy(alpha = 0.62f))))
		Worn(part, back, Modifier.padding(start = Layout.Margin, top = Layout.Top, bottom = Layout.Margin).width(Rail).fillMaxHeight()) { part = it }
		Column(Modifier.align(Alignment.TopEnd).padding(end = Layout.Margin, top = Layout.Top, bottom = Layout.Margin).width(width).fillMaxHeight().panel()) {
			if (part != null) EscapeCloses { if (adding) adding = false else part = null }
			Row(Modifier.fillMaxWidth().height(56.dp).padding(start = if (part == null) 16.dp else 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
				if (part != null) IconButton("left-arrow", tr("gui.back"), { if (adding) adding = false else part = null }, tooltip = null)
				Line(tr(if (adding) "zenthra.wardrobe.add" else part?.title ?: "zenthra.menu.wardrobe"), Modifier.weight(1f), style = PolyTheme.current.typography.titleSmall)
				if (part == Part.SKINS && !adding) TextButton(tr("zenthra.wardrobe.add"), "plus", { adding = true })
				if (part == Part.OUTFITS) TextButton(tr("zenthra.wardrobe.save"), "plus", { Closet.save() }, enabled = !Closet.busy && Closet.profile != null)
			}
			val inside = Modifier.weight(1f).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
			when {
				adding -> AddSkin(inside) { adding = false }
				part == Part.OUTFITS -> Outfits(inside, tried) { tried = it }
				part == Part.SKINS -> Skins(inside, tried, { adding = true }) { tried = it }
				part == Part.CAPES -> Capes(inside, tried) { tried = it }
				else -> Home(inside) { part = it }
			}
		}
		Closet.status?.let { Box(Modifier.align(Alignment.BottomCenter).padding(bottom = Layout.Margin + Layout.Gap)) { Badge(it, overImage = true) } }
	}
}

/** What the player in the scenery wears while something is chosen. */
private fun look(tried: Any?): Looks.Look? {
	val worn = Closet.profile?.skin
	val cape = Closet.cape?.hash
	return when (tried) {
		is Skin -> Looks.Look(tried.hash, tried.slim, cape)
		is Cape -> Looks.Look(worn?.hash, worn?.slim == true, tried.hash)
		is Outfit -> {
			val skin = Closet.content?.skin(tried.skin)
			Looks.Look(skin?.hash ?: worn?.hash, skin?.slim ?: (worn?.slim == true), Closet.profile?.capes?.firstOrNull { it.id == tried.cape }?.hash)
		}
		else -> null
	}
}

// ---- On the left: what is worn

@Composable
private fun Worn(part: Part?, back: () -> Unit, modifier: Modifier, choose: (Part) -> Unit) {
	Column(modifier.panel()) {
		Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
			IconButton("left-arrow", tr("gui.back"), back, tooltipPlacement = TooltipPlacement.BelowStart)
			Line(tr("zenthra.wardrobe.equipped"), Modifier.weight(1f), style = PolyTheme.current.typography.titleSmall)
			IconButton("refresh", tr("selectServer.refresh"), { Closet.refresh() }, enabled = !Closet.busy)
		}
		Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
			Slot(Part.OUTFITS, Closet.outfit?.name, part, choose) { modifier -> Closet.outfit?.let { OutfitArt(it, modifier) } }
			Slot(Part.SKINS, Closet.skin?.name ?: Closet.profile?.let { tr("zenthra.wardrobe.default") }, part, choose) { modifier -> Closet.profile?.skin?.let { SkinArt(it.hash, it.slim, modifier) } }
			Slot(Part.CAPES, Closet.cape?.name, part, choose) { modifier -> Closet.cape?.let { CapeArt(it.hash, modifier) } }
		}
		Closet.trouble?.let {
			Text(it, Modifier.padding(16.dp), PolyTheme.current.mutedText, PolyTheme.current.typography.small)
		}
	}
}

@Composable
private fun Slot(part: Part, name: String?, open: Part?, choose: (Part) -> Unit, art: @Composable (Modifier) -> Unit) {
	val active = part == open
	Row(Modifier.fillMaxWidth().height(56.dp).selectableRow(active, { choose(part) }, "${tr(part.key)}, ${name ?: tr("zenthra.wardrobe.nothing")}", PolyTheme.shape(10.dp)).padding(horizontal = 6.dp),
		horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
		Box(Modifier.size(44.dp).clip(PolyTheme.shape(6.dp)).background(PolyTheme.current.componentBackground), contentAlignment = Alignment.Center) {
			if (name == null) Icon(icon(part.icon), null, Modifier.size(18.dp), PolyTheme.current.mutedText) else art(Modifier.fillMaxSize().padding(2.dp))
		}
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
			Line(tr(part.key), color = SelectionDefaults.itemContentColor(active))
			Line(name ?: tr("zenthra.wardrobe.nothing"), color = SelectionDefaults.itemSecondaryColor(active, rest = PolyTheme.current.mutedText), style = PolyTheme.current.typography.small)
		}
	}
}

// ---- On the right: the drawer

@Composable
private fun Home(modifier: Modifier, choose: (Part) -> Unit) {
	Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
		Column(Modifier.fillMaxWidth().card().padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
			Switcher()
			TextButton(tr("zenthra.wardrobe.save"), "plus", { Closet.save() }, Modifier.fillMaxWidth(), size = ControlSize.Large, enabled = !Closet.busy && Closet.profile != null, fillWidth = true)
		}
		Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
			Drill(Part.OUTFITS, Closet.content?.outfits?.size, choose)
			Drill(Part.SKINS, Closet.content?.skins?.size, choose)
			Drill(Part.CAPES, Closet.profile?.capes?.size, choose)
		}
		Divider()
		Text(tr("zenthra.wardrobe.about"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
	}
}

@Composable
private fun Switcher() {
	val outfits = Closet.content?.outfits.orEmpty()
	val ready = !Closet.busy && Closet.profile != null && outfits.isNotEmpty() && (Closet.outfit == null || outfits.size > 1)
	Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		IconButton("left-arrow", tr("zenthra.wardrobe.previous"), { Closet.next(-1) }, enabled = ready, style = IconButtonStyle.Framed, tooltip = null)
		Box(Modifier.weight(1f).fillMaxHeight().clip(PolyTheme.shape(8.dp)).background(PolyTheme.current.componentBackground).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
			Line(Closet.outfit?.name ?: tr(if (outfits.isEmpty()) "zenthra.wardrobe.no_outfit" else "zenthra.wardrobe.none_worn"), color = if (Closet.outfit == null) PolyTheme.current.mutedText else PolyTheme.current.textColor, style = style(13, FontWeight.Medium))
		}
		IconButton("right-arrow", tr("zenthra.wardrobe.next"), { Closet.next(1) }, enabled = ready, style = IconButtonStyle.Framed, tooltip = null)
	}
}

@Composable
private fun Drill(part: Part, count: Int?, choose: (Part) -> Unit) {
	Row(Modifier.fillMaxWidth().height(44.dp).selectableRow(false, { choose(part) }, tr(part.title), PolyTheme.shape(10.dp)).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
		Icon(icon(part.icon), null, Modifier.size(18.dp), PolyTheme.current.mutedText)
		Line(tr(part.title), Modifier.weight(1f))
		if (count != null) Line("$count", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
		Icon(icon("chevron-right"), null, Modifier.size(16.dp), PolyTheme.current.mutedText)
	}
}

@Composable
private fun <T : Any> Cards(all: List<T>, columns: Int, modifier: Modifier, key: (T) -> Any, card: @Composable (T) -> Unit) {
	val state = rememberLazyGridState()
	ScrollContainer(state, modifier, scrollbar = false) {
		LazyVerticalGrid(GridCells.Fixed(columns), Modifier.fillMaxSize(), state, horizontalArrangement = Arrangement.spacedBy(Layout.PageGap), verticalArrangement = Arrangement.spacedBy(Layout.PageGap)) {
			items(all, key = key) { card(it) }
		}
	}
}

@Composable
private fun Outfits(modifier: Modifier, tried: Any?, choose: (Any) -> Unit) {
	val all = Closet.content?.outfits.orEmpty().sortedByDescending { it.favorite }
	if (all.isEmpty()) EmptyState(tr("zenthra.wardrobe.no_outfit"), modifier, icon = icon("sparkles"), text = tr("zenthra.wardrobe.no_outfit_hint"))
	else Cards(all, 2, modifier, { it.id }) { outfit ->
		var renaming by remember { mutableStateOf(false) }
		val worn = outfit.id == Closet.outfit?.id
		if (renaming) Rename(outfit.name, { renaming = false }) { Closet.rename(outfit, it) }
		GarmentCard(outfit.name, tr(if (worn) "zenthra.wardrobe.active" else "zenthra.wardrobe.outfit"), worn, (tried as? Outfit)?.id == outfit.id, { choose(outfit) }, { Closet.wear(outfit) }, outfit.favorite, { Closet.favorite(outfit) }, listOf(
			MenuAction(tr("zenthra.wardrobe.rename"), { renaming = true }, icon = icon("pencil")),
			MenuAction(tr("zenthra.wardrobe.delete"), { ask(outfit.name) { Closet.remove(outfit) } }, icon = icon("trash")),
		)) { OutfitArt(outfit, it) }
	}
}

@Composable
private fun Skins(modifier: Modifier, tried: Any?, add: () -> Unit, choose: (Any) -> Unit) {
	val all = Closet.content?.skins.orEmpty().sortedByDescending { it.favorite }
	if (all.isEmpty()) EmptyState(tr("zenthra.wardrobe.no_skin"), modifier, icon = icon("shirt"), action = { TextButton(tr("zenthra.wardrobe.add"), "plus", add, style = ControlStyle.Primary, size = ControlSize.Large) })
	else Cards(all, 2, modifier, { it.id }) { skin ->
		var renaming by remember { mutableStateOf(false) }
		val worn = skin.id == Closet.skin?.id
		if (renaming) Rename(skin.name, { renaming = false }) { Closet.rename(skin, it) }
		GarmentCard(skin.name, tr(if (skin.slim) "zenthra.wardrobe.slim" else "zenthra.wardrobe.classic"), worn, (tried as? Skin)?.id == skin.id, { choose(skin) }, { Closet.wear(skin) }, skin.favorite, { Closet.favorite(skin) }, listOf(
			MenuAction(tr("zenthra.wardrobe.rename"), { renaming = true }, icon = icon("pencil")),
			MenuAction(tr(if (skin.slim) "zenthra.wardrobe.to_classic" else "zenthra.wardrobe.to_slim"), { Closet.arms(skin) }, icon = icon("user")),
			MenuAction(tr("zenthra.wardrobe.delete"), { ask(skin.name) { Closet.remove(skin) } }, icon = icon("trash")),
		)) { SkinArt(skin.hash, skin.slim, it) }
	}
}

@Composable
private fun Capes(modifier: Modifier, tried: Any?, choose: (Any) -> Unit) {
	val all = Closet.profile?.capes
	when {
		all == null -> EmptyState(Closet.trouble ?: tr("zenthra.menu.loading"), modifier, icon = icon("bookmark"))
		all.isEmpty() -> EmptyState(tr("zenthra.wardrobe.no_cape"), modifier, icon = icon("bookmark"), text = tr("zenthra.wardrobe.no_cape_hint"))
		else -> Cards(all, 3, modifier, { it.id }) { cape ->
			GarmentCard(cape.name, tr(if (cape.active) "zenthra.wardrobe.active" else "zenthra.wardrobe.minecraft_cape"), cape.active, (tried as? Cape)?.id == cape.id, { choose(cape) }, { Closet.wear(if (cape.active) null else cape) }, off = tr("zenthra.wardrobe.take_off")) { CapeArt(cape.hash, it) }
		}
	}
}

private fun ask(name: String, delete: () -> Unit) = Confirm.ask(tr("zenthra.wardrobe.delete_question", name), tr("zenthra.wardrobe.delete_warning"), tr("zenthra.wardrobe.delete"), delete, icon = icon("trash"))

@Composable
private fun Rename(name: String, close: () -> Unit, save: (String) -> Unit) = TextPromptDialog(tr("zenthra.wardrobe.rename"), name, {
	close()
	if (it.isNotBlank() && it.trim() != name) save(it)
}, close, maxLength = WardrobeStore.MAX_NAME)

/** One click tries it on, two put it on. {@code off}: what the button says once it is worn, when it can be taken off. */
@Composable
private fun GarmentCard(name: String, detail: String, worn: Boolean, tried: Boolean, onTry: () -> Unit, onWear: () -> Unit, favorite: Boolean? = null, onFavorite: () -> Unit = {}, menu: List<MenuAction> = emptyList(), off: String? = null, art: @Composable (Modifier) -> Unit) {
	val hover = rememberHoverState()
	val shape = PolyTheme.shape(12.dp)
	val able = !Closet.busy && Closet.profile != null
	Column(Modifier.fillMaxWidth().card(worn, hover.hovered || tried, 12.dp).hoverable(hover.interactionSource)
		.control(name, choosing({ if (able && !worn) onWear() }, onTry), selected = tried, shape = shape, indication = false, interactionSource = hover.interactionSource)) {
		Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp).fillMaxWidth().aspectRatio(1f).clip(PolyTheme.shape(8.dp)).background(PolyTheme.current.componentBackground)) {
			art(Modifier.fillMaxSize().padding(8.dp))
			if (favorite != null && (favorite || hover.hovered)) IconButton(if (favorite) "star-filled" else "star", tr("zenthra.scene.favorite"), onFavorite, Modifier.align(Alignment.TopEnd).padding(2.dp), size = ControlSize.Compact, tooltip = null)
		}
		Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
			Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
				Line(name, style = style(14, FontWeight.Medium))
				Line(detail, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
			}
			if (menu.isNotEmpty()) AnchoredPopupButton("dots-vertical", tr("zenthra.menu.more")) { close -> MenuList(menu, close, size = MenuItemSize.Regular) }
		}
		TextButton(if (worn) off ?: tr("zenthra.wardrobe.is_worn") else tr("zenthra.wardrobe.wear"), onWear, Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp), style = if (worn) ControlStyle.Primary else ControlStyle.Secondary, enabled = able && (!worn || off != null), fillWidth = true)
	}
}

// ---- A new skin

private enum class Source(val key: String, val icon: String) { PLAYER("zenthra.wardrobe.from_player", "profiles"), LINK("zenthra.wardrobe.from_link", "cloud"), FILE("zenthra.wardrobe.from_file", "folder") }

@Composable
private fun AddSkin(modifier: Modifier, close: () -> Unit) {
	var source by remember { mutableStateOf(if (Closet.dropped != null) Source.FILE else Source.PLAYER) }
	var player by remember { mutableStateOf("") }
	var link by remember { mutableStateOf("") }
	var file by remember { mutableStateOf<Path?>(null) }
	var name by remember { mutableStateOf("") }
	var slim by remember { mutableStateOf(false) }
	LaunchedEffect(Closet.dropped) {
		file = Closet.dropped ?: return@LaunchedEffect
		source = Source.FILE
		Closet.dropped = null
	}
	val chosen = file
	val ready = !Closet.busy && when (source) {
		Source.PLAYER -> player.isNotBlank()
		Source.LINK -> link.isNotBlank() && Closet.profile != null
		Source.FILE -> chosen != null && Closet.profile != null
	}
	fun add() {
		if (ready) when (source) {
			Source.PLAYER -> Closet.addPlayer(player.trim(), close)
			Source.LINK -> Closet.add(name, slim, close) { Closet.services.download(link) }
			Source.FILE -> Closet.add(name, slim, close) { chosen!!.toFile().inputStream().use { it.readNBytes(1024 * 1024) } }
		}
	}
	Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
		TabRow(Source.entries.map { TabItem(it, tr(it.key), it.icon) }, source, { source = it }, style = TabStyle.Segmented)
		when (source) {
			Source.PLAYER -> Field(tr("zenthra.wardrobe.player_name"), tr("zenthra.wardrobe.player_hint")) { TextField(player, { player = it }, Modifier.fillMaxWidth(), maxLength = 16, onSubmit = ::add) }
			Source.LINK -> Field(tr("zenthra.wardrobe.link"), tr("zenthra.wardrobe.file_hint")) { TextField(link, { link = it }, Modifier.fillMaxWidth(), placeholder = "https://", maxLength = 512, onSubmit = ::add) }
			Source.FILE -> Field(tr("zenthra.wardrobe.file"), tr("zenthra.wardrobe.drop_hint") + " " + tr("zenthra.wardrobe.file_hint")) {
				Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
					TextButton(tr("zenthra.wardrobe.choose"), "folder", { FilePicker.png(tr("zenthra.wardrobe.choose")) { file = it } })
					Line(chosen?.fileName?.toString() ?: tr("zenthra.wardrobe.no_file"), Modifier.weight(1f), PolyTheme.current.mutedText, PolyTheme.current.typography.small)
				}
			}
		}
		if (source != Source.PLAYER) {
			Field(tr("zenthra.wardrobe.name"), null) { TextField(name, { name = it }, Modifier.fillMaxWidth(), maxLength = WardrobeStore.MAX_NAME) }
			Field(tr("zenthra.wardrobe.arms"), null) { TabRow(listOf(TabItem(false, tr("zenthra.wardrobe.classic")), TabItem(true, tr("zenthra.wardrobe.slim"))), slim, { slim = it }, style = TabStyle.Segmented) }
			if (Closet.profile == null) Text(Closet.trouble ?: tr("zenthra.menu.loading"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
		}
		TextButton(tr("zenthra.wardrobe.add"), "plus", ::add, Modifier.fillMaxWidth(), style = ControlStyle.Primary, size = ControlSize.Large, enabled = ready, fillWidth = true)
	}
}

@Composable
private fun Field(label: String, hint: String?, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
	Line(label, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
	content()
	if (hint != null) Text(hint, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
}

// ---- Pictures

@Composable
private fun OutfitArt(outfit: Outfit, modifier: Modifier) {
	val skin = Closet.content?.skin(outfit.skin)
	val cape = Closet.profile?.capes?.firstOrNull { it.id == outfit.cape }
	Box(modifier) {
		if (skin != null) SkinArt(skin.hash, skin.slim, Modifier.fillMaxSize()) else Icon(icon("shirt"), null, Modifier.align(Alignment.Center).fillMaxSize(0.4f), PolyTheme.current.mutedText)
		if (cape != null) CapeArt(cape.hash, Modifier.align(Alignment.BottomEnd).fillMaxSize(0.34f))
	}
}

/** The outside of a cape. */
@Composable
private fun CapeArt(hash: String, modifier: Modifier) {
	val cape = Closet.texture(hash) ?: return Box(modifier)
	Canvas(modifier) {
		val unit = cape.width / 64
		val height = min(size.height, size.width * 1.6f)
		val shown = IntSize((height / 1.6f).roundToInt(), height.roundToInt())
		if (unit > 0) drawImage(cape, IntOffset(unit, unit), IntSize(10 * unit, 16 * unit), IntOffset(((size.width - shown.width) / 2).roundToInt(), ((size.height - shown.height) / 2).roundToInt()), shown, filterQuality = FilterQuality.None)
	}
}

/** The front of a skin, flat. */
@Composable
private fun SkinArt(hash: String, slim: Boolean, modifier: Modifier) {
	val skin = Closet.texture(hash) ?: return Box(modifier)
	Canvas(modifier) { front(skin, slim) }
}

private fun DrawScope.front(skin: ImageBitmap, slim: Boolean) {
	val old = skin.height <= 32
	// Every part starts and ends on a multiple of 4 or 3 pixels of the skin: quarters keep the edges clean.
	val unit = (floor(min(size.width / 16f, size.height / 32f) * 4) / 4).coerceAtLeast(0.25f)
	val left = ((size.width - 16 * unit) / 2f).roundToInt()
	val top = ((size.height - 32 * unit) / 2f).roundToInt()
	fun part(u: Int, v: Int, w: Int, h: Int, x: Int, y: Int, mirror: Boolean = false) {
		val at = IntOffset(left + (x * unit).roundToInt(), top + (y * unit).roundToInt())
		val shown = IntSize(((x + w) * unit).roundToInt() - (x * unit).roundToInt(), ((y + h) * unit).roundToInt() - (y * unit).roundToInt())
		scale(if (mirror) -1f else 1f, 1f, Offset(at.x + shown.width / 2f, at.y + shown.height / 2f)) { drawImage(skin, IntOffset(u, v), IntSize(w, h), at, shown, filterQuality = FilterQuality.None) }
	}
	val arm = if (slim) 3 else 4
	part(8, 8, 8, 8, 4, 0)
	part(20, 20, 8, 12, 4, 8)
	part(44, 20, arm, 12, 4 - arm, 8)
	if (old) part(44, 20, arm, 12, 12, 8, true) else part(36, 52, arm, 12, 12, 8)
	part(4, 20, 4, 12, 4, 20)
	if (old) part(4, 20, 4, 12, 8, 20, true) else part(20, 52, 4, 12, 8, 20)
	if (!old) {
		part(20, 36, 8, 12, 4, 8)
		part(44, 36, arm, 12, 4 - arm, 8)
		part(52, 52, arm, 12, 12, 8)
		part(4, 36, 4, 12, 4, 20)
		part(4, 52, 4, 12, 8, 20)
	}
	part(40, 8, 8, 8, 4, 0)
}

/** The player's own face, with the skin just put on: the game only knows the one it started with. */
@Composable
internal fun OwnFace(modifier: Modifier, size: Dp) {
	val skin = Closet.texture(Closet.profile?.skin?.hash) ?: return McPlayerFace(mc.user.profileId, modifier, size)
	Canvas(modifier.size(size)) {
		val whole = IntSize(this.size.width.roundToInt(), this.size.height.roundToInt())
		for (u in listOf(8, 40)) drawImage(skin, IntOffset(u, 8), IntSize(8, 8), IntOffset.Zero, whole, filterQuality = FilterQuality.None)
	}
}
