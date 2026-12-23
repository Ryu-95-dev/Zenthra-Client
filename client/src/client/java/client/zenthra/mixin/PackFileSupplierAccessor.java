package client.zenthra.mixin;

import java.io.File;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.server.packs.FilePackResources$FileResourcesSupplier")
public interface PackFileSupplierAccessor {
	@Accessor("content")
	File zenthra$content();
}
