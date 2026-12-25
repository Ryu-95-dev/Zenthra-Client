package client.zenthra.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import client.zenthra.core.Place
import client.zenthra.core.Setting
import client.zenthra.ui.mc
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.numbers.StyledFormat
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.PlayerScoreEntry
import net.minecraft.world.scores.PlayerTeam

/** The scoreboard of the server, instead of the game's: the same lines, where and how the player wants them. */
class Sidebar : HudElement("scoreboard", Place(2, 1, -2.0, 0.0), "minecraft") {
	private val title = add(Setting.Toggle("title", true))
	private val titleBackground = add(Setting.Color("title_background", 0x40000000))
	private val numbers = add(Setting.Toggle("numbers", true))
	private val spacing = add(Setting.Slider("spacing", 1.0, 0.0, 6.0, 1.0))

	private val hide = add(Setting.Toggle("hide", false))

	private data class Line(val name: Component, val score: Component?)

	private data class Board(val title: Component, val lines: List<Line>)

	private var board by mutableStateOf<Board?>(null)

	override val empty get() = board == null || hide.get()

	override val ofGame get() = true

	override val framed get() = false

	override fun tick() {
		board = objective()?.let { it ->
			val format = it.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT)
			Board(it.displayName, it.scoreboard.listPlayerScores(it).filter { score -> !score.isHidden }.sortedWith(ORDER).take(15).map { score ->
				Line(PlayerTeam.formatNameForTeam(it.scoreboard.getPlayersTeam(score.owner()), score.ownerName()), score.formatValue(format).takeIf { text -> numbers.get() && text.string.isNotEmpty() })
			})
		}
	}

	/** The one of the player's team first, as the game does. */
	internal fun objective(): Objective? {
		val all = mc.level?.scoreboard ?: return null
		val team = mc.player?.let { all.getPlayersTeam(it.scoreboardName) }
//? if >=26.2 {
		val slot = team?.color?.orElse(null)?.displaySlot()
//?} else {
/*		val slot = team?.let { DisplaySlot.teamColorToSlot(it.color) }
*///?}
		return slot?.let(all::getDisplayObjective) ?: all.getDisplayObjective(DisplaySlot.SIDEBAR)
	}

	@Composable
	override fun Content(demo: Boolean) {
		val shown = board ?: if (demo) EXAMPLE else return
		val side = padding.get().dp
		Column(Modifier.width(IntrinsicSize.Max).frame().clip(RoundedCornerShape(radius.get().dp))) {
			if (title.get()) Box(Modifier.fillMaxWidth().background(Color(titleBackground.get())).padding(horizontal = side + 2.dp, vertical = side / 2 + 1.dp), contentAlignment = Alignment.Center) { Piece(shown.title, demo, true) }
			if (shown.lines.isNotEmpty()) Column(Modifier.padding(horizontal = side + 2.dp, vertical = side / 2 + 1.dp)) {
				for (line in shown.lines) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {
					Box(Modifier.weight(1f)) { Piece(line.name, demo) }
					line.score?.let { Piece(it, demo) }
				}
			}
		}
	}

	private val height get() = 9 + spacing.get().toInt()

	/** What a server draws with its own characters only exists in the game's fonts: a place is kept for it here, and the game fills it. */
	@Composable
	private fun Piece(text: Component, demo: Boolean, middle: Boolean = false) {
		val (words, special) = remember(text) { read(text) }
		if (!special || demo) return Words(words, middle = middle, line = height)
		val slot = remember { Any() }
		Box(Modifier.size(mc.font.width(text).dp, height.dp).onGloballyPositioned { slots[slot] = text to it.positionInRoot() })
		DisposableEffect(slot) { onDispose { slots -= slot } }
	}

	private val slots = HashMap<Any, Pair<Component, Offset>>()

	override fun over(g: GuiGraphicsExtractor) {
		if (slots.isEmpty()) return
		g.nextStratum()
		val scale = size.get().toFloat() * Hud.scale
		val top = (height - 8) / 2
		for ((text, at) in slots.values) {
			g.pose().pushMatrix()
			g.pose().translate(at.x / Hud.unit, at.y / Hud.unit)
			g.pose().scale(scale, scale)
			g.text(mc.font, text, 0, top, ink, shadow.get())
			g.pose().popMatrix()
		}
	}

	private companion object {
		val ORDER: Comparator<PlayerScoreEntry> = compareByDescending(PlayerScoreEntry::value).thenBy(String.CASE_INSENSITIVE_ORDER, PlayerScoreEntry::owner)

		fun words(text: String, vararg style: ChatFormatting) = Component.literal(text).withStyle(*style)

		val EXAMPLE = Board(words("ZENTHRA", ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), listOf(
			words("23/12/26", ChatFormatting.GRAY), words(" "), words("Kills : ").append(words("4", ChatFormatting.GREEN)), words("Map : ").append(words("Aurora", ChatFormatting.GREEN)), words(" "), words("play.example.net", ChatFormatting.YELLOW),
		).mapIndexed { at, it -> Line(it, words("${6 - at}", ChatFormatting.RED)) })

		/** The words with their colours, and whether only the game can draw them. Goes through what the game itself reads, old colour codes included. */
		fun read(text: Component): Pair<AnnotatedString, Boolean> {
			var special = false
			val built = AnnotatedString.Builder()
			val run = StringBuilder()
			var style = Style.EMPTY
			fun flush() {
				if (run.isEmpty()) return
				built.withStyle(SpanStyle(
					color = style.color?.let { Color(it.value or (0xFF shl 24)) } ?: Color.Unspecified,
					fontWeight = if (style.isBold) FontWeight.Bold else null,
					fontStyle = if (style.isItalic) FontStyle.Italic else null,
					textDecoration = TextDecoration.combine(listOfNotNull(TextDecoration.Underline.takeIf { style.isUnderlined }, TextDecoration.LineThrough.takeIf { style.isStrikethrough })),
				)) { append(run.toString()) }
				run.clear()
			}
			text.visualOrderText.accept { _, next, code ->
				if (next != style) {
					flush()
					style = next
				}
				if (next.font != Style.EMPTY.font || next.isObfuscated || code in 0xE000..0xF8FF) special = true
				run.appendCodePoint(code)
				true
			}
			flush()
			return built.toAnnotatedString() to special
		}
	}
}
