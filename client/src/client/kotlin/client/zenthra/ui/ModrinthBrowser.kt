package client.zenthra.ui

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.core.Modrinth
import client.zenthra.core.Modrinth.Found
import java.io.IOException
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.LoadState
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.theme.PolyTheme

private const val MANY = 20

/** Of the last projects seen; empty when there is none. */
private val pictures: MutableMap<String, ByteArray> = Collections.synchronizedMap(object : LinkedHashMap<String, ByteArray>(64, 0.75f, true) {
	override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>) = size > 150
})

/** What Modrinth offers for this version of the game. [has]: already installed; [progress]: being downloaded, from 0 to 1. */
@Composable
internal fun ModrinthBrowser(kind: String, loader: String?, modifier: Modifier, has: (Found) -> Boolean, progress: (Found) -> Float?, get: (Found) -> Unit) {
	var words by remember { mutableStateOf("") }
	var found by remember { mutableStateOf<List<Found>?>(null) }
	var total by remember { mutableIntStateOf(0) }
	var broken by remember { mutableStateOf(false) }
	var again by remember { mutableIntStateOf(0) }
	/** How many are wanted. */
	var wanted by remember { mutableIntStateOf(MANY) }

	suspend fun ask(from: Int): List<Found>? = try {
		val page = withContext(Dispatchers.IO) { ModLibrary.modrinth.search(kind, words.trim(), ModLibrary.game, loader, from, MANY) }
		total = page.total
		broken = false
		page.hits
	} catch (e: IOException) {
		Zenthra.LOG.warn("Modrinth", e)
		broken = true
		null
	}
	LaunchedEffect(words, again) {
		if (words.isNotEmpty()) delay(400)
		found = null
		wanted = MANY
		found = ask(0)
	}
	LaunchedEffect(wanted) {
		val before = found ?: return@LaunchedEffect
		if (before.size < wanted) ask(before.size)?.let { more -> found = (before + more).distinctBy { it.id } }
	}
	Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
		SearchField(words, { words = it.take(64) }, Modifier.fillMaxWidth(), placeholder = tr("zenthra.modrinth.search"), size = ControlSize.Large)
		val shown = found
		when {
			broken && shown == null -> EmptyState(tr("zenthra.modrinth.offline"), Modifier.weight(1f).fillMaxWidth(), icon = icon("globe"), text = tr("zenthra.modrinth.offline.text"), action = { TextButton(tr("zenthra.modrinth.again"), { again++ }) })
			shown == null -> EmptyState(tr("zenthra.modrinth.looking"), Modifier.weight(1f).fillMaxWidth(), state = LoadState.Loading)
			shown.isEmpty() -> EmptyState(tr("zenthra.modrinth.nothing"), Modifier.weight(1f).fillMaxWidth(), icon = "search", text = tr("zenthra.modrinth.nothing.text", ModLibrary.game))
			else -> {
				val state = rememberLazyListState()
				ScrollContainer(state, Modifier.weight(1f).fillMaxWidth(), fadingEdges = true) {
					LazyColumn(Modifier.fillMaxSize().padding(end = 12.dp), state, verticalArrangement = Arrangement.spacedBy(8.dp)) {
						items(shown, key = { it.id }) { Project(it, kind, has(it), progress(it)) { get(it) } }
						if (shown.size < total) item { TextButton(tr("zenthra.modrinth.more"), { wanted = shown.size + MANY }, Modifier.fillMaxWidth(), fillWidth = true, enabled = wanted <= shown.size || broken) }
					}
				}
			}
		}
	}
}

@Composable
private fun Project(project: Found, kind: String, here: Boolean, progress: Float?, get: () -> Unit) {
	val hover = rememberHoverState()
	Row(Modifier.fillMaxWidth().card(hovered = hover.hovered).hoverable(hover.interactionSource).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
		Picture(web(project.icon), "package", 48.dp)
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
				Line(project.title, Modifier.weight(1f, fill = false), style = style(15, FontWeight.SemiBold))
				Line(tr("zenthra.modrinth.by", project.author, short(project.downloads)), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
			}
			Text(project.description, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
		}
		IconButton(icon("globe"), tr("zenthra.modrinth.page"), { Look.openLink("https://modrinth.com/$kind/${project.slug}") })
		Box(Modifier.width(112.dp), contentAlignment = Alignment.Center) {
			if (progress != null) ProgressBar(progress.takeIf { it > 0 }, Modifier.fillMaxWidth())
			else TextButton(tr(if (here) "zenthra.modrinth.here" else "zenthra.modrinth.install"), get, Modifier.fillMaxWidth(), style = if (here) ControlStyle.Secondary else ControlStyle.Primary, enabled = !here, fillWidth = true)
		}
	}
}

/** Null while it comes, or when there is none. */
@Composable
private fun web(url: String?): ByteArray? {
	val bytes by produceState(url?.let(pictures::get), url) {
		if (value == null && url != null) value = withContext(Dispatchers.IO) { (ModLibrary.modrinth.picture(url) ?: ByteArray(0)).also { pictures[url] = it } }
	}
	return bytes?.takeIf { it.isNotEmpty() }
}

/** 12 300 000 → 12,3 M */
private fun short(count: Long): String {
	val (number, unit) = when {
		count >= 1_000_000 -> count / 1e6 to " M"
		count >= 1_000 -> count / 1e3 to " k"
		else -> return "$count"
	}
	return (if (number >= 100) "%.0f" else "%.1f").format(number).removeSuffix(",0").removeSuffix(".0") + unit
}
