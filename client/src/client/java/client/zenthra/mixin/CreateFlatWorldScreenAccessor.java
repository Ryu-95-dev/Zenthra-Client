package client.zenthra.mixin;

import java.util.function.Consumer;
import net.minecraft.client.gui.screens.CreateFlatWorldScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CreateFlatWorldScreen.class)
public interface CreateFlatWorldScreenAccessor {
	@Accessor("parent")
	CreateWorldScreen zenthra$parent();

	@Accessor("applySettings")
	Consumer<FlatLevelGeneratorSettings> zenthra$apply();
}
