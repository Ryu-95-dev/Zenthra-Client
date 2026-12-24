package client.zenthra.ui

import client.zenthra.cosmetics.Models
import client.zenthra.cosmetics.Cosmetics
import client.zenthra.core.ModelReader
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import java.nio.file.Path
import client.zenthra.Zenthra
import client.zenthra.core.MinecraftServices
import client.zenthra.core.MinecraftServices.Cape
import client.zenthra.core.MinecraftServices.Profile
import client.zenthra.core.MinecraftServices.Refused
import client.zenthra.core.WardrobeStore
import client.zenthra.core.WardrobeStore.Outfit
import client.zenthra.core.WardrobeStore.Skin
import client.zenthra.lobby.Looks
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.fabricmc.loader.api.FabricLoader

/**
 * What the wardrobe holds and what it does: skins and outfits are kept on this computer, together with the launcher's;
 * skins and capes are worn through Minecraft's own service. After PolyPlus' OutfitLibrary and SkinLibrary, GPL-3.0, © Polyfrost.
 */
internal object Closet {
	/** Replaced by the tests. */
	@JvmField
	var services = MinecraftServices { mc.user.accessToken.takeIf { it.length > 20 }.orEmpty() }
	private val folder: Path = FabricLoader.getInstance().configDir.resolve("zenthra")
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
	private val store by lazy { WardrobeStore(System.getProperty("zenthra.wardrobe")?.let { Path.of(it) } ?: folder.resolve("wardrobe.json"), mc.user.profileId) }

	/** Null until it is read. */
	var content by mutableStateOf<WardrobeStore.Content?>(null)
		private set
	/** Null until Minecraft's service has answered. */
	var profile by mutableStateOf<Profile?>(null)
		private set
	/** Why the skin and the capes of the account are not known. */
	var trouble by mutableStateOf<String?>(null)
		private set
	var busy by mutableStateOf(false)
		private set
	var status by mutableStateOf<String?>(null)
	/** A picture or a 3D model dropped on the window. */
	var dropped by mutableStateOf<Path?>(null)

	val skin get() = profile?.let { worn(content, it) }
	val cape: Cape? get() = profile?.cape()
	val outfit get() = content?.let { it.outfit(it.active) }

	private fun worn(content: WardrobeStore.Content?, profile: Profile): Skin? {
		val same = content?.skins?.filter { it.hash == profile.skin?.hash }.orEmpty()
		return same.firstOrNull { it.slim == profile.skin?.slim } ?: same.firstOrNull()
	}

	fun refresh() = act(null) {
		show(store.read())
		val now = try {
			services.profile()
		} catch (e: Refused) {
			mc.execute { trouble = reason(e) }
			return@act null
		}
		learn(now)
		null
	}

	fun wear(skin: Skin) = act(tr("zenthra.wardrobe.wearing", skin.name)) {
		learn(services.wearSkin(file(skin.hash), skin.slim))
		tr("zenthra.wardrobe.worn", skin.name)
	}

	/** Null takes the cape off. */
	fun wear(cape: Cape?) = act(tr("zenthra.wardrobe.changing_cape")) {
		learn(services.wearCape(cape?.id))
		if (cape == null) tr("zenthra.wardrobe.cape_off") else tr("zenthra.wardrobe.worn", cape.name)
	}

	fun wear(outfit: Outfit) = act(tr("zenthra.wardrobe.wearing", outfit.name)) {
		val skin = store.read().skin(outfit.skin)
		var now = services.profile()
		if (skin != null && (now.skin?.hash != skin.hash || now.skin.slim != skin.slim)) now = services.wearSkin(file(skin.hash), skin.slim)
		if (now.cape()?.id != outfit.cape) now = services.wearCape(outfit.cape)
		store.wear(outfit.id)
		learn(now)
		tr("zenthra.wardrobe.worn", outfit.name)
	}

	/** The outfits one after the other. */
	fun next(step: Int) {
		val all = content?.outfits.orEmpty()
		if (all.isEmpty()) return
		val at = all.indexOfFirst { it.id == outfit?.id }
		wear(if (at < 0) (if (step > 0) all.first() else all.last()) else all[(at + step).mod(all.size)])
	}

	fun save() = act(tr("zenthra.wardrobe.saving")) {
		val now = services.profile()
		learn(now)
		val made = store.addOutfit(worn(store.read(), now)?.id, now.cape()?.id)
		tr("zenthra.wardrobe.saved", made.name)
	}

	/** The skin of another player goes in the wardrobe, and is not put on. */
	fun addPlayer(name: String, then: () -> Unit) = act(tr("zenthra.wardrobe.adding")) {
		val skin = services.skinOf(name)
		store.addSkin(skin.hash, skin.slim, name)
		mc.execute(then)
		tr("zenthra.wardrobe.added", name)
	}

	/** Minecraft only keeps the pictures that are worn: a new one is put on at once. */
	fun add(name: String, slim: Boolean, then: () -> Unit, png: () -> ByteArray) = act(tr("zenthra.wardrobe.adding")) {
		val now = services.wearSkin(png(), slim)
		now.skin?.let { store.addSkin(it.hash, slim, name) }
		learn(now)
		mc.execute(then)
		tr("zenthra.wardrobe.added", name.ifBlank { tr("zenthra.wardrobe.skin") })
	}

	/** Changes with the player's 3D models, which are not Compose state. */
	var models by mutableIntStateOf(0)
		private set

	fun model(file: Path) = file.toString().let { it.endsWith(".glb", true) || it.endsWith(".obj", true) }

	fun picture(file: Path) = file.toString().let { it.endsWith(".png", true) || it.endsWith(".jpg", true) || it.endsWith(".jpeg", true) }

	/** A 3D model, or a picture for a cape. Put on at once: only its place is left to adjust. */
	fun addModel(file: Path, place: Cosmetics.Place, then: (String) -> Unit) = act(tr(if (place == Cosmetics.Place.CAPE) "zenthra.wardrobe.cape_adding" else "zenthra.wardrobe.model.adding")) {
		val found = Models.read(file, place)
		mc.submit {
			val id = Models.keep(found, place)
			place.setting().set(id)
			models++
			then(id)
		}.join()
		tr("zenthra.wardrobe.added", found.name)
	}

	/** Game thread. */
	fun changeModels(change: () -> Unit) {
		runCatching(change).onFailure { Zenthra.LOG.warn("Modèle 3D : {}", it.javaClass.simpleName) }
		models++
	}

	fun rename(skin: Skin, name: String) = edit { store.editSkin(skin.id, name, skin.slim, skin.favorite) }

	fun favorite(skin: Skin) = edit { store.editSkin(skin.id, skin.name, skin.slim, !skin.favorite) }

	fun arms(skin: Skin) = act(null) {
		val worn = profile?.let { worn(store.read(), it) }?.id == skin.id
		if (worn) learn(services.wearSkin(file(skin.hash), !skin.slim), record = false)
		store.editSkin(skin.id, skin.name, !skin.slim, skin.favorite)
		null
	}

	fun remove(skin: Skin) = edit { store.removeSkin(skin.id) }

	fun rename(outfit: Outfit, name: String) = edit { store.editOutfit(Outfit(outfit.id, name, outfit.skin, outfit.cape, outfit.favorite)) }

	fun favorite(outfit: Outfit) = edit { store.editOutfit(Outfit(outfit.id, outfit.name, outfit.skin, outfit.cape, !outfit.favorite)) }

	fun remove(outfit: Outfit) = edit { store.removeOutfit(outfit.id) }

	private fun edit(work: () -> Unit) = act(null) {
		work()
		null
	}

	/** One thing at a time, away from the game's thread. {@code work} gives the last word to show. */
	private fun act(doing: String?, work: () -> String?) {
		if (busy) return
		busy = true
		status = doing
		scope.launch {
			val said = try {
				work()
			} catch (e: Refused) {
				reason(e)
			} catch (e: ModelReader.Unusable) {
				tr("zenthra.wardrobe.model.error.${e.message}")
			} catch (e: WardrobeStore.Full) {
				tr("zenthra.wardrobe.full")
			} catch (e: Exception) {
				Zenthra.LOG.warn("Armoire : {}", e.javaClass.simpleName)
				tr("zenthra.wardrobe.unreadable")
			}
			val now = runCatching { store.read() }.getOrNull()
			mc.execute {
				if (now != null) content = now
				busy = false
				status = said
			}
		}
	}

	private fun show(read: WardrobeStore.Content) = mc.execute { content = read }

	/** What the account wears now: kept in the wardrobe, in the outfit worn, and shown on the player. */
	private fun learn(now: Profile, record: Boolean = true) {
		val skin = now.skin
		if (skin != null && record) try {
			store.addSkin(skin.hash, skin.slim, null)
		} catch (_: WardrobeStore.Full) {
			// Still worn, only not kept.
		}
		val all = store.read()
		val worn = worn(all, now)
		val outfit = all.outfit(all.active)
		if (outfit != null && worn != null && (outfit.skin != worn.id || outfit.cape != now.cape()?.id)) store.editOutfit(Outfit(outfit.id, outfit.name, worn.id, now.cape()?.id, outfit.favorite))
		mc.execute {
			profile = now
			trouble = null
			Looks.wear(Looks.Look(skin?.hash, skin?.slim == true, now.cape()?.hash))
		}
	}

	private fun reason(refused: Refused) = tr("zenthra.wardrobe.error.${refused.reason.name.lowercase()}")

	/** A picture of Minecraft's texture server, kept once downloaded. */
	private fun file(hash: String): ByteArray {
		require(hash.matches(Regex("[0-9a-f]{32,64}")))
		val file = folder.resolve("textures/$hash.png")
		if (Files.isRegularFile(file)) return Files.readAllBytes(file)
		val bytes = services.download("https://textures.minecraft.net/texture/$hash")
		Files.createDirectories(file.parent)
		val fresh = Files.createTempFile(file.parent, "texture", null)
		Files.write(fresh, bytes)
		// Asked twice at once, Windows refuses to replace the file the other one is reading: it is the same picture.
		runCatching { Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING) }.onFailure { Files.deleteIfExists(fresh) }
		return bytes
	}

	@Composable
	fun texture(hash: String?): ImageBitmap? {
		val bytes by produceState<ByteArray?>(null, hash) { value = if (hash == null) null else withContext(Dispatchers.IO) { runCatching { file(hash) }.getOrNull() } }
		return picture(bytes)
	}
}
