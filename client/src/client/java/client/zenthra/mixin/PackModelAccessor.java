package client.zenthra.mixin;

import java.util.function.Consumer;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PackSelectionModel.class)
public interface PackModelAccessor {
	@Accessor("repository")
	PackRepository zenthra$repository();

	@Accessor("output")
	Consumer<PackRepository> zenthra$output();

	@Mutable
	@Accessor("onListChanged")
//? if >1.21.1 {
	void zenthra$setOnListChanged(Consumer<PackSelectionModel.EntryBase> callback);
//?} else {
/*	void zenthra$setOnListChanged(Runnable callback);
*///?}

	@Invoker("updateRepoSelectedList")
	void zenthra$updateRepoSelectedList();
}
