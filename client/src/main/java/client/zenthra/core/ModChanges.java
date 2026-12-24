package client.zenthra.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The changes asked for while the game runs. Windows keeps the files of loaded mods locked: the launcher moves them just before the next start,
 * and puts everything back when that start fails (see mod_changes.rs, which reads the same file). Nothing is ever deleted: what goes away waits in .zenthra/old.
 */
public final class ModChanges {
	public enum Kind {
		@SerializedName("install") INSTALL, @SerializedName("update") UPDATE, @SerializedName("enable") ENABLE, @SerializedName("disable") DISABLE,
		@SerializedName("remove") REMOVE, @SerializedName("undo") UNDO
	}

	public enum State {
		/** For the next start. */
		@SerializedName("waiting") WAITING,
		/** Done by the launcher; the game has not said yet that it works. */
		@SerializedName("applied") APPLIED,
		@SerializedName("confirmed") CONFIRMED,
		/** The game did not start with it: everything was put back. */
		@SerializedName("reverted") REVERTED,
		/** The files could not be moved. Nothing changed. */
		@SerializedName("failed") FAILED
	}

	/** Paths from the folder that holds "mods", with slashes. */
	public record Move(String from, String to) {}

	public record Change(String id, Kind kind, String mod, String name, String version, List<Move> moves, State state, long at) {
		Change in(State state) {
			return new Change(id, kind, mod, name, version, moves, state, at);
		}
	}

	/** Drawing with Vulkan or not, where a mod does it: the launcher changes the mods for it. */
	private record Renderer(boolean vulkan, State state) {}

	private static final class Content {
		List<Change> changes = new ArrayList<>();
		boolean relaunch;
		Renderer renderer;
	}

	public static final String FOLDER = ".zenthra";
	public static final String OFF = ".disabled";
	private static final int KEPT = 30;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final Path root;
	private final Path file;
	private final String mods;
	private Content content = new Content();

	/** {@code mods}: the folder the loader reads. */
	public ModChanges(Path mods) throws IOException {
		root = mods.toAbsolutePath().normalize().getParent();
		this.mods = mods.getFileName().toString();
		file = root.resolve(FOLDER).resolve("changes.json");
		if (Files.isRegularFile(file)) try {
			Content read = GSON.fromJson(Files.readString(file), Content.class);
			if (read != null && read.changes != null) content = read;
			content.changes.removeIf(it -> it == null || it.id == null || it.kind == null || it.state == null || it.moves == null || it.mod == null);
		} catch (JsonParseException e) {
			throw new IOException("Journal illisible");
		}
		content.relaunch = false;
	}

	/** Where downloads wait. */
	public Path incoming() throws IOException {
		return Files.createDirectories(root.resolve(FOLDER).resolve("new"));
	}

	public Path modsFolder() {
		return root.resolve(mods);
	}

	public List<Change> all() {
		return List.copyOf(content.changes);
	}

	public List<Change> in(State state) {
		return content.changes.stream().filter(it -> it.state == state).toList();
	}

	/** The one to come for this mod, or null. */
	public Change waiting(String mod) {
		return in(State.WAITING).stream().filter(it -> it.mod.equals(mod)).findFirst().orElse(null);
	}

	public void install(ModInfo mod) throws IOException {
		add(Kind.INSTALL, mod, List.of(new Move(relative(mod.file()), arrival(mod.file().getFileName().toString(), null))));
	}

	/** {@code old}: the file there now, switched off or not. The new one is on. */
	public void update(ModInfo old, ModInfo mod) throws IOException {
		String gone = relative(old.file());
		add(Kind.UPDATE, mod, List.of(new Move(gone, put(FOLDER + "/old/", old.file().getFileName().toString(), null)),
			new Move(relative(mod.file()), arrival(mod.file().getFileName().toString(), gone))));
	}

	public void remove(ModInfo mod) throws IOException {
		add(Kind.REMOVE, mod, List.of(new Move(relative(mod.file()), put(FOLDER + "/old/", mod.file().getFileName().toString(), null))));
	}

	/** One that the launcher had put aside, copied among the downloads. */
	public void bringBack(ModInfo mod) throws IOException {
		add(Kind.ENABLE, mod, List.of(new Move(relative(mod.file()), arrival(mod.file().getFileName().toString(), null))));
	}

	public void setEnabled(ModInfo mod, boolean on) throws IOException {
		String name = mod.file().getFileName().toString();
		if (on != name.endsWith(OFF)) throw new IOException("Déjà fait");
		add(on ? Kind.ENABLE : Kind.DISABLE, mod, List.of(new Move(relative(mod.file()), arrival(on ? name.substring(0, name.length() - OFF.length()) : name + OFF, null))));
	}

	/** Puts back what a change of an earlier start did. */
	public void undo(Change done) throws IOException {
		List<Move> back = new ArrayList<>();
		for (Move move : done.moves) back.addFirst(new Move(move.to, move.from));
		content.changes.add(new Change(id(), Kind.UNDO, done.mod, done.name, done.version, List.copyOf(back), State.WAITING, System.currentTimeMillis()));
		save();
	}

	/** Undoing is only possible while the files are where the change left them. */
	public boolean canUndo(Change done) {
		if (done.state != State.CONFIRMED && done.state != State.APPLIED || waiting(done.mod) != null) return false;
		Set<String> freed = new HashSet<>();
		for (Move move : done.moves.reversed()) {
			if (!Files.exists(root.resolve(move.to)) || Files.exists(root.resolve(move.from)) && !freed.contains(move.from)) return false;
			freed.add(move.to);
		}
		return true;
	}

	private void add(Kind kind, ModInfo mod, List<Move> moves) throws IOException {
		if (waiting(mod.id()) != null) throw new IOException("Un changement attend déjà");
		content.changes.add(new Change(id(), kind, mod.id(), mod.name(), mod.version(), moves, State.WAITING, System.currentTimeMillis()));
		save();
	}

	/** A change that has not been made yet. Its download goes too. */
	public void cancel(Change change) throws IOException {
		if (!content.changes.removeIf(it -> it.id.equals(change.id) && it.state == State.WAITING)) return;
		save();
		for (Move move : change.moves) if (change.kind != Kind.UNDO && move.from.startsWith(FOLDER + "/new/")) discard(root.resolve(move.from));
	}

	/** A download that is of no use after all, and the folder made for it. */
	public void discard(Path download) throws IOException {
		Files.deleteIfExists(download);
		Path folder = download.toAbsolutePath().normalize().getParent();
		if (folder.equals(incoming())) return;
		try (var left = Files.list(folder)) {
			if (left.findAny().isPresent()) return;
		}
		Files.deleteIfExists(folder);
	}

	/** Forgets one that did not work. */
	public void dismiss(Change change) throws IOException {
		if (content.changes.removeIf(it -> it.id.equals(change.id) && (it.state == State.REVERTED || it.state == State.FAILED))) save();
	}

	/** Tries again one that did not work. */
	public void retry(Change change) throws IOException {
		turn(it -> it.id.equals(change.id) && (it.state == State.REVERTED || it.state == State.FAILED), State.WAITING);
	}

	/** The game runs: what the launcher just did can stay. */
	public void confirm() throws IOException {
		if (content.renderer != null && content.renderer.state == State.APPLIED) {
			content.renderer = null;
			save();
		}
		if (!in(State.APPLIED).isEmpty()) turn(it -> it.state == State.APPLIED, State.CONFIRMED);
	}

	/** What was asked for the next start, or null. */
	public Boolean renderer() {
		return content.renderer == null || content.renderer.state != State.WAITING ? null : content.renderer.vulkan;
	}

	/** Null: as now, after all. */
	public void renderer(Boolean vulkan) throws IOException {
		content.renderer = vulkan == null ? null : new Renderer(vulkan, State.WAITING);
		save();
	}

	private void turn(Predicate<Change> which, State state) throws IOException {
		content.changes.replaceAll(it -> which.test(it) ? it.in(state) : it);
		save();
	}

	/** Asks the launcher to start the game again as soon as it has closed. */
	public void relaunch() throws IOException {
		content.relaunch = true;
		save();
	}

	/** The files of the next start: where each one will be, and which it is now. */
	public Map<Path, Path> next(List<Path> now) {
		Map<Path, Path> places = new LinkedHashMap<>();
		for (Path path : now) places.put(path.toAbsolutePath().normalize(), path);
		for (Change change : in(State.WAITING)) for (Move move : change.moves) {
			Path from = root.resolve(move.from).normalize();
			Path was = places.remove(from);
			places.put(root.resolve(move.to).normalize(), was == null ? from : was);
		}
		places.keySet().removeIf(it -> !it.getParent().equals(modsFolder()));
		return places;
	}

	private static String id() {
		return UUID.randomUUID().toString();
	}

	private String relative(Path path) throws IOException {
		Path full = path.toAbsolutePath().normalize();
		if (!full.startsWith(root)) throw new IOException("Fichier hors du dossier du jeu");
		return root.relativize(full).toString().replace('\\', '/');
	}

	private String arrival(String name, String freed) {
		return put(mods + "/", name, freed);
	}

	/** A free place with this name, or one like it. {@code freed}: a place that will be empty by then. */
	private String put(String folder, String name, String freed) {
		Set<String> taken = new HashSet<>();
		for (Change change : in(State.WAITING)) for (Move move : change.moves) taken.add(move.to.toLowerCase(java.util.Locale.ROOT));
		for (int more = 0; ; more++) {
			String place = folder + (more == 0 ? "" : more + "-") + name;
			boolean free = !Files.exists(root.resolve(place)) || place.equalsIgnoreCase(freed);
			if (free && !taken.contains(place.toLowerCase(java.util.Locale.ROOT))) return place;
		}
	}

	private void save() throws IOException {
		int extra = (int) content.changes.stream().filter(it -> it.state == State.CONFIRMED).count() - KEPT;
		for (var it = content.changes.iterator(); it.hasNext() && extra > 0; ) if (it.next().state == State.CONFIRMED) {
			it.remove();
			extra--;
		}
		Files.createDirectories(file.getParent());
		Path fresh = file.resolveSibling("changes.json.new");
		Files.writeString(fresh, GSON.toJson(content));
		try {
			Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
