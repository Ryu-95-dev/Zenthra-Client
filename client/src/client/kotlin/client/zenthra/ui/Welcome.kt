package client.zenthra.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import client.zenthra.Zenthra
import client.zenthra.core.Module
import client.zenthra.core.Setting
import client.zenthra.hud.Hud
import client.zenthra.hud.Presets
import client.zenthra.lobby.Lobby
import com.mojang.text2speech.Narrator
import kotlinx.coroutines.delay
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.NarratorStatus
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvent
import org.polyfrost.compose.composables.align
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.ColorSwatchButton
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.selectableCard
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.design.ui.theme.PolyThemeData

/**
 * The first settings, on a card beside the player, the first time the main menu opens. Every choice is applied at once.
 * After PolyPlus' OnboardingFlow, LobbyOnboarding and StartupAccessibility, GPL-3.0, © Polyfrost.
 */
internal object Welcome {
	/** Everything happens in this many of the units of a screen of 1600 × 900. */
	private val Wide = 880.dp
	private val Tall = 660.dp
	private val Small = 620.dp
	private const val PROMPT = 2000L
	private const val FRAMES = 8
	private const val FRAME = 100L
	private const val GLASS = 0.55
	private val accents = listOf(0xFF8B5CF6, 0xFF6366F1, 0xFF3B82F6, 0xFF06B6D4, 0xFF22C55E, 0xFFF59E0B, 0xFFEF4444, 0xFFEC4899).map { it.toInt() }

	private class Step(val name: String, val content: @Composable ColumnScope.(MainMenu) -> Unit)

	@JvmStatic
	var shown by mutableStateOf(false)
		private set
	private var index by mutableIntStateOf(0)
	private var steps by mutableStateOf<List<Step>>(emptyList())
	/** The settings themselves do not announce their changes. */
	private var changes by mutableIntStateOf(0)
	private var prompted = false

	/** The same words as zenthra.welcome.start.spoken in French, recorded: not the computer's voice. */
	private fun recorded(): SimpleSoundInstance {
		val sound = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("zenthra", "welcome_fr"))
		return Look.instance(sound, 1f, Zenthra.UI.voice.get().toFloat())
	}

	private var voice: SimpleSoundInstance? = null

	@JvmStatic
	val speaking get() = voice?.let(mc.soundManager::isActive) == true
	private var preset by mutableStateOf<String?>(null)

	@JvmStatic
	fun start() {
		steps = buildList {
			add(Step("start") { Start(it) })
			add(Step("look") { Appearance() })
			add(Step("screens") { Screens() })
			add(Step("hud") { Arrangement() })
			add(Step("sprint") { Sprint() })
			OtherMods.present().chunked(2).forEach { pair -> add(Step("mods") { Mods(pair) }) }
			add(Step("visuals") { Effects() })
			add(Step("key") { MenuKey() })
		}
		index = 0
		preset = null
		prompted = false
		shown = true
	}

	/** By itself, never while developing: the tests click everywhere. */
	fun startIfNew() {
		if (!shown && Zenthra.UI.welcome.get() && !FabricLoader.getInstance().isDevelopmentEnvironment) start()
	}

	@JvmStatic
	fun end() {
		shown = false
		Zenthra.UI.welcome.set(false)
		mc.options.onboardingAccessibilityFinished()
		voice?.let(mc.soundManager::stop)
		Narrator.getNarrator().clear()
	}

	@JvmStatic
	val step: String get() = steps[index].name

	/** Escape. */
	fun back() {
		if (index > 0) index-- else end()
	}

	private fun next() {
		if (index < steps.lastIndex) index++ else end()
	}

	private fun change(what: () -> Unit) {
		what()
		Look.refresh()
		changes++
	}

	@Composable
	fun BoxScope.Layer(menu: MainMenu) = BoxWithConstraints(Modifier.fillMaxSize()) {
		// The brand must have reached its place.
		if (Startup.active) return@BoxWithConstraints
		val first = index == 0
		val width by animateDpAsState((if (first) Small else Wide).coerceAtMost(maxWidth - Layout.Margin * 2), tween(if (Zenthra.UI.shows(Zenthra.UI.animations)) 260 else 0))
		val stage = Lobby.Stage((Layout.Margin + Wide + Layout.Gap).coerceAtMost(maxWidth * 0.6f) / maxWidth, Layout.Top / maxHeight, 1 - Layout.Margin / maxWidth, 1 - Layout.Margin * 1.6f / maxHeight, 16f)
		SideEffect { Lobby.stage(stage) }
		DisposableEffect(Unit) { onDispose { Lobby.stage(null) } }
		val come = reveal(320)
		val height = if (first) Modifier else Modifier.height(Tall.coerceAtMost(maxHeight - Layout.Top - Layout.Margin))
		Column(Modifier.align(Alignment.CenterStart).padding(start = Layout.Margin, top = Layout.Top, bottom = Layout.Margin).graphicsLayer {
			alpha = come
			translationX = (come - 1) * 80.dp.toPx()
		}.width(width).then(height).panel().padding(26.dp)) {
			Crossfade(index, if (first) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().weight(1f), tween(if (Zenthra.UI.shows(Zenthra.UI.animations)) 180 else 0)) { at ->
				val step = steps[at.coerceAtMost(steps.lastIndex)]
				Column(Modifier.fillMaxWidth()) {
					if (at > 0) Head(tr("zenthra.welcome.${step.name}.kicker"), tr("zenthra.welcome.${step.name}"))
					step.content(this, menu)
				}
			}
			Spacer(Modifier.height(22.dp))
			Navigation()
		}
	}

	@Composable
	private fun Head(kicker: String, title: String) = Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
		Line(kicker, color = PolyTheme.current.textColorSecondary, style = style(16))
		Line(title, style = style(32))
	}

	@Composable
	private fun Navigation() = Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
		Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
			if (index > 0) TextButton(tr("gui.back"), "left-arrow", ::back)
			TextButton(tr(if (index > 0) "zenthra.welcome.skip_all" else "zenthra.tour.skip"), ::end, style = if (index > 0) ControlStyle.Ghost else ControlStyle.Secondary)
		}
		Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { steps.indices.forEach { Dot(if (it == index) PolyTheme.accent else PolyTheme.current.textColor.copy(alpha = 0.22f)) } }
		Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
			TextButton(tr(if (index == 0) "gui.continue" else if (index == steps.lastIndex) "zenthra.welcome.finish" else "zenthra.tour.next"), ::next, style = ControlStyle.Primary)
		}
	}

	/** The middle of a page: centred, or scrolled when the window is too low. */
	@Composable
	private fun ColumnScope.Middle(content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
		ScrollContainer(rememberScrollState(), Modifier.fillMaxWidth()) {
			Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
		}
	}

	@Composable
	private fun Explain(text: String) = Text(text, Modifier.width(720.dp), PolyTheme.current.textColorSecondary, style(14), textAlign = TextAlign.Center)

	@Composable
	private fun Pick(label: String, icon: String?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) = Chip(label, selected, onClick, modifier.height(36.dp), icon = icon, role = A11yRole.Option)

	// ---- The pages

	@Composable
	private fun Start(menu: MainMenu) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
		changes
		Line(tr("zenthra.welcome.start"), color = PolyTheme.current.textColorSecondary, style = style(16))
		Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			Mark(38.dp)
			Text("ZENTHRA", style = style(30, FontWeight.Bold).copy(letterSpacing = 3.2.sp), maxLines = 1, softWrap = false)
		}
		Explain(tr("zenthra.welcome.start.text"))
		Spacer(Modifier.height(2.dp))
		val speaks = mc.narrator.isActive
		LaunchedEffect(Unit) {
			// As the game does the very first time, for those who cannot see this card.
			if (prompted) return@LaunchedEffect
			prompted = true
			delay(PROMPT)
			if (mc.languageManager.selected.startsWith("fr_")) mc.soundManager.play(recorded().also { voice = it })
//? if >1.21.1 {
			else if (speaks && mc.options.onboardAccessibility) Narrator.getNarrator().say(tr("zenthra.welcome.start.spoken"), true, 1f)
//?} else {
/*			else if (speaks && mc.options.onboardAccessibility) Narrator.getNarrator().say(tr("zenthra.welcome.start.spoken"), true)
*///?}
		}
		val status = mc.options.narrator().get()
		val narrator = tr("options.narrator") + " : " + if (speaks) status.getName().string else tr("options.narrator.notavailable")
		val calm = !Zenthra.UI.shows(Zenthra.UI.animations)
		val pages = listOf(Triple("sound", "volume-2", "options.sounds"), Triple("accessibility", "eye", "options.accessibility"), Triple("language", "languages", "options.language"))
		Chip(narrator, false, { change { mc.options.narrator().set(NarratorStatus.byId(status.id + 1)) } }, Modifier.fillMaxWidth().height(36.dp), icon = icon("message-square"), enabled = speaks)
		for (pair in (pages + null).chunked(2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			for (page in pair) {
				if (page == null) Chip(tr("zenthra.welcome.calm"), calm, { change { Zenthra.UI.animations.set(calm) } }, Modifier.weight(1f).height(36.dp), icon = icon("sparkles"))
				else Chip(tr(page.third).trimEnd('.', '…'), false, { open(SettingsScreen(menu, page.first)) }, Modifier.weight(1f).height(36.dp), icon = icon(page.second))
			}
		}
	}

	@Composable
	private fun ColumnScope.Appearance() = Middle {
		changes
		val ui = Zenthra.UI
		val light = ui.theme.get().contains("light")
		val style = if (ui.theme.get().startsWith("minecraft")) 2 else if (ui.opacity.get() < 0.75) 1 else 0
		fun wear(style: Int, light: Boolean) = change {
			ui.theme.set(if (style == 2) (if (light) "minecraft_light" else "minecraft") else if (light) "light" else "dark")
			if (style == 1) ui.opacity.set(GLASS) else if (ui.opacity.get() < 0.75) ui.opacity.reset()
		}
		Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			SectionHeader(tr("zenthra.welcome.look.colors"), eyebrow = false)
			Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
				Pick(tr("zenthra.welcome.look.dark"), "assets/zenthra/icons/moon.svg", !light, Modifier.weight(1f)) { wear(style, false) }
				Pick(tr("zenthra.welcome.look.light"), "assets/zenthra/icons/sun.svg", light, Modifier.weight(1f)) { wear(style, true) }
			}
		}
		Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			SectionHeader(tr("zenthra.welcome.look.style"), eyebrow = false)
			Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
				listOf("zenthra", "glass", "minecraft").forEachIndexed { at, name ->
					val theme = remember(at, light) { Look.sample(if (at == 2) (if (light) "minecraft_light" else "minecraft") else if (light) "light" else "dark", if (at == 1) GLASS.toFloat() else 0.9f) }
					val label = tr("zenthra.welcome.look.$name")
					Column(Modifier.weight(1f).selectableCard(style == at, { wear(at, light) }, label, PolyTheme.shape(12.dp)).card(style == at, radius = 12.dp).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
						Sample(theme)
						Line(label, Modifier.padding(top = 4.dp), style = style(14, FontWeight.Medium))
						Text(tr("zenthra.welcome.look.$name.text"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 2)
					}
				}
			}
		}
		Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			SectionHeader(tr("zenthra.module.interface.buttons"), eyebrow = false)
			Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
				for (shape in listOf("zenthra", "round")) Pick(tr("zenthra.module.interface.buttons.$shape"), null, ui.buttons.get() == shape, Modifier.weight(1f)) { change { ui.buttons.set(shape) } }
			}
		}
		Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			SectionHeader(tr("zenthra.module.interface.accent"), eyebrow = false)
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
				val now = ui.accent.get()
				for (color in accents) Box(Modifier.size(34.dp).border(2.dp, if (color == now) PolyTheme.current.textColor else Color.Transparent, PolyTheme.current.circleShape).padding(5.dp)
					.clip(PolyTheme.current.circleShape).background(Color(color)).control(tr("zenthra.module.interface.accent"), { change { ui.accent.set(color) } }, selected = color == now))
				ColorSwatchButton(Color(now), { change { ui.accent.set(it.toArgb()) } })
			}
		}
	}

	/** A small menu in these colours, over a landscape. After PolyPlus' UiPreview. */
	@Composable
	private fun Sample(theme: PolyThemeData) = Box(Modifier.fillMaxWidth().height(96.dp).clip(PolyTheme.shape(6.dp)).background(Brush.verticalGradient(0f to Color(0xFF4F86D1), 0.58f to Color(0xFFA3CBEF), 0.59f to Color(0xFF5E9E3A), 1f to Color(0xFF3B6A25)))) {
		val window = theme.shapes.medium
		val small = theme.shapes.small
		Row(Modifier.fillMaxSize().padding(10.dp).clip(window).background(theme.pageBackground).border(1.dp, theme.borderColor, window)) {
			Column(Modifier.width(38.dp).fillMaxHeight().background(theme.sidebarBackground).padding(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
				Box(Modifier.size(24.dp, 5.dp).clip(small).background(PolyTheme.accent))
				repeat(3) { Box(Modifier.size(if (it == 1) 24.dp else 18.dp, 3.dp).clip(small).background(theme.textColorSecondary)) }
			}
			Column(Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
				Box(Modifier.size(34.dp, 4.dp).clip(small).background(theme.textColor))
				repeat(2) { row ->
					Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
						repeat(3) { column ->
							Box(Modifier.weight(1f).fillMaxHeight().clip(small).background(theme.modCardBackground).border(0.5.dp, theme.borderColor, small), contentAlignment = Alignment.BottomStart) {
								Box(Modifier.padding(4.dp).size(14.dp, 3.dp).clip(small).background(if (row + column == 0) PolyTheme.accent else theme.textColorSecondary))
							}
						}
					}
				}
			}
		}
	}

	private val screens: List<Pair<String, Setting.Toggle>> get() = Zenthra.UI.run { listOf("settings" to settings, "worlds" to worlds, "connecting" to connecting, "pause" to pauseMenu, "loading" to startup) }

	@Composable
	private fun ColumnScope.Screens() = Middle {
		changes
		val all = screens
		Explain(tr("zenthra.welcome.screens.text"))
		Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
			TextButton(tr("zenthra.welcome.screens.all"), { change { all.forEach { it.second.set(true) } } }, size = ControlSize.Compact, enabled = all.any { !it.second.get() })
			TextButton(tr("zenthra.welcome.screens.none"), { change { all.forEach { it.second.set(false) } } }, size = ControlSize.Compact, enabled = all.any { it.second.get() })
		}
		Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
			for ((name, setting) in all) {
				val ours = setting.get()
				Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).card(radius = 12.dp).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					Column(Modifier.weight(1f)) {
						Line(tr("zenthra.welcome.screens.$name"), style = style(14, FontWeight.Medium))
						Line(tr("zenthra.welcome.screens.$name.text"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
					}
					Chip("Zenthra", ours, { change { setting.set(true) } }, Modifier.width(100.dp).height(30.dp), size = ControlSize.Compact, role = A11yRole.Option)
					Chip("Minecraft", !ours, { change { setting.set(false) } }, Modifier.width(100.dp).height(30.dp), size = ControlSize.Compact, role = A11yRole.Option)
				}
			}
		}
	}

	/** Nothing is replaced before one is chosen. */
	@Composable
	private fun ColumnScope.Arrangement() = Middle {
		Explain(tr("zenthra.welcome.hud.text"))
		val names = remember { Hud.elements.associate { it.id() to tr("zenthra.module.${it.id()}") } }
		for (pair in Presets.READY.entries.filter { it.key != "competitive" }.chunked(2)) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			for ((name, elements) in pair) {
				val label = tr("zenthra.hud.preset.$name")
				Column(Modifier.weight(1f).fillMaxHeight().selectableCard(preset == name, {
					preset = name
					Presets.apply(name)
					Hud.changed()
				}, label, PolyTheme.shape(12.dp)).card(preset == name, radius = 12.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
					Line(label, style = style(15, FontWeight.Medium))
					Text(elements.joinToString(" · ") { names[it] ?: it }, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 4)
				}
			}
		}
	}

	@Composable
	private fun ColumnScope.Sprint() = Middle {
		changes
		val sprint = remember { Zenthra.modules().all().first { it.id() == "toggle_sprint" } }
		Explain(tr("zenthra.welcome.sprint.text"))
		Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
			Pick(tr("options.on"), icon("footprints"), sprint.enabled(), Modifier.width(198.dp)) { change { sprint.setEnabled(true) } }
			Pick(tr("options.off"), icon("x"), !sprint.enabled(), Modifier.width(198.dp)) { change { sprint.setEnabled(false) } }
		}
	}

	/** The settings of the mods delivered with Zenthra, kept by the mods themselves. */
	@Composable
	private fun ColumnScope.Mods(mods: List<OtherMods.Choice>) = Middle {
		changes
		Explain(tr("zenthra.welcome.mods.text"))
		Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
			for (mod in mods) Column(Modifier.width(376.dp).fillMaxHeight().card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
				val now = mod.now
				Line(tr("zenthra.welcome.${mod.name}"), style = style(16, FontWeight.Medium))
				Frame(Modifier.fillMaxWidth().aspectRatio(2f)) {
					Moving(mod.pictures(now))
					FpsBadge(if (mod.values.size == 2) now * 2 else now, mod.values.size == 2 && now == 1)
				}
				Text(tr("zenthra.welcome.${mod.name}.text"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				Spacer(Modifier.weight(1f))
				if (mod.values.size == 2) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
					for (value in 1 downTo 0) Pick(tr(mod.values[value]), null, now == value, Modifier.weight(1f)) { change { mod.choose(value) } }
				} else SettingRow(tr("zenthra.welcome.mode"), null, null) { ChoiceControl(tr("zenthra.welcome.mode"), mod.values.map { tr(it) }, now) { change { mod.choose(it) } } }
			}
		}
	}

	/** One switch each: how strong it is, or its colour, is chosen later on its own page. The grass is a mod that not every pack has. */
	@Composable
	private fun ColumnScope.Effects() = Middle {
		changes
		Explain(tr("zenthra.welcome.visuals.text"))
		val grass = remember { OtherMods.of("lambdabettergrass") }
		val modules = remember { listOf("full_bright", "overlays", "block_outline", "mount_opacity", "motion_blur").map { id -> Zenthra.modules().all().first { it.id() == id } } }
		for (line in (modules + listOfNotNull(grass)).chunked(3)) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			for (effect in line) {
				val module = effect as? Module
				val on = module?.enabled() ?: (grass!!.now > 0)
				val name = if (module != null) "zenthra.module.${module.id()}" else "zenthra.welcome.grass"
				val label = tr(name)
				Column(Modifier.weight(1f).fillMaxHeight().selectableCard(on, { change { if (module != null) module.setEnabled(!on) else grass!!.choose(if (on) 0 else grass.full) } }, label, PolyTheme.shape(12.dp)).card(on, radius = 12.dp).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
					Frame(Modifier.fillMaxWidth().aspectRatio(2f)) {
						Moving(listOf("${module?.id() ?: "grass"}-${if (on) "on" else "off"}.jpg"))
						if (module?.id() == "motion_blur") FpsBadge(if (on) 1 else 0, false)
					}
					Line(label, style = style(14, FontWeight.Medium))
					Text(tr(if (module != null) "$name.about" else "$name.text"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				}
			}
			repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
		}
	}

	@Composable
	private fun ColumnScope.MenuKey() = Middle {
		changes
		val hud = Zenthra.UI.hudFirst.get()
		Explain(tr("zenthra.welcome.key.text", Zenthra.MENU_KEY.translatedKeyMessage.string))
		Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
			for (editor in listOf(false, true)) {
				val label = tr(if (editor) "zenthra.welcome.key.hud" else "zenthra.welcome.key.modules")
				Column(Modifier.width(376.dp).selectableCard(hud == editor, { change { Zenthra.UI.hudFirst.set(editor) } }, label).card(hud == editor).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
					Frame(Modifier.fillMaxWidth().aspectRatio(16f / 9)) { Moving(listOf(if (editor) "key-hud.jpg" else "key-modules.jpg")) }
					Line(label, style = style(15, FontWeight.Medium))
				}
			}
		}
	}

	@Composable
	private fun Frame(modifier: Modifier, content: @Composable BoxScope.() -> Unit) = Box(modifier.clip(PolyTheme.shape(8.dp)).background(PolyTheme.current.componentBackground).border(1.dp, PolyTheme.current.borderColor, PolyTheme.shape(8.dp)), content = content)

	/** How heavy a choice is, told with example numbers, not with a measure: those of PolyPlus. */
	@Composable
	private fun BoxScope.FpsBadge(weight: Int, heavy: Boolean) {
		val theme = PolyTheme.current
		val color = when {
			heavy || weight == 3 -> theme.error
			weight == 0 -> theme.success
			weight == 1 -> lerp(theme.success, theme.warning, 0.5f)
			else -> theme.warning
		}
		Text("${400 - weight * 100} FPS", Modifier.align(Alignment.TopEnd).padding(8.dp).clip(PolyTheme.shape(4.dp)).background(theme.onMediaShadow).padding(horizontal = 6.dp, vertical = 2.dp),
			color, theme.typography.small.copy(fontWeight = FontWeight.Medium))
	}

	/** One picture, or several that follow one another. */
	@Composable
	private fun Moving(names: List<String>) {
		val shots = names.map { name -> picture(remember(name) { Welcome::class.java.getResourceAsStream("/assets/zenthra/welcome/$name")?.use { it.readBytes() } }) }
		var at by remember(names) { mutableIntStateOf(0) }
		if (names.size > 1 && Zenthra.UI.shows(Zenthra.UI.animations)) LaunchedEffect(names) {
			while (true) {
				delay(FRAME)
				at = (at + 1) % names.size
			}
		}
		shots[at]?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
	}

	internal val waves = List(FRAMES) { "capes-$it.png" }
}

/** Mods delivered by the launcher, whose own settings are read and written. After PolyPlus' OnboardingFeatures, GPL-3.0, © Polyfrost. */
internal object OtherMods {
	class Choice(val name: String, val values: List<String>, private val read: () -> Int, private val write: (Int) -> Unit, val full: Int = 1, val pictures: (Int) -> List<String>) {
		/** Read each time: the mod has a page of its own to change it. */
		val now get() = runCatching(read).getOrDefault(0)

		/** Throws when it cannot be read. */
		fun check() = read()

		fun choose(value: Int) {
			runCatching { write(value) }.onFailure { Zenthra.LOG.warn("Réglage impossible : {}", name, it) }
		}
	}

	private val onOff = listOf("options.off", "options.on")

	/** Those which are there and can be read. */
	fun present(): List<Choice> = listOf("waveycapes", "skinlayers3d", "lambdynlights").mapNotNull(::of)

	private val known = mapOf("waveycapes" to ::capes, "skinlayers3d" to ::layers, "lambdynlights" to ::lights, "continuity" to ::textures, "lambdabettergrass" to ::grass)
	private val made = HashMap<String, Choice?>()

	/** The one choice that stands for the whole mod: its first value is off. Null: there is none, or its settings cannot be read. */
	fun of(id: String): Choice? = made.getOrPut(id) {
		if (!FabricLoader.getInstance().isModLoaded(id)) null
		else runCatching { known[id]?.invoke()?.also { it.check() } }.onFailure { Zenthra.LOG.warn("Réglages illisibles : {}", id, it) }.getOrNull()
	}

	private fun textures(): Choice {
		val config = Class.forName("me.pepperbell.continuity.client.config.ContinuityConfig").run { getField("INSTANCE").get(null) }
		// Of the interface that all its options share
		val option = Class.forName("me.pepperbell.continuity.client.config.Option")
		val get = option.getMethod("get")
		val set = option.getMethod("set", Any::class.java)
		// Not the same ones in each version
		val options = (config.javaClass.getMethod("getOptionMapView").invoke(config) as Map<*, *>).values.filter { get.invoke(it) is Boolean }
		// One bit for each option, so that those the player had left off stay off.
		return Choice("textures", emptyList(), { options.foldIndexed(0) { at, all, it -> if (get.invoke(it) == true) all or (1 shl at) else all } }, { wanted ->
			options.forEachIndexed { at, it -> set.invoke(it, wanted and (1 shl at) != 0) }
			config.javaClass.getMethod("save").invoke(config)
			redraw()
		}, (1 shl options.size) - 1) { emptyList() }
	}

	/** What is already drawn of the world does not follow by itself. */
	private fun redraw() {
//? if >=26.2 {
		if (mc.level != null) mc.levelExtractor.allChanged()
//?} else {
/*		if (mc.level != null) mc.levelRenderer.allChanged()
*///?}
	}

	private fun grass(): Choice {
		val mod = Class.forName("dev.lambdaurora.lambdabettergrass.LambdaBetterGrass")
		val config = mod.getField("config").get(mod.getMethod("get").invoke(null))
		val modes = Class.forName("dev.lambdaurora.lambdabettergrass.LBGMode")
		val all = listOf("OFF", "FASTEST", "FAST", "FANCY").map { name -> modes.enumConstants.first { (it as Enum<*>).name == name } }
		val get = config.javaClass.getMethod("getMode")
		val set = config.javaClass.getMethod("setMode", modes)
		return Choice("grass", emptyList(), { all.indexOf(get.invoke(config)).coerceAtLeast(0) }, {
			set.invoke(config, all[it])
			config.javaClass.getMethod("setBetterLayer", Boolean::class.javaPrimitiveType).invoke(config, it > 0)
			config.javaClass.getMethod("save").invoke(config)
			redraw()
		}, 3) { emptyList() }
	}

	private fun capes(): Choice {
		val mod = Class.forName("dev.tr7zw.waveycapes.versionless.ModBase")
		val config = mod.getField("config").get(null)
		val moves = config.javaClass.getField("capeMovement")
		val kinds = moves.type.enumConstants.map { it as Enum<*> }
		return Choice("capes", onOff, { if ((moves.get(config) as Enum<*>).name == "VANILLA") 0 else 1 }, { on ->
			moves.set(config, kinds.first { it.name == if (on == 1) "BASIC_SIMULATION_3D" else "VANILLA" })
			mod.getMethod("writeConfig").invoke(mod.getField("INSTANCE").get(null))
		}) { if (it == 1) Welcome.waves else listOf("capes-off.png") }
	}

	private fun layers(): Choice {
		val mod = Class.forName("dev.tr7zw.skinlayers.SkinLayersModBase")
		val config = mod.getField("config").get(null)
		val parts = listOf("Hat", "Jacket", "LeftSleeve", "RightSleeve", "LeftPants", "RightPants").map { config.javaClass.getField("enable$it") }
		return Choice("layers", onOff, { if (parts.any { it.getBoolean(config) }) 1 else 0 }, { on ->
			parts.forEach { it.setBoolean(config, on == 1) }
			mod.getMethod("writeConfig").invoke(mod.getField("instance").get(null))
		}) { listOf(if (it == 1) "layers-on.png" else "layers-off.png") }
	}

	private fun lights(): Choice {
		val mod = Class.forName("dev.lambdaurora.lambdynlights.LambDynLights")
		val config = mod.getField("config").get(mod.getMethod("get").invoke(null))
		val mode = Class.forName("dev.lambdaurora.lambdynlights.DynamicLightsMode")
		val all = listOf("OFF", "FASTEST", "FAST", "FANCY").map { name -> mode.enumConstants.first { (it as Enum<*>).name == name } }
		val get = config.javaClass.getMethod("getDynamicLightsMode")
		val set = config.javaClass.getMethod("setDynamicLightsMode", mode)
		return Choice("lights", listOf("options.off", "zenthra.welcome.lights.fastest", "zenthra.welcome.lights.fast", "zenthra.welcome.lights.fancy"), { all.indexOf(get.invoke(config)).coerceAtLeast(0) }, {
			set.invoke(config, all[it])
			config.javaClass.getMethod("save").invoke(config)
		}) { listOf(if (it == 0) "lights-off.png" else "lights-on.png") }
	}
}
