package client.zenthra.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import client.zenthra.ui.tr
import net.minecraft.client.KeyMapping
//? if >=26.2 {
import net.minecraft.client.gui.Hud as GameHud
//?} else {
/*import net.minecraft.client.gui.Gui as GameHud
*///?}
import net.minecraft.util.Mth
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.polyfrost.compose.minecraft.mc.McItemIcon
import org.polyfrost.compose.minecraft.mc.McSprite
import org.polyfrost.compose.minecraft.mc.McSpriteKind
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class Fps : TextElement("fps", Place(0, 0, 4.0, 4.0), "240") {
	override fun value() = mc.fps.toString()
}

class Ping : TextElement("ping", Place(0, 0, 74.0, 4.0), "24") {
	override fun value() = mc.player?.let { mc.connection?.getPlayerInfo(it.uuid) }?.latency?.toString()
}

class Cps : TextElement("cps", Place(0, 0, 4.0, 24.0), "8 | 3") {
	private val buttons = add(Setting.Choice("buttons", "both", "left", "right"))

	override fun value() = when (buttons.get()) {
		"left" -> "${Clicks.left()}"
		"right" -> "${Clicks.right()}"
		else -> "${Clicks.left()} | ${Clicks.right()}"
	}
}

class Coordinates : TextElement("coordinates", Place(0, 0, 4.0, 44.0), "128 / 64 / -32") {
	private val decimals = add(Setting.Slider("decimals", 0.0, 0.0, 2.0, 1.0))
	private val biome = add(Setting.Toggle("biome", false))

	override fun value(): String? {
		val player = mc.player ?: return null
		val digits = decimals.get().toInt()
		fun text(at: Double) = if (digits == 0) Mth.floor(at).toString() else String.format(Locale.ROOT, "%.${digits}f", at)
		val where = "${text(player.x)} / ${text(player.y)} / ${text(player.z)}"
		return if (biome.get()) "$where\n${biomeName() ?: "?"}" else where
	}

	private fun biomeName() = mc.level?.getBiome(mc.player!!.blockPosition())?.registeredName?.split(":")?.takeIf { it.size == 2 }?.let { (mod, name) -> tr("biome.$mod.$name") }
}

class Direction : TextElement("direction", Place(1, 0, 0.0, 4.0), "N (Z-)", false) {
	private val degrees = add(Setting.Toggle("degrees", false))

	override fun value(): String? {
		val player = mc.player ?: return null
		val facing = player.direction
		val sign = if (facing.stepX + facing.stepZ > 0) "+" else "-"
		val name = "${tr("zenthra.hud.direction.${facing.serializedName}")} (${facing.axis.serializedName.uppercase()}$sign)"
		return if (degrees.get()) "$name ${Mth.floor(Mth.wrapDegrees(player.yRot))}°" else name
	}
}

class Combo : TextElement("combo", Place(1, 1, 0.0, 26.0), "3") {
	override fun value() = Fights.combo.takeIf { it > 0 }?.toString()
}

/** Distance of the player's last hit: what the game itself knows, nothing more. */
class Reach : TextElement("reach", Place(1, 1, 0.0, 46.0), "2.87") {
	private val decimals = add(Setting.Slider("decimals", 2.0, 0.0, 3.0, 1.0))

	override fun value() = Fights.reach()?.let { String.format(Locale.ROOT, "%.${decimals.get().toInt()}f", it) }
}

class Clock : TextElement("clock", Place(0, 0, 74.0, 24.0), "18:30", false) {
	private val format = add(Setting.Choice("format", "24", "12"))
	private val seconds = add(Setting.Toggle("seconds", false))

	override fun value(): String {
		val time = LocalTime.now()
		return if (format.get() == "24") time.format(if (seconds.get()) LONG else SHORT) else time.format(if (seconds.get()) LONG_12 else SHORT_12)
	}

	private companion object {
		val SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
		val LONG: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
		val SHORT_12: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
		val LONG_12: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm:ss a", Locale.ENGLISH)
	}
}

/** Started, paused and set back by two keys of the controls menu. */
class Stopwatch : TextElement("stopwatch", Place(1, 0, 0.0, 24.0), "1:23.4", false) {
	private var since = 0L
	private var before = 0L

	private fun elapsed() = before + if (since == 0L) 0 else System.nanoTime() - since

	fun toggle() {
		if (since == 0L) since = System.nanoTime()
		else {
			before = elapsed()
			since = 0
		}
	}

	fun clear() {
		since = 0
		before = 0
	}

	override fun value(): String {
		val tenths = elapsed() / 100_000_000
		val minutes = tenths / 600
		val rest = String.format(Locale.ROOT, "%02d.%d", tenths / 10 % 60, tenths % 10)
		return if (minutes >= 60) "${minutes / 60}:${"%02d".format(minutes % 60)}:$rest" else "$minutes:$rest"
	}
}

class Memory : TextElement("memory", Place(0, 0, 4.0, 64.0), "1.4 / 4.0") {
	private val format = add(Setting.Choice("format", "amount", "percent"))

	override fun value(): String {
		val java = Runtime.getRuntime()
		val used = java.totalMemory() - java.freeMemory()
		return if (format.get() == "percent") "${used * 100 / java.maxMemory()} %" else String.format(Locale.ROOT, "%.1f / %.1f", used / GB, java.maxMemory() / GB)
	}

	private companion object {
		const val GB = 1024.0 * 1024 * 1024
	}
}

class Server : TextElement("server", Place(0, 0, 4.0, 84.0), "play.exemple.fr", false) {
	private val show = add(Setting.Choice("show", "address", "name"))
	private val players = add(Setting.Toggle("players", true))

	override fun value(): String? {
		val connection = mc.connection ?: return null
		val server = mc.currentServer
		val name = if (server == null) tr("menu.singleplayer") else if (show.get() == "name") server.name else server.ip
		return if (players.get() && server != null) "$name\n${tr("zenthra.menu.online", connection.onlinePlayers.size)}" else name
	}
}

class Keystrokes : HudElement("keystrokes", Place(0, 0, 4.0, 118.0)) {
	private val mouse = add(Setting.Toggle("mouse", true))
	private val space = add(Setting.Toggle("space", true))
	private val cps = add(Setting.Toggle("cps", true))
	private val spacing = add(Setting.Slider("spacing", 2.0, 0.0, 8.0, 1.0))
	private val pressed = add(Setting.Color("pressed", 0xE68B5CF6.toInt()))

	/** A key and whether it is down, seen at once and not 20 times per second. */
	private class Key(val key: () -> KeyMapping) {
		var down by mutableStateOf(false)
		var name by mutableStateOf("")
	}

	private val forward = Key { mc.options.keyUp }
	private val left = Key { mc.options.keyLeft }
	private val back = Key { mc.options.keyDown }
	private val right = Key { mc.options.keyRight }
	private val jump = Key { mc.options.keyJump }
	private val attack = Key { mc.options.keyAttack }
	private val use = Key { mc.options.keyUse }
	private val keys = listOf(forward, left, back, right, jump, attack, use)
	private var leftCps by mutableStateOf(0)
	private var rightCps by mutableStateOf(0)

	override val framed get() = false

	override fun frame() {
		for (key in keys) key.down = key.key().isDown
	}

	override fun tick() {
		for (key in keys) key.name = short(key)
		leftCps = Clicks.left()
		rightCps = Clicks.right()
	}

	private fun short(key: Key) = key.key().translatedKeyMessage.string.take(3).uppercase()

	@Composable
	override fun Content(demo: Boolean) {
		val gap = spacing.get().dp
		val whole = SIDE * 3 + gap * 2
		Column(verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
			Key(forward, demo, Modifier.size(SIDE))
			Row(horizontalArrangement = Arrangement.spacedBy(gap)) { for (key in listOf(left, back, right)) Key(key, false, Modifier.size(SIDE)) }
			if (mouse.get()) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
				Mouse(attack, tr("zenthra.hud.left_click"), leftCps, Modifier.width((whole - gap) / 2))
				Mouse(use, tr("zenthra.hud.right_click"), rightCps, Modifier.width((whole - gap) / 2))
			}
			if (space.get()) Box(Modifier.width(whole).height(11.dp).frame(fill(jump.down)), contentAlignment = Alignment.Center) {
				Box(Modifier.width(whole / 3).height(1.5.dp).background(Color(ink), RoundedCornerShape(1.dp)))
			}
		}
	}

	private fun fill(down: Boolean) = Color(if (!down) paper else if (pressed.isInitial) Hud.theme()?.accent ?: pressed.get() else pressed.get())

	@Composable
	private fun Key(key: Key, example: Boolean, modifier: Modifier) = Box(modifier.frame(fill(key.down || example)), contentAlignment = Alignment.Center) { Words(key.name.ifEmpty { short(key) }, middle = true) }

	@Composable
	private fun Mouse(key: Key, name: String, clicks: Int, modifier: Modifier) = Column(modifier.height(SIDE).frame(fill(key.down)), Arrangement.Center, Alignment.CenterHorizontally) {
		Words(name, scale = if (cps.get()) 0.85f else 1f, middle = true)
		if (cps.get()) Words("$clicks CPS", color = Color(ink).copy(alpha = 0.7f), scale = 0.62f, middle = true)
	}

	private companion object {
		val SIDE = 22.dp
	}
}

/** Stacks of the player, copied only when one of them changed. */
private class Stacks(private val look: () -> List<ItemStack>) {
	var all by mutableStateOf<List<ItemStack>>(emptyList())
		private set

	fun tick() {
		val now = look()
		if (now.size != all.size || now.indices.any { !ItemStack.matches(now[it], all[it]) }) all = now.map(ItemStack::copy)
	}
}

class Armor : HudElement("armor", Place(2, 2, -4.0, -4.0)) {
	private val layout = add(Setting.Choice("layout", "column", "row"))
	private val durability = add(Setting.Choice("durability", "number", "percent", "none"))
	private val hand = add(Setting.Toggle("hand", true))
	private val stacks = Stacks {
		val player = mc.player
		if (player == null) emptyList() else (if (hand.get()) WORN + HELD else WORN).map(player::getItemBySlot).filter { !it.isEmpty }
	}

	override val empty get() = stacks.all.isEmpty()

	override fun tick() = stacks.tick()

	@Composable
	override fun Content(demo: Boolean) {
		val pieces: @Composable () -> Unit = {
			if (empty && demo) EXAMPLES.forEachIndexed { i, item -> Piece({ McItemIcon(item) }, 363 - i * 40, 363) }
			else for (stack in stacks.all) Piece({ McItemIcon(stack, decorations = !stack.isDamageableItem) }, stack.maxDamage - stack.damageValue, stack.maxDamage)
		}
		val end = place.get().h == 2
		if (layout.get() == "row") Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { pieces() }
		else Column(horizontalAlignment = if (end) Alignment.End else Alignment.Start) { pieces() }
	}

	@Composable
	private fun Piece(icon: @Composable () -> Unit, left: Int, whole: Int) {
		val text: @Composable () -> Unit = {
			if (whole > 0 && durability.get() != "none") Words(if (durability.get() == "percent") "${left * 100 / whole} %" else "$left", color = if (left * 100 / whole < 15) readable(LOW) else Color(ink))
		}
		// The icon stays at the edge of the screen.
		val end = place.get().h == 2 && layout.get() == "column"
		Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
			if (end) text()
			icon()
			if (!end) text()
		}
	}

	private companion object {
		val WORN = listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)
		val HELD = listOf(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND)
		val EXAMPLES: List<Item> = listOf(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS)
		val LOW = Color(0xFFFF6B6B)
	}
}

class Potions : HudElement("potions", Place(2, 0, -4.0, 4.0)) {
	private val names = add(Setting.Toggle("names", true))
	private val replace = add(Setting.Toggle("replace", true))

	private data class Effect(val icon: String, val name: String, val time: String)

	private var effects by mutableStateOf<List<Effect>>(emptyList())

	override val empty get() = effects.isEmpty()

	/** The game's own icons would be shown twice. */
	fun replacesGame() = enabled() && replace.get()

	override fun tick() {
		effects = mc.player?.activeEffects.orEmpty().filter { it.showIcon() }.sortedBy { it.descriptionId }.map {
			val seconds = it.duration / 20
//? if >1.21.1 {
			val icon = GameHud.getMobEffectSprite(it.effect).toString()
//?} else {
/*			val icon = it.effect.unwrapKey().map { key -> key.location().withPrefix("mob_effect/").toString() }.orElse("")
*///?}
			Effect(icon, it.effect.value().displayName.string + if (it.amplifier in 1..9) " ${it.amplifier + 1}" else "",
				if (it.isInfiniteDuration) "∞" else "${seconds / 60}:${"%02d".format(seconds % 60)}")
		}
	}

	@Composable
	override fun Content(demo: Boolean) {
		val end = place.get().h == 2
		Column(verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
			for (effect in if (empty && demo) EXAMPLES.map { (id, time) -> Effect("minecraft:mob_effect/$id", tr("effect.minecraft.$id"), time) } else effects) {
				Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
					if (!end) McSprite(effect.icon, kind = McSpriteKind.AtlasSprite, size = 18.dp)
					Column(horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
						if (names.get()) Words(effect.name)
						Words(effect.time, color = Color(ink).copy(alpha = if (names.get()) 0.7f else 1f))
					}
					if (end) McSprite(effect.icon, kind = McSpriteKind.AtlasSprite, size = 18.dp)
				}
			}
		}
	}

	private companion object {
		val EXAMPLES = listOf("speed" to "1:30", "strength" to "0:45")
	}
}

class Inventory : HudElement("inventory", Place(0, 1, 4.0, 56.0)) {
	private val stacks = Stacks { mc.player?.inventory?.let { all -> (9 until 36).map(all::getItem) } ?: emptyList() }

	override val empty get() = stacks.all.isEmpty()

	override fun tick() = stacks.tick()

	@Composable
	override fun Content(demo: Boolean) {
		val examples = demo && stacks.all.all { it.isEmpty }
		Column {
			for (row in 0..2) Row {
				for (column in 0..8) Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
					val at = row * 9 + column
					if (examples) EXAMPLES[at]?.let { McItemIcon(it) }
					else stacks.all.getOrNull(at)?.takeIf { !it.isEmpty }?.let { McItemIcon(it) }
				}
			}
		}
	}

	private companion object {
		val EXAMPLES: Map<Int, Item> = mapOf(0 to Items.GOLDEN_APPLE, 1 to Items.ENDER_PEARL, 3 to Items.COOKED_BEEF, 10 to Items.OAK_PLANKS, 11 to Items.TORCH, 14 to Items.ARROW, 20 to Items.WATER_BUCKET, 26 to Items.DIAMOND)
	}
}
