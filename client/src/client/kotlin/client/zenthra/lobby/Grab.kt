package client.zenthra.lobby

import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.model.player.PlayerModel
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.util.Mth
import net.minecraft.util.Util
import net.minecraft.world.entity.Pose
import net.minecraft.world.phys.Vec3

private const val TICK = 0.05
private const val ROD = 0.85
private const val SWING_GRAVITY = 30.0
private const val DAMPING = 0.8
private const val SUBSTEPS = 4
private const val FOLLOW = 16.0
private const val MAX_REACH = 10.0
private const val MIN_LIFT = 0.45
private const val MAX_LIFT = 3.5
private const val DROP_GRAVITY = 32.0
private const val DROP_DEPTH = 24.0
private const val MIN_DROP_TICKS = 5
private const val HOP = 0.35
private const val HOP_PACE = 0.3
private const val NEAR = 1.5
private const val SQUASH_TICKS = 6
private const val DAZE_TICKS = 14
private const val RADIANS = (Math.PI / 180).toFloat()
private val MAX_SWING = Math.toRadians(70.0)

/** Held by the mouse the player swings; let go, they fall and go back to their place. After PolyPlus' LobbyGrab. */
class Grab(private val avatar: Avatar, private val level: ClientLevel, private val hold: Hold) : Motion(0) {
	/** On the screen, from -1 to 1: the neck, then one block to the right and one block up. */
	class Hold(@JvmField val neckX: Double, @JvmField val neckY: Double, @JvmField val perRight: Double, @JvmField val perUp: Double, @JvmField val right: Vec3)

	private val anchor = avatar.position()
	private val started = Util.getNanos()
	private var u = 0.0
	private var v = 0.0
	private var targetU = 0.0
	private var targetV = MIN_LIFT
	private var bobU = 0.0
	private var bobV = -ROD
	private var lastBobU = 0.0
	private var lastBobV = -ROD
	private var swing = 0.0
	private var lastSwing = 0.0

	private var from = anchor
	private var to = anchor
	private var falling = 0
	private var elapsed = 0
	private var squashed = 0
	/** Let go too far from their place to slide back to it. */
	private var away = false

	val held get() = falling == 0

	override fun advance(avatar: Avatar, elapsed: Long) = true

	fun aim(x: Double, y: Double) {
		targetU = ((x - hold.neckX) / hold.perRight).coerceIn(-MAX_REACH, MAX_REACH)
		targetV = ((y - hold.neckY) / hold.perUp).coerceIn(MIN_LIFT, MAX_LIFT)
	}

	fun release() {
		if (!held) return
		val rest = avatar.rest
		val at = avatar.position()
		val ground = if (hypot(at.x - rest.x, at.z - rest.z) > NEAR) Entrance.landing(level, at, DROP_DEPTH) else null
		away = ground != null
		drop(if (ground == null) rest else Vec3(at.x, ground, at.z))
	}

	private fun drop(where: Vec3) {
		from = avatar.position()
		to = where
		elapsed = 0
		squashed = 0
		val fall = ceil(sqrt(2 * max(0.0, from.y - to.y) / DROP_GRAVITY) / TICK).toInt()
		falling = maxOf(MIN_DROP_TICKS, fall, ceil(hypot(to.x - from.x, to.z - from.z) / HOP_PACE).toInt())
	}

	/** Every tick, the player being already there. */
	override fun settle(avatar: Avatar) {
		if (held) follow() else if (squashed > 0) rise() else fall()
	}

	private fun follow() {
		val fromU = u
		val fromV = v
		val share = 1 - exp(-FOLLOW * TICK)
		u += (targetU - u) * share
		v += (targetV - v) * share
		val dt = TICK / SUBSTEPS
		for (i in 1..SUBSTEPS) {
			val pivotU = Mth.lerp(i / SUBSTEPS.toDouble(), fromU, u)
			val pivotV = Mth.lerp(i / SUBSTEPS.toDouble(), fromV, v)
			val nextU = bobU + (bobU - lastBobU) * (1 - DAMPING * dt)
			val nextV = bobV + (bobV - lastBobV) * (1 - DAMPING * dt) - SWING_GRAVITY * dt * dt
			lastBobU = bobU
			lastBobV = bobV
			val angle = atan2(nextU - pivotU, pivotV - nextV).coerceIn(-MAX_SWING, MAX_SWING)
			bobU = pivotU + sin(angle) * ROD
			bobV = pivotV - cos(angle) * ROD
		}
		lastSwing = swing
		swing = atan2(bobU - u, v - bobV)
		avatar.setPos(anchor.x + hold.right.x * u, anchor.y + v, anchor.z + hold.right.z * u)
	}

	private fun fall() {
		lastSwing = swing
		swing *= 0.6
		val progress = (++elapsed / falling.toDouble()).coerceAtMost(1.0)
		val slide = progress * progress * (3 - 2 * progress)
		val hop = max(0.0, HOP - max(0.0, from.y - to.y)) * 4 * progress * (1 - progress)
		avatar.setPos(Mth.lerp(slide, from.x, to.x), Mth.lerp(progress * progress, from.y, to.y) + hop, Mth.lerp(slide, from.z, to.z))
		if (progress < 1) return
		lastSwing = 0.0
		swing = 0.0
		squashed = 1
		avatar.pose = Pose.CROUCHING
		Entrance.land(level, to, from.y - to.y)
	}

	private fun rise() {
		if (squashed++ == SQUASH_TICKS) avatar.pose = Pose.STANDING
		if (squashed <= if (away) SQUASH_TICKS + DAZE_TICKS else SQUASH_TICKS) return
		if (!away) return avatar.follow(null)
		away = false
		val home = Entrance.home(level, avatar)
		if (home == null) drop(avatar.rest) else avatar.follow(home)
	}

	/** Around the neck, where the model turns, and legs and arms kick. */
	fun pose(model: PlayerModel) {
		if (squashed > 0) return
		val partial = Minecraft.getInstance().deltaTracker.getGameTimeDeltaPartialTick(false)
		model.root().zRot -= Mth.lerp(partial.toDouble(), lastSwing, swing).toFloat()
		val seconds = (Util.getNanos() - started) / 1e9f
		val arm = sin(seconds * 830 * RADIANS) * 30
		val spread = sin(seconds * 610 * RADIANS) * 18
		val kick = sin(seconds * 1000 * RADIANS) * 32
		model.rightArm.xRot += (arm - 25) * RADIANS
		model.rightArm.zRot += (60 + spread) * RADIANS
		model.leftArm.xRot -= (arm + 25) * RADIANS
		model.leftArm.zRot -= (60 + spread) * RADIANS
		model.rightLeg.xRot += kick * RADIANS
		model.rightLeg.zRot += 5 * RADIANS
		model.leftLeg.xRot -= kick * RADIANS
		model.leftLeg.zRot -= 5 * RADIANS
	}
}
