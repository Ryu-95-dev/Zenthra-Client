package client.zenthra.lobby;

import com.mojang.authlib.GameProfile;
import java.util.function.Supplier;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;

/** The player, standing in the scenery and looking around. */
public final class Avatar extends RemotePlayer {
	private static final float GLANCE = 30;
	private static final int CROUCH_STEP = 3;
	private static final double SPRINT_STEP = 0.12;

	private final Supplier<PlayerSkin> skin;
	private float head, pitch, wantedHead, wantedPitch;
	private double nextGlance = 4;

	/** Where they stand once arrived. */
	public final Vec3 rest;
	public final float restYaw;
	private Motion motion;
	/** Not come yet, then there. */
	private boolean waiting, landed = true;
	private Move move;
	private long moveStart;
	private int crouching, pokes;
	private long lastPoke;

	Avatar(ClientLevel level, GameProfile profile, Supplier<PlayerSkin> skin, Vec3 rest, float restYaw) {
		super(level, profile);
		this.skin = skin;
		this.rest = rest;
		this.restYaw = restYaw;
		snapTo(rest.x, rest.y, rest.z, restYaw, 0);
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

	@Override
	public boolean shouldRender(double x, double y, double z) {
		return !waiting && super.shouldRender(x, y, z);
	}

	boolean waiting() {
		return waiting;
	}

	boolean landed() {
		return landed;
	}

	/** Comes in this way, once the scenery is shown. */
	public void begin(Motion next) {
		motion = next;
		waiting = true;
		landed = false;
	}

	/** In the scenery already. Null: they stay where they are. */
	public void follow(Motion next) {
		motion = next;
		if (next == null || next instanceof Grab) return;
		landed = false;
		next.begin(this);
	}

	/** In the player's hand, or falling from it. */
	Grab grab() {
		return motion instanceof Grab grab ? grab : null;
	}

	/** No time to watch them come. */
	void arriveNow() {
		if (landed && grab() == null) return;
		waiting = false;
		landed = true;
		motion = null;
		play(null);
		setPose(net.minecraft.world.entity.Pose.STANDING);
		stride(null);
		walkAnimation.stop();
		place(rest, restYaw);
		yHeadRot = restYaw;
		setOldPosAndRot();
	}

	@Override
	public void tick() {
		float body = yBodyRot, before = yHeadRot;
		boolean appears = waiting, moving = step();
		if (crouching > 0) setPose(--crouching > 0 && crouching / CROUCH_STEP % 2 == 1 ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING);
		super.tick();
		if (!moving) return;
		yBodyRot = yHeadRot = getYRot();
		if (appears) return;
		yBodyRotO = yBodyRot + Mth.wrapDegrees(body - yBodyRot);
		yHeadRotO = yHeadRot + Mth.wrapDegrees(before - yHeadRot);
	}

	private boolean step() {
		if (motion == null) return false;
		if (landed) {
			motion.settle(this);
			return false;
		}
		long elapsed = Lobby.ticks() - motion.startTick;
		if (elapsed < 0) return false;
		if (waiting) {
			waiting = false;
			motion.begin(this);
			setOldPosAndRot();
		}
		if (motion.advance(this, elapsed)) {
			landed = true;
			stride(null);
			if (getPose() == net.minecraft.world.entity.Pose.STANDING) play(Move.WAVE);
		}
		return true;
	}

	public void place(Vec3 at, float yaw) {
		setPos(at);
		setYRot(yaw);
		yBodyRot = yHeadRot = yaw;
	}

	public void walk(Vec3 delta) {
		move(net.minecraft.world.entity.MoverType.SELF, delta);
	}

	public double leap() {
		jumpFromGround();
		return getDeltaMovement().y;
	}

	public void stride(Vec3 step) {
		setSprinting(step != null && Math.hypot(step.x, step.z) > SPRINT_STEP);
		setDeltaMovement(step == null ? Vec3.ZERO : step);
	}

	public void play(Move next) {
		move = next;
		moveStart = Util.getNanos();
	}

	/** Clicked three times they wave, eight times they crouch. After PolyPlus' LobbyAntics. */
	void poke() {
		if (!landed || crouching > 0 || grab() != null) return;
		long now = Util.getNanos();
		if (now - lastPoke > 500_000_000L) pokes = 0;
		lastPoke = now;
		pokes++;
		if (pokes == 3) play(Move.WAVE);
		if (pokes == 8) {
			pokes = 0;
			play(null);
			crouching = CROUCH_STEP * 8;
		}
	}

	/** The game has posed them: adds what they are doing. */
	public void pose(PlayerModel model) {
		if (grab() != null) {
			grab().pose(model);
			return;
		}
		if (move == null) return;
		float seconds = (Util.getNanos() - moveStart) / 1e9f;
		if (move.over(seconds)) move = null;
		else move.pose(model, seconds);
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
