package client.zenthra.lobby

import kotlin.math.min
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.player.PlayerModel

private val STILL = emptyArray<FloatArray>()
private const val RADIANS = (Math.PI / 180).toFloat()

/**
 * What the player of the scenery does with their arms and legs, added to the game's own pose.
 * Each limb: moment in seconds, then degrees around x and z. From PolyPlus' entrance.animation.json.
 */
enum class Move(@JvmField val length: Float, private val loops: Boolean, private val rightArm: Array<FloatArray>, private val leftArm: Array<FloatArray>, private val rightLeg: Array<FloatArray>, private val leftLeg: Array<FloatArray>) {
	WAVE(1.78f, false,
		arrayOf(
			floatArrayOf(0f, 0f, 0f),
			floatArrayOf(0.1f, 4f, -1f),
			floatArrayOf(0.3f, -140f, -14f),
			floatArrayOf(0.4f, -157f, -31f),
			floatArrayOf(0.57f, -150f, -6f),
			floatArrayOf(0.74f, -155f, -28f),
			floatArrayOf(0.9f, -149f, -9f),
			floatArrayOf(1.05f, -152f, -23f),
			floatArrayOf(1.16f, -146f, -15f),
			floatArrayOf(1.38f, -22f, -5f),
			floatArrayOf(1.48f, 5f, 0f),
			floatArrayOf(1.58f, 0f, 0f),
		), arrayOf(
			floatArrayOf(0f, 0f, 0f),
			floatArrayOf(0.18f, 3f, 1f),
			floatArrayOf(0.5f, -4f, -3.2f),
			floatArrayOf(0.8f, -2f, -2.4f),
			floatArrayOf(1.1f, -3f, -3.4f),
			floatArrayOf(1.4f, -1f, -1.4f),
			floatArrayOf(1.6f, 1f, 0.6f),
			floatArrayOf(1.78f, 0f, 0f),
		), STILL, STILL),
	FALL(0.3f, true,
		arrayOf(
			floatArrayOf(0f, -150f, 28f),
			floatArrayOf(0.15f, -165f, 36f),
			floatArrayOf(0.3f, -150f, 28f),
		), arrayOf(
			floatArrayOf(0f, -165f, -36f),
			floatArrayOf(0.15f, -150f, -28f),
			floatArrayOf(0.3f, -165f, -36f),
		), arrayOf(
			floatArrayOf(0f, -24f, 8f),
			floatArrayOf(0.15f, 14f, 8f),
			floatArrayOf(0.3f, -24f, 8f),
		), arrayOf(
			floatArrayOf(0f, 14f, -8f),
			floatArrayOf(0.15f, -24f, -8f),
			floatArrayOf(0.3f, 14f, -8f),
		));

	fun over(seconds: Float): Boolean = !loops && seconds >= length

	fun pose(model: PlayerModel, seconds: Float) {
		val at = if (loops) seconds % length else min(seconds, length)
		add(model.rightArm, rightArm, at)
		add(model.leftArm, leftArm, at)
		add(model.rightLeg, rightLeg, at)
		add(model.leftLeg, leftLeg, at)
	}

	private fun add(part: ModelPart, keys: Array<FloatArray>, at: Float) {
		if (keys.isEmpty()) return
		var i = keys.size - 2
		while (i > 0 && keys[i][0] > at) i--
		val a = keys[i]
		val b = keys[i + 1]
		val t = ((at - a[0]) / (b[0] - a[0])).coerceIn(0f, 1f)
		val before = keys[(i - 1).coerceAtLeast(0)]
		val after = keys[(i + 2).coerceAtMost(keys.size - 1)]
		part.xRot += curve(before[1], a[1], b[1], after[1], t) * RADIANS
		part.zRot += curve(before[2], a[2], b[2], after[2], t) * RADIANS
	}

	/** Catmull-Rom. */
	private fun curve(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float =
		0.5f * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (3 * p1 - p0 - 3 * p2 + p3) * t * t * t)
}
