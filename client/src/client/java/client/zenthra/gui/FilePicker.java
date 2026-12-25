package client.zenthra.gui;

import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.lwjgl.system.MemoryUtil;
//? if >=26.3 {
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
//?} else {
/*import org.lwjgl.PointerBuffer;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
*///?}

/** The window of the system to choose a file. The game goes on behind it. */
public final class FilePicker {
	private static boolean open;
//? if >=26.3 {
	/** Read by the system until it answers. */
	private static SDL_DialogFileFilter.Buffer filters;
	private static SDL_DialogFileCallback answer;
//?}

	private FilePicker() {}

	/** Game thread. {@code then} is called there too, and not at all when nothing is chosen. */
	public static void png(String title, Consumer<Path> then) {
		choose(title, then, "png");
	}

	public static void zip(String title, Consumer<Path> then) {
		choose(title, then, "zip");
	}

	public static void jar(String title, Consumer<Path> then) {
		choose(title, then, "jar");
	}

	/** What ModelReader reads. */
	public static void model(String title, Consumer<Path> then) {
		choose(title, then, "glb", "obj");
	}

	/** What CapeReader reads. */
	public static void picture(String title, Consumer<Path> then) {
		choose(title, then, "png", "jpg", "jpeg");
	}

	private static void choose(String title, Consumer<Path> then, String... kinds) {
		if (open) return;
		open = true;
		String said = String.join(", ", kinds).toUpperCase(java.util.Locale.ROOT);
		Minecraft mc = Minecraft.getInstance();
//? if >=26.3 {
		// A few bytes each time, never given back: the system may still read the last ones.
		filters = SDL_DialogFileFilter.create(1);
		filters.get(0).name(MemoryUtil.memUTF8(said)).pattern(MemoryUtil.memUTF8(String.join(";", kinds)));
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
			PointerBuffer pattern = MemoryUtil.memAllocPointer(kinds.length);
			for (String kind : kinds) pattern.put(MemoryUtil.memUTF8("*." + kind));
			pattern.flip();
			String path;
			try {
				path = TinyFileDialogs.tinyfd_openFileDialog(title, null, pattern, said, false);
			} finally {
				for (int i = 0; i < kinds.length; i++) MemoryUtil.nmemFree(pattern.get(i));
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
