package client.zenthra.hot;

import com.llamalad7.mixinextras.utils.MixinInternals;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Comes before any class of the game is loaded. */
public final class GatePlugin implements IMixinConfigPlugin {
	@Override
	public void onLoad(String mixinPackage) {
		try {
			MixinInternals.registerExtension(new GateExtension());
		} catch (Throwable e) {
			// The mods of the list then wait for the next start, as the others do.
			LoggerFactory.getLogger("Zenthra").warn("Mods : pas de changement en jeu", e);
		}
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		return true;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
