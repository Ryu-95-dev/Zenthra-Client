package client.zenthra.ui

import net.minecraft.client.gui.screens.packs.PackSelectionScreen
import client.zenthra.mixin.ConfirmScreenAccessor
import client.zenthra.mixin.AlertScreenAccessor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.lobby.Lobby
import net.minecraft.client.gui.screens.AlertScreen
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.CreateFlatWorldScreen
import net.minecraft.client.gui.screens.DisconnectedScreen
import net.minecraft.client.gui.screens.GenericMessageScreen
import net.minecraft.client.gui.screens.LevelLoadingScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen
import org.polyfrost.compose.composables.align
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme

/** Zenthra's pages in place of the game's own, which keep doing the work behind. After PolyPlus' WorldRoutes and ConnectionRoutes, GPL-3.0, © Polyfrost. */
object Routes {
	/** Coming back to a screen of the game brings the same page back, at the same step. */
	private val pages = HashMap<Screen, Screen>()
	/** Those the player wants as the game draws them. */
	private val classic = HashSet<Screen>()

	internal fun classic(screen: Screen) {
		pages.remove(screen)
		classic += screen
		open(screen)
	}

	/** Each screen about to be shown goes through here, once the menus are replaced. */
	@JvmStatic
	fun replace(screen: Screen?): Screen? {
		if (screen != null && list(screen)) {
			Library.multiplayer = true
			return replace(MainMenu())
		}
		val shown = if (screen == null || screen in classic || !Zenthra.UI.mainMenu.get()) screen else pages[screen] ?: page(screen)?.also { pages[screen] = it; behind(screen) } ?: screen
		if (shown == null || shown is MainMenu) {
			pages.clear()
			classic.clear()
			LoadingCard.forget()
		}
		if (shown !is LevelLoadingScreen) LoadingCard.release()
		// Anything that wants an answer brings the camera back.
		if (shown !is LevelLoadingScreen && shown !is StatusPage && shown !is ConnectingPage && !(shown is DisconnectedPage && Lobby.held())) Lobby.arrive()
		// The screens of the disconnection that comes first have brought the camera back.
		if (screen is ConnectScreen) Lobby.join()
		return shown
	}

	/** The game's list of servers, where it goes back after a server. From its own menu, chosen by the player, it stays. */
	private fun list(screen: Screen) = screen.javaClass == JoinMultiplayerScreen::class.java && Zenthra.UI.mainMenu.get() && mc.gui.screen() !is TitleScreen

	/** Never shown, it must still be able to work. */
	private fun behind(screen: Screen) {
//? if <1.21.11 {
/*		(screen as client.zenthra.mixin.ScreenAccessor).run { `zenthra$minecraft`(mc); `zenthra$font`(mc.font) }
*///?}
	}

	/** The player may prefer some of the game's. */
	private fun wanted(screen: Screen) = when (screen) {
		is CreateWorldScreen, is EditWorldScreen, is CreateFlatWorldScreen -> Zenthra.UI.worlds.get()
		is PackSelectionScreen -> Zenthra.UI.settings.get()
		is ConnectScreen, is DisconnectedScreen, is GenericMessageScreen -> Zenthra.UI.connecting.get()
		else -> true
	}

	/** Only the exact classes: those of other mods stay. */
	private fun page(screen: Screen): Screen? = if (!wanted(screen)) null else when (screen.javaClass) {
		CreateWorldScreen::class.java -> NewWorldPage(screen as CreateWorldScreen)
		EditWorldScreen::class.java -> EditWorldPage(screen as EditWorldScreen)
		CreateFlatWorldScreen::class.java -> FlatWorldPage(screen as CreateFlatWorldScreen)
		PackSelectionScreen::class.java -> PackPage(screen as PackSelectionScreen)
		ConnectScreen::class.java -> ConnectingPage(screen as ConnectScreen)
		DisconnectedScreen::class.java -> DisconnectedPage(screen as DisconnectedScreen)
		GenericMessageScreen::class.java -> StatusPage(screen as GenericMessageScreen)
		ConfirmScreen::class.java -> if (mc.level == null) QuestionPage(screen as ConfirmScreen) else null
		AlertScreen::class.java -> if (mc.level == null) QuestionPage(screen as AlertScreen) else null
		else -> null
	}
}

/** A question of the game, or something it tells. */
internal class QuestionPage private constructor(private val question: Screen, private val message: String, private val yes: String, private val no: String?, private val answer: (Boolean) -> Unit) : ZenthraScreen(null) {
	constructor(game: ConfirmScreen) : this(game, (game as ConfirmScreenAccessor).`zenthra$message`().string, game.`zenthra$yes`().string, game.`zenthra$no`().string, { game.`zenthra$answer`().accept(it) })
	constructor(game: AlertScreen) : this(game, (game as AlertScreenAccessor).`zenthra$message`().string, game.`zenthra$button`().string, null, { game.`zenthra$done`().run() })

	private var answered = false

	private fun reply(value: Boolean) {
		if (answered) return
		answered = true
		answer(value)
	}

	override fun onClose() = reply(false)

	@Composable
	override fun BoxScope.Content() {
		Backdrop()
		Column(Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 520.dp).panel().padding(28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
			Text(question.title.string, style = PolyTheme.current.typography.titleMedium)
			if (message.isNotBlank()) ScrollContainer(rememberScrollState(), Modifier.heightIn(max = 420.dp)) { Text(message, color = PolyTheme.current.textColorSecondary) }
			Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
				if (no != null) TextButton(no, { reply(false) }, size = ControlSize.Large)
				TextButton(yes, { reply(true) }, style = ControlStyle.Primary, size = ControlSize.Large)
			}
		}
	}
}
