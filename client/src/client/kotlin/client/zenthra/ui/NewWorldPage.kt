package client.zenthra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import client.zenthra.lobby.Lobby
import client.zenthra.mixin.CreateWorldScreenAccessor
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.WorldTypeEntry
import net.minecraft.world.Difficulty
import net.minecraft.world.flag.FeatureFlags
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme

private const val EXTRA = "?"

/** What Zenthra says of a type of world, and its icon. */
private val TYPES = mapOf("normal" to "globe", "flat" to "layers", "large_biomes" to "trees", "amplified" to "mountain", "single_biome_surface" to "image", "debug_all_block_states" to "grid-3x3")

private fun name(type: WorldTypeEntry): String = type.preset()?.unwrapKey()?.map { it.identifier().run { if (namespace == "minecraft") path else toString() } }?.orElse(null) ?: EXTRA

/**
 * Making a world, in three steps. Everything is kept and done by the game's own page, which stays behind.
 * After PolyPlus' CreateWorldPage, GPL-3.0, © Polyfrost.
 */
internal class NewWorldPage(private val game: CreateWorldScreen) : ZenthraScreen(null) {
	private val access = game as CreateWorldScreenAccessor
	private val ui = game.uiState
	/** Changes with the game's settings, which only announce that something moved. */
	private var changes by mutableIntStateOf(0)
	private var step by mutableIntStateOf(0)
	private var forward = true
	private var extra by mutableStateOf(false)
	/** What was typed for a rule and is not a number. */
	private val wrong = mutableStateMapOf<String, String>()

	init {
		ui.addListener { changes++ }
	}

	override fun onClose() = game.popScreen()

	private fun go(to: Int) {
		forward = to >= step
		step = to
	}

	private fun create() = Lobby.depart { access.`zenthra$create`() }

	@Composable
	override fun BoxScope.Content() {
		val blocked = wrong.isNotEmpty() && !ui.isDebug
		WorldFrame(tr(if (access.`zenthra$recreated`()) "zenthra.world.recreate" else "selectWorld.create"), ::onClose, {
			TextButton(tr("gui.cancel"), ::onClose, style = ControlStyle.Ghost, size = ControlSize.Large)
			TextButton(tr("zenthra.world.classic"), { Routes.classic(game) }, style = ControlStyle.Ghost, size = ControlSize.Large)
			if (blocked) Line(tr("zenthra.world.fix_rules"), Modifier.weight(1f), PolyTheme.current.error, PolyTheme.current.typography.small) else Spacer(Modifier.weight(1f))
			if (step > 0) TextButton(tr("gui.back"), { go(step - 1) }, size = ControlSize.Large)
			if (step < 2) TextButton(tr("zenthra.world.next"), { go(step + 1) }, size = ControlSize.Large)
			TextButton(tr("zenthra.world.create"), ::create, style = ControlStyle.Primary, size = ControlSize.Large, enabled = !blocked)
		}) {
			StepBar(listOf(tr("createWorld.tab.world.title"), tr("zenthra.world.generation"), tr("zenthra.world.advanced")), step, if (blocked) 2 else null, ::go)
			Divider(Modifier.fillMaxWidth())
			Box(Modifier.weight(1f).fillMaxWidth()) {
				PageSwitch(step, forward) { page ->
					Scrolling {
						when (page) {
							0 -> WorldStep()
							1 -> GenerationStep()
							else -> AdvancedStep()
						}
					}
				}
			}
		}
	}

	/** Drawn again each time the game's settings move: they are read outside of Compose's sight. */
	@Composable
	private inline fun Following(content: @Composable () -> Unit) {
		if (changes >= 0) content()
	}

	@Composable
	private fun WorldStep() = Following {
		val debug = ui.isDebug
		val hardcore = ui.isHardcore
		Row(Modifier.fillMaxWidth().card().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
			Picture(null, "box", 72.dp)
			Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
				TextField(ui.name, ui::setName, Modifier.fillMaxWidth(), label = tr("selectWorld.enterName"), placeholder = tr("selectWorld.newWorld"), size = ControlSize.Large, maxLength = 128, onSubmit = { go(1) })
				Line(tr("zenthra.world.folder", ui.targetFolder), color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
			}
		}
		Block(tr("selectWorld.gameMode"), if (debug) tr("zenthra.world.debug_mode") else ui.gameMode.info.string) {
			Segmented(if (debug) listOf(SelectedGameMode.DEBUG) else listOf(SelectedGameMode.SURVIVAL, SelectedGameMode.HARDCORE, SelectedGameMode.CREATIVE), ui.gameMode, { it.displayName.string }, !debug, ui::setGameMode)
		}
		val difficulty = if (debug) Difficulty.PEACEFUL else ui.difficulty
		Block(tr("options.difficulty"), if (debug) tr("zenthra.world.debug_difficulty") else if (hardcore) tr("zenthra.world.hardcore_difficulty") else difficulty.info.string) {
			Segmented(Difficulty.entries, difficulty, { it.displayName.string }, !debug && !hardcore, ui::setDifficulty)
		}
		Block(tr("zenthra.world.options")) {
			Sheet {
				ToggleLine(tr("selectWorld.allowCommands"), ui.isAllowCommands, tr(if (hardcore) "zenthra.world.not_hardcore" else "selectWorld.allowCommands.info"), !debug && !hardcore, set = ui::setAllowCommands)
				ToggleLine(tr("selectWorld.bonusItems"), ui.isBonusChest, tr(if (hardcore) "zenthra.world.not_hardcore" else "zenthra.world.bonus"), !debug && !hardcore, set = ui::setBonusChest)
			}
		}
	}

	@Composable
	private fun GenerationStep() = Following {
		val type = ui.worldType
		val locked = type.preset() == null
		val normal = ui.normalPresetList.let { if (type in it || type in ui.altPresetList) it else it + type }
		val others = ui.altPresetList.filter { it !in normal }
		val editor = if (ui.isDebug) null else ui.presetEditor
		Block(tr("selectWorld.mapType"), tr(if (locked) "zenthra.world.type_locked" else "zenthra.world.type_about"), if (editor == null) null else ({
			TextButton(tr("selectWorld.customizeType"), icon("settings"), { open(editor.createEditScreen(game, ui.settings)) })
		})) {
			Types(normal, type, locked)
			if (others.isNotEmpty()) {
				val more = extra || type in others
				Row { TextButton(tr(if (more) "zenthra.world.less_types" else "zenthra.world.more_types"), { extra = !more }, style = ControlStyle.Ghost, enabled = type !in others) }
				if (more) Types(others, type, locked)
			}
		}
		Block(tr("selectWorld.enterSeed"), tr("zenthra.world.seed_about")) {
			TextField(ui.seed, ui::setSeed, Modifier.fillMaxWidth(), placeholder = tr("selectWorld.seedInfo"), size = ControlSize.Large)
		}
		ToggleLine(tr("selectWorld.mapFeatures"), ui.isGenerateStructures, tr("selectWorld.mapFeatures.info"), !ui.isDebug, true, ui::setGenerateStructures)
	}

	@Composable
	private fun Types(types: List<WorldTypeEntry>, chosen: WorldTypeEntry, locked: Boolean) = ChoiceGrid(types, 3) { type ->
		val id = name(type)
		ChoiceCard(type.describePreset().string, if (id in TYPES) tr("zenthra.world.type.$id") else null, type == chosen, { ui.setWorldType(type) }, TYPES[id] ?: "globe", !locked || type == chosen)
	}

	@Composable
	private fun AdvancedStep() = Following {
		val data = ui.settings.dataConfiguration()
		val packs = data.dataPacks().enabled.count { it != "vanilla" }
		Block(tr("zenthra.world.packs")) {
			Sheet {
				ActionRow("package", tr("selectWorld.dataPacks"), if (packs == 0) tr("zenthra.world.no_pack") else tr("zenthra.world.pack_count", packs)) { access.`zenthra$dataPacks`(data) }
				ActionRow("sparkles", tr("selectWorld.experiments"), tr(if (FeatureFlags.isExperimental(data.enabledFeatures())) "options.on" else "options.off")) { access.`zenthra$experiments`(data) }
			}
		}
		if (ui.isDebug) Block(tr("selectWorld.gameRules"), tr("zenthra.world.debug_rules")) else RulesBlock(remember(data) { Rules(ui.gameRules.copy(ui.settings.dataConfiguration().enabledFeatures()), ui::setGameRules) }, wrong)
	}
}
