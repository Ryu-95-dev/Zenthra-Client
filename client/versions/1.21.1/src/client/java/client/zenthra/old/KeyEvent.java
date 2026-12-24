package client.zenthra.old;

/** A key, as the newer versions of the game give it. */
public record KeyEvent(int key, int scancode, int modifiers) {
	public boolean isEscape() {
		return key == 256;
	}
}
