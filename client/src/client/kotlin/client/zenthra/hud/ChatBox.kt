package client.zenthra.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import client.zenthra.core.Place
import client.zenthra.core.Setting
import client.zenthra.ui.HudEditor
import client.zenthra.ui.mc
import client.zenthra.ui.tr
import kotlin.math.ceil
import net.minecraft.client.gui.components.ChatComponent

/** The game's own chat, drawn by the game where and as large as the player wants it. */
class ChatBox : HudElement("chat_box", Place(0, 2, 0.0, -BOTTOM), "minecraft") {
	private val width = add(Setting.Slider("width", 320.0, 40.0, 640.0, 10.0))
	private val closed = add(Setting.Slider("height", 90.0, 20.0, 360.0, 9.0))
	private val opened = add(Setting.Slider("height_open", 180.0, 20.0, 360.0, 9.0))

	/** Where the game's own drawing goes: enlarged by [scale], then moved. */
	class Spot(@JvmField val x: Float, @JvmField val y: Float, @JvmField val scale: Float)

	override val ofGame get() = true

	override fun tick() {}

	/** Never drawn here while playing. */
	override val empty get() = true

	override val framed get() = false

	override val side get() = 0

	/** The look stays the game's: its own options change it. */
	override fun useful(): List<Setting<*>> = listOf(size, width, closed, opened, locked)

	/** The same size as before, at first. */
	override fun adopt() {
		if (enabled()) return
		super.adopt()
		width.set(ChatComponent.getWidth(mc.options.chatWidth().get()).toDouble())
		closed.set(ChatComponent.getHeight(mc.options.chatHeightUnfocused().get()).toDouble())
		opened.set(ChatComponent.getHeight(mc.options.chatHeightFocused().get()).toDouble())
	}

	fun width(game: Int) = if (enabled()) width.get().toInt() else game

	fun height(game: Int, open: Boolean) = if (enabled()) (if (open) opened else closed).get().toInt() else game

	/** Null: where the game puts it. */
	fun spot(): Spot? {
		// The editor shows an example in its place.
		if (mc.gui.screen() is HudEditor) return Spot(0f, -100_000f, 1f)
		if (!enabled()) return null
		val scale = size.get() * Hud.scale
		val screen = mc.window.guiScaledHeight
		val height = tall(false) * scale
		// Open, it grows upwards; at the top of the screen, downwards.
		val bottom = maxOf(place.get().top(height, screen.toDouble()) + height, if (chat().isChatFocused) tall(true) * scale else 0.0)
		return Spot(place.get().left(wide() * scale, mc.window.guiScaledWidth.toDouble()).toFloat(), (bottom - scale * (screen - BOTTOM)).toFloat(), scale.toFloat())
	}

	private fun chat(): ChatComponent =
//? if >=26.2 {
		mc.gui.hud.chat
//?} else {
/*		mc.gui.chat
*///?}

	/** The game's text starts 4 units from its edge and its background goes 8 further. */
	private fun wide(): Double {
		val scale = mc.options.chatScale().get()
		return (ceil(width(ChatComponent.getWidth(mc.options.chatWidth().get())) / scale) + 12) * scale
	}

	/** Whole lines. */
	private fun tall(open: Boolean): Double {
		val line = (9 * (mc.options.chatLineSpacing().get() + 1)).toInt()
		return height(ChatComponent.getHeight((if (open) mc.options.chatHeightFocused() else mc.options.chatHeightUnfocused()).get()), open) / line * line * mc.options.chatScale().get()
	}

	private var laid = 0

	/** The lines are cut to the width. */
	private fun lay() {
		val now = if (enabled()) width.get().toInt() else 0
		if (now == laid) return
		laid = now
		chat().rescaleChat()
	}

	override fun changed() {
		super.changed()
		lay()
	}

	override fun started() {
		super.started()
		lay()
	}

	override fun stopped() {
		super.stopped()
		lay()
	}

	@Composable
	override fun Content(demo: Boolean) {
		Column(Modifier.size(wide().dp, tall(false).dp).background(Color.Black.copy(alpha = 0.18f)), verticalArrangement = Arrangement.Bottom) {
			for (line in tr("zenthra.hud.chat_example").split('\n').takeLast((tall(false) / 9).toInt().coerceAtLeast(1)))
				Words(AnnotatedString(line), Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 4.dp), Color.White, line = 9)
		}
	}

	private companion object {
		/** Between the game's chat and the bottom of the screen. */
		const val BOTTOM = 40.0
	}
}
