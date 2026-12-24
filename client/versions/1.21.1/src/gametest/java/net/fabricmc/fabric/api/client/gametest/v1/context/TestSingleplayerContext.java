package net.fabricmc.fabric.api.client.gametest.v1.context;

import client.zenthra.test.driver.Driver;
import net.minecraft.client.gui.screens.TitleScreen;

public final class TestSingleplayerContext implements AutoCloseable {
	private final TestServerContext server = new TestServerContext();

	public TestServerContext getServer() {
		return server;
	}

	@Override
	public void close() {
		Driver.run(mc -> {
			if (mc.level == null) return null;
			mc.level.disconnect();
			mc.disconnect();
			mc.setScreen(new TitleScreen());
			return null;
		});
		Driver.waitTicks(1);
	}
}
