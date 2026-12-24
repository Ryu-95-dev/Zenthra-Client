package client.zenthra.mixin;

//? if >=26.3 {
import com.mojang.renderpearl.api.buffers.GpuBuffer;
//?} else {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
*///?}
import java.util.Map;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PostPass.class)
public interface PostPassAccessor {
	@Accessor("customUniforms")
	Map<String, GpuBuffer> zenthra$uniforms();
}
