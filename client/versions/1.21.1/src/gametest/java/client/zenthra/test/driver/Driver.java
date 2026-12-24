package client.zenthra.test.driver;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.apache.commons.lang3.function.FailableFunction;

/**
 * The test and the game take turns: at the end of a frame that follows a tick, the game does what the test asks for,
 * until the test wants to wait.
 */
public final class Driver implements ClientModInitializer {
	public static final Set<Integer> KEYS = ConcurrentHashMap.newKeySet();
	public static volatile boolean sending;
	/** The test itself puts the window away. */
	public static volatile boolean minimised;
	private static final BlockingQueue<Runnable> TASKS = new LinkedBlockingQueue<>();
	private static final Semaphore TURN = new Semaphore(0);
	/** The test lets the game go on. */
	private static final Runnable GO = () -> {};
	private static int ticks, wanted = 1, pictures;
	private static boolean started, over, busy, anyFrame;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> ticks++);
	}

	/** The end of a frame, on the game's thread. */
	public static void frameEnd() {
		var mc = Minecraft.getInstance();
		if (busy || over) return;
		if (!started) {
			if (mc.screen == null || mc.getOverlay() != null) return;
			started = true;
			mc.options.pauseOnLostFocus = false;
			var test = new Thread(Driver::play, "Essai");
			test.setDaemon(true);
			test.start();
		} else if (!anyFrame && ticks < wanted) return;
		busy = true;
		TURN.release();
		try {
			for (Runnable task; (task = TASKS.take()) != GO; ) task.run();
		} catch (InterruptedException stop) {
			Thread.currentThread().interrupt();
		} finally {
			busy = false;
		}
	}

	private static void play() {
		TURN.acquireUninterruptibly();
		try {
			for (var test : FabricLoader.getInstance().getEntrypoints("fabric-client-gametest", FabricClientGameTest.class)) test.runTest(new ClientGameTestContext());
			System.out.println("Essai fini");
			run(mc -> {
				mc.stop();
				return over = true;
			});
			TASKS.add(GO);
		} catch (Throwable wrong) {
			wrong.printStackTrace();
			picture("erreur");
			Runtime.getRuntime().halt(1);
		}
	}

	private static void go(int more) {
		run(mc -> {
			wanted = ticks + more;
			anyFrame = more == 0;
			return null;
		});
		TASKS.add(GO);
		TURN.acquireUninterruptibly();
	}

	public static void waitTicks(int count) {
		for (int i = 0; i < count; i++) go(1);
	}

	/** One frame, with or without a tick. */
	public static void frame() {
		go(0);
	}

	public static <T, E extends Throwable> T run(FailableFunction<Minecraft, T, E> action) throws E {
		var result = new CompletableFuture<T>();
		TASKS.add(() -> {
			try {
				result.complete(action.apply(Minecraft.getInstance()));
			} catch (Throwable wrong) {
				result.completeExceptionally(wrong);
			}
		});
		return get(result);
	}

	@SuppressWarnings("unchecked")
	public static <T, E extends Throwable> T get(CompletableFuture<T> result) throws E {
		try {
			return result.get();
		} catch (InterruptedException wrong) {
			throw new IllegalStateException(wrong);
		} catch (ExecutionException wrong) {
			throw (E) wrong.getCause();
		}
	}

	public static void picture(String name) {
		frame();
		frame();
		run(mc -> {
			var folder = mc.gameDirectory.toPath().resolve("screenshots");
			try (var picture = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
				Files.createDirectories(folder);
				picture.writeToFile(folder.resolve("%04d_%s.png".formatted(pictures++, name)));
			} catch (IOException wrong) {
				throw new java.io.UncheckedIOException(wrong);
			}
			return null;
		});
	}
}
