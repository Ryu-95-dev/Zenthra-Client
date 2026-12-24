package net.fabricmc.fabric.api.client.gametest.v1;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Fabric has no tests in the game for 1.21.1: the few methods ours use, under the same names. Never in the mod. */
public interface FabricClientGameTest {
	void runTest(ClientGameTestContext game);
}
