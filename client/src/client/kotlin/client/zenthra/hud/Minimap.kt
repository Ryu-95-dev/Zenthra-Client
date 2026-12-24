package client.zenthra.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import client.zenthra.core.Place
import client.zenthra.core.Setting
import client.zenthra.ui.mc
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.multiplayer.ClientLevel
//? if <1.21.2
/*import client.zenthra.old.Old*/
import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.material.MapColor

/**
 * The surroundings seen from above, with the colours of the game's maps. Only the surface: neither caves, players nor animals,
 * which many servers forbid. A server that wants no minimap at all is obeyed.
 */
class Minimap : HudElement("minimap", Place(2, 0, -6.0, 6.0)) {
	private val shape = add(Setting.Choice("shape", "round", "square"))
	private val range = add(Setting.Slider("range", 48.0, 16.0, 96.0, 8.0))
	private val turning = add(Setting.Toggle("turning", true))
	private val north = add(Setting.Toggle("north", true))
	private val position = add(Setting.Toggle("position", false))

	private var ground = IntArray(0)
	private var heights = ShortArray(0)
	private var texture: MapTexture? = null
	/** Compose state: the element appears once the world is there. */
	private var level by mutableStateOf<ClientLevel?>(null)
	/** The block in the middle of the picture. */
	private var x = 0
	private var z = 0
	private var next = 0
	/** The picture no longer shows what is known. */
	private var stale = true
	private var refused by mutableStateOf(false)
	private var where by mutableStateOf("")

	init {
		ClientReceiveMessageEvents.GAME.register { message, _ -> if (NO_MAP in message.string) refused = true }
	}

	override val empty get() = refused || level == null

	override val framed get() = false

	private val wide get() = range.get().toInt()

	/** Blocks from the middle to the edge of the picture: a turning square shows its corners. */
	private val reach get() = wide.let { if (shape.get() == "square" && turning.get()) ceil(it * 1.42).toInt() + 1 else it }

	override fun changed() {
		super.changed()
		stale = true
	}

	override fun stopped() {
		super.stopped()
		texture?.close()
		texture = null
		level = null
		ground = IntArray(0)
		heights = ShortArray(0)
	}

	override fun tick() {
		val player = mc.player
		val now = mc.level
		if (player == null || now == null) {
			level = null
			refused = false
			return
		}
		if (refused) return
		val far = abs(player.blockX - x) > 64 || abs(player.blockZ - z) > 64
		if (now !== level || far || ground.isEmpty()) {
			ground = IntArray(RING * RING)
			heights = ShortArray(RING * RING)
			level = now
			next = 0
		}
		if (x != player.blockX || z != player.blockZ) stale = true
		x = player.blockX
		z = player.blockZ
		where = if (position.get()) "${player.blockX} / ${player.blockY} / ${player.blockZ}" else ""
		val reach = reach
		val side = 2 * reach + 1
		// A part at a time, so that a large map does not cost more per tick than a small one.
		repeat(minOf(COLUMNS, side * side)) {
			if (next >= side * side) next = 0
			look(now, x - reach + next % side, z - reach + next / side, player.blockY)
			next++
		}
		if (stale || texture?.side != side) paint(reach, side)
		stale = false
	}

	private fun at(x: Int, z: Int) = (z and RING - 1) * RING + (x and RING - 1)

	private val spot = BlockPos.MutableBlockPos()

	private fun look(level: ClientLevel, x: Int, z: Int, from: Int) {
		if (!level.hasChunk(x shr 4, z shr 4)) {
			keep(x, z, 0)
			return
		}
		var y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1
		if (level.dimensionType().hasCeiling()) {
			// Under a roof, as in the Nether: the ground around the player.
			y = minOf(from + 1, y)
			var up = 0
			while (up++ < 8 && !level.getBlockState(spot.set(x, y, z)).isAir) y++
		}
		val bottom = level.minY
		var state: BlockState = level.getBlockState(spot.set(x, y, z))
		var color = state.getMapColor(level, spot)
		while (color === MapColor.NONE && y > bottom) {
			state = level.getBlockState(spot.set(x, --y, z))
			color = state.getMapColor(level, spot)
		}
		heights[at(x, z)] = y.toShort()
		val shade = if (!state.fluidState.isEmpty) {
			var deep = y
			while (deep > bottom && y - deep < 10 && !level.getBlockState(spot.set(x, deep, z)).fluidState.isEmpty) deep--
			if (y - deep < 3) MapColor.Brightness.HIGH else if (y - deep < 7) MapColor.Brightness.NORMAL else MapColor.Brightness.LOW
		} else {
			val before = heights[at(x, z - 1)].toInt()
			if (y > before) MapColor.Brightness.HIGH else if (y < before) MapColor.Brightness.LOW else MapColor.Brightness.NORMAL
		}
		keep(x, z, if (color === MapColor.NONE) 0 else color.calculateARGBColor(shade))
	}

	private fun keep(x: Int, z: Int, color: Int) {
		val at = at(x, z)
		if (ground[at] != color) stale = true
		ground[at] = color
	}

	private fun paint(reach: Int, side: Int) {
		val drawn = texture?.takeIf { it.side == side } ?: run {
			texture?.close()
			MapTexture("minimap", side).also { texture = it }
		}
		val circle = shape.get() == "round"
		val nothing = paper or (0xFF shl 24)
		val edge = (reach + 0.5) * (reach + 0.5)
		for (row in 0 until side) for (column in 0 until side) {
			val dx = column - reach
			val dz = row - reach
			val color = if (circle && dx * dx + dz * dz > edge) 0 else ground[at(x + dx, z + dz)].let { if (it == 0) nothing else it }
			drawn.image.setPixel(column, row, color)
		}
		drawn.upload()
	}

	override fun under(g: GuiGraphicsExtractor) {
		val drawn = texture ?: return
		val player = mc.player ?: return
		if (empty) return
		val part = mc.deltaTracker.getGameTimeDeltaPartialTick(false)
		val seen = player.getPosition(part)
		val unit = size.get().toFloat() * Hud.scale
		val half = SIDE * unit / 2
		val left = bounds.left / Hud.unit
		val top = bounds.top / Hud.unit
		// Under the line around it, never past it.
		val inside = half - 1.5f * unit
		val zoom = inside / (wide + 0.5f)
		val square = shape.get() == "square"
		if (square) g.enableScissor((left + half - inside).roundToInt(), (top + half - inside).roundToInt(), (left + half + inside).roundToInt(), (top + half + inside).roundToInt())
		g.pose().pushMatrix()
		g.pose().translate(left + half, top + half)
		if (turning.get()) g.pose().rotate(angle(player.getViewYRot(part)))
		g.pose().scale(zoom, zoom)
		g.pose().translate((x - seen.x).toFloat(), (z - seen.z).toFloat())
		val reach = drawn.side / 2
//? if >1.21.1 {
		g.blit(drawn.id, -reach, -reach, reach + 1, reach + 1, 0f, 1f, 0f, 1f)
//?} else {
/*		Old.picture(g, drawn.id, -reach, -reach, reach + 1, reach + 1, -1)
*///?}
		g.pose().popMatrix()
		if (square) g.disableScissor()
	}

	override fun over(g: GuiGraphicsExtractor) {
		val player = mc.player ?: return
		if (empty || texture == null) return
		val yaw = player.getViewYRot(mc.deltaTracker.getGameTimeDeltaPartialTick(false))
		val unit = size.get().toFloat() * Hud.scale
		g.nextStratum()
		g.pose().pushMatrix()
		g.pose().translate(bounds.left / Hud.unit, bounds.top / Hud.unit)
		g.pose().scale(unit, unit)
		g.pose().translate(SIDE / 2f, SIDE / 2f)
		if (north.get()) {
			val turn = if (turning.get()) angle(yaw) else 0f
			val x = sin(turn)
			val y = -cos(turn)
			val away = (SIDE / 2f - 8) / if (shape.get() == "round") 1f else maxOf(abs(x), abs(y))
			g.pose().pushMatrix()
			g.pose().translate(x * away, y * away)
			g.text(mc.font, "N", -mc.font.width("N") / 2, -4, ink, true)
			g.pose().popMatrix()
		}
		if (!turning.get()) g.pose().rotate((yaw - 180) * Mth.DEG_TO_RAD)
		g.pose().scale(0.5f, 0.5f)
		arrow(g, 1, 0xB0000000.toInt())
		arrow(g, 0, ink)
		g.pose().popMatrix()
	}

	/** Points to the top. */
	private fun arrow(g: GuiGraphicsExtractor, around: Int, color: Int) {
		for (row in 0 until 9) {
			val wide = row / 2 + around
			g.fill(-wide - 1, row - 6 - around, wide + 1, row - 5 + around, color)
		}
	}

	/** Puts what the player looks at on top. */
	private fun angle(yaw: Float) = (PI - yaw * PI / 180).toFloat()

	@Composable
	override fun Content(demo: Boolean) {
		val outline = if (shape.get() == "round") CircleShape else RoundedCornerShape(radius.get().coerceAtMost(6.0).dp)
		val line = Color(this.line).takeIf { it.alpha > 0 } ?: Color(0xFF18181C)
		Column(horizontalAlignment = Alignment.CenterHorizontally) {
			Box(Modifier.size(SIDE.dp).then(if (demo) Modifier.background(Color(0xFF5E8C3A), outline) else Modifier).border(2.dp, line, outline), contentAlignment = Alignment.Center) { if (demo) Words("N") }
			if (position.get()) Box(Modifier.padding(top = 3.dp).frame().padding(horizontal = 4.dp, vertical = 2.dp)) { Words(where.ifEmpty { "128 / 64 / -32" }, scale = 0.85f) }
		}
	}

	private companion object {
		const val SIDE = 84
		/** More than the widest picture, and a power of two. */
		const val RING = 512
		const val COLUMNS = 2048
		/** What servers send to the minimap mods to have none, as Xaero's Minimap reads it. */
		const val NO_MAP = "§n§o§m§i§n§i§m§a§p"
	}
}
