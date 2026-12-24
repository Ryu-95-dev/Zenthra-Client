package client.zenthra.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import client.zenthra.Zenthra
import client.zenthra.visual.PhotoCamera
import client.zenthra.visual.PhotoCamera.Move
import com.mojang.blaze3d.platform.InputConstants
import kotlin.math.roundToInt
import net.minecraft.client.Screenshot
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.sounds.SoundEvents
import org.polyfrost.compose.composables.align
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme

/** A free camera in a paused world, with nothing on the picture. The pictures go with the game's own. */
class PhotoMode(parent: Screen?) : ZenthraScreen(parent) {
	private var bare by mutableStateOf(false)
	private var fov by mutableFloatStateOf(0f)
	private var pace by mutableFloatStateOf(0f)
	private var time by mutableFloatStateOf(0f)
	private var weather by mutableIntStateOf(0)
	private var said by mutableStateOf<String?>(null)
	/** The frame after which the picture is taken; -1: none wanted. */
	private var shot = -1
	/** The panel was already hidden by the player. */
	private var wasBare = false

	override fun added() {
		super.added()
		PhotoCamera.enter()
		fov = PhotoCamera.fov()
		pace = PhotoCamera.pace().toFloat()
		time = PhotoCamera.time().toFloat()
		weather = PhotoCamera.weather()
	}

	override fun removed() {
		PhotoCamera.leave()
		super.removed()
	}

	/** How many ticks a picture still waits for the world. */
	private var patience = 0

	override fun isPauseScreen() = true

	override fun tick() {
		super.tick()
		if (!PhotoCamera.active()) return onClose()
		if (!mc.isWindowActive) PhotoCamera.release()
		if (shot < 0 || PhotoCamera.frames() < shot) return
		// What the camera has just turned to is still being built.
		if (!mc.levelRenderer.hasRenderedAllSections() && patience-- > 0) return
		shot = -1
		Screenshot.grab(mc.gameDirectory,
//? if >=26.2 {
			mc.gameRenderer.mainRenderTarget(),
//?} else {
/*			mc.mainRenderTarget,
*///?}
		) { message -> mc.execute { said = message.string } }
		bare = wasBare
		Look.play(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f, Zenthra.UI.clicks)
	}

	fun shoot() {
		if (shot >= 0) return
		wasBare = bare
		bare = true
		said = null
		patience = 40
		shot = PhotoCamera.frames() + 4
	}

	private fun move(event: KeyEvent): Move? = mc.options.run {
		when {
			keyUp.matches(event) -> Move.FORWARD
			keyDown.matches(event) -> Move.BACK
			keyLeft.matches(event) -> Move.LEFT
			keyRight.matches(event) -> Move.RIGHT
			keyJump.matches(event) -> Move.UP
			keyShift.matches(event) -> Move.DOWN
			keySprint.matches(event) -> Move.FAST
			else -> null
		}
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		move(event)?.let { return true.also { _ -> PhotoCamera.hold(it, true) } }
		when (event.key()) {
			InputConstants.KEY_RETURN -> shoot()
			InputConstants.KEY_F1 -> if (shot < 0) bare = !bare
			else -> return super.keyPressed(event)
		}
		return true
	}

	override fun keyReleased(event: KeyEvent): Boolean {
		move(event)?.let { return true.also { _ -> PhotoCamera.hold(it, false) } }
		return super.keyReleased(event)
	}

	override fun mouseScrolled(x: Double, y: Double, scrollX: Double, scrollY: Double): Boolean {
		if (super.mouseScrolled(x, y, scrollX, scrollY)) return true
		zoom(fov - scrollY.toFloat() * 4)
		return true
	}

	private fun zoom(value: Float) {
		PhotoCamera.fov(value)
		fov = PhotoCamera.fov()
	}

	@Composable
	override fun BoxScope.Content() {
		Box(Modifier.fillMaxSize().pointerInput(Unit) {
			detectDragGestures { change, moved ->
				change.consume()
				PhotoCamera.turn(moved.x / size.height * SWEEP, moved.y / size.height * SWEEP)
			}
		})
		if (!bare) Column(Modifier.align(Alignment.CenterEnd).padding(Layout.Margin).width(420.dp).panel().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			Line(tr("zenthra.photo"), style = PolyTheme.current.typography.titleMedium)
			Text(tr("zenthra.photo.move", mc.options.run { listOf(keyUp, keyLeft, keyDown, keyRight).joinToString(" ") { it.translatedKeyMessage.string } }, mc.options.keyJump.translatedKeyMessage.string, mc.options.keyShift.translatedKeyMessage.string), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
			Text(tr("zenthra.photo.look"), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
			Column(Modifier.fillMaxWidth().card().padding(6.dp)) {
				Slide("fov", fov, 10f..110f, 1f, { "${it.roundToInt()}°" }, ::zoom)
				Slide("pace", pace, 1f..30f, 1f, { it.roundToInt().toString() }) {
					pace = it
					PhotoCamera.pace(it.toDouble())
				}
				// The game's day starts at six in the morning.
				Slide("time", time, 0f..23999f, 100f, { val minutes = (it / 1000 * 60 + 360).toInt() % 1440; "%02d:%02d".format(minutes / 60, minutes % 60) }) {
					time = it
					PhotoCamera.time(it.toLong())
				}
				SettingRow(tr("zenthra.photo.weather"), null, null) {
					ChoiceControl(tr("zenthra.photo.weather"), listOf("clear", "rain", "storm").map { tr("zenthra.photo.weather.$it") }, weather) {
						weather = it
						PhotoCamera.weather(it)
					}
				}
			}
			said?.let { Line(it, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small) }
			Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End)) {
				TextButton(tr("zenthra.gallery"), { open(GalleryScreen(this@PhotoMode)) })
				TextButton(tr("gui.back"), { onClose() })
				TextButton(tr("zenthra.photo.shoot"), ::shoot, style = ControlStyle.Primary)
			}
		}
	}

	@Composable
	private fun Slide(name: String, value: Float, range: ClosedFloatingPointRange<Float>, step: Float, text: (Float) -> String, set: (Float) -> Unit) {
		val label = tr("zenthra.photo.$name")
		SettingRow(label, null, null) { SliderControl(label, value, range, step, true, text, set) }
	}

	private companion object {
		/** Degrees turned by a hand crossing the height of the screen. */
		const val SWEEP = 90f
	}
}
