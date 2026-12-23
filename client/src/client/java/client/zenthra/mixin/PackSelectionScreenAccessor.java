package client.zenthra.mixin;

import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PackSelectionScreen.class)
public interface PackSelectionScreenAccessor {
	@Accessor("model")
	PackSelectionModel zenthra$model();

	@Accessor("packDir")
	Path zenthra$packDir();

	@Accessor("ticksToReload")
	long zenthra$ticksToReload();

	@Accessor("ticksToReload")
	void zenthra$setTicksToReload(long ticks);

	@Invoker("closeWatcher")
	void zenthra$closeWatcher();

	@Invoker("copyPacks")
	static void zenthra$copyPacks(Minecraft minecraft, List<Path> files, Path targetDir) {
		throw new AssertionError();
	}
}
