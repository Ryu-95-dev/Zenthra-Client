package client.zenthra.ui

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import client.zenthra.Performance
import client.zenthra.Zenthra
import client.zenthra.core.PerfLog
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import net.minecraft.client.CloudStatus
//? if >=1.21.11 {
import net.minecraft.client.GraphicsPreset
//?} else {
/*import net.minecraft.client.GraphicsStatus
*///?}
import net.minecraft.client.OptionInstance
import net.minecraft.server.level.ParticleStatus
import org.polyfrost.design.ui.components.ArmedConfirmButton
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme

/** Several graphics options at once: only the game's own, that each stay changeable afterwards. */
internal object PerformanceModes {
	class Wish<T : Any>(val option: OptionInstance<T>, val value: T) {
		val met: Boolean get() = option.get() == value

		/** What is there now, to be given back. */
		fun now() = Wish(option, option.get())

		fun grant() {
//? if >=1.21.11 {
			if (!met) option.set(value)
//?} else {
/*			if (met) return
			// The graphics do not redraw the world by themselves.
			val values = option.values()
			if (values is OptionInstance.CycleableValueSet<T>) values.valueSetter().set(option, value) else option.set(value)
*///?}
		}
	}

	val NAMES = listOf("low", "performance", "balanced")

	private var before: List<Wish<*>>? = null
	var revision by mutableIntStateOf(0)
		private set

	private fun wishes(name: String): List<Wish<*>> = mc.options.run {
		fun <T : Any> pick(option: OptionInstance<T>, low: T, performance: T, balanced: T) = Wish(option, when (name) { "low" -> low; "performance" -> performance; else -> balanced })
		listOf(
//? if >=1.21.11 {
			// First: the game's own presets would change the others.
			Wish(graphicsPreset(), GraphicsPreset.CUSTOM),
//?} else {
/*			// One option for the leaves, the rain and the see-through blocks.
			pick(graphicsMode(), GraphicsStatus.FAST, GraphicsStatus.FANCY, GraphicsStatus.FANCY),
*///?}
			pick(renderDistance(), 5, 8, 12),
			pick(simulationDistance(), 5, 5, 8),
			pick(entityDistanceScaling(), 0.5, 0.75, 1.0),
			pick(biomeBlendRadius(), 0, 1, 2),
			pick(particles(), ParticleStatus.MINIMAL, ParticleStatus.DECREASED, ParticleStatus.ALL),
			pick(cloudStatus(), CloudStatus.OFF, CloudStatus.OFF, CloudStatus.FAST),
//? if >=1.21.11
			pick(weatherRadius(), 3, 5, 5),
			pick(ambientOcclusion(), false, true, true),
			pick(entityShadows(), false, false, true),
//? if >=1.21.11 {
			pick(cutoutLeaves(), false, true, true),
			pick(improvedTransparency(), false, false, false),
			pick(chunkSectionFadeInTime(), 0.0, 0.0, chunkSectionFadeInTime().get()),
//?}
		)
	}

	/** This mode also draws with Vulkan, where the launcher can: at the next start. */
	fun vulkan(name: String) = name == "performance" && ModLibrary.vulkan != null

	/** Vulkan was asked for by the mode, and not by the player. */
	private var asked = false

	fun chosen(): String? = NAMES.firstOrNull { name -> wishes(name).all { it.met } && (!vulkan(name) || (ModLibrary.changes?.renderer() ?: ModLibrary.vulkan) == true) }

	fun apply(name: String) {
		if (before == null) before = wishes(name).map { it.now() }
		if (vulkan(name) && chosen() != name) {
			asked = ModLibrary.vulkan == false
			ModLibrary.renderer(true.takeIf { asked })
		} else if (!vulkan(name)) forget()
		set(wishes(name))
	}

	private fun forget() {
		if (asked && ModLibrary.changes?.renderer() == true) ModLibrary.renderer(null)
		asked = false
	}

	val canGoBack: Boolean get() = before?.any { !it.met } == true

	fun back() {
		forget()
		before?.let(::set)
		before = null
	}

	private fun set(wishes: List<Wish<*>>) {
		wishes.forEach { it.grant() }
		mc.options.save()
		// Sodium keeps the values it read when its pages were opened.
		Sodium.use(Unit) { it.begin() }
		revision++
	}

	/** Fewer effects in the menus: they cost most on a small computer. */
	var minimal: Boolean
		get() = Zenthra.UI.minimal.get()
		set(on) {
			Zenthra.UI.minimal.set(on)
			revision++
		}
}

/** The modes, at the top of the graphics settings. */
@Composable
internal fun Modes(changed: () -> Unit = {}) {
	PerformanceModes.revision
	ModLibrary.revision
	val chosen = PerformanceModes.chosen()
	Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
		SectionHeader(tr("zenthra.perf.modes"))
		Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			for (name in PerformanceModes.NAMES) {
				val label = tr("zenthra.perf.mode.$name")
				Column(Modifier.weight(1f).card(name == chosen).control(label, { PerformanceModes.apply(name); changed() }, shape = PolyTheme.shape(14.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
					Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
						Line(label, style = PolyTheme.current.typography.title)
						if (PerformanceModes.vulkan(name)) Badge("VULKAN", tone = BadgeTone.Accent)
					}
					Line(tr(if (PerformanceModes.vulkan(name)) "zenthra.perf.mode.vulkan.about" else "zenthra.perf.mode.$name.about"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				}
			}
		}
		Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
			SettingRow(tr("zenthra.module.interface.minimal"), tr("zenthra.perf.minimal.about"), null) {
				if (ModLibrary.changes?.renderer() != null) RelaunchButton()
				if (PerformanceModes.canGoBack) TextButton(tr("zenthra.perf.back"), { PerformanceModes.back(); changed() })
				SwitchControl(tr("zenthra.module.interface.minimal"), PerformanceModes.minimal) { PerformanceModes.minimal = it }
			}
		}
	}
}

/** The sessions measured, the latest first, and what held the chosen one back. */
@Composable
internal fun ColumnScope.PerformanceList(chosen: PerfLog.Session?, sessions: List<PerfLog.Session>, clear: () -> Unit, choose: (PerfLog.Session) -> Unit) {
	Column(Modifier.weight(1f).fillMaxWidth().panel().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
		var measuring by remember { mutableStateOf(Zenthra.UI.measure.get()) }
		Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			Column(Modifier.weight(1f)) {
				Line(tr("zenthra.perf.sessions"), style = PolyTheme.current.typography.title)
				Line(tr("zenthra.stats.private"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
			}
			if (sessions.isNotEmpty()) ArmedConfirmButton(tr("zenthra.perf.clear"), clear, armedText = tr("zenthra.hud.sure"), style = ControlStyle.Ghost)
			Line(tr("zenthra.module.interface.measure"), color = PolyTheme.current.mutedText)
			SwitchControl(tr("zenthra.module.interface.measure"), measuring) {
				measuring = it
				Zenthra.UI.measure.set(it)
			}
		}
		if (sessions.isEmpty()) {
			EmptyState(tr("zenthra.perf.none"), Modifier.fillMaxWidth().weight(1f), text = tr("zenthra.perf.none_hint"))
			return@Column
		}
		val most = sessions.maxOf { it.fps }.coerceAtLeast(1)
		Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
			// The oldest on the left, as for the days.
			for (session in sessions.take(40).reversed()) ProgressBar(session.fps.toFloat() / most, Modifier.height(110.dp), tint = if (session == chosen) PolyTheme.accent else PolyTheme.accent.copy(alpha = 0.45f),
				trackColor = PolyTheme.current.componentBackground.copy(alpha = 0.5f), thickness = 14.dp, orientation = Orientation.Vertical)
		}
		val dates = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.forLanguageTag(mc.languageManager.selected.replace('_', '-'))) }
		ScrollContainer(rememberScrollState(), Modifier.fillMaxWidth().weight(1f), fadingEdges = true) {
			Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
				for (session in sessions) Row(
					Modifier.fillMaxWidth().height(50.dp).card(session == chosen, radius = 10.dp).control(session.place, { choose(session) }, shape = PolyTheme.shape(10.dp)).padding(horizontal = 12.dp),
					verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
				) {
					Column(Modifier.weight(1f)) {
						Line(session.place, style = style(14, FontWeight.Medium))
						Line("${dates.format(Date(session.`when`))} · ${duration(session.millis)}", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
					}
					Line(tr("zenthra.hud.text.fps", session.fps), style = style(16, FontWeight.SemiBold))
				}
			}
		}
	}
}

@Composable
internal fun ColumnScope.PerformanceDetails(session: PerfLog.Session?) {
	if (session == null) {
		EmptyState(tr("zenthra.perf.nothing"), Modifier.fillMaxSize(), text = tr("zenthra.perf.nothing_hint"))
		return
	}
	Line(session.place, style = PolyTheme.current.typography.title)
	Column {
		val rows = listOf(
			"fps" to "${session.fps}", "low" to "${session.low}", "stutters" to "${session.stutters}", "memory" to tr("zenthra.perf.megabytes", session.memory),
			"distance" to tr("zenthra.perf.chunks", session.distance), "limit" to if (session.limit == 0) tr("zenthra.perf.no_limit") else "${session.limit}",
		)
		rows.forEachIndexed { index, (name, value) ->
			if (index > 0) Divider()
			Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
				Column(Modifier.weight(1f)) {
					Line(tr("zenthra.perf.$name"))
					if (name == "low" || name == "stutters") Line(tr("zenthra.perf.$name.about"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
				}
				Line(value, style = style(17, FontWeight.SemiBold))
			}
		}
	}
	val cause = session.cause.name.lowercase()
	Column(Modifier.fillMaxWidth().card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
		Line(tr("zenthra.perf.cause.$cause"), style = PolyTheme.current.typography.title)
		Text(tr("zenthra.perf.cause.$cause.about"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
	}
	TextButton(tr("zenthra.perf.settings"), { open(SettingsScreen(mc.gui.screen(), "graphics")) }, style = ControlStyle.Secondary)
}
