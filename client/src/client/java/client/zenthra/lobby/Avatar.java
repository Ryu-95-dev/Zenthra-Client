package client.zenthra.lobby;

import com.mojang.authlib.GameProfile;
import java.util.function.Supplier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;

/** The player, standing in the scenery and looking around. */
final class Avatar extends RemotePlayer {
	private static final float GLANCE = 30;

	private final Supplier<PlayerSkin> skin;
	private float head, pitch, wantedHead, wantedPitch;
	private double nextGlance = 4;

	Avatar(ClientLevel level, GameProfile profile, Supplier<PlayerSkin> skin) {
		super(level, profile);
		this.skin = skin;
	}

	@Override
	public PlayerSkin getSkin() {
		return Looks.shown(skin.get());
	}

	@Override
	public boolean isModelPartShown(PlayerModelPart part) {
		return true;
	}

	/** Never too far away to be drawn. */
	@Override
	public double distanceToSqr(Vec3 from) {
		return 0;
	}

	/** Set for every frame, so there is nothing to smooth between two ticks. */
	void face(float body, double time, double elapsed, boolean animated) {
		if (!animated) {
			head = pitch = 0;
		} else {
			if (time > nextGlance) {
				nextGlance = time + 2.5 + random.nextDouble() * 4;
				wantedHead = random.nextFloat() < 0.4f ? 0 : (random.nextFloat() * 2 - 1) * GLANCE;
				wantedPitch = random.nextFloat() * 10 - 4;
			}
			float share = (float) (1 - Math.exp(-elapsed * 5));
			head = Mth.lerp(share, head, wantedHead);
			pitch = Mth.lerp(share, pitch, wantedPitch);
		}
		setYRot(body);
		yRotO = body;
		yBodyRot = yBodyRotO = body + head * 0.18f;
		yHeadRot = yHeadRotO = body + head;
		setXRot(pitch);
		xRotO = pitch;
	}
}
