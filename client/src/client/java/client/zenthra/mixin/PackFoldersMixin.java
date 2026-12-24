package client.zenthra.mixin;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.level.validation.DirectoryValidator;
//? if >=26.4 {
import net.minecraft.world.level.validation.ContentValidationException;
//?} else {
/*import net.minecraft.world.level.validation.ForbiddenSymlinkInfo;
*///?}
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game only reads the packs lying directly in the folder: those in subfolders count too. After PolyPlus, GPL-3.0, © Polyfrost. */
@Mixin(FolderRepositorySource.class)
public abstract class PackFoldersMixin {
	@Unique
	private static final PackSelectionConfig ZENTHRA$CONFIG = new PackSelectionConfig(false, Pack.Position.TOP, false);

	@Shadow @Final private Path folder;
	@Shadow @Final private PackType packType;
	@Shadow @Final private PackSource packSource;
	@Shadow @Final private DirectoryValidator validator;

	@Inject(method = "loadPacks", at = @At("TAIL"))
	private void zenthra$loadNestedPacks(Consumer<Pack> result, CallbackInfo ci) {
		if (this.packType != PackType.CLIENT_RESOURCES) return;
		zenthra$walk(this.folder, 0, result, new HashSet<>());
	}

	@Unique
	private void zenthra$walk(Path dir, int depth, Consumer<Pack> result, Set<Path> ancestors) {
		if (depth > 6) return;
		Path real;
		try {
			real = dir.toRealPath();
		} catch (IOException e) {
			return;
		}
		if (!ancestors.add(real)) return;
		List<Path> groups = new ArrayList<>();
		try (DirectoryStream<Path> children = Files.newDirectoryStream(dir)) {
			for (Path child : children) {
				if (zenthra$forbidden(child)) continue;
				Pack.ResourcesSupplier resources = depth == 0 ? null : zenthra$detect(child);
				if (resources != null) {
					String id = "file/" + this.folder.relativize(child).toString().replace('\\', '/');
					PackLocationInfo info = new PackLocationInfo(id, Component.literal(child.getFileName().toString()), this.packSource, Optional.empty());
					Pack pack = Pack.readMetaAndCreate(info, resources, this.packType, ZENTHRA$CONFIG);
					if (pack != null) result.accept(pack);
				} else if (Files.isDirectory(child)
					&& !child.getFileName().toString().startsWith(".")
					&& !Files.isRegularFile(child.resolve("pack.mcmeta"))) {
					groups.add(child);
				}
			}
		} catch (IOException ignored) {
		}
		for (Path group : groups) zenthra$walk(group, depth + 1, result, ancestors);
		ancestors.remove(real);
	}

	@Unique
	private Pack.ResourcesSupplier zenthra$detect(Path entry) {
		try {
			BasicFileAttributes attributes = Files.readAttributes(entry, BasicFileAttributes.class);
			if (attributes.isDirectory()) {
				if (!Files.isRegularFile(entry.resolve("pack.mcmeta"))) return null;
//? if >=26.4 {
				try {
					this.validator.validateKnownDirectory(entry.toRealPath());
				} catch (ContentValidationException e) {
					return null;
				}
				return new PathPackResources.PathResourcesSupplier(entry);
//?} else {
/*	            List<ForbiddenSymlinkInfo> issues = new ArrayList<>();
				this.validator.validateKnownDirectory(entry.toRealPath(), issues);
				return issues.isEmpty() ? new PathPackResources.PathResourcesSupplier(entry) : null;
*///?}
			}
			if (attributes.isRegularFile() && entry.getFileName().toString().endsWith(".zip")) {
				return new FilePackResources.FileResourcesSupplier(entry);
			}
		} catch (IOException ignored) {
		}
		return null;
	}

	@Unique
	private boolean zenthra$forbidden(Path entry) {
		try {
//? if <26.4 {
/*			List<ForbiddenSymlinkInfo> issues = new ArrayList<>();
*///?}
			Path link = entry;
			for (int hops = 0; Files.isSymbolicLink(link); hops++) {
				if (hops >= 40) return true;
//? if >=26.4 {
				this.validator.validateAndResolveLink(link);
//?} else {
/*				this.validator.validateSymlink(link, issues);
				if (!issues.isEmpty()) return true;
*///?}
				link = link.resolveSibling(Files.readSymbolicLink(link));
			}
			return false;
		} catch (IOException e) {
			return true;
//? if >=26.4 {
		} catch (ContentValidationException e) {
			return true;
//?}
		}
	}
}
