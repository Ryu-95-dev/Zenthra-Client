package client.zenthra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import java.util.Optional
import net.minecraft.client.OptionInstance
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen
import net.minecraft.client.gui.screens.options.OptionsScreen
import net.minecraft.client.gui.screens.options.VideoSettingsScreen
import net.minecraft.client.gui.screens.packs.PackSelectionScreen
import net.minecraft.network.chat.Component
import kotlin.math.roundToInt
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.player.PlayerModelPart
import org.polyfrost.compose.composables.align
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.theme.PolyTheme

/** Minecraft's settings. Every row is the game's own option, or Sodium's. After PolyPlus' settings pages, GPL-3.0, © Polyfrost. */
class SettingsScreen @JvmOverloads constructor(parent: Screen?, first: String? = null) : ZenthraScreen(parent) {
//? if >=1.21.11 {
	private class Group(val name: String, val options: List<OptionInstance<*>>)
//?} else {
/*	/^* Null: an option this version does not have, see OldGame.kt. ^/
	private class Group(val name: String, options: List<OptionInstance<*>?>) {
		val options = options.filterNotNull()
	}
*///?}

	private class Tab(val name: String, val icon: String, val groups: List<Group>, val extra: (@Composable () -> Unit)? = null, val link: String? = null, val screen: (() -> Screen)? = null)

	private val game = mc.options
	private val mipmaps = game.mipmapLevels().get()
//? if >=1.21.11 {
	private val anisotropy = game.maxAnisotropyBit().get()
	private val filtering = game.textureFiltering().get()
//?}
	private var changes by mutableIntStateOf(0)
	private var query by mutableStateOf("")
	/** Kept: an option is read once for its name, and its rows live as long as the screen. */
	private val known = HashMap<OptionInstance<*>, GameOption>()

	private val sodium = Sodium.use(emptyList()) {
		it.begin()
		it.pages()
	}

	private var sodiumPage by mutableIntStateOf(0)

	private val tabs = game.run {
		listOf(
			Tab("video", "monitor", listOf(
				Group("screen", listOf(
//? if >=26.2
					preferredGraphicsBackend(),
					fov(), guiScale(), gamma(), framerateLimit(), enableVsync(), inactivityFpsLimit(), fullscreen(),
//? if >=26.1
					exclusiveFullscreen(),
				)),
				Group("effects", listOf(bobView(), fovEffectScale(), screenEffectScale(), damageTiltStrength(), darknessEffectScale(), vignette(), attackIndicator(), menuBackgroundBlurriness(), showAutosaveIndicator())),
			), extra = {
				Renderer()
				Resolution()
			}),
			Tab("graphics", "image", listOf(
				Group("distance", listOf(graphicsPreset(), renderDistance(), simulationDistance(), entityDistanceScaling(), biomeBlendRadius(), prioritizeChunkUpdates(), chunkSectionFadeInTime())),
				Group("details", listOf(particles(), cloudStatus(), cloudRange(), weatherRadius(), ambientOcclusion(), entityShadows(), mipmapLevels(), cutoutLeaves(),
//? if >=26.4 {
					improvedFog(),
//?} else {
/*					improvedTransparency(),
*///?}
				)),
			), {
				// Sodium's other pages are long enough without them.
				if (sodiumPage == 0) Modes { changes++ }
				if (sodium.isNotEmpty()) key(PerformanceModes.revision) { SodiumPages() }
			}, if (sodium.isEmpty()) "more_graphics" else null) { VideoSettingsScreen(this@SettingsScreen, mc, this) },
			Tab("sound", "volume-2", listOf(
				Group("volumes", SoundSource.entries.map(::getSoundSourceOptionInstance)),
				Group("sound_more", listOf(soundDevice(), musicFrequency(), musicToast(), directionalAudio(), showSubtitles())),
			), { OwnVolumes() }),
			Tab("controls", "keyboard", listOf(
				Group("mouse", listOf(sensitivity(), mouseWheelSensitivity(), invertMouseX(), invertMouseY(), discreteMouseScroll())),
				Group("moves", listOf(autoJump(), toggleCrouch(), toggleSprint(), toggleAttack(), toggleUse(), sprintWindow(), operatorItemsTab())),
			), link = "keys") { KeysPage(this@SettingsScreen) },
			Tab("chat", "message-square", listOf(
				Group("chat", listOf(chatVisibility(), chatColors(), chatLinks(), chatLinksPrompt(), autoSuggestions(), saveChatDrafts(), onlyShowSecureChat())),
				Group("chat_look", listOf(chatOpacity(), textBackgroundOpacity(), chatScale(), chatLineSpacing(), chatDelay(), chatWidth(), chatHeightFocused(), chatHeightUnfocused())),
			)),
			Tab("online", "globe", listOf(Group("online", listOf(allowServerListing(), hideMatchedNames(), reducedDebugInfo()))), link = "more_online") { OnlineOptionsScreen(this@SettingsScreen, this) },
			Tab("skin", "user", listOf(Group("skin", listOf(mainHand()))), extra = { SkinParts() }),
			Tab("language", "languages", listOf(Group("font", listOf(forceUnicodeFont(), japaneseGlyphVariants()))), extra = { Languages() }),
			Tab("accessibility", "eye", listOf(
				Group("reading", listOf(narrator(), narratorHotkey(), showSubtitles(), highContrast(), highContrastBlockOutline(), menuBackgroundBlurriness(), textBackgroundOpacity(), backgroundForChatOnly(), notificationDisplayTime())),
				Group("comfort", listOf(bobView(), screenEffectScale(), fovEffectScale(), darknessEffectScale(), damageTiltStrength(), hideLightningFlash(), rotateWithMinecart(), glintSpeed(), glintStrength(), panoramaSpeed(), hideSplashTexts(), darkMojangStudiosBackground())),
			)),
		)
	}

	init {
		if (first != null) page = tabs.indexOfFirst { it.name == first }.coerceAtLeast(0)
	}

	override fun blurAlpha() = if (Zenthra.UI.shows(Zenthra.UI.blur)) 1f else 0f

	@Composable
	override fun BoxScope.Content() {
		Backdrop()
		Row(Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 1160.dp).height(760.dp).panel()) {
			Side()
			Divider(Modifier.fillMaxHeight(), vertical = true)
			Column(Modifier.weight(1f).fillMaxHeight().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
				val tab = tabs[page]
				val searching = query.isNotBlank()
				Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					Line(tr(if (searching) "zenthra.settings.results" else "zenthra.settings.${tab.name}"), Modifier.weight(1f), style = PolyTheme.current.typography.titleLarge)
					if (!searching && (tab.name != "graphics" || sodium.isEmpty())) key(tab) { ArmedConfirmButton(tr("zenthra.settings.reset"), { reset(tab) }, armedText = tr("zenthra.settings.confirm"), style = ControlStyle.Secondary) }
					TextButton(tr("zenthra.settings.classic"), { open(OptionsScreen(this@SettingsScreen, game)) })
					BarButton("close", tr("gui.done")) { onClose() }
				}
				if (searching) Found() else key(tab) { Rows(tab) }
			}
		}
	}

	@Composable
	private fun Side() {
		Column(Modifier.width(236.dp).fillMaxHeight().background(PolyTheme.current.sidebarBackground).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
			Line(tr("menu.options"), Modifier.padding(start = 10.dp, top = 8.dp, bottom = 10.dp), style = PolyTheme.current.typography.titleSmall)
			SearchField(query, { query = it }, Modifier.fillMaxWidth().padding(bottom = 8.dp), placeholder = tr("zenthra.search"))
			tabs.forEachIndexed { index, tab ->
				Rail(icon(tab.icon), tr("zenthra.settings.${tab.name}"), index == page && query.isBlank()) {
					page = index
					query = ""
				}
			}
			Divider(Modifier.fillMaxWidth().padding(vertical = 8.dp))
			Rail(icon("package"), tr("zenthra.settings.packs"), false, true) {
				open(PackSelectionScreen(mc.resourcePackRepository, { packs ->
					game.updateResourcePacks(packs)
					open(this@SettingsScreen)
				}, mc.resourcePackDirectory, Component.translatable("resourcePack.title")))
			}
			Rail(icon("sparkles"), tr("zenthra.settings.zenthra"), false, true) { open(ModulesScreen(this@SettingsScreen, Zenthra.UI)) }
		}
	}

	@Composable
	private fun Rows(tab: Tab) {
		ScrollContainer(rememberScrollState(), Modifier.fillMaxSize(), fadingEdges = true) {
			Column(Modifier.fillMaxWidth().padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
				if (tab.link != null) Column(Modifier.fillMaxWidth().card().padding(6.dp)) { MenuRow(icon("settings"), tr("zenthra.settings.${tab.link}")) { open(tab.screen!!()) } }
				tab.extra?.invoke()
				if (tab.name != "graphics" || sodium.isEmpty()) for (group in tab.groups) {
					Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
						SectionHeader(tr("zenthra.settings.group.${group.name}"))
						Block(group.options)
					}
				}
			}
		}
	}

	/** Vulkan or OpenGL, where a mod draws with Vulkan: the launcher puts the right mods in place at the next start. */
	@Composable
	private fun Renderer() {
		val now = ModLibrary.vulkan ?: return
		ModLibrary.revision
		val asked = ModLibrary.changes?.renderer()
		val name = tr("zenthra.settings.renderer")
		Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
			SettingRow(name, tr(if (asked == null) "zenthra.settings.renderer.hint" else "zenthra.settings.renderer.waiting"), null) {
				if (asked != null) RelaunchButton()
				ChoiceControl(name, listOf("OpenGL", "Vulkan"), if (asked ?: now) 1 else 0) { ModLibrary.renderer((it == 1).takeIf { wanted -> wanted != now }) }
			}
		}
	}

	/** The screen the game takes in full screen. */
	@Composable
	private fun Resolution() {
		val monitor = remember { mc.window.findBestMonitor() } ?: return
		val modes = remember {
//? if >=26.2 {
			monitor.videoModes()
//?} else {
/*			List(monitor.modeCount) { monitor.getMode(it) }
*///?}
		}
		var chosen by remember { mutableStateOf(mc.window.preferredFullscreenVideoMode.orElse(null)) }
		val name = tr("options.fullscreen.resolution")
		Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
			SettingRow(name, tr("zenthra.settings.resolution_hint"), null) {
				ChoiceControl(name, listOf(tr("options.fullscreen.current")) + modes.map { "${it.width} × ${it.height}, ${it.refreshRate} Hz" }, modes.indexOf(chosen) + 1) {
					chosen = if (it == 0) null else modes[it - 1]
					mc.window.setPreferredFullscreenVideoMode(Optional.ofNullable(chosen))
					mc.window.changeFullscreenVideoMode()
					game.fullscreenVideoModeString = chosen?.write()
				}
			}
		}
	}

	/** Sodium's own pages, in place of the game's. Nothing changes before "Apply", or leaving the settings. */
	@Composable
	private fun SodiumPages() {
		val at = sodiumPage
		var revision by remember { mutableIntStateOf(0) }
		val again = { revision++; Unit }
		val dirty = remember(revision) { Sodium.use(false) { it.dirty() } }
		val groups = remember(revision, at) { Sodium.use(null) { it.groups(sodium[at]) } }
		Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
				sodium.forEachIndexed { index, page ->
					Chip(page.name, index == at, { if (page.external == null) sodiumPage = index else page.external.accept(this@SettingsScreen) })
				}
			}
			if (dirty) TextButton(tr("zenthra.settings.undo"), { Sodium.use(Unit) { it.undo() }; again() })
			TextButton(tr("zenthra.settings.apply"), { Sodium.use(Unit) { it.apply() }; again() }, style = ControlStyle.Primary, enabled = dirty)
		}
		if (groups == null) {
			Column(Modifier.fillMaxWidth().card().padding(6.dp)) { MenuRow(icon("settings"), tr("zenthra.settings.more_graphics")) { open(VideoSettingsScreen(this@SettingsScreen, mc, game)) } }
			return
		}
		groups.forEachIndexed { index, group ->
			if (group.rows.isNotEmpty()) key(at, index) {
				Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
					group.name?.let { SectionHeader(it) }
					Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
						group.rows.forEachIndexed { line, row ->
							// Sodium hides nothing: an option that cannot be used is only paler.
							if (row.open != null) MenuRow(icon("settings"), row.name, enabled = row.enabled) { row.open.invoke(this@SettingsScreen) }
							else key(line) {
								Box(Modifier.alpha(if (row.enabled) 1f else 0.4f)) {
									SettingRow(row.name, row.hint, if (row.enabled) row.reset?.let { reset -> { reset(); again() } } else null) { row.control(this) { if (row.enabled) again() } }
								}
							}
						}
					}
				}
			}
		}
	}

	/** What Zenthra adds to the sounds of the game. */
	@Composable
	private fun OwnVolumes() {
		changes
		Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
			SectionHeader("Zenthra")
			Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
				val music = Zenthra.UI.music
				val title = tr("zenthra.module.interface.music")
				SettingRow(title, null, if (music.isInitial) null else ({ music.reset(); changes++ })) {
					ChoiceControl(title, music.options.map { tr("zenthra.module.interface.music.$it") }, music.options.indexOf(music.get())) {
						music.set(music.options[it])
						changes++
					}
				}
				for (volume in listOf(Zenthra.UI.clicks, Zenthra.UI.voice)) {
					val label = tr("zenthra.module.interface.${volume.id()}")
					SettingRow(label, null, if (volume.isInitial) null else ({ volume.reset(); changes++ })) {
						SliderControl(label, volume.get().toFloat(), 0f..1f, 0.05f, true, { "${(it * 100).roundToInt()} %" }) {
							volume.set(it.toDouble())
							changes++
						}
					}
				}
			}
		}
	}

	@Composable
	private fun SkinParts() {
		Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
			SectionHeader(tr("zenthra.settings.skin_parts"))
			Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
				for (part in PlayerModelPart.entries) {
					var on by remember { mutableStateOf(game.isModelPartEnabled(part)) }
					SettingRow(part.getName().string, null, null) {
						SwitchControl(part.getName().string, on) {
							on = it
//? if >1.21.1 {
							game.setModelPart(part, it)
							game.broadcastOptions()
//?} else {
/*							game.toggleModelPart(part, it)
*///?}
						}
					}
				}
			}
		}
	}

	@Composable
	private fun Languages() {
		var wanted by remember { mutableStateOf("") }
		val current = remember { mc.languageManager.selected }
		var pending by remember { mutableStateOf(current) }
		val all = remember { mc.languageManager.languages.entries.map { it.key to it.value.toComponent().string } }
		val shown = remember(wanted) { all.filter { (code, name) -> name.contains(wanted.trim(), true) || code.contains(wanted.trim(), true) } }
		Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			SearchField(wanted, { wanted = it }, Modifier.weight(1f), placeholder = tr("zenthra.settings.find_language"))
			TextButton(tr("zenthra.settings.apply"), { speak(pending) }, style = ControlStyle.Primary, enabled = pending != current)
		}
		if (shown.isEmpty()) EmptyState(tr("zenthra.settings.nothing"), Modifier.fillMaxWidth().height(160.dp), icon = "search")
		else Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
			for ((code, name) in shown) key(code) { Rail(null, name, code == pending) { pending = code } }
		}
	}

	/** Every text comes from the language files: they are read again, then this screen is made again. */
	private fun speak(code: String) {
		mc.languageManager.setSelected(code)
		game.languageCode = code
		game.save()
		mc.reloadResourcePacks().thenRunAsync({ if (mc.gui.screen() === this) open(SettingsScreen(parent)) }, mc)
	}

	/** While searching: every page at once. */
	@Composable
	private fun Found() {
		val wanted = query.trim()
		val seen = HashSet<OptionInstance<*>>()
		val found = remember(wanted) { tabs.map { tab -> tab to tab.groups.flatMap(Group::options).filter { row(it).name.contains(wanted, true) && seen.add(it) } }.filter { it.second.isNotEmpty() } }
		val renderer = ModLibrary.vulkan != null && "${tr("zenthra.settings.renderer")} Vulkan OpenGL".contains(wanted, true)
		if (found.isEmpty() && !renderer) return EmptyState(tr("zenthra.settings.nothing"), Modifier.fillMaxSize(), icon = "search")
		ScrollContainer(rememberScrollState(), Modifier.fillMaxSize(), fadingEdges = true) {
			Column(Modifier.fillMaxWidth().padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
				if (renderer) Renderer()
				for ((tab, options) in found) key(tab) {
					Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
						SectionHeader(tr("zenthra.settings.${tab.name}"))
						Block(options)
					}
				}
			}
		}
	}

	@Composable
	private fun Block(options: List<OptionInstance<*>>) {
		Column(Modifier.fillMaxWidth().card().padding(6.dp)) { for (option in options) key(option) { Option(row(option)) } }
	}

	@Composable
	private fun Option(option: GameOption) {
		// The same row all along: made again at each change, it would let go of the slider being dragged.
		val revision = changes
		val again = { this.changes++; Unit }
		SettingRow(option.name, option.hint, if (option.changed) ({ option.reset(); again() }) else null) { with(option) { Control(revision, again) } }
	}

	private fun row(option: OptionInstance<*>) = known.getOrPut(option) { GameOption(option) }

	private fun reset(tab: Tab) {
		tab.groups.flatMap(Group::options).forEach { row(it).run { if (changed) reset() } }
		changes++
	}

	override fun removed() {
		super.removed()
		Sodium.use(Unit) { it.apply() }
		game.save()
		// Same as the game's video page.
//? if >=1.21.11 {
		if (game.mipmapLevels().get() != mipmaps || game.maxAnisotropyBit().get() != anisotropy || game.textureFiltering().get() != filtering) {
//?} else {
/*		if (game.mipmapLevels().get() != mipmaps) {
*///?}
			mc.updateMaxMipLevel(game.mipmapLevels().get())
			mc.delayTextureReload()
		}
	}

	private companion object {
		/** Kept between two visits. */
		var page by mutableIntStateOf(0)
	}
}
