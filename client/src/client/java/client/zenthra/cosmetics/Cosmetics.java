package client.zenthra.cosmetics;

import client.zenthra.Zenthra;
import client.zenthra.core.Model;
import client.zenthra.core.Setting;
import client.zenthra.lobby.Avatar;
import client.zenthra.visual.Badge;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
//? if >1.21.1 {
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
//?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
//? if >1.21.1 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?} else {
/*import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
*///?}
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
//? if >1.21.1 {
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
//?}
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
//? if >1.21.1
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerSkin;

/** What Zenthra lends: on the back, on the head, and capes. Only drawn: nothing changes in the game, and only those who play with Zenthra see it. */
//? if >1.21.1 {
public final class Cosmetics extends RenderLayer<AvatarRenderState, PlayerModel> {
//?} else {
/*public final class Cosmetics extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
*///?}
	public static final String NOTHING = "none";

	/** Where it is worn. Each one is a choice of the interface's settings, kept with them. */
	public enum Place {
		BACK, HEAD, CAPE;

		/** The player's own models for it, then what Zenthra has. */
		public List<String> all() {
			List<String> all = new ArrayList<>(Models.all(this));
			all.addAll(setting().options);
			all.remove(NOTHING);
			return all;
		}

		public Setting.Choice setting() {
			return switch (this) {
				case BACK -> Zenthra.UI.back;
				case HEAD -> Zenthra.UI.hat;
				case CAPE -> Zenthra.UI.cape;
			};
		}
	}

	/** One piece: its corners four by four, as x y z u v and the direction they face. side: -1 or 1 for a wing, which beats, 0 otherwise. fit: for a player's own model, null otherwise. */
	record Piece(Identifier picture, float[] corners, int side, Model.Fit fit) {}

	private static final Identifier ITEMS = Identifier.fromNamespaceAndPath("zenthra", "textures/cosmetics/items.png");
	/** Beyond, the players' own models are not worth their price. */
	private static final double FAR = 32 * 32;

//? if >1.21.1
	private static final RenderStateDataKey<String> ON_BACK = RenderStateDataKey.create(() -> "zenthra:on_back"), ON_HEAD = RenderStateDataKey.create(() -> "zenthra:on_head");
	/** Room for a chestplate, and for a cape, in blocks. */
	private static final float ARMOR = 0.05f, CAPE = 0.06f;
	private static final int CORNER = 8;
	/** Where a wing is held, in blocks. */
	private static final float HINGE = 0.6f / 16, BEHIND = 2.3f / 16;

	private static final UUID MYSELF = new UUID(0, 0), MIRROR = new UUID(0, 1);

	/** Tried on in the wardrobe, by the player of the scenery only. */
	private static final Map<Place, String> tried = new EnumMap<>(Place.class);
	/** Read once. */
	private static Map<String, List<Piece>> shapes;
	/** The last skin of each player given a cape: asked for every frame. */
	private record Caped(PlayerSkin bare, String id, Identifier own, PlayerSkin skin) {}

	private static final Map<UUID, Caped> caped = new HashMap<>();

//? if >1.21.1 {
	private Cosmetics(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
//?} else {
/*	private Cosmetics(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
*///?}
		super(parent);
	}

	public static void register() {
//? if >=26.1 {
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
//?} else {
/*		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
*///?}
//? if >1.21.1 {
			if (renderer instanceof AvatarRenderer<?> players) helper.register(new Cosmetics(players));
//?} else {
/*			if (renderer instanceof PlayerRenderer players) helper.register(new Cosmetics(players));
*///?}
		});
	}

	/** Null to stop. */
	public static void preview(Place place, String id) {
		if (id == null) tried.remove(place);
		else tried.put(place, id);
	}

	private static String worn(Place place, LivingEntity entity) {
		if (entity instanceof Avatar) return tried.getOrDefault(place, place.setting().get());
		var player = Minecraft.getInstance().player;
		if (entity == player) return place.setting().get();
		String id = theirs(place, entity.getUUID());
		return !id.startsWith(Models.THEIRS) || player != null && entity.distanceToSqr(player) < FAR ? id : NOTHING;
	}

	/** What another player wears, when they play with Zenthra too. */
	private static String theirs(Place place, UUID player) {
		var worn = Badge.worn(player);
		if (worn == null) return NOTHING;
		return switch (place) {
			case BACK -> worn.back();
			case HEAD -> worn.hat();
			case CAPE -> worn.cape();
		};
	}

	/** The skin with Zenthra's cape over Minecraft's. scenery: with what is being tried on. */
	public static PlayerSkin cape(PlayerSkin skin, boolean scenery) {
		return cape(skin, scenery ? tried.getOrDefault(Place.CAPE, Zenthra.UI.cape.get()) : Zenthra.UI.cape.get(), scenery ? MIRROR : MYSELF);
	}

	/** The same for another player. */
	public static PlayerSkin cape(PlayerSkin skin, UUID player) {
		return cape(skin, theirs(Place.CAPE, player), player);
	}

	private static PlayerSkin cape(PlayerSkin skin, String id, UUID who) {
		if (id.equals(NOTHING) || skin == null) return skin;
		boolean lent = Zenthra.UI.cape.options.contains(id);
		// Null until the player's own is ready.
		Identifier own = lent ? null : Models.cape(id);
		if (!lent && own == null) return skin;
		Caped known = caped.get(who);
		if (known == null || !skin.equals(known.bare) || !id.equals(known.id) || own != known.own) {
			if (caped.size() > 500) caped.clear();
			PlayerSkin with;
			Identifier picture = lent ? Identifier.fromNamespaceAndPath("zenthra", "textures/cosmetics/capes/" + id + ".png") : own;
//? if >=1.21.9 {
			var cape = new net.minecraft.core.ClientAsset.ResourceTexture(picture, picture);
			with = new PlayerSkin(skin.body(), cape, cape, skin.model(), skin.secure());
//?} else {
/*			with = new PlayerSkin(skin.texture(), skin.textureUrl(), picture, picture, skin.model(), skin.secure());
*///?}
			caped.put(who, known = new Caped(skin, id, own, with));
		}
		return known.skin;
	}

//? if >1.21.1 {
	/** Called for every living thing about to be drawn. */
	public static void note(LivingEntity entity, LivingEntityRenderState state) {
		if (!(state instanceof AvatarRenderState)) return;
		((FabricRenderState) state).setData(ON_BACK, worn(Place.BACK, entity));
		((FabricRenderState) state).setData(ON_HEAD, worn(Place.HEAD, entity));
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yaw, float pitch) {
		if (state.isInvisible || state.isSpectator) return;
		String back = ((FabricRenderState) state).getDataOrDefault(ON_BACK, NOTHING), hat = ((FabricRenderState) state).getDataOrDefault(ON_HEAD, NOTHING);
		var chest = state.chestEquipment;
		boolean elytra = chest.has(DataComponents.GLIDER), helmet = !state.headEquipment.isEmpty(), cape = state.showCape && state.skin.cape() != null;
//?} else {
/*	@Override
	public void render(PoseStack pose, MultiBufferSource out, int light, AbstractClientPlayer player, float walk, float speed, float partial, float age, float yaw, float pitch) {
		if (player.isInvisible() || player.isSpectator()) return;
		String back = worn(Place.BACK, player), hat = worn(Place.HEAD, player);
		var chest = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
		boolean elytra = chest.is(net.minecraft.world.item.Items.ELYTRA), helmet = !player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty();
		boolean cape = player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.CAPE) && player.getSkin().capeTexture() != null;
*///?}
		// Folded or open, an elytra takes the whole back.
		if (!back.equals(NOTHING) && !elytra) {
			pose.pushPose();
			getParentModel().body.translateAndRotate(pose);
			// The game's models are upside down.
			pose.scale(-1, -1, 1);
			pose.translate(0, 0, (chest.isEmpty() ? 0 : ARMOR) + (cape ? CAPE : 0));
			for (Piece piece : pieces(back)) {
				pose.pushPose();
				if (piece.fit != null) fit(pose, piece.fit);
				if (piece.side != 0) {
					float open = Zenthra.UI.shows(Zenthra.UI.animations) ? (float) Math.sin(Util.getMillis() / 420.0) * 11 + 27 : 24;
					pose.rotateAround(Axis.YP.rotationDegrees(-piece.side * open), piece.side * HINGE, 0, BEHIND);
				}
//? if >1.21.1 {
				collector.submitCustomGeometry(pose, texture(piece.picture), (at, buffer) -> draw(at, buffer, piece.corners, light));
//?} else {
/*				draw(pose.last(), out.getBuffer(texture(piece.picture)), piece.corners, light);
*///?}
				pose.popPose();
			}
			pose.popPose();
		}
		if (hat.equals(NOTHING)) return;
		pose.pushPose();
		getParentModel().head.translateAndRotate(pose);
		pose.scale(-1, -1, 1);
		// Around the middle of the head: room for a helmet.
		if (helmet) {
			pose.translate(0, 0.25f, 0);
			pose.scale(1.15f, 1.15f, 1.15f);
			pose.translate(0, -0.25f, 0);
		}
		for (Piece piece : pieces(hat)) {
			pose.pushPose();
			if (piece.fit != null) fit(pose, piece.fit);
//? if >1.21.1 {
			collector.submitCustomGeometry(pose, texture(piece.picture), (at, buffer) -> draw(at, buffer, piece.corners, light));
//?} else {
/*			draw(pose.last(), out.getBuffer(texture(piece.picture)), piece.corners, light);
*///?}
			pose.popPose();
		}
		pose.popPose();
	}

	private static void fit(PoseStack pose, Model.Fit fit) {
		pose.translate(fit.x(), fit.y(), fit.z());
		pose.rotateAround(Axis.YP.rotationDegrees(fit.yaw()), 0, 0, 0);
		pose.rotateAround(Axis.XP.rotationDegrees(fit.pitch()), 0, 0, 0);
		pose.rotateAround(Axis.ZP.rotationDegrees(fit.roll()), 0, 0, 0);
		pose.scale(fit.size(), fit.size(), fit.size());
	}

	private static List<Piece> pieces(String id) {
		if (id.startsWith(Models.OWN) || id.startsWith(Models.THEIRS)) {
			Piece own = Models.piece(id);
			return own == null ? List.of() : List.of(own);
		}
		if (shapes == null) {
			Map<String, List<Piece>> all = new HashMap<>();
			read(all);
			shapes = all;
		}
		return shapes.getOrDefault(id, List.of());
	}

	private static RenderType texture(Identifier picture) {
//? if >=26.1 {
		return RenderTypes.entityCutout(picture);
//?} elif <1.21.2 {
/*		return RenderType.entityCutoutNoCull(picture);
*///?} else {
/*		return RenderTypes.entityCutoutNoCull(picture);
*///?}
	}

	private static void draw(PoseStack.Pose at, VertexConsumer buffer, float[] corners, int light) {
		for (int i = 0; i < corners.length; i += CORNER) {
			buffer.addVertex(at, corners[i], corners[i + 1], corners[i + 2]).setColor(-1).setUv(corners[i + 3], corners[i + 4])
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, corners[i + 5], corners[i + 6], corners[i + 7]);
		}
	}

	/** usemtl says what the faces after it belong to, with .l or .r for a wing. */
	private static void read(Map<String, List<Piece>> into) {
		List<float[]> places = new ArrayList<>(), pictures = new ArrayList<>(), directions = new ArrayList<>();
		Map<String, List<float[]>> pieces = new HashMap<>();
		List<float[]> piece = null;
		try (var in = Cosmetics.class.getResourceAsStream("/assets/zenthra/cosmetics/items.obj"); var lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
			for (String line; (line = lines.readLine()) != null; ) {
				String[] words = line.split(" ");
				switch (words[0]) {
					case "v" -> places.add(numbers(words));
					case "vt" -> pictures.add(numbers(words));
					case "vn" -> directions.add(numbers(words));
					case "usemtl" -> piece = pieces.computeIfAbsent(words[1], name -> new ArrayList<>());
					// The game draws shapes of four corners: the last of three is given twice.
					case "f" -> {
						for (int i = 1; i <= 4; i++) {
							String[] corner = words[Math.min(i, words.length - 1)].split("/");
							float[] place = places.get(Integer.parseInt(corner[0]) - 1), picture = pictures.get(Integer.parseInt(corner[1]) - 1), direction = directions.get(Integer.parseInt(corner[2]) - 1);
							piece.add(new float[] {place[0], place[1], place[2], picture[0], 1 - picture[1], direction[0], direction[1], direction[2]});
						}
					}
					default -> {}
				}
			}
		} catch (IOException | RuntimeException e) {
			Zenthra.LOG.error("Cosmétiques illisibles", e);
			return;
		}
		pieces.forEach((name, corners) -> {
			float[] all = new float[corners.size() * CORNER];
			for (int i = 0; i < corners.size(); i++) System.arraycopy(corners.get(i), 0, all, i * CORNER, CORNER);
			String[] id = name.split("\\.");
			into.computeIfAbsent(id[0], key -> new ArrayList<>()).add(new Piece(ITEMS, all, id.length == 1 ? 0 : id[1].equals("r") ? 1 : -1, null));
		});
	}

	private static float[] numbers(String[] words) {
		float[] numbers = new float[words.length - 1];
		for (int i = 0; i < numbers.length; i++) numbers[i] = Float.parseFloat(words[i + 1]);
		return numbers;
	}
}
