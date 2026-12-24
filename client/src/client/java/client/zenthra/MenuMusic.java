package client.zenthra;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundEvent;

/** What plays in the main menu: the game's music, Zenthra's, or nothing. The game itself plays it, at its own music volume. */
public final class MenuMusic {
	private static final Music ZENTHRA = new Music(Holder.direct(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("zenthra", "music.menu"))), 20, 600, true);

	private MenuMusic() {}

	public static Music instead(Music game) {
		if (game != Musics.MENU) return game;
		return switch (Zenthra.UI.music.get()) {
			case "zenthra" -> ZENTHRA;
			case "none" -> null;
			default -> game;
		};
	}

	/** The game lets a music end when nothing replaces it: silence is wanted at once. */
	public static void chosen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getMusicManager() == null || !Zenthra.UI.music.get().equals("none")) return;
		mc.getMusicManager().stopPlaying(Musics.MENU);
		mc.getMusicManager().stopPlaying(ZENTHRA);
	}
}
