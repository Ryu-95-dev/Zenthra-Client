package client.zenthra.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mojang.blaze3d.platform.InputConstants
import java.util.Collections
import java.util.WeakHashMap
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.fabricmc.fabric.api.event.Event
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/* What the page of keys reads and changes in the game. After PolyPlus, GPL-3.0, © Polyfrost. */

internal class KeyBindRow(
	val id: String,
	val name: String,
	val key: String,
	val keyId: String,
	val category: String,
	val owner: String,
	val order: Int,
	val isDefault: Boolean,
	val unbound: Boolean,
	val conflicts: List<String>,
	val conflictText: String?,
) {
	fun uses(id: String): Boolean = keyId == id

	val allIds: List<String> get() = if (unbound) emptyList() else listOf(keyId)
}

internal object KeyBindCapture {
	var target by mutableStateOf<String?>(null)
		internal set

	var revision by mutableIntStateOf(0)
		internal set

	@Volatile
	internal var overChip = false
}

internal object KeyBindsPlatform {
	private val mc: Minecraft get() = Minecraft.getInstance()
	private val hooked: MutableSet<Event<*>> = Collections.newSetFromMap(WeakHashMap())
	private var installed = false
	private var swallowKey: Int? = null
	private var swallowButton: Int? = null
	private var cancelOnRelease = false
	private val owners = HashMap<String, String>()
	private var byId: Map<String, KeyMapping> = emptyMap()

	fun rows(): List<KeyBindRow> {
		val all = mc.options.keyMappings
		val ids = HashMap<String, KeyMapping>()
		val rows = all.sorted().mapIndexed { index, key ->
			val id = if (key.name in ids) key.name + "#" + index else key.name
			ids[id] = key
			row(key, id, all, index)
		}
		byId = ids
		return rows
	}

	fun keyLabel(keyId: String): String? = runCatching { InputConstants.getKey(keyId).displayName.string }.getOrNull()

	fun anyChanged(): Boolean = mc.options.keyMappings.any { !it.isDefault }

	fun reset(id: String) {
		val key = find(id) ?: return
		key.setKey(key.defaultKey)
		commit()
	}

	fun clear(id: String) {
		val key = find(id) ?: return
		if (key.isUnbound) return
		key.setKey(InputConstants.UNKNOWN)
		commit()
	}

	fun resetAll() {
		mc.options.keyMappings.forEach { it.setKey(it.defaultKey) }
		commit()
	}

	fun start(id: String) {
		install()
		mc.gui.screen()?.let(::hook)
		KeyBindCapture.overChip = false
		KeyBindCapture.target = id
		KeyBindCapture.revision++
	}

	fun stop() {
		KeyBindCapture.overChip = false
		if (KeyBindCapture.target == null) return
		KeyBindCapture.target = null
		KeyBindCapture.revision++
	}

//? if >=26.1 {
//?} else {
/*    @JvmStatic
	fun blockChar(): Boolean = KeyBindCapture.target != null || swallowKey != null
*///?}

	private fun keyPressed(code: Int, escape: Boolean, key: () -> InputConstants.Key): Boolean {
		if (KeyBindCapture.target == null) return true
		swallowKey = code
		bind(if (escape) InputConstants.UNKNOWN else key())
		return false
	}

	private fun keyReleased(code: Int): Boolean {
		if (swallowKey != code) return true
		swallowKey = null
		return false
	}

	private fun mousePressed(button: Int): Boolean {
		if (KeyBindCapture.target == null) return true
		if (button == InputConstants.MOUSE_BUTTON_LEFT && KeyBindCapture.overChip) {
			cancelOnRelease = true
			return true
		}
		swallowButton = button
		bind(InputConstants.Type.MOUSE.getOrCreate(button))
		return false
	}

	private fun mouseReleased(button: Int): Boolean {
		if (button == InputConstants.MOUSE_BUTTON_LEFT && cancelOnRelease) {
			cancelOnRelease = false
			stop()
			return true
		}
		if (swallowButton != button) return true
		swallowButton = null
		return false
	}

	private fun screenRemoved() {
		swallowKey = null
		swallowButton = null
		cancelOnRelease = false
		stop()
	}

	private fun bind(key: InputConstants.Key) {
		val id = KeyBindCapture.target ?: return
		find(id)?.setKey(key)
		stop()
		commit()
	}

	private fun find(id: String): KeyMapping? = byId[id]

	private fun commit() {
		KeyMapping.resetMapping()
		mc.options.save()
		KeyBindCapture.revision++
	}

	private fun row(key: KeyMapping, id: String, all: Array<KeyMapping>, order: Int): KeyBindRow {
		val conflicts = if (key.isUnbound) {
			emptyList()
		} else {
			all.filter { other -> other !== key && key.same(other) && (!other.isDefault || !key.isDefault) }
				.map { Component.translatable(it.name).string }
		}
		val text = if (conflicts.isEmpty()) null else Component.translatable("controls.keybinds.duplicateKeybinds", conflicts.joinToString(", ")).string
		return KeyBindRow(
			id,
			Component.translatable(key.name).string,
			if (key.isUnbound) "" else key.translatedKeyMessage.string,
			key.saveString(),
//? if >1.21.1 {
			key.category.label().string,
//?} else {
/*			Component.translatable(key.category).string,
*///?}
//? if >1.21.1 {
			owner(key.category.id().namespace),
//?} else {
/*			owner(key.category),
*///?}
			order,
			key.isDefault,
			key.isUnbound,
			conflicts,
			text,
		)
	}

//? if <1.21.2 {
/*	/^* Only a text here: the mod is the one it names, or else the category itself. ^/
	private fun owner(category: String): String = owners.getOrPut(category) {
		if (category.startsWith("key.categories.") && category.count { it == '.' } == 2) return@getOrPut "Minecraft"
		category.split('.', ':', '/').firstNotNullOfOrNull { FabricLoader.getInstance().getModContainer(it).orElse(null) }?.metadata?.name ?: Component.translatable(category).string
	}
*///?} else {
	private fun owner(namespace: String): String = owners.getOrPut(namespace) {
		if (namespace == "minecraft") return@getOrPut "Minecraft"
		FabricLoader.getInstance().getModContainer(namespace)
			.map { it.metadata.name }
			.filter { it.isNotBlank() }
			.orElse(namespace.replaceFirstChar { it.uppercase() })
	}
//?}


	private fun install() {
		if (installed) return
		installed = true
		ScreenEvents.AFTER_INIT.register { _, screen, _, _ -> hook(screen) }
	}

	private fun hook(screen: Screen) {
		hookRemove(screen)
		val press = ScreenKeyboardEvents.allowKeyPress(screen)
		if (hooked.add(press)) {
//? if >1.21.1 {
			press.register { _, event -> keyPressed(event.key(), event.isEscape) { InputConstants.getKey(event) } }
//?} else {
/*			press.register { _, key, scan, _ -> keyPressed(key, key == InputConstants.KEY_ESCAPE) { InputConstants.getKey(key, scan) } }
*///?}
		}
		val release = ScreenKeyboardEvents.allowKeyRelease(screen)
		if (hooked.add(release)) {
//? if >1.21.1 {
			release.register { _, event -> keyReleased(event.key()) }
//?} else {
/*			release.register { _, key, _, _ -> keyReleased(key) }
*///?}
		}
//? if >=26.1 {
		val chars = ScreenKeyboardEvents.allowCharType(screen)
		if (hooked.add(chars)) {
			chars.register { _, _ -> KeyBindCapture.target == null && swallowKey == null }
		}
//?}
		val click = ScreenMouseEvents.allowMouseClick(screen)
		if (hooked.add(click)) {
//? if >1.21.1 {
			click.register { _, event -> mousePressed(event.button()) }
//?} else {
/*			click.register { _, _, _, button -> mousePressed(button) }
*///?}
		}
		val mouseUp = ScreenMouseEvents.allowMouseRelease(screen)
		if (hooked.add(mouseUp)) {
//? if >1.21.1 {
			mouseUp.register { _, event -> mouseReleased(event.button()) }
//?} else {
/*			mouseUp.register { _, _, _, button -> mouseReleased(button) }
*///?}
		}
	}

	private fun hookRemove(screen: Screen) {
		val remove = ScreenEvents.remove(screen)
		if (hooked.add(remove)) {
			remove.register { screenRemoved() }
		}
	}
}
