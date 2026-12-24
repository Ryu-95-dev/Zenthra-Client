package net.fabricmc.fabric.api.client.gametest.v1.context;

import client.zenthra.test.driver.Driver;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.apache.commons.lang3.function.FailableConsumer;
import org.apache.commons.lang3.function.FailableFunction;

public final class ClientGameTestContext {
	private final TestInput input = new TestInput();

	public TestInput getInput() {
		return input;
	}

	public void waitTick() {
		Driver.waitTicks(1);
	}

	public void waitTicks(int ticks) {
		Driver.waitTicks(ticks);
	}

	public int waitFor(Predicate<Minecraft> wanted) {
		return waitFor(wanted, 200);
	}

	public int waitFor(Predicate<Minecraft> wanted, int most) {
		for (int i = 0; i <= most; i++) {
			if (Driver.run(wanted::test)) return i;
			Driver.waitTicks(1);
		}
		throw new AssertionError("Attente trop longue : " + most + " ticks, écran " + Driver.run(mc -> String.valueOf(mc.screen)));
	}

	public int waitForScreen(Class<? extends Screen> screen) {
		return waitFor(mc -> screen == null ? mc.screen == null : screen.isInstance(mc.screen));
	}

	public void setScreen(Supplier<Screen> screen) {
		runOnClient(mc -> mc.setScreen(screen.get()));
		Driver.waitTicks(1);
	}

	public void takeScreenshot(String name) {
		Driver.picture(name);
	}

	public TestWorldBuilder worldBuilder() {
		return new TestWorldBuilder();
	}

	public <E extends Throwable> void runOnClient(FailableConsumer<Minecraft, E> action) throws E {
		Driver.<Void, E>run(mc -> {
			action.accept(mc);
			return null;
		});
	}

	public <T, E extends Throwable> T computeOnClient(FailableFunction<Minecraft, T, E> action) throws E {
		return Driver.run(action);
	}
}
