package client.zenthra.lobby;

import client.zenthra.Zenthra;
//? if >1.21.1
import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
//? if >1.21.1
import com.mojang.authlib.properties.PropertyMap;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerSkin;

/** The skin and cape just put on or tried on, which the game only reads when it starts. */
public final class Looks {
	/** {@code skin} and {@code cape}: names of the pictures on Minecraft's texture server, or null. */
	public record Look(String skin, boolean slim, String cape) {}

	private static volatile PlayerSkin worn, tried;
	private static Look trying;

	private Looks() {}

	/** Tried on in the scenery only; null to stop. Game thread. */
	public static void preview(Look look) {
		if (look == null ? trying == null : look.equals(trying)) return;
		trying = look;
		if (look == null) tried = null;
		else load(look, skin -> {
			if (look.equals(trying)) tried = skin;
		});
	}

	/** Really worn, since this session began. */
	public static void wear(Look look) {
		load(look, skin -> worn = skin);
	}

	public static PlayerSkin worn(PlayerSkin original) {
		return client.zenthra.cosmetics.Cosmetics.cape(worn == null ? original : worn, false);
	}

	public static PlayerSkin shown(PlayerSkin original) {
		return client.zenthra.cosmetics.Cosmetics.cape(tried != null ? tried : worn != null ? worn : original, true);
	}

	/** The skin of a player, the default one while it is not there yet. */
	public static java.util.function.Supplier<PlayerSkin> lookup(GameProfile profile) {
//? if >1.21.1 {
		return Minecraft.getInstance().getSkinManager().createLookup(profile, false);
//?} else {
/*		return Minecraft.getInstance().getSkinManager().lookupInsecure(profile);
*///?}
	}

	/** The game downloads, checks and keeps the pictures itself, as it does for every player it meets. */
	private static void load(Look look, Consumer<PlayerSkin> then) {
		Minecraft mc = Minecraft.getInstance();
		JsonObject textures = new JsonObject();
		if (look.skin != null) {
			JsonObject skin = texture(look.skin);
			if (look.slim) {
				JsonObject model = new JsonObject();
				model.addProperty("model", "slim");
				skin.add("metadata", model);
			}
			textures.add("SKIN", skin);
		}
		if (look.cape != null) textures.add("CAPE", texture(look.cape));
		JsonObject all = new JsonObject();
		all.add("textures", textures);
		String packed = Base64.getEncoder().encodeToString(all.toString().getBytes(StandardCharsets.UTF_8));
		// With the player's own number, so that the default skin is theirs too.
		UUID id = mc.getUser().getProfileId();
//? if >1.21.1 {
		var profile = new GameProfile(id, "zenthra", new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", packed))));
		mc.getSkinManager().get(profile).whenCompleteAsync((skin, error) -> {
			if (error == null && skin.isPresent()) then.accept(skin.get());
//?} else {
/*		var profile = new GameProfile(id, "zenthra");
		profile.getProperties().put("textures", new Property("textures", packed));
		mc.getSkinManager().getOrLoad(profile).whenCompleteAsync((skin, error) -> {
			if (error == null && skin != null) then.accept(skin);
*///?}
			else Zenthra.LOG.warn("Skin impossible à afficher");
		}, mc);
	}

	private static JsonObject texture(String hash) {
		JsonObject texture = new JsonObject();
		texture.addProperty("url", "http://textures.minecraft.net/texture/" + hash);
		return texture;
	}
}
