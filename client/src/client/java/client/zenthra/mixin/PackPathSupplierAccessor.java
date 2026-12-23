package client.zenthra.mixin;

import java.nio.file.Path;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.server.packs.PathPackResources$PathResourcesSupplier")
public interface PackPathSupplierAccessor {
	@Accessor("content")
	Path zenthra$content();
}
