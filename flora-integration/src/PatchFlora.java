import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.VarInsnNode;
import static org.objectweb.asm.Opcodes.*;

public final class PatchFlora {
    private static final String BASE = "de/artemis/floraexpansion/";
    private static final String RULES = "ua/empirecraft/flora/PackRules";
    private static final String STATE = "Lnet/minecraft/world/level/block/state/BlockState;";
    private static final String LEVEL = "Lnet/minecraft/server/level/ServerLevel;";
    private static final String POS = "Lnet/minecraft/core/BlockPos;";
    private static final String USE = "Lnet/minecraft/world/item/context/UseOnContext;";

    public static void main(String[] args) throws Exception {
        try (JarFile source = new JarFile(args[0])) {
            Path out = Path.of(args[1]);
            patch(source, out, "common/block/JarBlock", PatchFlora::removeDuplicateJams);
            if (args.length == 3 && args[2].equals("--jam-only")) return;
            patch(source, out, "common/block/FlaxBlock", node -> guard(
                    method(node, "m_213898_", "(" + STATE + LEVEL + POS + "Lnet/minecraft/util/RandomSource;)V"),
                    "mayGrow", "(" + STATE + LEVEL + POS + ")Z", RETURN, 1, 2, 3));
            patch(source, out, "common/registry/ModCreativeModeTabs", node -> {
                String output = "Lnet/minecraft/world/item/CreativeModeTab$Output;";
                MethodNode display = method(node, "lambda$static$2",
                        "(Lnet/minecraft/world/item/CreativeModeTab$ItemDisplayParameters;" + output + ")V");
                display.instructions.clear();
                display.localVariables = null;
                display.instructions.add(new VarInsnNode(ALOAD, 1));
                display.instructions.add(new MethodInsnNode(INVOKESTATIC, RULES, "display", "(" + output + ")V", false));
                display.instructions.add(new InsnNode(RETURN));
            });
            patch(source, out, "common/event/ConsumableItemEvents", node -> {
                var apple = method(node, "onItemFinished",
                        "(Lnet/minecraftforge/event/entity/living/LivingEntityUseItemEvent$Finish;)V");
                apple.instructions.clear();
                apple.localVariables = null;
                apple.instructions.add(new InsnNode(RETURN));
            });
            patch(source, out, "common/item/BasketHarvestHelper", node -> {
                guard(method(node, "tryHarvest", "(" + USE + ")Z"), "mayHarvest", "(" + USE + ")Z", IRETURN, 0);
                guard(method(node, "tryHarvestCrop", "(" + USE + STATE + "Lnet/minecraft/world/item/ItemStack;)Z"),
                        "useNativeCropHarvest", "(" + STATE + ")Z", IRETURN, 1);
            });
            patch(source, out, "common/event/BasketInteractionEvents", node -> {
                var event = method(node, "onRightClickBlock",
                        "(Lnet/minecraftforge/event/entity/player/PlayerInteractEvent$RightClickBlock;)V");
                var annotation = event.visibleAnnotations.stream()
                        .filter(a -> a.desc.equals("Lnet/minecraftforge/eventbus/api/SubscribeEvent;")).findFirst().orElseThrow();
                annotation.visitEnum("priority", "Lnet/minecraftforge/eventbus/api/EventPriority;", "LOWEST");
                InsnList checks = new InsnList();
                String type = "net/minecraftforge/event/entity/player/PlayerInteractEvent$RightClickBlock";
                String result = "net/minecraftforge/eventbus/api/Event$Result";
                LabelNode deny = new LabelNode();
                LabelNode proceed = new LabelNode();
                for (String getter : new String[]{"getUseBlock", "getUseItem"}) {
                    checks.add(new VarInsnNode(ALOAD, 0));
                    checks.add(new MethodInsnNode(INVOKEVIRTUAL, type, getter, "()L" + result + ";", false));
                    checks.add(new org.objectweb.asm.tree.FieldInsnNode(GETSTATIC, result, "DENY", "L" + result + ";"));
                    checks.add(new JumpInsnNode(IF_ACMPEQ, deny));
                }
                checks.add(new JumpInsnNode(GOTO, proceed));
                checks.add(deny);
                checks.add(new FrameNode(F_SAME, 0, null, 0, null));
                checks.add(new InsnNode(RETURN));
                checks.add(proceed);
                checks.add(new FrameNode(F_SAME, 0, null, 0, null));
                event.instructions.insert(checks);
            });
        }
    }

    private static void removeDuplicateJams(ClassNode node) {
        var jam = method(node, "jamForFruit",
                "(Lnet/minecraft/world/item/ItemStack;)L" + BASE + "common/block/JamJarBlock;");
        int removed = 0;
        for (var insn : jam.instructions.toArray()) {
            if (!(insn instanceof org.objectweb.asm.tree.FieldInsnNode field)
                    || field.getOpcode() != GETSTATIC
                    || !field.owner.equals(BASE + "common/registry/ModBlocks")
                    || !java.util.Set.of("APPLE_JAM", "BLUEBERRY_JAM").contains(field.name)) continue;
            var next = field.getNext();
            if (!(next instanceof MethodInsnNode get) || !get.name.equals("get")
                    || next.getNext().getOpcode() != CHECKCAST
                    || next.getNext().getNext().getOpcode() != ARETURN) {
                throw new IllegalStateException("Unexpected jam branch for " + field.name);
            }
            jam.instructions.remove(next.getNext());
            jam.instructions.remove(next);
            jam.instructions.set(field, new InsnNode(ACONST_NULL));
            removed++;
        }
        if (removed != 2) throw new IllegalStateException("Expected to disable both duplicate jams");
    }

    private static void guard(MethodNode method, String name, String signature, int result, int... parameters) {
        InsnList call = new InsnList();
        for (int local : parameters) call.add(new VarInsnNode(ALOAD, local));
        call.add(new MethodInsnNode(INVOKESTATIC, RULES, name, signature, false));
        LabelNode proceed = new LabelNode();
        call.add(new JumpInsnNode(IFNE, proceed));
        if (result == IRETURN) call.add(new InsnNode(ICONST_0));
        call.add(new InsnNode(result));
        call.add(proceed);
        call.add(new FrameNode(F_SAME, 0, null, 0, null));
        method.instructions.insert(call);
    }

    private static MethodNode method(ClassNode node, String name, String signature) {
        return node.methods.stream().filter(m -> m.name.equals(name) && m.desc.equals(signature))
                .findFirst().orElseThrow();
    }

    private static void patch(JarFile jar, Path out, String name, Consumer<ClassNode> transform) throws Exception {
        String entry = BASE + name + ".class";
        ClassNode node = new ClassNode();
        try (var source = jar.getInputStream(jar.getJarEntry(entry))) {
            new ClassReader(source).accept(node, 0);
        }
        transform.accept(node);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        Path dest = out.resolve(entry);
        Files.createDirectories(dest.getParent());
        Files.write(dest, writer.toByteArray());
    }
}
