package client.zenthra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentUtils
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.gamerules.GameRule
import net.minecraft.world.level.gamerules.GameRuleType
import net.minecraft.world.level.gamerules.GameRules
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme

/* The rules of a world, being made or being played. */

@Composable
internal fun RulesBlock(rules: Rules, wrong: MutableMap<String, String>) {
	// Those of a data pack that is gone.
	LaunchedEffect(rules) { wrong.keys.retainAll(rules.all.map { it.id }.toSet()) }
	var query by remember { mutableStateOf("") }
	var edits by remember { mutableIntStateOf(0) }
	val wanted = query.trim()
	fun set(rule: Rules.Rule, value: String) {
		if (rules.set(rule, value)) wrong.remove(rule.id) else wrong[rule.id] = value
		edits++
	}
	val changed = edits.let { wrong.isNotEmpty() || rules.all.any { rules.value(it) != it.initial } }
	Block(tr("selectWorld.gameRules"), tr("zenthra.world.rules_about"), {
		TextButton(tr("zenthra.world.rules_reset"), {
			wrong.clear()
			rules.all.forEach { set(it, it.initial) }
		}, style = ControlStyle.Ghost, enabled = changed)
	}) {
		SearchField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = tr("zenthra.search"))
		val shown = rules.all.filter { it.label.contains(wanted, true) || it.id.contains(wanted, true) || it.category.contains(wanted, true) }
		if (shown.isEmpty()) Text(tr("zenthra.menu.nothing"), color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
		for ((category, list) in shown.groupBy { it.category }) key(category) {
			Line(category, Modifier.padding(start = 4.dp, top = 6.dp), PolyTheme.current.textColorSecondary, PolyTheme.current.typography.smallMedium)
			Sheet {
				for (rule in list) key(rule.id) {
					val value = wrong[rule.id] ?: edits.let { rules.value(rule) }
					if (rule.toggle) ToggleLine(rule.label, value == "true", rule.about) { set(rule, it.toString()) }
					else NumberRule(rule, value, rule.id in wrong) { set(rule, it) }
				}
			}
		}
	}
}

@Composable
private fun NumberRule(rule: Rules.Rule, value: String, invalid: Boolean, set: (String) -> Unit) {
	Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
			Line(rule.label)
			if (rule.about != null) Text(rule.about, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
		}
		TextField(value, set, Modifier.width(96.dp), invalid = invalid, maxLength = 11)
	}
}

/** Works on a copy: each change is told at once. */
internal class Rules(private val copy: GameRules, private val told: (GameRules) -> Unit = {}) {
	class Rule(val rule: GameRule<Any>, val start: String) {
		val id: String = rule.id()
		val label: String = tr(rule.descriptionId)
		val about: String? = "${rule.descriptionId}.description".takeIf { ComponentUtils.isTranslationResolvable(Component.translatable(it)) }?.let { tr(it) }
		val category: String = rule.category().label().string
		val toggle = rule.gameRuleType() == GameRuleType.BOOL
		val initial: String = rule.serialize(rule.defaultValue())
	}

	@Suppress("UNCHECKED_CAST")
	val all: List<Rule> = copy.availableRules().toList().map { Rule(it as GameRule<Any>, copy.getAsString(it)) }.sortedWith(compareBy({ it.category }, { it.label }))

	/** Those which are no longer as they were. */
	val changed get() = all.filter { value(it) != it.start }

	fun value(line: Rule): String = copy.getAsString(line.rule)

	/** False: not a value for this rule. */
	fun set(line: Rule, value: String): Boolean {
		val read = line.rule.deserialize(value).result().orElse(null) ?: return false
		copy.set(line.rule, read, null)
		told(copy)
		return true
	}

	/** To be called on the world's own thread. */
	fun apply(to: GameRules, server: MinecraftServer) = changed.forEach { to.set(it.rule, copy.get(it.rule), server) }
}
