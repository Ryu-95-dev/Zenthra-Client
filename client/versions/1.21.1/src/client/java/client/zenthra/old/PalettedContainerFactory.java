package client.zenthra.old;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

/** What a piece of the world is made of, under the names of the newer versions of the game. */
public record PalettedContainerFactory(Registry<Biome> biomes) {
	public static PalettedContainerFactory create(RegistryAccess registries) {
		return new PalettedContainerFactory(registries.registryOrThrow(Registries.BIOME));
	}

	public LevelChunkSection section() {
		return new LevelChunkSection(biomes);
	}

	public PalettedContainer<BlockState> createForBlockStates() {
		return new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, Blocks.AIR.defaultBlockState(), PalettedContainer.Strategy.SECTION_STATES);
	}

	public PalettedContainer<Holder<Biome>> createForBiomes() {
		return new PalettedContainer<>(biomes.asHolderIdMap(), biomes.getHolderOrThrow(Biomes.PLAINS), PalettedContainer.Strategy.SECTION_BIOMES);
	}

	public Codec<PalettedContainer<BlockState>> blockStatesContainerCodec() {
		return PalettedContainer.codecRW(Block.BLOCK_STATE_REGISTRY, BlockState.CODEC, PalettedContainer.Strategy.SECTION_STATES, Blocks.AIR.defaultBlockState());
	}
}
