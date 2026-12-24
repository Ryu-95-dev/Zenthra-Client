package client.zenthra.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import client.zenthra.core.Place
import client.zenthra.core.Setting
import client.zenthra.core.SkyBlock
import client.zenthra.core.SkyBlock.Board
import client.zenthra.core.SkyBlock.Stats
import client.zenthra.ui.tr
import java.text.NumberFormat
import java.util.Locale
import net.minecraft.network.chat.Component
import net.minecraft.world.scores.PlayerTeam

/** Health, mana, defence, money and place in Hypixel SkyBlock: only what the server already shows, arranged. Elsewhere, nothing. */
class SkyBlockHud(private val sidebar: Sidebar) : HudElement("skyblock", Place(0, 1, 4.0, 0.0)) {
	private val bars = add(Setting.Toggle("bars", true))
	private val defense = add(Setting.Toggle("defense", true))
	private val money = add(Setting.Toggle("money", true))
	private val where = add(Setting.Toggle("where", true))
	private val hide = add(Setting.Toggle("hide", true))

	private var here by mutableStateOf(false)
	private var stats by mutableStateOf(Stats.NONE)
	private var board by mutableStateOf(NOWHERE)

	override val empty get() = !here

	/** The line above the hotbar, before the game shows it. */
	fun read(message: Component): Component {
		if (!enabled() || !here) return message
		val line = message.string
		stats = SkyBlock.stats(line, stats)
		// Hypixel writes its colours in the text itself: a line made otherwise is left whole.
		return if (hide.get() && '§' in line) Component.literal(SkyBlock.without(line)) else message
	}

	override fun tick() {
		val shown = sidebar.objective()
		here = shown != null && SkyBlock.here(shown.displayName.string)
		if (!here) {
			stats = Stats.NONE
			return
		}
		board = SkyBlock.board(shown!!.scoreboard.listPlayerScores(shown).map { PlayerTeam.formatNameForTeam(shown.scoreboard.getPlayersTeam(it.owner()), it.ownerName()).string })
	}

	@Composable
	override fun Content(demo: Boolean) {
		if (!here && !demo) return
		val stats = if (here) stats else EXAMPLE
		val board = if (here) board else EXAMPLE_BOARD
		Column(Modifier.width(IntrinsicSize.Max).widthIn(min = 150.dp), Arrangement.spacedBy(3.dp)) {
			if (bars.get()) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
				Bar(Modifier.weight(1f), "health", stats.health, stats.maxHealth, HEALTH)
				Bar(Modifier.weight(1f), "mana", stats.mana, stats.maxMana, MANA)
			}
			val words = listOfNotNull(
				if (defense.get()) tr("zenthra.hud.text.skyblock.defense", number(stats.defense)) to readable(DEFENSE) else null,
				if (money.get()) board.purse?.let { tr("zenthra.hud.text.skyblock.purse", it) to readable(PURSE) } else null,
				if (money.get()) board.bits?.let { tr("zenthra.hud.text.skyblock.bits", it) to readable(BITS) } else null,
			)
			if (words.isNotEmpty()) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) { for ((text, tint) in words) Words(text, color = tint) }
			if (where.get()) board.place?.let { Words(it, Modifier.fillMaxWidth(), middle = true) }
		}
	}

	@Composable
	private fun Bar(modifier: Modifier, name: String, now: Double, most: Double, tint: Color) = Column(modifier, Arrangement.spacedBy(1.dp)) {
		Words(tr("zenthra.hud.text.skyblock.$name", "${number(now)} / ${number(most)}"), Modifier.fillMaxWidth(), readable(tint), middle = true)
		val shape = RoundedCornerShape(2.dp)
		// More than whole: absorption, or a server's bonus.
		Box(Modifier.fillMaxWidth().height(4.dp).clip(shape).background(tint.copy(alpha = 0.25f))) {
			Box(Modifier.fillMaxWidth(if (most <= 0) 0f else (now / most).coerceIn(0.0, 1.0).toFloat()).height(4.dp).background(tint, shape))
		}
	}

	/** As the server writes them. */
	private fun number(value: Double) = NumberFormat.getIntegerInstance(Locale.ENGLISH).format(value.toLong())

	private companion object {
		val NOWHERE = Board(null, null, null)
		val EXAMPLE = Stats(1240.0, 1500.0, 420.0, 310.0, 600.0)
		val EXAMPLE_BOARD = Board("1,250,000", "940", "Village")
		val HEALTH = Color(0xFFFF5C5C)
		val MANA = Color(0xFF5CC8FF)
		val DEFENSE = Color(0xFF6BE07A)
		val PURSE = Color(0xFFFFC04D)
		val BITS = Color(0xFF5CE0E0)
	}
}
