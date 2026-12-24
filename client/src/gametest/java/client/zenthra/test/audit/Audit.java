package client.zenthra.test.audit;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;

/** ZENTHRA_TEST=audit: every class changed by Zenthra is loaded at once, to know which changes no longer fit this version. The game does not start. */
public final class Audit implements PreLaunchEntrypoint {
	@Override
	public void onPreLaunch() {
		if (!"audit".equals(System.getenv("ZENTHRA_TEST"))) return;
		ClassLoader loader = Audit.class.getClassLoader();
		int wrong = 0;
		try (var in = new InputStreamReader(loader.getResourceAsStream("zenthra.mixins.json"))) {
			var config = JsonParser.parseReader(in).getAsJsonObject();
			String folder = config.get("package").getAsString().replace('.', '/') + "/";
			Set<String> targets = new LinkedHashSet<>();
			for (var mixin : config.getAsJsonArray("client")) targets.addAll(targets(loader, folder + mixin.getAsString().replace('.', '/')));
			for (String target : targets) {
				try {
					Class.forName(target, false, loader);
				} catch (Throwable error) {
					Throwable cause = error;
					while (cause.getCause() != null) cause = cause.getCause();
					// Mods made for other mods.
					if (cause instanceof ClassNotFoundException && !target.startsWith("net.minecraft") && !target.startsWith("com.mojang")) continue;
					wrong++;
					System.out.println("GREFFE " + target + " : " + String.valueOf(cause.getMessage()).replaceAll("\\s+", " "));
				}
			}
			System.out.println("GREFFES " + targets.size() + " classes, " + wrong + " en erreur");
		} catch (Throwable error) {
			error.printStackTrace(System.out);
			wrong = 1;
		}
		System.out.flush();
		Runtime.getRuntime().halt(wrong == 0 ? 0 : 1);
	}

	@SuppressWarnings("unchecked")
	private static List<String> targets(ClassLoader loader, String mixin) throws Exception {
		List<String> targets = new ArrayList<>();
		try (var in = loader.getResourceAsStream(mixin + ".class")) {
			ClassNode node = new ClassNode();
			new ClassReader(in).accept(node, ClassReader.SKIP_CODE);
			for (var annotation : node.invisibleAnnotations) {
				if (!annotation.desc.endsWith("/Mixin;")) continue;
				for (int i = 0; i < annotation.values.size(); i += 2) {
					for (Object value : annotation.values.get(i + 1) instanceof List<?> list ? list : List.of()) {
						if (value instanceof Type type) targets.add(type.getClassName());
						else if (value instanceof String name) targets.add(name.replace('/', '.'));
					}
				}
			}
		}
		return targets;
	}
}
