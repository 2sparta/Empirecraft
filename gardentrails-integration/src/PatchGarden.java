import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.function.Consumer;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

public final class PatchGarden {
    private static final String BASE = "org/dawnoftime/gardentrails/";
    private static final String LEGACY = "ua/empirecraft/garden/LegacyContent";
    private static final String STATE = "Lnet/minecraft/world/level/block/state/BlockState;";
    private static final String ITEM = "Lnet/minecraft/world/item/Item;";
    private static final String INTERACTION = "net/minecraft/world/InteractionResult";

    public static void main(String[] args) throws Exception {
        try (var jar = new JarFile(args[0])) {
            Path target = Path.of(args[1]);
            Set<String> legacy = Set.copyOf(Arrays.asList(args).subList(2, args.length));
            patch(jar, target, "registry/GTItemsRegistry", node -> retireItemFactories(node, legacy));
            patch(jar, target, "registry/GTCreativeModeTabsRegistry", node -> hideCreative(node, legacy));
            patch(jar, target, "item/GTCauldronInteractions", node -> replaceWithReturn(method(node, "init")));
            patch(jar, target, "item/GTDispenserBehaviors", node -> {
                var init = method(node, "init");
                var registration = findCall(init, "m_52672_");
                while (registration.getNext() != null) init.instructions.remove(registration.getNext());
                init.instructions.add(new InsnNode(RETURN));
                init.localVariables = null;
            });
            patch(jar, target, "block/templates/SakeVatBlock", node -> {
                var use = method(node, "m_6227_");
                clear(use);
                use.instructions.add(new FieldInsnNode(GETSTATIC, INTERACTION, "PASS", "L" + INTERACTION + ";"));
                use.instructions.add(new InsnNode(ARETURN));
                replaceWithReturn(method(node, "m_213897_"));
            });
            patch(jar, target, "block/templates/DoubleCropsBlock",
                    node -> guard(method(node, "setPlantWithAge"), "retiredCrop", 1, RETURN));
            patch(jar, target, "block/IBlockClimbingPlant", node -> {
                guard(method(node, "tickPlant"), "retiredGrapevine", 1, RETURN);
                guard(method(node, "dropPlant"), "retiredGrapevine", 1, IRETURN);
                guard(method(node, "m_7370_"), "retiredGrapevine", 3, IRETURN);
                guard(method(node, "m_214148_"), "retiredGrapevine", 4, RETURN);
            });
            patch(jar, target, "util/GTBlockStateProperties$ClimbingPlant", node -> {
                var lookup = method(node, "getFromItem");
                for (var instruction : lookup.instructions) {
                    if (instruction instanceof FieldInsnNode field && field.getOpcode() == GETSTATIC
                            && field.owner.equals(node.name) && field.name.equals("GRAPE")) field.name = "NONE";
                }
            });
            patch(jar, target, "compat/jei/GTJeiPlugin", node -> {
                var registration = method(node, "registerRecipeCatalysts");
                var first = findCall(registration, "addRecipeCatalyst");
                while (registration.instructions.getFirst() != first) {
                    registration.instructions.remove(registration.instructions.getFirst());
                }
                registration.instructions.remove(first);
                registration.localVariables = null;
            });
        }
    }

    private static void retireItemFactories(ClassNode node, Set<String> legacy) {
        var register = method(node, "registerAll");
        for (var instruction : register.instructions) {
            if (!(instruction instanceof LdcInsnNode literal) || !legacy.contains(literal.cst)) continue;
            var factory = (InvokeDynamicInsnNode) literal.getNext();
            if (!factory.desc.equals("()Ljava/util/function/Supplier;")) {
                throw new IllegalStateException("Unexpected supplier for " + literal.cst);
            }
            factory.bsmArgs[1] = new Handle(H_INVOKESTATIC, LEGACY, "retiredItem", "()" + ITEM, false);
            factory.bsmArgs[2] = org.objectweb.asm.Type.getMethodType("()" + ITEM);
        }
    }

    private static void hideCreative(ClassNode node, Set<String> legacy) {
        for (var method : node.methods) {
            for (var instruction : method.instructions.toArray()) {
                if (!(instruction instanceof FieldInsnNode field) || field.getOpcode() != GETFIELD
                        || !legacy.contains(field.name.toLowerCase(java.util.Locale.ROOT))) continue;
                var start = field.getPrevious().getPrevious();
                var end = field.getNext();
                while (!(end instanceof MethodInsnNode call) || !call.name.equals("accept")) end = end.getNext();
                while (start != end) {
                    var next = start.getNext();
                    method.instructions.remove(start);
                    start = next;
                }
                method.instructions.remove(end);
            }
        }
    }

    private static void guard(MethodNode method, String predicate, int local, int returnOpcode) {
        var code = new InsnList();
        var resume = new LabelNode();
        code.add(new VarInsnNode(ALOAD, local));
        code.add(new MethodInsnNode(INVOKESTATIC, LEGACY, predicate, "(" + STATE + ")Z", false));
        code.add(new JumpInsnNode(IFEQ, resume));
        if (returnOpcode == IRETURN) code.add(new InsnNode(ICONST_0));
        code.add(new InsnNode(returnOpcode));
        code.add(resume);
        code.add(new FrameNode(F_SAME, 0, null, 0, null));
        method.instructions.insert(code);
    }

    private static MethodInsnNode findCall(MethodNode method, String name) {
        for (var instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && call.name.equals(name)) return call;
        }
        throw new IllegalStateException(method.name + " has no call to " + name);
    }

    private static void replaceWithReturn(MethodNode method) {
        clear(method);
        method.instructions.add(new InsnNode(RETURN));
    }

    private static void clear(MethodNode method) {
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
    }

    private static MethodNode method(ClassNode node, String name) {
        return node.methods.stream().filter(method -> method.name.equals(name)).findFirst().orElseThrow();
    }

    private static void patch(JarFile jar, Path target, String name, Consumer<ClassNode> transform) throws Exception {
        String path = BASE + name + ".class";
        var node = new ClassNode();
        try (var stream = jar.getInputStream(jar.getJarEntry(path))) {
            new ClassReader(stream).accept(node, 0);
        }
        transform.accept(node);
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        var file = target.resolve(path);
        Files.createDirectories(file.getParent());
        Files.write(file, writer.toByteArray());
    }
}
