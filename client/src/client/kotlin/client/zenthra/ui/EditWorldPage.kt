package client.zenthra.ui

import client.zenthra.mixin.EditWorldScreenAccessor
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import java.nio.file.Path
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
//? if >=26.3 {
import com.mojang.blaze3d.Blaze3D
//?} else {
/*import net.minecraft.util.Util
*///?}
import java.io.IOException
import java.nio.file.Files
import net.minecraft.client.gui.components.toasts.SystemToast
import net.minecraft.client.gui.screens.BackupConfirmScreen
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen
import net.minecraft.client.gui.screens.worldselection.OptimizeWorldScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.level.storage.LevelResource
import org.apache.commons.io.FileUtils
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme

/** The name, the files and the care of a world; done by the game. After PolyPlus' EditWorldPage, GPL-3.0, © Polyfrost. */
internal class EditWorldPage(private val game: EditWorldScreen) : ZenthraScreen(null) {
	private val access = game as EditWorldScreenAccessor
	private val world = access.`zenthra$world`()
	private val summary = runCatching {
//? if >=26.1 {
		world.fixAndGetSummary()
//?} else {
/*		world.getSummary(world.getDataTag())
*///?}
	}.getOrNull()
	private var name by mutableStateOf(summary?.levelName ?: world.levelId)
	private var picture by mutableStateOf(runCatching { world.iconFile.filter { Files.isRegularFile(it) }.map(Files::readAllBytes).orElse(null) }.getOrNull())

	override fun onClose() = access.`zenthra$done`().accept(false)

	private fun save() {
		if (name.isNotBlank()) access.`zenthra$rename`(name)
	}

	private fun backup() {
//? if >=26.1 {
		EditWorldScreen.makeBackupAndShowToast(world).thenAcceptAsync({ access.`zenthra$done`().accept(!it) }, mc)
//?} else {
/*		access.`zenthra$done`().accept(!EditWorldScreen.makeBackupAndShowToast(world))
*///?}
	}

	private fun optimize() = open(BackupConfirmScreen({ open(game) }, { backup, erase ->
		val next = { open(OptimizeWorldScreen.create(mc, access.`zenthra$done`(), mc.fixerUpper, world, erase)) }
//? if >=26.1 {
		EditWorldScreen.conditionallyMakeBackupAndShowToast(backup, world).thenAcceptAsync({ next() }, mc)
//?} else {
/*		if (backup) EditWorldScreen.makeBackupAndShowToast(world)
		next()
*///?}
//? if >1.21.1 {
	}, Component.translatable("optimizeWorld.confirm.title"), Component.translatable("optimizeWorld.confirm.description"), Component.translatable("optimizeWorld.confirm.proceed"), true))
//?} else {
/*	}, Component.translatable("optimizeWorld.confirm.title"), Component.translatable("optimizeWorld.confirm.description"), true))
*///?}

	private fun backups() {
		val folder = mc.levelSource.backupPath
		runCatching { Files.createDirectories(folder) }.onSuccess { openFolder(folder) }
	}

	private fun delete() {
		try {
			world.deleteLevel()
		} catch (e: IOException) {
			SystemToast.onWorldDeleteFailure(mc, world.levelId)
			Zenthra.LOG.warn("Monde impossible à supprimer", e)
		}
		access.`zenthra$done`().accept(true)
	}

	@Composable
	override fun BoxScope.Content() {
		WorldFrame(tr("selectWorld.edit.title"), ::onClose, {
			TextButton(tr("gui.cancel"), ::onClose, style = ControlStyle.Ghost, size = ControlSize.Large)
			TextButton(tr("zenthra.world.classic"), { Routes.classic(game) }, style = ControlStyle.Ghost, size = ControlSize.Large)
			Spacer(Modifier.weight(1f))
			TextButton(tr("selectWorld.edit.save"), ::save, style = ControlStyle.Primary, size = ControlSize.Large, enabled = name.isNotBlank())
		}) {
			Box(Modifier.weight(1f).fillMaxWidth()) {
				Scrolling {
					Header()
					Block(tr("zenthra.world.files")) {
						Sheet {
							ActionRow("folder-open", tr("selectWorld.edit.openFolder"), world.levelId) { openFolder(world.getLevelPath(LevelResource.ROOT)) }
							ActionRow("folder-open", tr("selectWorld.edit.backupFolder"), tr("zenthra.world.backups_about")) { backups() }
							ActionRow("image", tr("selectWorld.edit.resetIcon"), tr(if (picture != null) "zenthra.world.icon_about" else "zenthra.world.no_icon"), enabled = picture != null) {
								Confirm.ask(tr("selectWorld.edit.resetIcon"), tr("zenthra.world.icon_about"), tr("selectWorld.edit.resetIcon"), {
									world.iconFile.ifPresent { FileUtils.deleteQuietly(it.toFile()) }
									picture = null
								}, ControlStyle.Primary, icon("image"))
							}
						}
					}
					Block(tr("zenthra.world.care")) {
						Sheet {
							ActionRow("archive", tr("selectWorld.edit.backup"), tr("zenthra.world.backup_about")) { backup() }
							ActionRow("refresh-cw", tr("selectWorld.edit.optimize"), tr("zenthra.world.optimize_about")) { optimize() }
						}
					}
					Block(tr("zenthra.world.danger")) {
						Sheet {
							ActionRow("trash", tr("zenthra.menu.delete"), tr("zenthra.world.delete_about"), danger = true) {
								Confirm.ask(tr("zenthra.menu.delete_world", name), tr("zenthra.world.delete_warning"), tr("zenthra.menu.delete"), ::delete, icon = icon("trash"))
							}
						}
					}
				}
			}
		}
	}

	@Composable
	private fun Header() = Row(Modifier.fillMaxWidth().card().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
		Picture(picture, "box", 88.dp)
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			TextField(name, { name = it }, Modifier.fillMaxWidth(), label = tr("selectWorld.enterName"), size = ControlSize.Large, invalid = name.isBlank(), maxLength = 128, onSubmit = ::save)
			if (summary != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
				if (summary.isHardcore) Badge(tr("selectWorld.gameMode.hardcore"), tone = BadgeTone.Danger) else Badge(summary.gameMode.shortDisplayName.string, tone = BadgeTone.Accent)
				if (summary.hasCommands()) Badge(tr("selectWorld.commands"))
				Line(tr("zenthra.menu.last_played") + " : " + ago(summary.lastPlayed) + "  ·  " + summary.worldVersionName.string, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
			}
		}
	}
}

internal fun openFolder(path: Path) {
//? if >=26.3 {
	Blaze3D.openPath(path)
//?} else {
/*	Util.getPlatform().openPath(path)
*///?}
}
