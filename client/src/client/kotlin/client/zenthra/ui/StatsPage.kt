package client.zenthra.ui

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import client.zenthra.Performance
import client.zenthra.PlayTime
import client.zenthra.Zenthra
import client.zenthra.core.PlayLog
import client.zenthra.core.WorldStats
import java.io.File
import java.time.LocalDate
import java.time.format.TextStyle as DayName
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.theme.PolyTheme

/* The time played and the totals of every world, read on this computer only. After PolyPlus' StatsPage and LocalStats, GPL-3.0, © Polyfrost. */

private class Ranked(val id: String, val name: String, val millis: Long)

private class Day(val label: String, val millis: Long, val today: Boolean)

private class Report(val worlds: List<Ranked>, val servers: List<Ranked>, val days: List<Day>, val sessions: Int, val counted: Long, val stats: WorldStats) {
	val inWorlds = worlds.sumOf { it.millis }
	val onServers = servers.sumOf { it.millis }
	val week = days.sumOf { it.millis }
}

private const val TICK = 50L

/** The game moved the statistics of a world between two versions. */
private val PLACES = listOf("players/stats", "stats")

private fun report(log: PlayLog.Log, player: String, language: Locale): Report {
	val stats = WorldStats()
	val worlds = mutableListOf<Ranked>()
	val seen = mutableSetOf<String>()
	for (world in mc.levelSource.baseDir.toFile().listFiles().orEmpty()) {
		val file = PLACES.map { File(world, "$it/$player.json") }.filter(File::isFile).maxByOrNull(File::lastModified) ?: continue
		val ticks = runCatching { stats.add(file.readText()) }.onFailure { Zenthra.LOG.warn("Statistiques illisibles : {}", it.javaClass.simpleName) }.getOrDefault(0)
		if (ticks > 0) {
			seen += world.name
			worlds += Ranked(world.name, log.spots()[PlayLog.WORLD + world.name]?.name() ?: world.name, ticks * TICK)
		}
	}
	val (servers, others) = log.spots().entries.partition { it.key.startsWith(PlayLog.SERVER) }
	// Worlds deleted since.
	for ((key, spot) in others) key.removePrefix(PlayLog.WORLD).let { if (it !in seen) worlds += Ranked(it, spot.name(), spot.millis()) }
	val today = LocalDate.now()
	return Report(
		worlds.sortedByDescending { it.millis },
		servers.map { Ranked(it.key.removePrefix(PlayLog.SERVER), it.value.name(), it.value.millis()) }.sortedByDescending { it.millis },
		(6L downTo 0).map { back -> today.minusDays(back).let { Day(it.dayOfWeek.getDisplayName(DayName.SHORT, language), log.days()[it.toEpochDay()] ?: 0, back == 0L) } },
		log.spots().values.sumOf { it.sessions() }, log.spots().values.sumOf { it.millis() }, stats,
	)
}

@Composable
internal fun BoxScope.StatsPage(library: Library, back: () -> Unit) {
	val report by produceState<Report?>(null, library.log) {
		val language = Locale.forLanguageTag(mc.languageManager.selected.replace('_', '-'))
		value = withContext(Dispatchers.IO) { report(library.log, PlayTime.player(), language) }
	}
	val all = report
	var measures by remember { mutableStateOf(false) }
	var sessions by remember { mutableStateOf(Performance.LOG.sessions()) }
	var session by remember { mutableStateOf(sessions.firstOrNull()) }
	PageFrame(page = {
		if (all == null) EmptyState(tr("zenthra.stats.loading"), Modifier.weight(1f).fillMaxWidth().panel())
		else {
			Summary(all, back, measures) { measures = it }
			if (measures) PerformanceList(session, sessions, {
				Performance.LOG.clear()
				sessions = emptyList()
				session = null
			}) { session = it }
			else Places(library, all, Modifier.weight(1f).fillMaxWidth())
		}
	}) { if (measures) PerformanceDetails(session) else if (all != null) Totals(all.stats) }
}

@Composable
private fun big(size: Int) = style(size, FontWeight.SemiBold)

@Composable
private fun Small(text: String, modifier: Modifier = Modifier) = Line(text, modifier, PolyTheme.current.mutedText, PolyTheme.current.typography.small)

@Composable
private fun Summary(all: Report, back: () -> Unit, measures: Boolean, show: (Boolean) -> Unit) {
	Column(Modifier.fillMaxWidth().panel().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
		Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			IconButton("left-arrow", tr("gui.back"), back, tooltipPlacement = TooltipPlacement.BelowStart)
			Line(tr("zenthra.menu.stats"), Modifier.weight(1f), style = style(24, FontWeight.Medium))
			Chip(tr("zenthra.stats.time"), !measures, { show(false) })
			Chip(tr("zenthra.stats.performance"), measures, { show(true) })
		}
		Row(Modifier.fillMaxWidth().height(146.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
			Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
				SectionHeader(tr("zenthra.stats.total"), contentPadding = PaddingValues(0.dp))
				Line(duration(all.inWorlds + all.onServers), style = big(64))
				Small(listOfNotNull(tr("zenthra.stats.in_worlds", duration(all.inWorlds)).takeIf { all.inWorlds > 0 }, tr("zenthra.stats.on_servers", duration(all.onServers)).takeIf { all.onServers > 0 }).joinToString(" · "))
			}
			Divider(vertical = true)
			Column(Modifier.width(190.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
				SectionHeader(tr("zenthra.stats.week"), contentPadding = PaddingValues(0.dp))
				Line(duration(all.week), style = big(36))
				Small(tr(if (all.week > 0) "zenthra.stats.seven_days" else "zenthra.stats.from_now"))
			}
			Week(all.days, Modifier.width(310.dp))
		}
		Divider()
		Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) {
			Figure(count(all.sessions.toLong()), tr(if (all.sessions == 1) "zenthra.stats.sessions.one" else "zenthra.stats.sessions"))
			Figure(count(all.worlds.size.toLong()), tr(if (all.worlds.size == 1) "zenthra.stats.worlds.one" else "zenthra.stats.worlds"))
			Figure(count(all.servers.size.toLong()), tr(if (all.servers.size == 1) "zenthra.stats.servers.one" else "zenthra.stats.servers"))
			if (all.sessions > 0) Figure(duration(all.counted / all.sessions), tr("zenthra.stats.average"))
		}
	}
}

@Composable
private fun Figure(value: String, label: String) = Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
	Line(value, style = big(20))
	Small(label)
}

@Composable
private fun Week(days: List<Day>, modifier: Modifier) {
	val most = days.maxOf { it.millis }.coerceAtLeast(1)
	Row(modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
		for (day in days) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
			TooltipBox(duration(day.millis), placement = TooltipPlacement.AboveCenter) {
				ProgressBar(if (day.millis > 0) (day.millis.toFloat() / most).coerceAtLeast(0.03f) else 0f, Modifier.height(118.dp), tint = if (day.today) PolyTheme.accent else PolyTheme.accent.copy(alpha = 0.55f),
					trackColor = PolyTheme.current.componentBackground.copy(alpha = 0.5f), thickness = 30.dp, orientation = Orientation.Vertical)
			}
			Line(day.label, color = if (day.today) PolyTheme.current.textColor else PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
		}
	}
}

@Composable
private fun Places(library: Library, all: Report, modifier: Modifier) {
	Row(modifier.panel().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
		Ranking(tr("zenthra.stats.top_worlds"), tr("zenthra.menu.no_world"), "", all.worlds, Modifier.weight(1f)) { place -> Picture(library.worlds?.firstOrNull { it.id == place.id }?.icon, "box", 34.dp) }
		Divider(vertical = true)
		Ranking(tr("zenthra.stats.top_servers"), tr("zenthra.menu.no_server"), tr("zenthra.stats.servers_hint"), all.servers, Modifier.weight(1f)) { place -> Picture(library.servers.firstOrNull { it.ip.trim().equals(place.id, true) }?.iconBytes, "globe", 34.dp) }
	}
}

@Composable
private fun Ranking(title: String, none: String, hint: String, places: List<Ranked>, modifier: Modifier, picture: @Composable (Ranked) -> Unit) {
	Column(modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
		Line(title, style = PolyTheme.current.typography.title)
		if (places.isEmpty()) EmptyState(none, Modifier.fillMaxWidth().weight(1f), text = hint.ifEmpty { null })
		else ScrollContainer(rememberScrollState(), Modifier.fillMaxWidth().weight(1f), fadingEdges = true) {
			Column {
				places.take(20).forEachIndexed { index, place ->
					Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
						Small("${index + 1}", Modifier.widthIn(min = 16.dp))
						picture(place)
						Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
							Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
								Line(place.name, Modifier.weight(1f), style = style(14, FontWeight.Medium))
								Small(duration(place.millis))
							}
							ProgressBar((place.millis.toFloat() / places.first().millis.coerceAtLeast(1)).coerceIn(0.02f, 1f))
						}
					}
				}
			}
		}
	}
}

/** The narrow space of the French thousands is not in the font. */
private fun count(value: Long) = "%,d".format(value).replace('\u202f', '\u00a0')

/** Name of a block or an animal, in the player's language. */
private fun named(kind: String, id: String?) = id?.let { tr("zenthra.stats.mostly", tr("$kind.${it.replace(':', '.')}")) }

@Composable
private fun ColumnScope.Totals(stats: WorldStats) {
	val rows = listOf(
		Triple("mined", count(stats.total("mined")), named("block", stats.mostMined())), Triple("mobs", count(stats.total("mobs")), named("entity", stats.mostKilled())),
		Triple("deaths", count(stats.total("deaths")), null), Triple("walked", stats.total("walked").let { if (it >= 100_000) "%,.1f km".format(it / 100_000.0) else "${it / 100} m" }, null),
		Triple("crafted", count(stats.total("crafted")), null), Triple("jumps", count(stats.total("jumps")), null), Triple("fish", count(stats.total("fish")), null),
		Triple("trades", count(stats.total("trades")), null), Triple("bred", count(stats.total("bred")), null), Triple("players", count(stats.total("players")), null),
	).filter { stats.total(it.first) > 0 }
	if (rows.isEmpty()) {
		EmptyState(tr("zenthra.stats.none"), Modifier.fillMaxSize(), text = tr("zenthra.stats.none_hint"))
		return
	}
	Line(tr("zenthra.stats.totals"), style = PolyTheme.current.typography.title)
	ScrollContainer(rememberScrollState(), Modifier.fillMaxWidth().weight(1f), fadingEdges = true) {
		Column {
			rows.forEachIndexed { index, (name, value, detail) ->
				if (index > 0) Divider()
				Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
					Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
						Line(tr("zenthra.stats.$name"))
						if (detail != null) Small(detail)
					}
					Line(value, style = big(17))
				}
			}
		}
	}
}
