package client.zenthra.lobby

import java.util.Random
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.util.Mth
import net.minecraft.world.entity.Pose
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext

/** How the player comes into the scenery. After PolyPlus' LobbyEntrance. */
abstract class Motion(@JvmField val startTick: Long) {
	open fun begin(avatar: Avatar) = Unit

	abstract fun advance(avatar: Avatar, elapsed: Long): Boolean

	open fun settle(avatar: Avatar) = Unit
}

class Route(private val points: List<Vec3>, val climbs: Int = 0) {
	private val lengths = points.zipWithNext { a, b -> hypot(b.x - a.x, b.z - a.z) }
	val length = lengths.sum()
	val start: Vec3 = points.first()

	fun at(distance: Double): Vec3 {
		var left = distance
		for ((index, segment) in lengths.withIndex()) {
			if (left <= segment && segment > 0.0) return points[index].lerp(points[index + 1], left / segment)
			left -= segment
		}
		return points.last()
	}

	fun nearest(pos: Vec3): Double {
		var best = 0.0
		var bestGap = Double.MAX_VALUE
		var start = 0.0
		for ((index, segment) in lengths.withIndex()) {
			val a = points[index]
			val b = points[index + 1]
			val t = if (segment > 0.0) (((pos.x - a.x) * (b.x - a.x) + (pos.z - a.z) * (b.z - a.z)) / (segment * segment)).coerceIn(0.0, 1.0) else 0.0
			val gap = hypot(a.x + (b.x - a.x) * t - pos.x, a.z + (b.z - a.z) * t - pos.z)
			if (gap < bestGap) {
				bestGap = gap
				best = start + segment * t
			}
			start += segment
		}
		return best
	}

	fun heading(distance: Double): Float {
		val from = at(distance)
		val to = at(min(distance + LOOKAHEAD, length))
		if (hypot(to.x - from.x, to.z - from.z) < 0.01) return yawBetween(points[points.size - 2], points.last())
		return yawBetween(from, to)
	}

	private fun yawBetween(from: Vec3, to: Vec3): Float = Math.toDegrees(atan2(-(to.x - from.x), to.z - from.z)).toFloat()

	companion object {
		private const val LOOKAHEAD = 1.4
	}
}

/** {@code back}: already in the scenery, they only turn round. */
private class RunIn(start: Long, private val level: ClientLevel, private val route: Route, private val back: Boolean = false) : Motion(start) {
	private var travelled = 0.0
	private var speed = 0.0
	private var yaw = 0f
	private var lift = 0.0
	private var stuck = 0
	private var arrived = false
	private var windup = 0
	private var aim: Vec3? = null
	private var jumps = 0

	override fun begin(avatar: Avatar) {
		yaw = if (back) avatar.yBodyRot else route.heading(0.0)
		avatar.place(route.start, yaw)
	}

	override fun advance(avatar: Avatar, elapsed: Long): Boolean {
		if (arrived) return true
		val from = avatar.position()
		val rest = avatar.rest
		val routeDone = route.length - travelled <= 0.01
		if (windup == 0 && aim == null && jumps < MAX_JUMPS && avatar.onGround()) {
			val step = if (routeDone) rest.takeIf { it.y - from.y > avatar.maxUpStep() && !near(from, rest) } else stepAhead(avatar, from)
			if (step != null) {
				windup = WINDUP_TICKS
				aim = step
				jumps++
			}
		}
		val target = aim
		val to = when {
			windup > 0 -> {
				speed = 0.0
				if (--windup > 0) from else {
					lift = avatar.leap()
					toward(avatar, from, target ?: rest, JUMP_SPEED)
				}
			}
			target != null -> toward(avatar, from, target, JUMP_SPEED).also {
				if (avatar.onGround() && lift <= 0.0) {
					aim = null
					travelled = route.nearest(it)
					speed = LANDING_SPEED
				}
			}
			routeDone && !near(from, rest) -> toward(avatar, from, rest, min(Entrance.RUN_SPEED, max(hypot(rest.x - from.x, rest.z - from.z) * SETTLE_RATE, SETTLE_CREEP)))
			else -> running(avatar, from)
		}
		val progress = hypot(to.x - from.x, to.z - from.z)
		val busy = windup > 0 || aim != null
		val moving = !routeDone || !near(to, rest)
		stuck = if (moving && progress < STALL && !busy) stuck + 1 else 0
		val going = moving && stuck <= STUCK_TICKS
		val wanted = when {
			target != null -> yawTo(from, target)
			routeDone && going -> yawTo(from, rest)
			going -> route.heading(travelled)
			else -> avatar.restYaw
		}
		yaw += Mth.wrapDegrees(wanted - yaw).coerceIn(-TURN_RATE, TURN_RATE)
		avatar.place(to, yaw)
		avatar.stride(if (moving && windup == 0) Vec3(to.x - from.x, 0.0, to.z - from.z) else null)
		if (busy || going || !avatar.onGround() || abs(Mth.wrapDegrees(avatar.restYaw - yaw)) > TURN_DONE) return false
		avatar.place(avatar.rest, avatar.restYaw)
		arrived = true
		return false
	}

	private fun near(at: Vec3, rest: Vec3): Boolean = hypot(rest.x - at.x, rest.z - at.z) <= ARRIVE_REACH && abs(rest.y - at.y) <= ARRIVE_RISE

	private fun yawTo(from: Vec3, to: Vec3): Float =
		if (hypot(to.x - from.x, to.z - from.z) < 0.01) yaw else Math.toDegrees(atan2(-(to.x - from.x), to.z - from.z)).toFloat()

	private fun toward(avatar: Avatar, from: Vec3, target: Vec3, pace: Double): Vec3 {
		val dx = target.x - from.x
		val dz = target.z - from.z
		val distance = hypot(dx, dz)
		val step = if (distance > 0.0) min(pace, distance) / distance else 0.0
		avatar.walk(Vec3(dx * step, lift, dz * step))
		if (avatar.verticalCollision) lift = 0.0
		lift = (lift - avatar.gravity) * DRAG
		return avatar.position()
	}

	private fun running(avatar: Avatar, from: Vec3): Vec3 {
		val remaining = route.length - travelled
		speed = min(speed + ACCELERATION, min(Entrance.RUN_SPEED, remaining * BRAKE + CREEP))
		val target = min(route.length, travelled + speed)
		val pursuit = route.at(min(route.length, travelled + max(speed, PURSUIT)))
		val to = toward(avatar, from, pursuit, max(speed, CREEP))
		travelled = route.nearest(to).coerceIn(travelled, target)
		return to
	}

	private fun stepAhead(avatar: Avatar, from: Vec3): Vec3? {
		var feet = from.y
		var ahead = PROBE
		while (ahead <= RUN_JUMP_LEAD && travelled + ahead <= route.length) {
			val at = route.at(travelled + ahead)
			val top = level.obstacle(at.x, at.z, feet)
			if (top == null) {
				feet = level.ground(at.x, at.z, feet, LOOK_DROP) ?: return null
			} else if (top - feet <= avatar.maxUpStep() && level.obstacle(at.x, at.z, top) == null) {
				feet = top
			} else {
				val rise = top - from.y
				val room = level.obstacle(at.x, at.z, top) == null && level.obstacle(from.x, from.z, from.y, BODY_HEIGHT + rise + HEADROOM) == null
				if (rise > MAX_RISE || !room) return null
				if (rise < BRACE_RISE) {
					if (ahead <= HOP_LEAD) lift = avatar.leap()
					return null
				}
				if (speed >= RUNNING_SPEED) {
					if (ahead <= RUN_JUMP_LEAD) lift = avatar.leap()
					return null
				}
				if (ahead > JUMP_LEAD) return null
				val past = route.at(min(route.length, travelled + ahead + LANDING_REACH))
				return Vec3(Mth.floor(past.x) + 0.5, top, Mth.floor(past.z) + 0.5)
			}
			ahead += PROBE
		}
		return null
	}

	companion object {
		private const val ACCELERATION = 0.09
		private const val BRAKE = 0.3
		private const val CREEP = 0.05
		private const val TURN_RATE = 32f
		private const val TURN_DONE = 6f
		private const val DRAG = 0.98
		private const val PROBE = 0.05
		private const val LOOK_DROP = 0.5
		private const val STALL = 0.005
		private const val STUCK_TICKS = 40
		private const val JUMP_LEAD = 0.7
		private const val JUMP_SPEED = 0.16
		private const val LANDING_REACH = 0.8
		private const val ARRIVE_REACH = 0.05
		private const val SETTLE_CREEP = 0.06
		private const val SETTLE_RATE = 0.5
		private const val PURSUIT = 1.2
		private const val ARRIVE_RISE = 0.6
		private const val MAX_JUMPS = 6
		private const val BRACE_RISE = 0.9
		private const val HOP_LEAD = 0.35
		private const val RUNNING_SPEED = 0.2
		private const val LANDING_SPEED = 0.22
		private const val RUN_JUMP_LEAD = 1.0
		const val WINDUP_TICKS = 10
		const val AIR_TICKS = 10
	}
}

private const val HALF_WIDTH = 0.3
private const val BODY_HEIGHT = 1.8
private const val PLAYER_STEP = 0.6
private const val MAX_RISE = 1.2
private const val HEADROOM = 0.15
private const val SNAP = 1.0e-3

private fun ClientLevel.obstacle(x: Double, z: Double, feet: Double, height: Double = BODY_HEIGHT): Double? =
	highest(AABB(x - HALF_WIDTH, feet + SNAP, z - HALF_WIDTH, x + HALF_WIDTH, feet + height, z + HALF_WIDTH))

private fun ClientLevel.ground(x: Double, z: Double, feet: Double, depth: Double): Double? =
	highest(AABB(x - HALF_WIDTH, feet - depth, z - HALF_WIDTH, x + HALF_WIDTH, feet + SNAP, z + HALF_WIDTH))

private fun ClientLevel.highest(box: AABB): Double? {
	//? if > 1.8.9 {
	return getBlockCollisions(null, box).flatMap { it.toAabbs() }.filter { it.intersects(box) }.maxOfOrNull { it.maxY }
	//?} else {
	/*return getBlockCollisions(box).maxOfOrNull { it.maxY }
	*///?}
}

private class DropIn(start: Long, private val level: ClientLevel, private val height: Double) : Motion(start) {
	private var fall = START_FALL
	private var offset = height
	private var crouching = 0

	override fun begin(avatar: Avatar) {
		avatar.place(avatar.rest.add(0.0, offset, 0.0), avatar.restYaw)
		avatar.play(Move.FALL)
	}

	override fun advance(avatar: Avatar, elapsed: Long): Boolean {
		fall += GRAVITY
		offset -= fall
		if (offset > 0.0) {
			avatar.place(avatar.rest.add(0.0, offset, 0.0), avatar.restYaw)
			return false
		}
		avatar.place(avatar.rest, avatar.restYaw)
		avatar.play(null)
		avatar.pose = Pose.CROUCHING
		crouching = CROUCH_TICKS
		Entrance.land(level, avatar.rest, height)
		return true
	}

	override fun settle(avatar: Avatar) {
		if (crouching <= 0 || --crouching > 0) return
		avatar.pose = Pose.STANDING
		avatar.play(Move.WAVE)
	}

	companion object {
		private const val START_FALL = 1.1
		private const val GRAVITY = 0.16
		private const val CROUCH_TICKS = 7
	}
}

object Entrance {
	data class View(val camera: Vec3, val look: Vec3, val right: Vec3, val up: Vec3, val tanHalf: Double, val aspect: Double)

	const val RUN_SPEED = 0.27
	private const val MAX_FALL = 24.0

	private const val FIRST_TICK = 24L
	private const val FIRST_STOP_TICK = 46L
	private const val STAGGER_TICKS = 5L
	private const val STOP_MARGIN_TICKS = 6L
	private const val MIN_ROUTE_STEPS = 7
	private const val MAX_ROUTE_STEPS = 16
	private const val SEARCH_LIMIT = 2400
	private const val WALK_LIMIT = 6000
	private const val START_GAP = 3
	private const val FRAME_PAD = 1.02
	private const val SLOT_CLEARANCE = 0.85
	private const val LINE_STEP = 0.3
	private const val MAX_DROP = 1.6
	private const val LEVEL_MATCH = 0.01
	private const val DROP_HEIGHT = 15

	private const val SAFE_FALL = 3.0
	private const val LANDING_PARTICLES = 150.0
	private const val LANDING_BASE = 0.2
	private const val LANDING_SPAN = 15.0
	private const val LANDING_CAP = 2.5
	private const val LANDING_SPEED = 0.15

	private val VIEW_TIMES = listOf(1.1, 1.8, 2.6, 5.0)
	private val BODY_HEIGHTS = listOf(0.2, 1.0, 1.8)

	/** Chooses how the player comes: running from where the camera cannot see, or from the sky. */
	@JvmStatic
	fun plan(level: ClientLevel, avatar: Avatar, viewAt: java.util.function.DoubleFunction<View>) {
		val route = Planner(level, viewAt).fromCover(avatar)
		if (route == null) {
			avatar.begin(DropIn(FIRST_TICK, level, headroom(level, avatar.rest)))
		} else {
			val ticks = (route.length / RUN_SPEED).toLong() + STOP_MARGIN_TICKS + route.climbs * (RunIn.WINDUP_TICKS + RunIn.AIR_TICKS)
			avatar.begin(RunIn((FIRST_STOP_TICK - ticks).coerceAtLeast(FIRST_TICK), level, route))
		}
	}

	/** The way back to their place, null when there is none. */
	fun home(level: ClientLevel, avatar: Avatar): Motion? =
		Planner(level) { throw IllegalStateException() }.back(avatar)?.let { RunIn(Lobby.ticks(), level, it, true) }

	/** The ground under them, null inside a block or above nothing. */
	fun landing(level: ClientLevel, at: Vec3, depth: Double): Double? =
		if (level.obstacle(at.x, at.z, at.y) != null) null else level.ground(at.x, at.z, at.y, depth)

	private fun headroom(level: ClientLevel, feet: Vec3): Double {
		val base = BlockPos.containing(feet)
		val blocked = (2..DROP_HEIGHT).firstOrNull { !level.getBlockState(base.above(it)).getCollisionShape(level, base.above(it)).isEmpty }
		return (blocked ?: DROP_HEIGHT).toDouble()
	}

	fun land(level: ClientLevel, feet: Vec3, fallen: Double) {
		val power = (fallen - SAFE_FALL).toInt()
		if (power <= 0) return
		val count = (LANDING_PARTICLES * min(LANDING_BASE + power / LANDING_SPAN, LANDING_CAP)).toInt()
		val engine = Minecraft.getInstance().particleEngine
		val random = Random()
		//? if > 1.8.9
		val particle = BlockParticleOption(ParticleTypes.BLOCK, groundState(level, feet))
		//? if = 1.8.9
		/*val state = groundState(level, feet)*/
		repeat(count) {
			val vx = random.nextGaussian() * LANDING_SPEED
			val vy = random.nextGaussian() * LANDING_SPEED
			val vz = random.nextGaussian() * LANDING_SPEED
			//? if > 1.8.9 {
			engine.createParticle(particle, feet.x, feet.y, feet.z, vx, vy, vz)
			//?} else {
			/*LobbyCompat.blockDust(engine, state, feet.x, feet.y, feet.z, vx, vy, vz)
			*///?}
		}
	}

	private fun groundState(level: ClientLevel, feet: Vec3): BlockState {
		val pos = BlockPos.containing(feet)
		val here = level.getBlockState(pos)
		return if (here.isAir) level.getBlockState(pos.below()) else here
	}

	@JvmStatic
	fun view(camera: Vec3, yaw: Double, pitch: Double, fov: Float, aspect: Double): View {
		val yawRad = Math.toRadians(yaw)
		val pitchRad = Math.toRadians(pitch)
		val look = Vec3(-sin(yawRad) * cos(pitchRad), -sin(pitchRad), cos(yawRad) * cos(pitchRad))
		val right = Vec3(-cos(yawRad), 0.0, -sin(yawRad))
		return View(camera, look, right, right.cross(look), tan(Math.toRadians(fov / 2.0)), aspect)
	}

	private class Planner(
		private val level: ClientLevel,
		viewAt: java.util.function.DoubleFunction<View>,
	) {
		private val views by lazy { VIEW_TIMES.map { viewAt.apply(it) } }
		private val walkable = HashMap<BlockPos, Boolean>()
		private val cover = HashMap<BlockPos, Boolean>()

		fun fromCover(avatar: Avatar): Route? {
			val cells = search(avatar) { cell, steps -> steps >= MIN_ROUTE_STEPS && hidden(cell) } ?: return null
			return route(cells, avatar)
		}

		fun back(avatar: Avatar): Route? {
			val here = avatar.position()
			val feet = BlockPos.containing(here.x, here.y + 0.6, here.z)
			val cells = search(avatar) { cell, _ -> cell == feet } ?: return null
			return if (cells.size < 2) null else route(cells, avatar, here)
		}

		private fun search(avatar: Avatar, found: (BlockPos, Int) -> Boolean): List<BlockPos>? {
			val origin = BlockPos.containing(avatar.rest.x, avatar.rest.y + 0.6, avatar.rest.z)
			val parents = HashMap<BlockPos, BlockPos>()
			val depth = hashMapOf(origin to 0)
			val queue = ArrayDeque(listOf(origin))
			var visited = 0
			while (queue.isNotEmpty() && visited++ < SEARCH_LIMIT) {
				val cell = queue.removeFirst()
				val steps = depth.getValue(cell)
				if (found(cell, steps)) return generateSequence(cell) { parents[it] }.toList()
				if (steps >= MAX_ROUTE_STEPS) continue
				for (next in neighbours(cell)) {
					if (next in depth) continue
					depth[next] = steps + 1
					parents[next] = cell
					queue += next
				}
			}
			return null
		}

		private fun neighbours(cell: BlockPos): List<BlockPos> {
			val found = ArrayList<BlockPos>(4)
			for (direction in Direction.Plane.HORIZONTAL) {
				val flat = cell.relative(direction)
				listOf(flat, flat.above(), flat.below()).firstOrNull { open(it) && climbable(it, cell) }?.let(found::add)
			}
			return found
		}

		private fun climbable(from: BlockPos, to: BlockPos): Boolean {
			val base = height(from)
			val rise = height(to) - base
			if (rise <= PLAYER_STEP) return true
			return rise <= MAX_RISE && level.obstacle(from.x + 0.5, from.z + 0.5, base, BODY_HEIGHT + rise + HEADROOM) == null
		}

		private fun height(cell: BlockPos): Double {
			val below = cell.below()
			return below.y + level.getBlockState(below).getCollisionShape(level, below).max(Direction.Axis.Y)
		}

		private fun open(pos: BlockPos): Boolean = walkable.getOrPut(pos) { canStand(level, pos) }

		private fun hidden(pos: BlockPos): Boolean = cover.getOrPut(pos) {
			views.all { view -> BODY_HEIGHTS.all { height -> concealed(view, Vec3(pos.x + 0.5, pos.y + height, pos.z + 0.5)) } }
		}

		private fun concealed(view: View, point: Vec3): Boolean {
			val offset = point.subtract(view.camera)
			val depth = offset.dot(view.look)
			if (depth <= 0.1) return true
			val halfHeight = depth * view.tanHalf * FRAME_PAD
			if (abs(offset.dot(view.up)) > halfHeight || abs(offset.dot(view.right)) > halfHeight * view.aspect) return true
			return reach(level, view.camera, point) < view.camera.distanceTo(point) - 0.6
		}

		private fun route(cells: List<BlockPos>, avatar: Avatar, start: Vec3? = null): Route {
			val feet = cells.map { Vec3(it.x + 0.5, height(it), it.z + 0.5) }.toMutableList()
			if (start != null) feet[0] = start
			val pulled = arrayListOf(feet.first())
			var index = 0
			while (index < feet.size - 1) {
				var next = index + 1
				while (next + 1 < feet.size && clear(feet[index], feet[next + 1])) next++
				pulled += feet[next]
				index = next
			}
			pulled[pulled.size - 1] = avatar.rest
			val climbs = feet.zipWithNext().count { (a, c) -> c.y - a.y > PLAYER_STEP }
			return Route(pulled.distinct(), climbs)
		}

		private fun clear(from: Vec3, to: Vec3): Boolean {
			val distance = hypot(to.x - from.x, to.z - from.z)
			var travelled = 0.0
			var height: Double? = from.y
			var last = from
			while (height != null && travelled < distance + LINE_STEP) {
				val point = if (distance > 0.0) from.lerp(to, min(travelled, distance) / distance) else to
				height = walk(last, point, height)
				last = point
				travelled += LINE_STEP
			}
			return height != null && abs(height - to.y) < LEVEL_MATCH
		}

		private fun walk(from: Vec3, to: Vec3, feet: Double): Double? {
			val top = level.obstacle(to.x, to.z, feet)
			val next = top ?: level.ground(to.x, to.z, feet, MAX_DROP) ?: return null
			val rise = next - feet
			val fits = top == null || rise <= MAX_RISE && level.obstacle(to.x, to.z, top) == null &&
				(rise <= PLAYER_STEP || level.obstacle(from.x, from.z, feet, BODY_HEIGHT + rise + HEADROOM) == null)
			val dry = level.getFluidState(BlockPos.containing(to.x, next + SNAP, to.z)).isEmpty
			return next.takeIf { fits && dry }
		}
	}
}

private fun invisible(state: BlockState): Boolean = state.renderShape == RenderShape.INVISIBLE && state.fluidState.isEmpty && !state.hasBlockEntity()

private fun canStand(level: BlockGetter, pos: BlockPos): Boolean {
	val below = level.getBlockState(pos.below())
	if (invisible(below) || below.getCollisionShape(level, pos.below()).isEmpty) return false
	if (!level.getFluidState(pos.below()).isEmpty) return false
	return listOf(pos, pos.above()).all { level.getBlockState(it).getCollisionShape(level, it).isEmpty && level.getFluidState(it).isEmpty }
}

/** How far one can see from one point towards another. */
private fun reach(level: BlockGetter, from: Vec3, to: Vec3): Double {
	val hit = BlockGetter.traverseBlocks<BlockHitResult, ClipContext>(from, to, ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()), { context, pos ->
		val state = level.getBlockState(pos)
		if (invisible(state)) null else level.clipWithInteractionOverride(from, to, pos, context.getBlockShape(state, level, pos), state)
	}, { BlockHitResult.miss(to, Direction.UP, BlockPos.containing(to)) })
	return if (hit.type == HitResult.Type.MISS) from.distanceTo(to) else from.distanceTo(hit.location)
}
