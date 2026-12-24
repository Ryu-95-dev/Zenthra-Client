package net.fabricmc.fabric.api.client.gametest.v1.context;

import client.zenthra.test.driver.Driver;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import org.apache.commons.lang3.function.FailableFunction;

public final class TestServerContext {
	public void runCommand(String command) {
		computeOnServer(server -> {
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
			return null;
		});
	}

	/** The server goes on while the game waits for the test. */
	public <T, E extends Throwable> T computeOnServer(FailableFunction<MinecraftServer, T, E> action) throws E {
		IntegratedServer server = Driver.run(mc -> mc.getSingleplayerServer());
		return Driver.get(server.submit(() -> {
			try {
				return action.apply(server);
			} catch (Throwable wrong) {
				throw new RuntimeException(wrong);
			}
		}));
	}
}
