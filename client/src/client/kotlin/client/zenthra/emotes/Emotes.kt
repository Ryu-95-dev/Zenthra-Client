package client.zenthra.emotes

import client.zenthra.core.Module
import client.zenthra.core.Setting
import net.minecraft.client.CameraType
import net.minecraft.client.Minecraft
import net.minecraft.client.model.player.PlayerModel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.util.Util
import net.minecraft.world.phys.Vec3

private const val FADE = 0.2f
private const val STEP = 0.05

/** Gestures of the player of this computer. Only drawn: nothing is sent to the server, and the other players see nothing. */
object Emotes : Module("emotes", Category.VISUAL, true) {
	private val view = add(Setting.Choice("camera", "front", "back", "same"))
	private val wanted = Emote.entries.associateWith { add(Setting.Toggle(it.id, true)) }

	/** What the wheel offers. */
	val chosen: List<Emote> get() = Emote.entries.filter { wanted.getValue(it).get() }

	private var emote: Emote? = null
	private var player: LocalPlayer? = null
	private var start = 0L
	/** When it was stopped, 0 while it goes on. */
	private var end = 0L
	private var place = Vec3.ZERO
	private var before: CameraType? = null

	/** The key: opens the wheel, or stops what is being done. */
	@JvmStatic
	fun pressed() {
		if (!enabled()) return
		if (playing()) stop() else if (free()) Minecraft.getInstance().gui.setScreen(EmoteWheel())
	}

	fun playing() = emote != null && end == 0L

	private fun free(): Boolean = Minecraft.getInstance().player.let {
		it != null && it.isAlive && !it.isSpectator && !it.isPassenger && !it.isSleeping && !it.isFallFlying && !it.isSwimming && chosen.isNotEmpty()
	}

	fun play(next: Emote) {
		if (!enabled() || !free()) return
		val mc = Minecraft.getInstance()
		val type = when (view.get()) {
			"front" -> CameraType.THIRD_PERSON_FRONT
			"back" -> CameraType.THIRD_PERSON_BACK
			else -> null
		}
		if (type != null) {
			if (before == null) before = mc.options.cameraType
			mc.options.cameraType = type
		}
		player = mc.player
		place = mc.player!!.position()
		emote = next
		start = Util.getNanos()
		end = 0
	}

	fun stop() {
		if (!playing()) return
		end = Util.getNanos()
		before?.let { Minecraft.getInstance().options.cameraType = it }
		before = null
	}

	/** Moving, hitting, being hit or changing the view ends it. */
	@JvmStatic
	fun tick() {
		val doing = emote ?: return
		if (!playing()) return
		val mc = Minecraft.getInstance()
		val now = mc.player
		if (now == null || now !== player) {
			stop()
			emote = null
			player = null
			return
		}
		val moved = now.position().subtract(place)
		val seconds = (Util.getNanos() - start) / 1e9f
		if (before != null && mc.options.cameraType.isFirstPerson) before = null.also { stop() }
		else if (moved.lengthSqr() > STEP * STEP || swinging(now) || now.hurtTime > 0 || now.isShiftKeyDown || !free() || doing.length > 0 && seconds >= doing.length) stop()
	}

	private fun swinging(player: LocalPlayer) =
//? if >=26.3 {
		player.isSwinging
//?} else {
/*		player.swinging
*///?}

	override fun stopped() = stop()

	/** The game has posed a player. */
	@JvmStatic
	fun pose(entity: Int, model: PlayerModel) {
		val doing = emote ?: return
		if (player?.id != entity) return
		val now = Util.getNanos()
		val seconds = (now - start) / 1e9f
		var share = (seconds / FADE).coerceAtMost(1f)
		if (end != 0L) share = minOf(share, 1 - (now - end) / 1e9f / FADE)
		if (share <= 0 && end != 0L) {
			emote = null
			return
		}
		doing.limbs(seconds).pose(model, share * share * (3 - 2 * share))
	}
}
