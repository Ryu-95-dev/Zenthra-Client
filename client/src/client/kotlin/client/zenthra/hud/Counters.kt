package client.zenthra.hud

import client.zenthra.ui.mc
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.minecraft.client.KeyMapping
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity

/** The clicks of the last second, really made by the player: they are only counted. */
object Clicks {
	private val left = ArrayDeque<Long>()
	private val right = ArrayDeque<Long>()

	/** Name of a key or button just pressed in game. */
	@JvmStatic
	fun pressed(name: String) {
		if (isKey(mc.options.keyAttack, name)) add(left)
		if (isKey(mc.options.keyUse, name)) add(right)
	}

	private fun isKey(key: KeyMapping, name: String) = key.saveString() == name

	private fun add(clicks: ArrayDeque<Long>) {
		clicks += System.nanoTime()
		// Even when nobody asks for the count.
		if (clicks.size > 100) clicks.removeFirst()
	}

	fun left() = count(left)

	fun right() = count(right)

	private fun count(clicks: ArrayDeque<Long>): Int {
		val old = System.nanoTime() - 1_000_000_000
		while (clicks.isNotEmpty() && clicks.first() < old) clicks.removeFirst()
		return clicks.size
	}
}

/** What happened to the player's own hits, seen from what the game already shows. */
object Fights {
	private const val FORGET = 4_000_000_000L

	private var target: Entity? = null
	private var lastHit = 0L
	private var distance = 0.0
	private var waiting = false
	private var hurt = 0
	private var targetHurt = 0
	private var count = 0

	fun listen() {
		AttackEntityCallback.EVENT.register { player, level, _, entity, _ ->
			if (level.isClientSide && player === mc.player) attacked(entity)
			InteractionResult.PASS
		}
	}

	private fun attacked(entity: Entity) {
		if (entity !== target) {
			count = 0
			targetHurt = (entity as? LivingEntity)?.hurtTime ?: 0
		}
		target = entity
		waiting = true
		lastHit = System.nanoTime()
		distance = mc.hitResult?.location?.distanceTo(mc.player!!.eyePosition) ?: 0.0
	}

	fun tick() {
		val player = mc.player
		if (player == null || !recent()) {
			count = 0
			target = null
			return
		}
		// The other one hit back.
		if (player.hurtTime > hurt) count = 0
		hurt = player.hurtTime
		val hit = target as? LivingEntity ?: return
		// It only goes up when hurt again, even after a slow frame.
		if (waiting && hit.hurtTime > targetHurt) {
			waiting = false
			count++
		}
		targetHurt = hit.hurtTime
	}

	private fun recent() = target != null && System.nanoTime() - lastHit < FORGET

	val combo: Int get() = count

	/** Null: no hit lately. */
	fun reach(): Double? = if (recent()) distance else null
}
