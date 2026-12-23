package client.zenthra.mixin;

import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.storage.PrimaryLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PrimaryLevelData.class)
public interface PrimaryLevelDataAccessor {
	@Accessor("settings")
	LevelSettings zenthra$settings();

	/** Before 26.1, the only way to allow commands afterwards. */
	@Accessor("settings")
	void zenthra$settings(LevelSettings settings);
}
