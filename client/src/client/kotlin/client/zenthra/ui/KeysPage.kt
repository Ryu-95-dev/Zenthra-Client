package client.zenthra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen
import org.polyfrost.compose.composables.align
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme

/** The keys of the game and of the mods, on a drawn keyboard. */
internal class KeysPage(parent: Screen?) : ZenthraScreen(parent) {
	private val keys = KeyBindsState()

	/** Escape removes the key being chosen: it must not close the page as well. */
	override fun shouldCloseOnEsc() = KeyBindCapture.target == null

	@Composable
	override fun BoxScope.Content() {
		Backdrop()
		Column(Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 1240.dp).height(820.dp).panel().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				Line(tr("zenthra.keys.title"), Modifier.weight(1f), style = PolyTheme.current.typography.titleLarge)
				TextButton(tr("zenthra.settings.classic"), { open(KeyBindsScreen(this@KeysPage, mc.options)) })
				BarButton("close", tr("gui.done")) { onClose() }
			}
			Scrolling(Modifier.weight(1f)) {
				KeyBindsKeymap(keys, 0)
				KeyBindsSection(keys, 0)
			}
		}
	}

	override fun removed() {
		KeyBindsPlatform.stop()
		super.removed()
	}
}
