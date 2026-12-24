package client.zenthra.hud

import client.zenthra.Zenthra
import client.zenthra.core.Lyrics
import client.zenthra.core.Module
import client.zenthra.core.Modules
import client.zenthra.core.Setting
import client.zenthra.lobby.StepBack
import client.zenthra.ui.Music
import client.zenthra.ui.mc
import com.mojang.blaze3d.vertex.PoseStack
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import net.minecraft.client.gui.Font
//? if >1.21.1 {
import net.minecraft.client.renderer.SubmitNodeCollector
//?} else {
/*import net.minecraft.client.renderer.MultiBufferSource as SubmitNodeCollector
*///?}
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import net.minecraft.util.Mth
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import org.joml.Quaternionf
import org.joml.Vector3f
//? if >=26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
//?} elif <1.21.2 {
/*import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
*///?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents
*///?}

/** The words of the song, in relief in the world: they pop up one after the other in front of the player, and stay there a moment. */
class FloatingLyrics : Module("floating_lyrics", Category.VISUAL, false), Modules.Ticking {
	private val size = add(Setting.Slider("size", 1.0, 0.5, 3.0, 0.1))
	private val distance = add(Setting.Slider("distance", 5.0, 3.0, 15.0, 0.5))
	private val depth = add(Setting.Slider("depth", 4.0, 0.0, 6.0, 0.5))
	private val palette = add(Setting.Choice("palette", "cover", "own"))
	private val color = add(Setting.Color("color", 0xFF8B5CF6.toInt()))
	private val gradient = add(Setting.Toggle("gradient", true))
	private val capitals = add(Setting.Toggle("capitals", false))
	private val tilted = add(Setting.Toggle("tilted", true))
	private val notes = add(Setting.Toggle("notes", true))
	private val offset = add(Setting.Slider("offset", 0.0, -5.0, 5.0, 0.1))

	/** A word of the line being sung. {@code x}, {@code y}: blocks from the middle of the line. {@code at}: milliseconds in the song. */
	private class Cue(val text: FormattedCharSequence, val half: Float, val at: Long, val row: Int, val x: Double, val y: Double, val zoom: Float, val ink: Int)

	/** That word, in the world. */
	private class Word(val cue: Cue, val at: Vec3, val turn: Quaternionf, val scale: Float, val born: Long, var leaves: Long)

	/** Where the line is: {@code turn} is the angle of the player's eyes. */
	private class Anchor(val at: Vec3, val turn: Float, val zoom: Double)

	private val words = ArrayList<Word>()
	private var sung: Pair<Lyrics, Int>? = null
	private var cues = emptyList<Cue>()
	private var next = 0
	private var anchor: Anchor? = null
	private var eyes: Vec3? = null
	private val look = Vector3f(0f, 0f, -1f)

	/** For the tests. */
	val count get() = words.size

	init {
//? if >=26.1 {
		LevelRenderEvents.COLLECT_SUBMITS.register { draw(it.poseStack(), it.submitNodeCollector(), it.levelState().cameraRenderState.pos, it.levelState().cameraRenderState.orientation) }
//?} elif <1.21.2 {
/*		WorldRenderEvents.AFTER_ENTITIES.register { draw(it.matrixStack()!!, it.consumers()!!, it.camera().position, it.camera().rotation()) }
*///?} else {
/*		WorldRenderEvents.BEFORE_ENTITIES.register { draw(it.matrices(), it.commandQueue(), it.worldState().cameraRenderState.pos, it.worldState().cameraRenderState.orientation) }
*///?}
	}

	override fun started() = Music.acquire()

	override fun stopped() {
		Music.release()
		Singer.forget()
		clear()
		words.clear()
		eyes = null
	}

	private fun clear() {
		sung = null
		cues = emptyList()
		next = 0
	}

	override fun tick() {
		val now = System.currentTimeMillis()
		words.removeIf { now > it.leaves + LEAVING }
		val lyrics = Singer.lyrics()
		val position = Singer.position(offset.get())
		val line = if (lyrics == null || mc.player == null) -1 else lyrics.at(position)
		if (line < 0) {
			for (word in words) word.leaves = min(word.leaves, now)
			return clear()
		}
		if (sung?.first !== lyrics || sung?.second != line) {
			sung = Pair(lyrics!!, line)
			cues = write(lyrics, line)
			next = 0
			anchor = null
			// Switched on in the middle of a long silence.
			if (cues.isNotEmpty() && position > cues.last().at + STAY) next = cues.size
		}
		// One at a time, even when several are late.
		val cue = cues.getOrNull(next) ?: return
		if (position >= cue.at && eyes != null) {
			next++
			show(cue, now)
		}
	}

	/** The words of a line, with the moment and the place of each one. Only the line has a known time: its words share it, the long ones take more. */
	private fun write(lyrics: Lyrics, line: Int): List<Cue> {
		val start = lyrics.lines[line].at
		val texts = split(lyrics.text(line))
		if (texts.isEmpty()) return emptyList()
		val until = lyrics.lines.getOrNull(line + 1)?.at ?: Long.MAX_VALUE
		val length = min((until - start) * 0.85, texts.sumOf { 180.0 + 45 * it.length })
		val total = texts.sumOf { it.length + 2 }
		val chance = Random(lyrics.text(line).hashCode())
		val hue = hue(if (palette.get() == "own") color.get() else Music.track()?.art?.accent ?: Zenthra.UI.accent.get())
		val made = ArrayList<Cue>()
		var before = 0
		var row = 0
		var index = 0
		while (index < texts.size) {
			// Rows of one to three words.
			var end = index
			var wide = 0
			while (end < texts.size && end < index + 3 && (end == index || wide + mc.font.width(texts[end]) <= WIDE)) wide += mc.font.width(texts[end++]) + SPACE
			var left = -(wide - SPACE) / 2.0 + if (tilted.get()) chance.nextDouble(-14.0, 14.0) else 0.0
			for (i in index until end) {
				val words = Component.literal(texts[i]).visualOrderText
				val across = mc.font.width(words)
				val zoom = if (tilted.get()) chance.nextDouble(0.8, 1.25).toFloat() else 1f
				val part = if (gradient.get() && texts.size > 1) i / (texts.size - 1f) else 0f
				made += Cue(words, across / 2f, start + (length * before / total).toLong(), row, (left + across / 2.0) * SCALE,
					(1 - row % ROWS) * HIGH + if (tilted.get()) chance.nextDouble(-0.12, 0.12) else 0.0, zoom, Mth.hsvToRgb(Mth.positiveModulo(hue.first + part * SPREAD, 1f), hue.second, hue.third) and 0xFFFFFF)
				left += across + SPACE
				before += texts[i].length + 2
			}
			index = end
			row++
		}
		return made
	}

	/** Japanese and Chinese have no spaces: a few letters at a time. */
	private fun split(line: String): List<String> = (if (capitals.get()) line.uppercase(Locale.ROOT) else line).split(' ', '\u3000').filter { it.isNotBlank() }
		.flatMap { word -> if (word.length > 4 && word.any { it.code in 0x2E80..0x9FFF }) word.chunked(4) else listOf(word) }

	private fun show(cue: Cue, now: Long) {
		// Three rows, then the place is free for the next ones: the words are always read downwards.
		for (word in words) if (word.cue !in cues || word.cue.row / ROWS != cue.row / ROWS) word.leaves = min(word.leaves, now)
		val place = anchor?.takeIf { seen(it) } ?: aim().also { anchor = it }
		val x = cue.x * size.get() * place.zoom
		val at = place.at.add(cos(place.turn) * x, cue.y * size.get() * place.zoom, -sin(place.turn) * x)
		val turn = Quaternionf().rotationY(place.turn)
		if (tilted.get()) {
			// Turned on one side, never quite in front: the relief shows.
			val side = Random.nextDouble(0.2, 0.42) * if (cue.x < 0) 1 else -1
			turn.rotateY(side.toFloat()).rotateX(-0.22f).rotateZ(Random.nextDouble(-0.14, 0.14).toFloat())
		}
		words += Word(cue, at, turn, (SCALE * size.get() * place.zoom).toFloat() * cue.zoom, now, now + STAY)
		if (notes.get()) {
			// Behind the word, not in front of it.
			val behind = at.add(at.subtract(eyes!!).normalize().scale(1.2))
			mc.level?.addParticle(ParticleTypes.NOTE, behind.x, behind.y + 0.4 * size.get(), behind.z, Random.nextInt(25) / 24.0, 0.0, 0.0)
		}
	}

	private fun seen(place: Anchor): Boolean {
		val eyes = eyes ?: return false
		val away = place.at.subtract(eyes)
		val far = away.length()
		return far > 1.5 && far < distance.get() * 3 && (away.x * look.x + away.z * look.z) / far > 0.6
	}

	/** In front of the eyes, ahead of a player who runs or flies, before the first wall. */
	private fun aim(): Anchor {
		val eyes = eyes!!
		val flat = max(1e-4f, sqrt(look.x * look.x + look.z * look.z))
		val rise = look.y.coerceIn(-0.1f, 0.6f).toDouble()
		val level = sqrt(1 - rise * rise)
		val towards = Vec3(look.x / flat * level, rise, look.z / flat * level)
		val speed = mc.player!!.deltaMovement
		val lead = ((speed.x * towards.x + speed.z * towards.z) * 14).coerceIn(0.0, 25.0)
		var far = distance.get() + lead
		var zoom = 1.0
		val wall = mc.level!!.clip(ClipContext(eyes, eyes.add(towards.scale(far + 0.5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player!!))
		if (wall.type != HitResult.Type.MISS) {
			far = max(1.6, wall.location.distanceTo(eyes) - 0.5)
			zoom = min(1.0, far / distance.get())
		}
		return Anchor(eyes.add(towards.scale(far)).add(0.0, 0.35 * zoom, 0.0), atan2(-look.x, -look.z), zoom)
	}

	private fun draw(pose: PoseStack, out: SubmitNodeCollector, camera: Vec3, turned: Quaternionf) {
		if (!enabled()) return
		eyes = camera
		look.set(0f, 0f, -1f).rotate(turned)
		if (words.isEmpty() || Hud.hidden() || StepBack.hides()) return
		val now = System.currentTimeMillis()
		for (word in words) {
			val age = (now - word.born).toFloat()
			val gone = ((now - word.leaves) / LEAVING.toFloat()).coerceIn(0f, 1f)
			val alpha = (255 * (1 - gone)).toInt()
			// The game shows a nearly invisible text as a full one.
			if (alpha < 8) continue
			val scale = word.scale * pop(min(1f, age / ARRIVING))
			val lift = 0.04 * sin(age / 1000.0 * PI) + 0.5 * gone * gone
			pose.pushPose()
			pose.translate((word.at.x - camera.x).toFloat(), (word.at.y - camera.y + lift).toFloat(), (word.at.z - camera.z).toFloat())
			pose.rotateAround(word.turn, 0f, 0f, 0f)
			pose.scale(scale, -scale, scale)
			// The front first: what is behind it is then left out, even while it fades.
			layer(pose, out, word, alpha, word.cue.ink)
			val layers = (depth.get() * 3).toInt()
			for (i in 1..layers) {
				pose.translate(0f, 0f, -1 / 3f)
				layer(pose, out, word, alpha, dark(word.cue.ink))
			}
			pose.popPose()
		}
	}

	private fun layer(pose: PoseStack, out: SubmitNodeCollector, word: Word, alpha: Int, ink: Int) =
//? if >1.21.1 {
		out.submitText(pose, -word.cue.half, -4f, word.cue.text, false, Font.DisplayMode.NORMAL, FULL_LIGHT, alpha shl 24 or ink, 0, 0)
//?} else {
/*		mc.font.drawInBatch(word.cue.text, -word.cue.half, -4f, alpha shl 24 or ink, false, pose.last().pose(), out, Font.DisplayMode.NORMAL, 0, FULL_LIGHT)
*///?}

	private fun dark(ink: Int) = ((ink shr 16 and 255) / 4 shl 16) or ((ink shr 8 and 255) / 4 shl 8) or ((ink and 255) / 4)

	/** From 0 to 1, a little further on the way. */
	private fun pop(t: Float): Float = 1 + 2.7f * (t - 1) * (t - 1) * (t - 1) + 1.7f * (t - 1) * (t - 1)

	/** Hue, saturation and brightness, strong enough to be read. Grey covers take Zenthra's colour. */
	private fun hue(argb: Int): Triple<Float, Float, Float> {
		val r = (argb shr 16 and 255) / 255f
		val g = (argb shr 8 and 255) / 255f
		val b = (argb and 255) / 255f
		val high = maxOf(r, g, b)
		val range = high - minOf(r, g, b)
		val own = palette.get() == "own"
		if (range < 0.08f) return if (own) Triple(0f, 0f, high) else Triple(0.72f, 0.63f, 0.96f)
		val hue = when (high) {
			r -> (g - b) / range
			g -> 2 + (b - r) / range
			else -> 4 + (r - g) / range
		} / 6
		return if (own) Triple(hue, range / high, high) else Triple(hue, max(0.6f, range / high), max(0.9f, high))
	}

	private companion object {
		const val SCALE = 0.06
		const val HIGH = 0.8
		const val ROWS = 3
		const val WIDE = 66
		const val SPACE = 9
		const val SPREAD = 0.17f
		const val STAY = 4500L
		const val ARRIVING = 260f
		const val LEAVING = 450L
		const val FULL_LIGHT = 0xF000F0
	}
}
