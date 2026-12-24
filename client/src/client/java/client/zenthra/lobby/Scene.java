package client.zenthra.lobby;

import com.mojang.serialization.Codec;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** A saved place. Blocks and biomes are kept by name: a scene opens in every supported version of the game. */
final class Scene {
	private static final long MAX_BYTES = 64L << 20;
	/** The original framing was made for a group of friends. */
	private static final double CLOSER = 0.68;
	private static final double DISTANCE = 12.5;
	private static final float PITCH = 14;
	private static final int RADIUS = 6, BELOW = 16, ABOVE = 48, CELLS = 4096, BIOME_CELLS = 64;
	/** What may be kept of chests, signs…: their look, never their contents. On a server, no text either. */
	private static final Set<String> LOOK = Set.of("id", "x", "y", "z", "patterns", "sherds", "blockState", "facing", "progress", "extending", "source");
	private static final Set<String> TEXTS = Set.of("front_text", "back_text", "is_waxed");

	record Light(int y, DataLayer block, DataLayer sky) {}

	record Column(ChunkPos pos, LevelChunkSection[] sections, List<Light> lights, List<CompoundTag> blockEntities) {}

	final BlockPos spot;
	/** Radians: the camera looks towards (sin, cos). */
	final double heading;
	final float pitch;
	final double distance;
	final long time;
	final int radius;
	final ResourceKey<DimensionType> dimension;
	final List<Column> columns = new ArrayList<>();

	private Scene(CompoundTag root, RegistryAccess registries) {
		CompoundTag stage = root.getCompoundOrEmpty("stage");
		int[] at = stage.getIntArray("spot")
//? if >1.21.1
			.orElseThrow(() -> new IllegalArgumentException("Décor sans emplacement"))
			;
		spot = new BlockPos(at[0], at[1], at[2]);
		heading = stage.getDoubleOr("heading", 0);
		pitch = stage.getFloatOr("pitch", 16);
		distance = stage.getDoubleOr("distance", 18.5) * CLOSER;
		time = root.getLongOr("time", 6000);
		radius = Math.clamp(root.getIntOr("radius", RADIUS), 1, 12);
		dimension = ResourceKey.create(Registries.DIMENSION_TYPE, Identifier.parse(root.getStringOr("dimension", "minecraft:overworld")));

		DimensionType type = registries.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(dimension).value();
		int bottom = type.minY() >> 4, count = type.height() >> 4;
		PalettedContainerFactory factory = PalettedContainerFactory.create(registries);
		var biomes = registries.lookupOrThrow(Registries.BIOME);
		Holder<Biome> plains = biomes.getOrThrow(Biomes.PLAINS);
		Map<Tag, BlockState> states = new HashMap<>();
		root.getListOrEmpty("chunks").compoundStream().forEach(chunk -> {
			LevelChunkSection[] sections = new LevelChunkSection[count];
			for (int i = 0; i < count; i++) sections[i] = new LevelChunkSection(factory);
			List<Light> lights = new ArrayList<>();
			chunk.getListOrEmpty("sections").compoundStream().forEach(section -> {
				int y = section.getIntOr("y", 0);
				if (y < bottom || y >= bottom + count) return;
				sections[y - bottom] = new LevelChunkSection(blocks(section.getCompoundOrEmpty("blocks"), factory, states),
					biomes(section.getCompoundOrEmpty("biomes"), factory, name -> {
						Identifier id = Identifier.tryParse(name);
						return id == null ? plains : biomes.get(ResourceKey.create(Registries.BIOME, id)).<Holder<Biome>>map(b -> b).orElse(plains);
					}));
				lights.add(new Light(y, light(section, "block_light"), light(section, "sky_light")));
			});
			columns.add(new Column(new ChunkPos(chunk.getIntOr("x", 0), chunk.getIntOr("z", 0)), sections, lights, chunk.getListOrEmpty("block_entities").compoundStream().toList()));
		});
		if (columns.isEmpty()) throw new IllegalArgumentException("Décor vide");
	}

	static Scene read(InputStream in, RegistryAccess registries) throws IOException {
		try (in) {
			return new Scene(NbtIo.readCompressed(in, NbtAccounter.create(MAX_BYTES)), registries);
		}
	}

	private static PalettedContainer<BlockState> blocks(CompoundTag tag, PalettedContainerFactory factory, Map<Tag, BlockState> known) {
		PalettedContainer<BlockState> result = factory.createForBlockStates();
		ListTag names = tag.getListOrEmpty("palette");
		if (names.isEmpty()) return result;
		BlockState[] palette = new BlockState[names.size()];
		for (int i = 0; i < palette.length; i++) palette[i] = known.computeIfAbsent(names.get(i), Scene::state);
		SimpleBitStorage data = storage(tag, palette.length, CELLS, 4);
		for (int i = 0; i < CELLS; i++) {
			BlockState state = palette[data == null ? 0 : data.get(i)];
			if (!state.isAir()) result.set(i & 15, i >> 8, i >> 4 & 15, state);
		}
		return result;
	}

	private static PalettedContainerRO<Holder<Biome>> biomes(CompoundTag tag, PalettedContainerFactory factory, java.util.function.Function<String, Holder<Biome>> find) {
		PalettedContainer<Holder<Biome>> result = factory.createForBiomes();
		List<Holder<Biome>> palette = new ArrayList<>();
		for (Tag name : tag.getListOrEmpty("palette")) palette.add(find.apply(name.asString().orElse("")));
		if (palette.isEmpty()) return result;
		SimpleBitStorage data = storage(tag, palette.size(), BIOME_CELLS, 1);
		for (int i = 0; i < BIOME_CELLS; i++) {
			int x = i & 3, y = i >> 4, z = i >> 2 & 3;
			Holder<Biome> biome = palette.get(data == null ? 0 : data.get(i));
//? if >=26.4 {
			// One biome per block since then, one for 4x4x4 blocks before.
			result.fillUnchecked(x * 4, y * 4, z * 4, x * 4 + 3, y * 4 + 3, z * 4 + 3, biome);
//?} else {
/*			result.set(x, y, z, biome);
*///?}
		}
		return result;
	}

	/** Null when the whole section holds one value. */
	private static SimpleBitStorage storage(CompoundTag tag, int palette, int cells, int leastBits) {
		long[] data = tag.getLongArray("data").orElse(null);
		if (data == null || palette == 1) return null;
		for (int bits = Math.max(leastBits, Mth.ceillog2(palette)); bits <= 32; bits++) {
			int perLong = 64 / bits;
			if ((cells + perLong - 1) / perLong == data.length) return new SimpleBitStorage(bits, cells, data);
		}
		throw new IllegalArgumentException("Section abîmée");
	}

	/** A block is written differently by each version of the game. */
	private static BlockState state(Tag tag) {
//? if >1.21.1 {
		CompoundTag entry = tag.asCompound().orElseGet(CompoundTag::new);
		String name = tag.asString().or(() -> entry.getString("")).or(() -> entry.getString("id")).or(() -> entry.getString("Name")).orElse("");
//?} else {
/*		CompoundTag entry = tag instanceof CompoundTag compound ? compound : new CompoundTag();
		String name = tag instanceof StringTag text ? text.getAsString() : entry.getString(entry.contains("") ? "" : entry.contains("id") ? "id" : "Name");
*///?}
		Identifier id = Identifier.tryParse(name);
		var block = id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
		if (block == null) return Blocks.STONE.defaultBlockState();
		BlockState state = block.defaultBlockState();
//? if >1.21.1 {
		CompoundTag properties = entry.getCompound("properties").or(() -> entry.getCompound("Properties")).orElseGet(CompoundTag::new);
//?} else {
/*		CompoundTag properties = entry.getCompound(entry.contains("properties") ? "properties" : "Properties");
*///?}
		for (String key : properties.keySet()) {
			Property<?> property = block.getStateDefinition().getProperty(key);
			if (property != null) state = with(state, property, properties.getStringOr(key, ""));
		}
		return state;
	}

	private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
		return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
	}

	private static DataLayer light(CompoundTag section, String name) {
//? if >1.21.1 {
		return section.getByteArray(name).map(DataLayer::new).or(() -> section.getByte(name + "_fill").map(level -> new DataLayer(level.intValue()))).orElse(null);
//?} else {
/*		return section.contains(name) ? new DataLayer(section.getByteArray(name)) : section.contains(name + "_fill") ? new DataLayer(section.getByte(name + "_fill")) : null;
*///?}
	}

	/** A copy of what surrounds the player, to be written on another thread. */
	static CompoundTag capture(ClientLevel level, BlockPos spot, float yaw, long time, boolean server) {
		CompoundTag stage = new CompoundTag();
		stage.putIntArray("spot", new int[] {spot.getX(), spot.getY(), spot.getZ()});
		double[] view = view(level, spot, -Math.toRadians(yaw));
		stage.putDouble("heading", view[0]);
		stage.putFloat("pitch", PITCH);
		stage.putDouble("distance", view[1] / CLOSER);
		CompoundTag root = new CompoundTag();
		root.put("stage", stage);
		root.putLong("time", time);
		root.putInt("radius", RADIUS);
		root.putString("dimension", level.dimensionTypeRegistration().unwrapKey().map(key -> key.identifier().toString()).orElse("minecraft:overworld"));

		Codec<PalettedContainer<BlockState>> codec = level.palettedContainerFactory().blockStatesContainerCodec();
		int low = Math.max(level.getMinSectionY(), spot.getY() - BELOW >> 4), high = Math.min(level.getMaxSectionY(), spot.getY() + ABOVE >> 4);
		int cx = spot.getX() >> 4, cz = spot.getZ() >> 4;
		ListTag chunks = new ListTag();
		for (int x = cx - RADIUS; x <= cx + RADIUS; x++) {
			for (int z = cz - RADIUS; z <= cz + RADIUS; z++) {
				LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
				if (chunk != null) chunks.add(chunk(level, chunk, x, z, low, high, codec, server));
			}
		}
		root.put("chunks", chunks);
		return root;
	}

	/** The direction closest to the wanted one from which nothing hides the player, and how far away the camera can be. */
	private static double[] view(ClientLevel level, BlockPos spot, double wanted) {
		Vec3 head = Vec3.atBottomCenterOf(spot).add(0, 1.5, 0);
		double[] best = {wanted, 0};
		for (int turn : new int[] {0, 25, -25, 50, -50, 80, -80, 115, -115, 150, -150, 180}) {
			double heading = wanted + Math.toRadians(turn), p = Math.toRadians(PITCH);
			Vec3 back = new Vec3(-Math.sin(heading) * Math.cos(p), Math.sin(p), -Math.cos(heading) * Math.cos(p));
			var hit = level.clip(new ClipContext(head, head.add(back.scale(DISTANCE + 1)), ClipContext.Block.VISUAL, ClipContext.Fluid.ANY, CollisionContext.empty()));
			double free = hit.getType() == HitResult.Type.MISS ? DISTANCE : hit.getLocation().distanceTo(head) - 1;
			if (free > best[1] + 0.5) best = new double[] {heading, free};
			if (free >= DISTANCE) break;
		}
		return new double[] {best[0], Math.max(2.5, best[1])};
	}

	private static CompoundTag chunk(ClientLevel level, LevelChunk chunk, int x, int z, int low, int high, Codec<PalettedContainer<BlockState>> codec, boolean server) {
		ListTag sections = new ListTag();
		for (int y = low; y <= high; y++) {
			LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(y));
			CompoundTag tag = new CompoundTag();
			tag.putInt("y", y);
			if (!section.hasOnlyAir()) tag.put("blocks", codec.encodeStart(NbtOps.INSTANCE, section.getStates()).getOrThrow());
			tag.put("biomes", biomes(section.getBiomes()));
			SectionPos at = SectionPos.of(x, y, z);
			light(tag, "block_light", level.getLightEngine().getLayerListener(LightLayer.BLOCK).getDataLayerData(at));
			light(tag, "sky_light", level.getLightEngine().getLayerListener(LightLayer.SKY).getDataLayerData(at));
			sections.add(tag);
		}
		ListTag blockEntities = new ListTag();
		for (BlockEntity entity : chunk.getBlockEntities().values()) {
			int y = entity.getBlockPos().getY() >> 4;
			if (y < low || y > high) continue;
			CompoundTag tag = entity.saveWithFullMetadata(level.registryAccess());
			List.copyOf(tag.keySet()).stream().filter(key -> !LOOK.contains(key) && (server || !TEXTS.contains(key))).forEach(tag::remove);
			blockEntities.add(tag);
		}
		CompoundTag result = new CompoundTag();
		result.putInt("x", x);
		result.putInt("z", z);
		result.put("sections", sections);
		result.put("block_entities", blockEntities);
		return result;
	}

	private static CompoundTag biomes(PalettedContainerRO<Holder<Biome>> biomes) {
		List<String> palette = new ArrayList<>();
		int[] cells = new int[BIOME_CELLS];
		for (int i = 0; i < BIOME_CELLS; i++) {
			int x = i & 3, y = i >> 4, z = i >> 2 & 3;
//? if >=26.4 {
			Holder<Biome> biome = biomes.get(x * 4, y * 4, z * 4);
//?} else {
/*			Holder<Biome> biome = biomes.get(x, y, z);
*///?}
			String name = biome.unwrapKey().map(key -> key.identifier().toString()).orElse("minecraft:plains");
			if (!palette.contains(name)) palette.add(name);
			cells[i] = palette.indexOf(name);
		}
		CompoundTag tag = new CompoundTag();
		ListTag names = new ListTag();
		palette.forEach(name -> names.add(StringTag.valueOf(name)));
		tag.put("palette", names);
		if (palette.size() > 1) tag.putLongArray("data", new SimpleBitStorage(Mth.ceillog2(palette.size()), BIOME_CELLS, cells).getRaw());
		return tag;
	}

	private static void light(CompoundTag section, String name, DataLayer light) {
		if (light != null) section.putByteArray(name, light.getData().clone());
	}
}
