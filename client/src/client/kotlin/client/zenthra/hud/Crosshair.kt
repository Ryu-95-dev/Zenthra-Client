package client.zenthra.hud

import client.zenthra.core.Module
import client.zenthra.core.Setting
import client.zenthra.ui.mc
import net.minecraft.client.AttackIndicatorStatus
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.entity.LivingEntity
import kotlin.math.max
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The player's own crosshair, in place of the game's. Only drawn: it helps with nothing else. */
class Crosshair : Module("crosshair", Category.VISUAL, false) {
	private val shape = add(Setting.Choice("shape", "cross", "t", "dot", "circle", "square", "drawn"))
	/** Drawn by the player: one dot is as wide as the thickness. */
	val drawing = add(Setting.Drawing("drawing", SIDE, List(SIDE * SIDE) { if ((it % SIDE == SIDE / 2) != (it / SIDE == SIDE / 2) && abs(it % SIDE - SIDE / 2) + abs(it / SIDE - SIDE / 2) in 2..5) '#' else '.' }.joinToString("")))
	val custom get() = shape.get() == "drawn"
	private val color = add(Setting.Color("color", 0xFFFFFFFF.toInt()))
	private val length = add(Setting.Slider("length", 4.0, 1.0, 12.0, 0.5))
	private val thickness = add(Setting.Slider("thickness", 1.0, 0.5, 4.0, 0.5))
	private val gap = add(Setting.Slider("gap", 2.0, 0.0, 8.0, 0.5))
	private val dot = add(Setting.Toggle("dot", false))
	private val outline = add(Setting.Toggle("outline", true))
	private val onEntity = add(Setting.Toggle("on_entity", false))
	private val entityColor = add(Setting.Color("entity_color", 0xFFFF5555.toInt()))

	/** A drawing has neither length nor gap. */
	override fun useful(): List<Setting<*>> = if (custom) settings().filter { it !== length && it !== gap } else settings()

	/** A filled rectangle, in real pixels. */
	class Part(val left: Int, val top: Int, val right: Int, val bottom: Int, val color: Int)

	private var drawn: List<Part>? = null
	private var unit = 0f
	private var width = 0
	private var height = 0
	private var ink = 0

	override fun changed() {
		drawn = null
	}

	/** Computed again only when something changed. */
	fun draw(g: GuiGraphicsExtractor) {
		if (!mc.options.cameraType.isFirstPerson) return
		val window = mc.window
		val now = if (onEntity.get() && (mc.crosshairPickEntity as? LivingEntity)?.isAlive == true) entityColor.get() else color.get()
		if (drawn == null || unit != window.guiScale.toFloat() || width != window.width || height != window.height || ink != now) {
			unit = window.guiScale.toFloat()
			width = window.width
			height = window.height
			ink = now
			drawn = shapes(unit, width, height, ink)
		}
		g.pose().pushMatrix()
		g.pose().scale(1 / unit, 1 / unit)
		for (part in drawn!!) g.fill(part.left, part.top, part.right, part.bottom, part.color)
		indicator(g)
		g.pose().popMatrix()
	}

	/** The game's own indicator is part of its crosshair. */
	private fun indicator(g: GuiGraphicsExtractor) {
		val ready = mc.player?.getAttackStrengthScale(0f) ?: 1f
		if (mc.options.attackIndicator().get() != AttackIndicatorStatus.CROSSHAIR || ready >= 1) return
		fun pixels(value: Double) = (value * unit).roundToInt()
		val whole = pixels(16.0)
		val top = height / 2 + if (custom) SIDE * max(1, pixels(thickness.get())) / 2 + pixels(2.0) else pixels(thickness.get() / 2 + gap.get() + length.get() + 4)
		val left = (width - whole) / 2
		g.fill(left, top, left + whole, top + pixels(1.0), 0x80000000.toInt())
		g.fill(left, top, left + (whole * ready).roundToInt(), top + pixels(1.0), ink)
	}

	/** {@code unit}: pixels in one unit of the settings. */
	fun shapes(unit: Float, width: Int, height: Int, ink: Int = color.get()): List<Part> {
		fun pixels(value: Double) = (value * unit).roundToInt()
		val thick = max(1, pixels(thickness.get()))
		val long = max(1, pixels(length.get()))
		val space = pixels(gap.get())
		val x = (width - thick) / 2
		val y = (height - thick) / 2
		val parts = ArrayList<Part>()
		fun part(left: Int, top: Int, w: Int, h: Int) {
			parts += Part(left, top, left + w, top + h, ink)
		}
		when (shape.get()) {
			"cross", "t" -> {
				part(x - space - long, y, long, thick)
				part(x + thick + space, y, long, thick)
				part(x, y + thick + space, thick, long)
				if (shape.get() == "cross") part(x, y - space - long, thick, long)
			}
			"square" -> {
				val side = 2 * (long + space) + thick
				val left = x - space - long
				val top = y - space - long
				part(left, top, side, thick)
				part(left, top + side - thick, side, thick)
				part(left, top + thick, thick, side - 2 * thick)
				part(left + side - thick, top + thick, thick, side - 2 * thick)
			}
			"drawn" -> {
				val left = (width - SIDE * thick) / 2
				val top = (height - SIDE * thick) / 2
				for (row in 0 until SIDE) {
					var from = 0
					while (from < SIDE) {
						var to = from
						while (to < SIDE && drawing.filled(to, row)) to++
						if (to > from) part(left + from * thick, top + row * thick, (to - from) * thick, thick)
						from = to + 1
					}
				}
			}
			"circle" -> circle(x + thick / 2, y + thick / 2, long + space, thick, ::part)
		}
		if (dot.get() || shape.get() == "dot") part(x, y, thick, thick)
		if (!outline.get()) return parts
		val line = max(1, (unit / 2).roundToInt())
		val dark = (ink ushr 25) shl 24
		return parts.map { Part(it.left - line, it.top - line, it.right + line, it.bottom + line, dark) } + parts
	}

	/** Row by row, each part of the ring once. */
	private fun circle(x: Int, y: Int, radius: Int, thick: Int, part: (Int, Int, Int, Int) -> Unit) {
		val inner = radius - thick
		for (row in -radius..radius) {
			val out = sqrt(((radius + 0.5) * (radius + 0.5) - row * row).coerceAtLeast(0.0)).toInt()
			val hole = if (abs(row) > inner) -1 else sqrt(((inner + 0.5) * (inner + 0.5) - row * row).coerceAtLeast(0.0)).toInt()
			if (hole < 0) part(x - out, y + row, 2 * out + 1, 1)
			else {
				part(x - out, y + row, out - hole, 1)
				part(x + hole + 1, y + row, out - hole, 1)
			}
		}
	}

	companion object {
		const val SIDE = 15
	}
}
