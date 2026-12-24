package client.zenthra.emotes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.player.PlayerModel
import net.minecraft.util.Mth

private const val RADIANS = (PI / 180).toFloat()

/**
 * Where a player's limbs are. Degrees around x (forward is negative), y and z; for the arms and legs z and y are the
 * same on both sides: outwards is positive.
 */
class Limbs {
	val rightArm = FloatArray(3)
	val leftArm = FloatArray(3)
	val rightLeg = FloatArray(3)
	val leftLeg = FloatArray(3)
	val head = FloatArray(3)
	/** Off the ground, in sixteenths of a block. */
	var up = 0f
	/** The whole body, around itself then to its side; and how far the chest leans forward. */
	var spin = 0f
	var tilt = 0f
	var bow = 0f

	fun FloatArray.at(x: Float = 0f, y: Float = 0f, z: Float = 0f) {
		this[0] = x
		this[1] = y
		this[2] = z
	}

	/** {@code share}: from 0, the game's own pose, to 1. */
	fun pose(model: PlayerModel, share: Float) {
		val lean = bow * share * RADIANS
		for (part in listOf(model.head, model.body)) {
			part.y += 12 - 12 * cos(lean)
			part.z -= 12 * sin(lean)
			part.xRot += lean
		}
		for (part in listOf(model.rightArm, model.leftArm)) {
			part.y += 10 - 10 * cos(lean)
			part.z -= 10 * sin(lean)
		}
		model.head.xRot += head[0] * share * RADIANS
		model.head.yRot += head[1] * share * RADIANS
		model.head.zRot += head[2] * share * RADIANS
		turn(model.rightArm, rightArm, 1, share)
		turn(model.leftArm, leftArm, -1, share)
		turn(model.rightLeg, rightLeg, 1, share)
		turn(model.leftLeg, leftLeg, -1, share)
		val root = model.root()
		root.y -= up * share
		root.yRot += spin * RADIANS
		root.zRot += tilt * share * RADIANS
	}

	private fun turn(part: ModelPart, to: FloatArray, side: Int, share: Float) {
		part.xRot = Mth.lerp(share, part.xRot, to[0] * RADIANS)
		part.yRot = Mth.lerp(share, part.yRot, to[1] * side * RADIANS)
		part.zRot = Mth.lerp(share, part.zRot, to[2] * side * RADIANS)
	}

	/** A little figure seen from the front, for the wheel. */
	fun draw(on: DrawScope, size: Size, color: Color) {
		val unit = min(size.width, size.height) / 38
		val turned = tilt * RADIANS
		fun spot(x: Float, y: Float) = Offset(size.width / 2 + (x * cos(turned) - y * sin(turned)) * unit, size.height / 2 + (x * sin(turned) + y * cos(turned) - 9 - up) * unit)
		val lean = bow * RADIANS
		val neck = 12 - 12 * cos(lean)
		val aside = 12 * sin(lean)
		fun line(x: Float, y: Float, to: Offset) = on.drawLine(color, spot(x, y), to, unit * 4.4f, StrokeCap.Round)
		fun limb(x: Float, y: Float, turn: FloatArray, side: Int, length: Float) {
			val a = turn[0] * RADIANS
			val b = turn[1] * side * RADIANS
			val c = turn[2] * side * RADIANS
			val across = length * sin(a) * sin(b)
			val down = length * cos(a)
			line(x, y, spot(x + across * cos(c) - down * sin(c), y + across * sin(c) + down * cos(c)))
		}
		on.drawCircle(color, unit * 4.6f, spot(aside + head[2] * 0.08f, neck - 5))
		line(aside, neck + 2, spot(0f, 11f))
		limb(aside - 3.5f, neck + 2, rightArm, 1, 10f)
		limb(aside + 3.5f, neck + 2, leftArm, -1, 10f)
		limb(-2.2f, 12f, rightLeg, 1, 11f)
		limb(2.2f, 12f, leftLeg, -1, 11f)
	}
}

private fun wave(t: Float, turns: Float) = sin(t * turns * 2 * PI.toFloat())
/** From 0 to 1 and back, like a ball. */
private fun hop(t: Float, turns: Float) = abs(sin(t * turns * PI.toFloat()))

/** Zenthra's own, made for it. {@code length} in seconds, 0 to go on until the player moves; {@code still}: the moment drawn in the wheel. */
enum class Emote(val length: Float, val still: Float, val set: Limbs.(Float) -> Unit) {
	WAVE(2.6f, 0.1f, { t ->
		rightArm.at(z = 150 + wave(t, 2f) * 22)
		leftArm.at(z = 6f)
		head.at(z = -6f)
	}),
	CHEER(3f, 0.25f, { t ->
		up = hop(t, 2f) * 6
		val pump = hop(t, 2f) * 25
		rightArm.at(-165 + pump, z = 14f)
		leftArm.at(-165 + pump, z = 14f)
		rightLeg.at(z = 4f)
		leftLeg.at(z = 4f)
		head.at(-12f)
	}),
	CLAP(0f, 0f, { t ->
		val open = hop(t, 2.2f) * 28
		rightArm.at(-78f, -32 + open)
		leftArm.at(-78f, -32 + open)
		head.at(6f, wave(t, 0.5f) * 8)
	}),
	DANCE(0f, 0.12f, { t ->
		val side = wave(t, 1f)
		up = hop(t, 2f) * 2.5f
		tilt = side * 7
		rightArm.at(-20f, z = 70 + side * 60)
		leftArm.at(-20f, z = 70 - side * 60)
		rightLeg.at(side * 22, z = 6f)
		leftLeg.at(-side * 22, z = 6f)
		head.at(hop(t, 2f) * 10, side * 14, -side * 8)
	}),
	DAB(2f, 1f, { t ->
		val nod = if (t < 0.25f) t * 4 else 1f
		rightArm.at(-105 * nod, -62 * nod, 0f)
		leftArm.at(-20 * nod, z = 118 * nod)
		head.at(28 * nod, 28 * nod)
		tilt = 6 * nod
		leftLeg.at(z = 12 * nod)
	}),
	BOW(2.6f, 1.2f, { t ->
		bow = 52 * sin(min(1f, t / 2.6f) * PI.toFloat()).coerceAtMost(0.8f) / 0.8f
		rightArm.at(-bow * 1.1f, -bow)
		leftArm.at(bow * 0.5f, z = bow * 0.5f)
	}),
	JACKS(0f, 0.5f, { t ->
		val open = hop(t, 1f)
		up = hop(t, 2f) * 5
		rightArm.at(z = 8 + open * 150)
		leftArm.at(z = 8 + open * 150)
		rightLeg.at(z = open * 24)
		leftLeg.at(z = open * 24)
	}),
	SPIN(3f, 0.1f, { t ->
		val done = (t / 3).coerceIn(0f, 1f)
		spin = 360 * 4 * done * done * (3 - 2 * done)
		up = sin(done * PI.toFloat()) * 5
		rightArm.at(z = 92f)
		leftArm.at(z = 92f)
		rightLeg.at(-14f)
	}),
	FACEPALM(3f, 1f, { t ->
		rightArm.at(-128f, -34f)
		leftArm.at(z = 4f)
		head.at(22f, wave(t, 0.9f) * 12)
	}),
	ROBOT(0f, 0.1f, { t ->
		// One position held at a time, reached at once.
		val beat = floor(t * 2.5f).toInt() % 4
		val first = beat < 2
		rightArm.at(if (first) -90f else 0f, z = if (beat == 1) 40f else 4f)
		leftArm.at(if (first) 0f else -90f, z = if (beat == 3) 40f else 4f)
		head.at(y = floatArrayOf(-35f, 0f, 35f, 0f)[beat])
		tilt = if (beat % 2 == 0) 0f else if (first) 5f else -5f
		rightLeg.at(if (beat == 2) -25f else 0f)
		leftLeg.at(if (beat == 0) -25f else 0f)
	}),
	SIT(0f, 0f, { t ->
		up = -10f
		rightLeg.at(-84f, 16f)
		leftLeg.at(-84f, 16f)
		rightArm.at(24f, z = 12f)
		leftArm.at(24f, z = 12f)
		head.at(wave(t, 0.2f) * 4, wave(t, 0.12f) * 16)
	}),
	ZOMBIE(0f, 0.2f, { t ->
		val step = wave(t, 0.7f)
		rightArm.at(-88 + step * 8, 4f)
		leftArm.at(-88 - step * 8, 4f)
		rightLeg.at(step * 24)
		leftLeg.at(-step * 24)
		tilt = step * 4
		head.at(8f, z = 16f)
	});

	val id = name.lowercase()

	fun limbs(seconds: Float) = Limbs().also { it.set(seconds) }
}
