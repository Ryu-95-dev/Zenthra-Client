package net.fabricmc.fabric.api.client.gametest.v1;

import client.zenthra.test.driver.Driver;
import client.zenthra.test.driver.KeyboardAccess;
import client.zenthra.test.driver.MouseAccess;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.lwjgl.glfw.GLFW;

public final class TestInput {
	private static void send(Consumer<Minecraft> event) {
		Driver.run(mc -> {
			Driver.sending = true;
			try {
				event.accept(mc);
			} finally {
				Driver.sending = false;
			}
			return null;
		});
	}

	private static int modifiers() {
		return (Driver.KEYS.contains(InputConstants.KEY_LSHIFT) ? GLFW.GLFW_MOD_SHIFT : 0) | (Driver.KEYS.contains(InputConstants.KEY_LCONTROL) ? GLFW.GLFW_MOD_CONTROL : 0) | (Driver.KEYS.contains(InputConstants.KEY_LALT) ? GLFW.GLFW_MOD_ALT : 0);
	}

	private static void key(int key, boolean down) {
		if (down) Driver.KEYS.add(key);
		else Driver.KEYS.remove(key);
		send(mc -> mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key, 0, down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, modifiers()));
	}

	private static void bound(Function<Options, KeyMapping> of, boolean down) {
		var key = Driver.run(mc -> KeyBindingHelper.getBoundKeyOf(of.apply(mc.options)));
		if (key.getType() == InputConstants.Type.MOUSE) mouse(key.getValue(), down);
		else key(key.getValue(), down);
	}

	private static void mouse(int button, boolean down) {
		send(mc -> ((MouseAccess) mc.mouseHandler).test$press(mc.getWindow().getWindow(), button, down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, modifiers()));
	}

	public void holdKey(int key) {
		key(key, true);
	}

	public void holdKey(Function<Options, KeyMapping> of) {
		bound(of, true);
	}

	public void releaseKey(int key) {
		key(key, false);
	}

	public void releaseKey(Function<Options, KeyMapping> of) {
		bound(of, false);
	}

	public void pressKey(int key) {
		key(key, true);
		key(key, false);
		Driver.waitTicks(1);
	}

	public void pressKey(Function<Options, KeyMapping> of) {
		bound(of, true);
		bound(of, false);
		Driver.waitTicks(1);
	}

	public void holdKey(KeyMapping key) {
		bound(options -> key, true);
	}

	public void releaseKey(KeyMapping key) {
		bound(options -> key, false);
	}

	public void pressKey(KeyMapping key) {
		pressKey(options -> key);
	}

	public void holdKeyFor(int key, int ticks) {
		key(key, true);
		Driver.waitTicks(ticks);
		key(key, false);
	}

	public void holdKeyFor(Function<Options, KeyMapping> of, int ticks) {
		bound(of, true);
		Driver.waitTicks(ticks);
		bound(of, false);
	}

	public void holdControl() {
		key(InputConstants.KEY_LCONTROL, true);
	}

	public void releaseControl() {
		key(InputConstants.KEY_LCONTROL, false);
	}

	public void holdMouse(int button) {
		mouse(button, true);
	}

	public void releaseMouse(int button) {
		mouse(button, false);
	}

	public void pressMouse(int button) {
		mouse(button, true);
		mouse(button, false);
		Driver.waitTicks(1);
	}

	public void typeChars(String text) {
		text.codePoints().forEach(c -> send(mc -> ((KeyboardAccess) mc.keyboardHandler).test$type(mc.getWindow().getWindow(), c, 0)));
	}

	public void scroll(double amount) {
		send(mc -> ((MouseAccess) mc.mouseHandler).test$scroll(mc.getWindow().getWindow(), 0, amount));
	}

	public void setCursorPos(double x, double y) {
		send(mc -> ((MouseAccess) mc.mouseHandler).test$move(mc.getWindow().getWindow(), x, y));
		Driver.frame();
	}

	public void resizeWindow(int width, int height) {
		Driver.run(mc -> {
			mc.getWindow().setWindowed(width, height);
			return null;
		});
		for (int i = 0; i < 40 && Driver.run(mc -> mc.getWindow().getWidth() != width || mc.getWindow().getHeight() != height); i++) Driver.waitTicks(1);
		Driver.waitTicks(1);
	}
}
