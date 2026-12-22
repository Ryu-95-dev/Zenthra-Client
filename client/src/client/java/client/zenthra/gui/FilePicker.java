package client.zenthra.gui;

import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.lwjgl.system.MemoryUtil;
//? if >=26.1 {
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
//?} else {
/*import org.lwjgl.PointerBuffer;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
*///?}

/** The window of the system to choose a picture. The game goes on behind it. */
public final class FilePicker {
	private static boolean open;
//? if >=26.1 {
	/** Read by the system until it answers. */
	private static SDL_DialogFileFilter.Buffer filters;
	private static SDL_DialogFileCallback answer;
//?}

	private FilePicker() {}

	/** Game thread. {@code then} is called there too, and not at all when nothing is chosen. */
	public static void png(String title, Consumer<Path> then) {
		if (open) return;
		open = true;
		Minecraft mc = Minecraft.getInstance();
//? if >=26.1 {
		if (filters == null) {
			filters = SDL_DialogFileFilter.create(1);
			filters.get(0).name(MemoryUtil.memUTF8("PNG")).pattern(MemoryUtil.memUTF8("png"));
		}
		answer = SDL_DialogFileCallback.create((data, files, filter) -> {
			long first = files == MemoryUtil.NULL ? MemoryUtil.NULL : MemoryUtil.memGetAddress(files);
			String path = first == MemoryUtil.NULL ? null : MemoryUtil.memUTF8(first);
			mc.execute(() -> {
				answer.free();
				done(path, then);
			});
		});
		SDLDialog.SDL_ShowOpenFileDialog(answer, MemoryUtil.NULL, mc.getWindow().handle(), filters, (CharSequence) null, false);
//?} else {
/*		Thread.ofPlatform().daemon().name("Zenthra file picker").start(() -> {
			PointerBuffer pattern = MemoryUtil.memAllocPointer(1);
			var text = MemoryUtil.memUTF8("*.png");
			String path;
			try {
				path = TinyFileDialogs.tinyfd_openFileDialog(title, null, pattern.put(0, text), "PNG", false);
			} finally {
				MemoryUtil.memFree(text);
				MemoryUtil.memFree(pattern);
			}
			mc.execute(() -> done(path, then));
		});
*///?}
	}

	private static void done(String path, Consumer<Path> then) {
		open = false;
		if (path != null) then.accept(Path.of(path));
	}
}
