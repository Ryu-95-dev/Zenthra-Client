package client.zenthra.lobby;

import client.zenthra.Zenthra;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.Util;

/** Biomes, dimensions and tags: the game only reads them when a world opens, the menu needs them before. */
//? if >1.21.1 {
record LobbyRegistries(RegistryAccess.Frozen access, List<Registry.PendingTags<?>> tags) {
//?} else {
/*record LobbyRegistries(RegistryAccess.Frozen access, List<Runnable> tags) {
*///?}
	/** Only used to create worlds. */
	private static final Set<ResourceKey<?>> USELESS = Set.of(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST, Registries.WORLD_PRESET, Registries.FLAT_LEVEL_GENERATOR_PRESET);

	/** Slow: never on the game's thread. */
	static LobbyRegistries load() {
		try {
			Minecraft mc = Minecraft.getInstance();
			PackRepository packs = ServerPacksSource.createPackRepository(Scenes.folder().resolve("datapacks"), mc.directoryValidator());
			packs.reload();
			packs.setSelected(List.of("vanilla"));
			return load(packs.openAllSelected());
		} catch (RuntimeException e) {
			Zenthra.LOG.warn("Données des mods illisibles pour le décor, celles du jeu suffiront", e);
//? if >=26.3 {
			return load(List.of(ServerPacksSource.createVanillaPackSource().fullResources()));
//?} else {
/*			return load(List.of(ServerPacksSource.createVanillaPackSource()));
*///?}
		}
	}

	private static LobbyRegistries load(List<PackResources> sources) {
		try (var resources = new MultiPackResourceManager(PackType.SERVER_DATA, sources)) {
			var layers = RegistryLayer.createRegistryAccess();
//? if <1.21.2 {
/*			var wanted = DynamicRegistries.getWorldRegistries().stream().filter(r -> !USELESS.contains(r.key())).toList();
			var world = RegistryDataLoader.load(resources, layers.getAccessForLoading(RegistryLayer.WORLD), wanted);
			var access = layers.replaceFrom(RegistryLayer.WORLD, world).compositeAccess();
			return new LobbyRegistries(access, access.registries().<Runnable>map(entry -> tags(resources, entry)).toList());
*///?} else {
			var tags = TagLoader.loadTagsForExistingRegistries(resources, layers.getLayer(RegistryLayer.STATIC));
			var known = TagLoader.buildUpdatedLookups(layers.getAccessForLoading(RegistryLayer.WORLD), tags);
			var wanted = DynamicRegistries.getWorldRegistries().stream().filter(r -> !USELESS.contains(r.key())).toList();
//? if >=26.1 {
			var world = RegistryDataLoader.load(resources, known, wanted, Util.backgroundExecutor()).join();
//?} else {
/*			var world = RegistryDataLoader.load(resources, known, wanted);
*///?}
			return new LobbyRegistries(layers.replaceFrom(RegistryLayer.WORLD, world).compositeAccess(), tags);
//?}
		}
	}

//? if <1.21.2 {
/*	/^* Read here, given to the registry later. After PolyPlus' LobbyRegistries. ^/
	private static <T> Runnable tags(net.minecraft.server.packs.resources.ResourceManager resources, RegistryAccess.RegistryEntry<T> entry) {
		Registry<T> registry = entry.value();
		var read = new java.util.HashMap<net.minecraft.tags.TagKey<T>, List<net.minecraft.core.Holder<T>>>();
		new TagLoader<net.minecraft.core.Holder<T>>(registry::getHolder, Registries.tagsDirPath(entry.key())).loadAndBuild(resources)
			.forEach((id, all) -> read.put(net.minecraft.tags.TagKey.create(entry.key(), id), List.copyOf(all)));
		return () -> registry.bindTags(read);
	}
*///?}

	/** On the game's thread, and never while a world is open. */
	void bind() {
//? if >1.21.1 {
		tags.forEach(Registry.PendingTags::apply);
//?} else {
/*		tags.forEach(Runnable::run);
*///?}
//? if >=26.1 {
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(access).forEach(components -> components.apply());
//?}
	}
}
