package client.zenthra.ui

import client.zenthra.mixin.CreateFlatWorldScreenAccessor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.minecraft.client.gui.screens.CreateFlatWorldScreen
import net.minecraft.client.gui.screens.PresetFlatWorldScreen
import net.minecraft.core.registries.Registries
import net.minecraft.world.item.Item
import net.minecraft.tags.FlatLevelGeneratorPresetTags
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings
import org.polyfrost.compose.minecraft.mc.McItemIcon
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme

/** The layers of a flat world. After PolyPlus' FlatWorldPage, GPL-3.0, © Polyfrost. */
internal class FlatWorldPage(private val game: CreateFlatWorldScreen) : ZenthraScreen(null) {
	private class Preset(val name: String, val item: Item, val biome: String, val settings: FlatLevelGeneratorSettings)

	private val access = game as CreateFlatWorldScreenAccessor
	private val world = access.`zenthra$parent`()
	private val registries = world.uiState.settings.worldgenLoadContext()
	private val features = world.uiState.settings.dataConfiguration().enabledFeatures()
	private var settings by mutableStateOf(game.settings())

	private val presets = registries.lookupOrThrow(Registries.FLAT_LEVEL_GENERATOR_PRESET).getTagOrEmpty(FlatLevelGeneratorPresetTags.VISIBLE)
		.filter { holder -> holder.value().settings().layersInfo.all { it.blockState.block.isEnabled(features) } }
		.map { holder ->
			val preset = holder.value()
			Preset(holder.unwrapKey().map { tr(it.identifier().toLanguageKey("flat_world_preset")) }.orElse("?"), preset.displayItem().value(), biome(preset.settings()), preset.settings())
		}

	private fun biome(of: FlatLevelGeneratorSettings): String = of.biome.unwrapKey().map { tr(it.identifier().toLanguageKey("biome")) }.orElse("?")

	/** The game's own way to write them. */
	private fun code(of: FlatLevelGeneratorSettings): String = of.layersInfo.joinToString(",") + of.biome.unwrapKey().map { ";" + it.identifier() }.orElse("")

	private fun read(code: String) {
		settings = PresetFlatWorldScreen.fromString(registries.lookupOrThrow(Registries.BLOCK).filterFeatures(features), registries.lookupOrThrow(Registries.BIOME),
			registries.lookupOrThrow(Registries.STRUCTURE_SET), registries.lookupOrThrow(Registries.PLACED_FEATURE), code, settings)
	}

	/** Counted from the bottom, like the game does. */
	private fun remove(index: Int) {
		val left = settings.layersInfo.toMutableList().apply { removeAt(index) }
		settings = settings.withBiomeAndLayers(left, settings.structureOverrides(), settings.biome).also { it.updateLayers() }
	}

	override fun onClose() = open(world)

	private fun done() {
		access.`zenthra$apply`().accept(settings)
		open(world)
	}

	@Composable
	override fun BoxScope.Content() {
		val now = code(settings)
		WorldFrame(tr("createWorld.customize.flat.title"), ::onClose, {
			TextButton(tr("gui.cancel"), ::onClose, style = ControlStyle.Ghost, size = ControlSize.Large)
			TextButton(tr("zenthra.world.classic"), {
				game.setConfig(settings)
				Routes.classic(game)
			}, style = ControlStyle.Ghost, size = ControlSize.Large)
			Spacer(Modifier.weight(1f))
			TextButton(tr("gui.done"), ::done, style = ControlStyle.Primary, size = ControlSize.Large)
		}) {
			Box(Modifier.weight(1f).fillMaxWidth()) {
				Scrolling {
					Block(tr("zenthra.world.layers"), tr("zenthra.world.layers_about", biome(settings))) { Layers() }
					Block(tr("createWorld.customize.presets"), tr("zenthra.world.presets_about")) {
						ChoiceGrid(presets, 3) { preset ->
							ChoiceCard(preset.name, preset.biome, code(preset.settings) == now, { settings = preset.settings }) { McItemIcon(preset.item, size = 34.dp) }
						}
					}
					Block(tr("zenthra.world.code"), tr("zenthra.world.code_about")) {
						var text by remember(now) { mutableStateOf(now) }
						val usable = text.trim().length > 1 && text.trim() != now
						Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
							TextField(text, { text = it }, Modifier.weight(1f), maxLength = 1230, onSubmit = { if (usable) read(text.trim()) })
							TextButton(tr("zenthra.world.use_code"), { read(text.trim()) }, enabled = usable)
						}
					}
				}
			}
		}
	}

	@Composable
	private fun Layers() {
		val layers = settings.layersInfo
		if (layers.isEmpty()) return Text(tr("zenthra.world.no_layer"), color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
		Sheet {
			for (index in layers.indices.reversed()) {
				val state = layers[index].blockState
				val height = layers[index].height
				Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
					McItemIcon(if (state.`is`(Blocks.WATER)) Items.WATER_BUCKET else if (state.`is`(Blocks.LAVA)) Items.LAVA_BUCKET else state.block.asItem(), size = 32.dp)
					Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
						Line(state.block.name.string, style = PolyTheme.current.typography.bodyMedium)
						Line(tr(if (height == 1) "zenthra.world.block" else "zenthra.world.blocks", height), color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
					}
					IconButton(icon("trash"), tr("createWorld.customize.flat.removeLayer"), { remove(index) })
				}
			}
		}
	}
}
