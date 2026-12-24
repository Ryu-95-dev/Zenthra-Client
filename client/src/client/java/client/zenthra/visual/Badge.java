package client.zenthra.visual;

import client.zenthra.Zenthra;
import client.zenthra.core.BadgeService;
import client.zenthra.core.BadgeService.Worn;
import client.zenthra.cosmetics.Models;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
//? if >=1.21.9 {
import net.minecraft.network.chat.FontDescription;
//?}
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.ProfileKeyPair;

/** Zenthra's mark before the names of those who play with it, among the players of a server. Only for those who show their own. */
public final class Badge {
	/** Zenthra's own service, see service/README.md. Empty: nothing of this is shown. */
	private static final String ADDRESS = System.getProperty("zenthra.badge", "https://zenthra.zenthra-client.workers.dev");
	private static final long MINUTE = 60_000, SETTLED = 5_000;

	private static final Identifier FONT = Identifier.fromNamespaceAndPath("zenthra", "badge");
	private static final Component MARK = Component.literal("\uE000 ").withStyle(Style.EMPTY.withColor(0xA78BFA).withBold(false).withItalic(false).withUnderlined(false).withStrikethrough(false).withObfuscated(false)
//? if >=1.21.9 {
		.withFont(new FontDescription.Resource(FONT)));
//?} else {
/*		.withFont(FONT));
*///?}

	private record Answer(boolean there, long until, Worn worn) {}

	private static final BadgeService SERVICE = new BadgeService(ADDRESS);
	private static final Map<UUID, Answer> KNOWN = new ConcurrentHashMap<>();
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Zenthra Badge");
		thread.setDaemon(true);
		return thread;
	});

	private static volatile boolean busy;
	private static volatile boolean seen;
	private static volatile long nextHere;
	private static volatile long nextWho;
	/** What the others were told, and what they will be once it stays the same for a moment. */
	private static Worn told = Worn.NONE, wanted = Worn.NONE;
	private static long since;
	/** The models that could not be had, not asked for again before long. */
	private static final Map<String, Long> MISSED = new ConcurrentHashMap<>();
	private static ClientPacketListener server;
	private static int ticks;

	private Badge() {}

	public static boolean available() {
		return !ADDRESS.isEmpty();
	}

	/** Every tick; looks once per second. */
	public static void tick(Minecraft mc) {
		if (!available() || ++ticks % 20 != 0 || busy) return;
		if (!Zenthra.UI.badge.get()) {
			if (seen) sign(mc, false);
			return;
		}
		ClientPacketListener connection = mc.getConnection();
		// Alone in one's own world: nobody to tell nor to ask about.
		if (connection == null || connection.getOnlinePlayers().size() < 2) return;
		if (connection != server) {
			server = connection;
			nextWho = 0;
		}
		long now = System.currentTimeMillis();
		Worn worn = worn();
		if (!worn.equals(wanted)) {
			wanted = worn;
			since = now;
		}
		if (now >= nextHere || !wanted.equals(told) && now - since > SETTLED) {
			nextHere = now + 10 * MINUTE;
			told = wanted;
			sign(mc, true);
		} else if (now >= nextWho) ask(connection, now);
	}

	private static Worn worn() {
		return Zenthra.UI.others.get() ? new Worn(Models.shared(Zenthra.UI.back.get()), Models.shared(Zenthra.UI.hat.get()), Models.shared(Zenthra.UI.cape.get())) : Worn.NONE;
	}

	private static void sign(Minecraft mc, boolean here) {
		busy = true;
		Worn worn = told;
		// Read here: the models belong to the game's thread.
		Map<String, byte[]> files = new java.util.HashMap<>();
		if (here) for (String id : new String[] {Zenthra.UI.back.get(), Zenthra.UI.hat.get(), Zenthra.UI.cape.get()}) {
			byte[] file = id.startsWith(Models.OWN) ? Models.file(id) : null;
			if (file != null) files.put(BadgeService.fingerprint(file), file);
		}
		UUID id = mc.getUser().getProfileId();
		mc.getProfileKeyPairManager().prepareKeyPair().thenAcceptAsync(found -> {
			// A player without a real account has no key, and cannot be told apart from someone else.
			ProfileKeyPair pair = found.orElse(null);
			if (pair == null) return;
			var open = pair.publicKey().data();
			var key = new BadgeService.Key(id, open.expiresAt().toEpochMilli(), open.key().getEncoded(), open.keySignature(), pair.privateKey());
			try {
				if (here) {
					for (String missing : SERVICE.here(key, worn)) if (files.containsKey(missing)) SERVICE.send(key, files.get(missing));
				} else SERVICE.bye(key);
				seen = here;
				if (!here) nextHere = 0;
				if (here) KNOWN.put(id, new Answer(true, Long.MAX_VALUE, Worn.NONE));
				else KNOWN.clear();
			} catch (IOException e) {
				Zenthra.LOG.debug("Badge : {}", e.getMessage());
				// Without the service, the player is not seen for long anyway.
				if (here) nextHere = System.currentTimeMillis() + MINUTE;
				else seen = false;
			}
		}, WORKER).whenComplete((done, error) -> busy = false);
	}

	private static void ask(ClientPacketListener connection, long now) {
		List<UUID> unknown = connection.getOnlinePlayers().stream().map(Badge::id)
			// The characters of the servers have ids of another kind.
			.filter(id -> id.version() == 4).filter(id -> {
				Answer answer = KNOWN.get(id);
				return answer == null || answer.until < now;
			}).limit(BadgeService.MANY).toList();
		if (unknown.isEmpty()) return;
		busy = true;
		nextWho = now + MINUTE;
		WORKER.execute(() -> {
			try {
				Map<UUID, Worn> there = SERVICE.who(unknown);
				KNOWN.values().removeIf(it -> it.until < now);
				for (UUID id : unknown) {
					Worn worn = there.getOrDefault(id, Worn.NONE);
					KNOWN.put(id, new Answer(there.containsKey(id), now + (there.containsKey(id) ? 2 : 5) * MINUTE, worn));
					fetch(worn.back(), now);
					fetch(worn.hat(), now);
					fetch(worn.cape(), now);
				}
			} catch (IOException e) {
				Zenthra.LOG.debug("Badge : {}", e.getMessage());
				nextWho = now + 5 * MINUTE;
			} finally {
				busy = false;
			}
		});
	}

	/** On the worker: a model someone wears here, once. */
	private static void fetch(String id, long now) {
		if (!id.startsWith(Models.THEIRS) || !Zenthra.UI.others.get() || MISSED.getOrDefault(id, 0L) > now) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.submit(() -> Models.knows(id)).join()) return;
		String fingerprint = id.substring(Models.THEIRS.length());
		try {
			var model = SERVICE.model(fingerprint);
			mc.execute(() -> Models.received(fingerprint, model));
		} catch (IOException e) {
			Zenthra.LOG.debug("Modèle 3D : {}", e.getMessage());
			MISSED.put(id, now + MINUTE);
		}
	}

	/** What another player wears, or null. */
	public static Worn worn(UUID player) {
		if (KNOWN.isEmpty() || !Zenthra.UI.badge.get() || !Zenthra.UI.others.get()) return null;
		Answer answer = KNOWN.get(player);
		return answer == null || !answer.there ? null : answer.worn;
	}

	private static UUID id(PlayerInfo player) {
//? if >=1.21.9 {
		return player.getProfile().id();
//?} else {
/*		return player.getProfile().getId();
*///?}
	}

	public static Component before(PlayerInfo player, Component name) {
		return KNOWN.isEmpty() ? name : before(id(player), name);
	}

	/** The name, after the mark if this player has it. */
	public static Component before(UUID player, Component name) {
		Answer answer = name == null ? null : KNOWN.get(player);
		return answer == null || !answer.there || !Zenthra.UI.badge.get() ? name : Component.empty().append(MARK).append(name);
	}
}
