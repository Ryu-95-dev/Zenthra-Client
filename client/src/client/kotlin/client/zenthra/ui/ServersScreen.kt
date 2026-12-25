package client.zenthra.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.compose.composables.align

/** The servers, from the Escape menu: joining one leaves the world being played. */
internal class ServersScreen(parent: Screen) : ZenthraScreen(parent) {
	private val library = Library(this)

	override fun added() {
		super.added()
		library.load()
	}

	override fun removed() {
		super.removed()
		library.close()
	}

	override fun tick() {
		super.tick()
		library.tick()
	}

	/** After a server that could not be joined, there is no game left to go back to. */
	override fun onClose() = if (mc.level == null) open(null) else super.onClose()

	@Composable
	override fun BoxScope.Content() {
		Dark(true)
		ServersPage(library, Layout.Margin + 60.dp + Layout.Gap) { onClose() }
		val server = library.server
		PlayButton(tr(if (server == null) "zenthra.menu.choose_server" else "zenthra.menu.play"), Modifier.align(Alignment.BottomEnd).padding(Layout.Margin).width(Layout.Unit), server != null) { server?.let(library::join) }
		library.dialog?.invoke()
	}
}
