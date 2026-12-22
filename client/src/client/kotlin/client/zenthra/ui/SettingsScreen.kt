package client.zenthra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import net.minecraft.client.OptionInstance
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen
import net.minecraft.client.gui.screens.options.LanguageSelectScreen
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen
import net.minecraft.client.gui.screens.options.OptionsScreen
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen
import net.minecraft.client.gui.screens.options.VideoSettingsScreen
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen
import net.minecraft.client.gui.screens.packs.PackSelectionScreen
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundSource
import org.polyfrost.design.ui.components.ArmedConfirmButton
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme

/** Minecraft's settings. Every row is the game's own option; the pages Zenthra does not draw are the game's screens. */
class SettingsScreen(parent: Screen?) : ZenthraScreen(parent) {
	private class Group(val name: String, val options: List<OptionInstance<*>>)

	private class Tab(val name: String, val icon: String, val groups: List<Group>, val link: String? = null, val screen: (() -> Screen)? = null)

	private val game = mc.options
	private val mipmaps = game.mipmapLevels().get()
	private val anisotropy = game.maxAnisotropyBit().get()
	private val filtering = game.textureFiltering().get()
	private var changes by mutableIntStateOf(0)
	private var query by mutableStateOf("")
	/** Kept: an option is read once for its name, and its rows live as long as the screen. */
	private val known = HashMap<OptionInstance<*>, GameOption>()

	private val tabs = game.run {
		listOf(
			Tab("video", "monitor", listOf(
				Group("screen", listOf(fov(), guiScale(), gamma(), framerateLimit(), enableVsync(), inactivityFpsLimit(), fullscreen())),
				Group("effects", listOf(bobView(), fovEffectScale(), screenEffectScale(), damageTiltStrength(), darknessEffectScale(), vignette(), attackIndicator(), menuBackgroundBlurriness(), showAutosaveIndicator())),
			), "resolution") { VideoSettingsScreen(this@SettingsScreen, mc, this) },
			Tab("graphics", "image", listOf(
				Group("distance", listOf(graphicsPreset(), renderDistance(), simulationDistance(), entityDistanceScaling(), biomeBlendRadius(), prioritizeChunkUpdates(), chunkSectionFadeInTime())),
				Group("details", listOf(particles(), cloudStatus(), cloudRange(), weatherRadius(), ambientOcclusion(), entityShadows(), mipmapLevels(), cutoutLeaves(),
//? if >=26.1 {
					improvedFog(),
//?} else {
/*					improvedTransparency(),
*///?}
				)),
			), "more_graphics") { VideoSettingsScreen(this@SettingsScreen, mc, this) },
			Tab("sound", "volume-2", listOf(
				Group("volumes", SoundSource.entries.map(::getSoundSourceOptionInstance)),
				Group("sound_more", listOf(soundDevice(), musicFrequency(), musicToast(), directionalAudio(), showSubtitles())),
			)),
			Tab("controls", "keyboard", listOf(
				Group("mouse", listOf(sensitivity(), mouseWheelSensitivity(), invertMouseX(), invertMouseY(), discreteMouseScroll())),
				Group("moves", listOf(autoJump(), toggleCrouch(), toggleSprint(), toggleAttack(), toggleUse(), sprintWindow(), operatorItemsTab())),
			), "keys") { KeyBindsScreen(this@SettingsScreen, this) },
			Tab("chat", "message-square", listOf(
				Group("chat", listOf(chatVisibility(), chatColors(), chatLinks(), chatLinksPrompt(), autoSuggestions(), saveChatDrafts(), onlyShowSecureChat())),
				Group("chat_look", listOf(chatOpacity(), textBackgroundOpacity(), chatScale(), chatLineSpacing(), chatDelay(), chatWidth(), chatHeightFocused(), chatHeightUnfocused())),
			)),
			Tab("online", "globe", listOf(Group("online", listOf(allowServerListing(), hideMatchedNames(), reducedDebugInfo()))), "more_online") { OnlineOptionsScreen(this@SettingsScreen, this) },
			Tab("skin", "user", listOf(Group("skin", listOf(mainHand()))), "skin_parts") { SkinCustomizationScreen(this@SettingsScreen, this) },
		)
	}

	override fun blurAlpha() = if (Zenthra.UI.blur.get()) 1f else 0f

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
					if (!searching) key(tab) { ArmedConfirmButton(tr("zenthra.settings.reset"), { reset(tab) }, armedText = tr("zenthra.settings.confirm"), style = ControlStyle.Secondary) }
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
			Rail(icon("languages"), tr("zenthra.settings.language"), false, true) { open(LanguageSelectScreen(this@SettingsScreen, game, mc.languageManager)) }
			Rail(icon("package"), tr("zenthra.settings.packs"), false, true) {
				open(PackSelectionScreen(mc.resourcePackRepository, { packs ->
					game.updateResourcePacks(packs)
					open(this@SettingsScreen)
				}, mc.resourcePackDirectory, Component.translatable("resourcePack.title")))
			}
			Rail(icon("eye"), tr("zenthra.settings.accessibility"), false, true) { open(AccessibilityOptionsScreen(this@SettingsScreen, game)) }
			Rail(icon("sparkles"), tr("zenthra.settings.zenthra"), false, true) { open(ModulesScreen(this@SettingsScreen, Zenthra.UI)) }
		}
	}

	@Composable
	private fun Rows(tab: Tab) {
		ScrollContainer(rememberScrollState(), Modifier.fillMaxSize(), fadingEdges = true) {
			Column(Modifier.fillMaxWidth().padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
				if (tab.link != null) Column(Modifier.fillMaxWidth().card().padding(6.dp)) { MenuRow(icon("settings"), tr("zenthra.settings.${tab.link}")) { open(tab.screen!!()) } }
				for (group in tab.groups) {
					Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
						SectionHeader(tr("zenthra.settings.group.${group.name}"))
						Block(group.options)
					}
				}
			}
		}
	}

	/** While searching: every page at once. */
	@Composable
	private fun Found() {
		val wanted = query.trim()
		val found = remember(wanted) { tabs.map { tab -> tab to tab.groups.flatMap(Group::options).filter { row(it).name.contains(wanted, true) } }.filter { it.second.isNotEmpty() } }
		if (found.isEmpty()) return EmptyState(tr("zenthra.settings.nothing"), Modifier.fillMaxSize(), icon = "search")
		ScrollContainer(rememberScrollState(), Modifier.fillMaxSize(), fadingEdges = true) {
			Column(Modifier.fillMaxWidth().padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
		Column(Modifier.fillMaxWidth().card().padding(6.dp)) { for (option in options) key(option) { Option(row(option), changes) } }
	}

	/** {@code changes} draws the row again: one option may change others (the graphics preset). */
	@Composable
	private fun Option(option: GameOption, @Suppress("UNUSED_PARAMETER") changes: Int) {
		val again = { this.changes++; Unit }
		SettingRow(option.name, option.hint, if (option.changed) ({ option.reset(); again() }) else null) { with(option) { Control(again) } }
	}

	private fun row(option: OptionInstance<*>) = known.getOrPut(option) { GameOption(option) }

	private fun reset(tab: Tab) {
		tab.groups.flatMap(Group::options).forEach { row(it).run { if (changed) reset() } }
		changes++
	}

	override fun removed() {
		super.removed()
		game.save()
		// Same as the game's video page.
		if (game.mipmapLevels().get() != mipmaps || game.maxAnisotropyBit().get() != anisotropy || game.textureFiltering().get() != filtering) {
			mc.updateMaxMipLevel(game.mipmapLevels().get())
			mc.delayTextureReload()
		}
	}

	private companion object {
		/** Kept between two visits. */
		var page by mutableIntStateOf(0)
	}
}
