package client.zenthra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import com.google.gson.Gson
import java.time.LocalDate
import java.time.ZoneId
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SelectionDefaults
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.selectableRow
import org.polyfrost.design.ui.theme.PolyTheme

/* What changed in Zenthra. Delivered with it: nothing is asked on the internet. After PolyPlus' NewsPage and NewsCards, GPL-3.0, © Polyfrost. */

private const val HOME_PAGE = "https://github.com/Ryu-95-dev/Zenthra-Client"

/** One note of assets/zenthra/news.json: its title and text by language. */
private class Post(val date: String, val image: String?, val title: Map<String, String>, val text: Map<String, String>) {
	val millis get() = LocalDate.parse(date).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

private fun Map<String, String>.here() = this[mc.languageManager.selected.take(2)] ?: getValue("en")

private val posts: List<Post> by lazy {
	runCatching { Post::class.java.getResourceAsStream("/assets/zenthra/news.json")!!.reader().use { Gson().fromJson(it, Array<Post>::class.java).toList() } }
		.onFailure { Zenthra.LOG.warn("Actualités illisibles", it) }.getOrDefault(emptyList())
}

@Composable
internal fun BoxScope.NewsPage(back: () -> Unit) {
	var chosen by remember { mutableStateOf(posts.firstOrNull()) }
	PageFrame({
		Row(Modifier.fillMaxWidth().height(54.dp).panel(16.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			IconButton("left-arrow", tr("gui.back"), back, tooltipPlacement = TooltipPlacement.BelowStart)
			Line(tr("zenthra.menu.news"), Modifier.weight(1f), style = style(24, FontWeight.Medium))
			TextButton(tr("zenthra.news.page"), "external-link", { Look.openLink(HOME_PAGE) }, size = ControlSize.Large)
		}
		chosen?.let { post ->
			Column(Modifier.fillMaxWidth().weight(1f).panel()) {
				Cover(post, Modifier.fillMaxWidth().weight(1f).padding(start = 12.dp, top = 12.dp, end = 12.dp).clip(PolyTheme.shape(14.dp)), 96.dp)
				Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
					Line(listOfNotNull(tr("zenthra.news.latest").takeIf { post === posts.first() }, ago(post.millis)).joinToString("  ·  ").uppercase(), color = PolyTheme.current.mutedText, style = style(11, FontWeight.Medium))
					Text(post.title.here(), style = style(28, FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis)
					Text(post.text.here(), color = PolyTheme.current.mutedText, style = style(16), maxLines = 5, overflow = TextOverflow.Ellipsis)
				}
			}
		}
	}) {
		Line(tr("zenthra.news.all"), style = PolyTheme.current.typography.title)
		ScrollContainer(rememberScrollState(), Modifier.fillMaxWidth().weight(1f)) {
			Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
				for (post in posts) Row(Modifier.fillMaxWidth().selectableRow(post === chosen, { chosen = post }, post.title.here(), PolyTheme.shape(12.dp)).padding(8.dp),
					verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
					Cover(post, Modifier.size(72.dp, 44.dp).clip(PolyTheme.shape(8.dp)), 18.dp)
					Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
						Text(post.title.here(), color = SelectionDefaults.itemContentColor(post === chosen), style = style(14, FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis)
						Line(ago(post.millis), color = SelectionDefaults.itemSecondaryColor(post === chosen, rest = PolyTheme.current.mutedText), style = PolyTheme.current.typography.small)
					}
				}
			}
		}
	}
}

@Composable
private fun Cover(post: Post, modifier: Modifier, mark: Dp) {
	val bytes = remember(post) { post.image?.let { name -> Post::class.java.getResourceAsStream("/assets/zenthra/news/$name")?.use { it.readBytes() } } }
	Box(modifier.background(Brush.verticalGradient(listOf(PolyTheme.accent.copy(alpha = 0.38f), PolyTheme.accent.copy(alpha = 0.12f)))), contentAlignment = Alignment.Center) {
		if (bytes == null) Mark(mark) else Cropped(bytes)
	}
}
