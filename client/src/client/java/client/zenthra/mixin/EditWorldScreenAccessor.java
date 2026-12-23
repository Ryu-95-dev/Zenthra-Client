package client.zenthra.mixin;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EditWorldScreen.class)
public interface EditWorldScreenAccessor {
	/** Told true when something changed. */
	@Accessor("callback")
	BooleanConsumer zenthra$done();

	@Accessor("levelAccess")
	LevelStorageSource.LevelStorageAccess zenthra$world();

	@Invoker("onRename")
	void zenthra$rename(String name);
}
