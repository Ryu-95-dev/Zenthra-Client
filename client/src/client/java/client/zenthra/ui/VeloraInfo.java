package client.zenthra.ui;

import client.zenthra.core.Velora;
import org.polyfrost.mediasession.MediaInfo;

/** In Java: the library keeps this constructor from Kotlin. */
final class VeloraInfo {
	private VeloraInfo() {}

	static MediaInfo of(Velora.Now now) {
		return new MediaInfo("velora", "velora", "Velora", now.pid(), now.title(), now.artist(), now.album() == null ? "" : now.album(), "", now.playing(),
			now.positionMs(), false, now.durationMs(), 1, now.at(), true, now.canNext(), true, true, true, false, now.at());
	}
}
