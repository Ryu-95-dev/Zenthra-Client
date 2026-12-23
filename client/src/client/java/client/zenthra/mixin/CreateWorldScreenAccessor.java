package client.zenthra.mixin;

import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.WorldDataConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** What the game's page does, for Zenthra's own. */
@Mixin(CreateWorldScreen.class)
public interface CreateWorldScreenAccessor {
	@Accessor("recreated")
	boolean zenthra$recreated();

	@Invoker("onCreate")
	void zenthra$create();

	@Invoker("openDataPackSelectionScreen")
	void zenthra$dataPacks(WorldDataConfiguration configuration);

	@Invoker("openExperimentsScreen")
	void zenthra$experiments(WorldDataConfiguration configuration);
}
