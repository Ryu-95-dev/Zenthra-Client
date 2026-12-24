package client.zenthra.hot;

import com.llamalad7.mixinextras.utils.MixinInternals;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.spongepowered.asm.mixin.FabricUtil;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

/** Once the mixins are in a class, puts a gate at the head of those of the mods in the list: closed, the game does as if they were not there. */
final class GateExtension implements IExtension {
	private static final String MERGED = "Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;";
	private static final String OPERATION = "com/llamalad7/mixinextras/injector/wrapoperation/Operation";

	@Override
	public boolean checkActive(MixinEnvironment environment) {
		return true;
	}

	@Override
	public void preApply(ITargetClassContext context) {}

	@Override
	public void export(MixinEnvironment env, String name, boolean force, ClassNode classNode) {}

	@Override
	public void postApply(ITargetClassContext context) {
		for (var mixin : MixinInternals.getMixinsFor(context)) {
			int mod = Gates.index(FabricUtil.getModId(mixin.getLeft().getConfig(), ""));
			if (mod < 0) continue;
			Map<String, String> kinds = new HashMap<>();
			for (MethodNode method : mixin.getRight().methods) {
				String kind = kind(method.visibleAnnotations);
				if (kind == null) kind = kind(method.invisibleAnnotations);
				if (kind != null) kinds.put(method.name, kind);
			}
			String from = mixin.getLeft().getClassName();
			for (MethodNode method : context.getClassNode().methods) {
				String kind = from.equals(source(method)) ? kinds.entrySet().stream().filter(it -> method.name.equals(it.getKey()) || method.name.endsWith("$" + it.getKey()))
					.max(java.util.Comparator.comparingInt(it -> it.getKey().length())).map(Map.Entry::getValue).orElse(null) : null;
				if (kind == null) continue;
				InsnList skipped = skipped(kind, method);
				if (skipped == null) Gates.stuck(mod);
				else {
					gate(method, mod, skipped);
					Gates.gated(mod);
				}
			}
		}
	}

	private static String source(MethodNode method) {
		if (method.visibleAnnotations != null) for (AnnotationNode one : method.visibleAnnotations) if (one.desc.equals(MERGED)) {
			for (int at = 0; at < one.values.size(); at += 2) if (one.values.get(at).equals("mixin")) return (String) one.values.get(at + 1);
		}
		return null;
	}

	/** The short name of what puts it in the game, or null for a method that only helps. MixinExtras wraps the annotations it completes. */
	private static String kind(List<AnnotationNode> annotations) {
		if (annotations == null) return null;
		for (AnnotationNode one : annotations) {
			if (one.values != null) for (int at = 0; at < one.values.size(); at += 2) {
				if (one.values.get(at).equals("original") && one.values.get(at + 1) instanceof AnnotationNode inner) return kind(List.of(inner));
			}
			String name = one.desc.substring(one.desc.lastIndexOf('/') + 1, one.desc.length() - 1);
			if (one.desc.startsWith("Lorg/spongepowered/asm/mixin/injection/") || one.desc.startsWith("Lcom/llamalad7/mixinextras/injector/") || name.equals("Overwrite")) return name;
		}
		return null;
	}

	/** What it answers when it has to do nothing. Null: there is no such answer. */
	private static InsnList skipped(String kind, MethodNode method) {
		Type back = Type.getReturnType(method.desc);
		Type[] given = Type.getArgumentTypes(method.desc);
		int first = (method.access & Opcodes.ACC_STATIC) != 0 ? 0 : 1;
		InsnList code = new InsnList();
		switch (kind) {
			case "Inject" -> {
				if (back.getSort() != Type.VOID) return null;
			}
			case "ModifyExpressionValue", "ModifyReturnValue", "ModifyReceiver", "ModifyVariable", "ModifyConstant", "ModifyArg" -> {
				if (given.length == 0 || !given[0].equals(back) || kind.equals("ModifyArg") && given.length > 1) return null;
				code.add(new VarInsnNode(back.getOpcode(Opcodes.ILOAD), first));
			}
			case "WrapWithCondition" -> code.add(new InsnNode(Opcodes.ICONST_1));
			case "WrapOperation", "WrapMethod" -> {
				int count = 0;
				int operation = first;
				while (count < given.length && !(given[count].getSort() == Type.OBJECT && given[count].getInternalName().equals(OPERATION))) operation += given[count++].getSize();
				if (count == given.length) return null;
				code.add(new VarInsnNode(Opcodes.ALOAD, operation));
				code.add(new IntInsnNode(Opcodes.SIPUSH, count));
				code.add(new TypeInsnNode(Opcodes.ANEWARRAY, "java/lang/Object"));
				int place = first;
				for (int at = 0; at < count; at++) {
					code.add(new InsnNode(Opcodes.DUP));
					code.add(new IntInsnNode(Opcodes.SIPUSH, at));
					code.add(new VarInsnNode(given[at].getOpcode(Opcodes.ILOAD), place));
					String box = box(given[at]);
					if (box != null) code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, box, "valueOf", "(" + given[at].getDescriptor() + ")L" + box + ";", false));
					code.add(new InsnNode(Opcodes.AASTORE));
					place += given[at].getSize();
				}
				code.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, OPERATION, "call", "([Ljava/lang/Object;)Ljava/lang/Object;", true));
				String box = box(back);
				if (back.getSort() == Type.VOID) code.add(new InsnNode(Opcodes.POP));
				else if (box == null) code.add(new TypeInsnNode(Opcodes.CHECKCAST, back.getInternalName()));
				else {
					code.add(new TypeInsnNode(Opcodes.CHECKCAST, box));
					code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, box, back.getClassName() + "Value", "()" + back.getDescriptor(), false));
				}
			}
			default -> {
				return null;
			}
		}
		code.add(new InsnNode(back.getOpcode(Opcodes.IRETURN)));
		return code;
	}

	private static String box(Type type) {
		return switch (type.getSort()) {
			case Type.BOOLEAN -> "java/lang/Boolean";
			case Type.CHAR -> "java/lang/Character";
			case Type.BYTE -> "java/lang/Byte";
			case Type.SHORT -> "java/lang/Short";
			case Type.INT -> "java/lang/Integer";
			case Type.FLOAT -> "java/lang/Float";
			case Type.LONG -> "java/lang/Long";
			case Type.DOUBLE -> "java/lang/Double";
			default -> null;
		};
	}

	private static void gate(MethodNode method, int mod, InsnList skipped) {
		LabelNode open = new LabelNode();
		InsnList code = new InsnList();
		code.add(new FieldInsnNode(Opcodes.GETSTATIC, "client/zenthra/hot/Gates", "OFF", "[Z"));
		code.add(new IntInsnNode(Opcodes.SIPUSH, mod));
		code.add(new InsnNode(Opcodes.BALOAD));
		code.add(new JumpInsnNode(Opcodes.IFEQ, open));
		code.add(skipped);
		// The frames are worked out again when the class is written.
		code.add(open);
		method.instructions.insert(code);
	}
}
