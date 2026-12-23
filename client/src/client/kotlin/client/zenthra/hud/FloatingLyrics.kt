package client.zenthra.hud

import client.zenthra.core.Module
import client.zenthra.core.Modules
import client.zenthra.core.Setting
import client.zenthra.lobby.StepBack
import client.zenthra.ui.Music
import client.zenthra.ui.mc
import com.mojang.blaze3d.vertex.PoseStack
import kotlin.math.exp
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.phys.Vec3
import org.joml.Quaternionf
import org.joml.Vector3f
//? if >=26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
//?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents
*///?}

/** The words of the song, in the world in front of the player. Each new line pushes the one before up, then out. */
class FloatingLyrics : Module("floating_lyrics", Category.VISUAL, false), Modules.Ticking {
	private val motion = add(Setting.Choice("motion", "follow", "stay"))
	private val size = add(Setting.Slider("size", 1.0, 0.5, 3.0, 0.1))
	private val distance = add(Setting.Slider("distance", 4.0, 2.0, 12.0, 0.5))
	private val height = add(Setting.Slider("height", 0.9, -2.0, 3.0, 0.1))
	private val color = add(Setting.Color("color", 0xFFFFFFFF.toInt()))
	private val before = add(Setting.Toggle("before", true))
	private val offset = add(Setting.Slider("offset", 0.0, -5.0, 5.0, 0.1))

	/** {@code rank}: 0 for the line being sung, 1 for the one before. {@code shift} and {@code shown} go towards it. */
	private class Verse(val rows: List<FormattedCharSequence>, val birth: Vec3) {
		var rank = 0
		var shift = -0.6f
		var shown = 0f
	}

	private val verses = ArrayList<Verse>()
	private var sung: Pair<Any, Int>? = null
	private val ahead = Vector3f(0f, 0f, -1f)
	private var from = Vec3.ZERO
	private var last = 0L

	/** For the tests. */
	val count get() = verses.count { it.rank == 0 && it.shown > 0.5f }

	init {
//? if >=26.1 {
		LevelRenderEvents.COLLECT_SUBMITS.register { draw(it.poseStack(), it.submitNodeCollector(), it.levelState().cameraRenderState.pos, it.levelState().cameraRenderState.orientation) }
//?} else {
/*		WorldRenderEvents.BEFORE_ENTITIES.register { draw(it.matrices(), it.commandQueue(), it.worldState().cameraRenderState.pos, it.worldState().cameraRenderState.orientation) }
*///?}
	}

	override fun started() = Music.acquire()

	override fun stopped() {
		Music.release()
		Singer.forget()
		verses.clear()
		sung = null
	}

	override fun tick() {
		val lyrics = Singer.lyrics()
		val line = if (lyrics == null) -1 else Singer.line(lyrics, offset.get())
		val now = if (line < 0) null else Pair(lyrics!!, line)
		if (now == sung) return
		sung = now
		for (verse in verses) verse.rank++
		// Without a song, nothing stays in the air.
		if (now == null) for (verse in verses) verse.rank += 2
		val words = lyrics?.text(line).orEmpty()
		if (words.isNotEmpty()) verses += Verse(mc.font.split(Component.literal(words), WIDEST), place(ahead))
	}

	private fun place(towards: Vector3f) = from.add(towards.x * distance.get(), towards.y * distance.get(), towards.z * distance.get())

	private fun draw(pose: PoseStack, out: SubmitNodeCollector, camera: Vec3, turned: Quaternionf) {
		if (!enabled()) return
		val now = System.nanoTime()
		val passed = ((now - last) / 1e9f).coerceIn(0f, 0.1f)
		last = now
		from = camera
		// A little late behind the eyes: it floats, instead of being stuck to the screen.
		ahead.lerp(Vector3f(0f, 0f, -1f).rotate(turned), 1 - exp(-passed * 7)).normalize()
		if (verses.isEmpty() || mc.player == null || Hud.hidden() || StepBack.hides()) return
		val near = 1 - exp(-passed * 6)
		val up = Vector3f(0f, 1f, 0f).rotate(turned)
		val stays = motion.get() == "stay"
		val scale = (SCALE * size.get()).toFloat()
		val ink = color.get()
		val iterator = verses.iterator()
		while (iterator.hasNext()) {
			val verse = iterator.next()
			val wanted = when {
				verse.rank == 0 -> 1f
				verse.rank == 1 && before.get() -> 0.4f
				else -> 0f
			}
			verse.shown += (wanted - verse.shown) * near
			verse.shift += (verse.rank - verse.shift) * near
			if (verse.rank > 0 && wanted == 0f && verse.shown < 0.03f) {
				iterator.remove()
				continue
			}
			val alpha = ((ink ushr 24) * verse.shown).toInt()
			// The game shows a nearly invisible text as a full one.
			if (alpha < 8) continue
			val at = if (stays) verse.birth else place(ahead)
			// Two rows tall, for the lines cut in two.
			val rise = height.get().toFloat() + verse.shift * ROW * 2.4f * scale
			pose.pushPose()
			pose.translate((at.x - camera.x + up.x * rise).toFloat(), (at.y - camera.y + up.y * rise).toFloat(), (at.z - camera.z + up.z * rise).toFloat())
			pose.rotateAround(turned, 0f, 0f, 0f)
			pose.scale(scale, -scale, scale)
			verse.rows.forEachIndexed { row, words ->
				out.submitText(pose, -mc.font.width(words) / 2f, (row - verse.rows.size) * ROW, words, true, Font.DisplayMode.SEE_THROUGH, FULL_LIGHT, alpha shl 24 or (ink and 0xFFFFFF), 0, 0)
			}
			pose.popPose()
		}
	}

	private companion object {
		const val SCALE = 0.02
		const val ROW = 10f
		const val WIDEST = 220
		const val FULL_LIGHT = 0xF000F0
	}
}
