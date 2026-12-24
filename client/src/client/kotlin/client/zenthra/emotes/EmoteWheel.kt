@file:OptIn(ExperimentalDesignUiApi::class)

package client.zenthra.emotes

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.ui.ZenthraScreen
import client.zenthra.ui.tr
import net.minecraft.client.input.KeyEvent
import net.minecraft.util.Util
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.RadialMenu
import org.polyfrost.design.ui.components.RadialMenuItem
import org.polyfrost.design.ui.components.RadialMenuState

/** Held: aim and let go of the key. Pressed briefly: it stays open, for a click or a number. */
class EmoteWheel : ZenthraScreen(null) {
	private val offered = Emotes.chosen
	private val state = RadialMenuState()
	private val opened = Util.getMillis()

	override fun isPauseScreen() = false

	private fun pick(index: Int) {
		onClose()
		offered.getOrNull(index)?.let(Emotes::play)
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		if (!Zenthra.EMOTES_KEY.matches(event)) return super.keyPressed(event)
		if (Util.getMillis() - opened > BRIEF) onClose()
		return true
	}

	override fun keyReleased(event: KeyEvent): Boolean {
		if (!Zenthra.EMOTES_KEY.matches(event)) return super.keyReleased(event)
		if (Util.getMillis() - opened > BRIEF) pick(state.highlighted)
		return true
	}

	@Composable
	override fun BoxScope.Content() {
		val items = remember {
			offered.map { emote ->
				val still = emote.limbs(emote.still)
				RadialMenuItem(tr("zenthra.module.emotes.${emote.id}"), drawIcon = { size, tint -> still.draw(this, size, tint) })
			}
		}
		RadialMenu(items, state, onSelect = ::pick, onDismiss = ::onClose, title = tr("zenthra.module.emotes"), subtitle = tr("zenthra.emotes.only_you"), hint = tr("zenthra.emotes.hint"), minDiameter = 620.dp, maxDiameter = 700.dp)
	}

	private companion object {
		/** Milliseconds. */
		const val BRIEF = 250
	}
}
