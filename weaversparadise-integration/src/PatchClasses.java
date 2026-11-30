import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import static org.objectweb.asm.Opcodes.*;

public final class PatchClasses {
    private static final String MOD = "xox/labvorty/weaversparadise/";
    private static final String PATCH = "ua/empirecraft/weavers/";
    private static final String COMPONENT = "net/minecraft/network/chat/Component";
    private static final String MUTABLE = "net/minecraft/network/chat/MutableComponent";
    private static final String LOCATION = "Lnet/minecraft/resources/ResourceLocation;";
    private static final String STACK = "Lnet/minecraft/world/item/ItemStack;";
    private static final String GFX = "net/minecraft/client/gui/GuiGraphics";
    private static final String FONT = "Lnet/minecraft/client/gui/Font;";
    private static final String SCREEN = MOD + "gui/screen/DyemakingScreen";
    private static final String CLOTH = MOD + "gui/screen/ClothcraftingScreen";
    private static final String OUTPUT = "Lnet/minecraft/world/item/CreativeModeTab$Output;";
    private static final String PROTOCOL = "3";
    private static final String STATION = "weaversparadise.medieval.station";

    public static void main(String[] args) throws Exception {
        try (JarFile jar = new JarFile(args[0])) {
            Path out = Path.of(args[1]);
            patch(jar, out, "WeaversParadiseMod", node -> {
                for (String name : new String[] {"<clinit>", "lambda$static$0"}) {
                    for (var insn : method(node, name, name.equals("<clinit>") ? "()V" : "()Ljava/lang/String;").instructions) {
                        if (insn instanceof LdcInsnNode constant && "1".equals(constant.cst)) constant.cst = PROTOCOL;
                    }
                }
                node.fields.stream().filter(field -> field.name.equals("PROTOCOL_VERSION")).findFirst()
                        .orElseThrow().value = PROTOCOL;
            });
            patch(jar, out, "init/WeaversParadiseItems", node -> {
                MethodNode init = method(node, "<clinit>", "()V");
                InsnList registration = new InsnList();
                String type = "Lnet/minecraftforge/registries/DeferredRegister;";
                registration.add(new FieldInsnNode(GETSTATIC, node.name, "ITEMS", type));
                registration.add(call(PATCH + "MedievalDyes", "register", "(" + type + ")V"));
                registration.add(new FieldInsnNode(GETSTATIC, node.name, "ITEMS", type));
                registration.add(call(PATCH + "LinenItems", "register", "(" + type + ")V"));
                insertBeforeReturn(init, registration);
            });
            patch(jar, out, "init/WeaversParadiseClientRegistry", PatchClasses::linenRenderers);
            patch(jar, out, "data/initializers/BuiltInDyeTypes", node -> replace(node, "register", "()V", body -> {
                body.add(call(PATCH + "ClientPalette", "register", "()V"));
                body.add(new InsnNode(RETURN));
            }));
            patch(jar, out, "utilities/WeaversUtilities", node -> {
                MethodNode init = method(node, "<clinit>", "()V");
                for (var insn : init.instructions) {
                    if (insn instanceof FieldInsnNode field && field.getOpcode() == PUTSTATIC && field.name.equals("dyeTypes")) {
                        InsnList palette = new InsnList();
                        palette.add(new InsnNode(POP));
                        palette.add(call(PATCH + "MedievalDyes", "ids", "()Ljava/util/List;"));
                        init.instructions.insertBefore(field, palette);
                        return;
                    }
                }
                throw new IllegalStateException("Missing creative dye palette");
            });
            patch(jar, out, "init/WeaversParadiseCreativeTabs", node -> {
                for (int tab : new int[] {1, 7}) {
                    MethodNode display = method(node, "lambda$static$" + tab,
                            "(Lnet/minecraft/world/item/CreativeModeTab$ItemDisplayParameters;" + OUTPUT + ")V");
                    InsnList linen = new InsnList();
                    linen.add(new VarInsnNode(ALOAD, 1));
                    linen.add(call(PATCH + "LinenItems", tab == 1 ? "addMaterials" : "addClothes", "(" + OUTPUT + ")V"));
                    insertBeforeReturn(display, linen);
                }
                replace(node, "lambda$static$4",
                    "(Lnet/minecraft/world/item/CreativeModeTab$ItemDisplayParameters;" + OUTPUT + ")V", body -> {
                body.add(new VarInsnNode(ALOAD, 1));
                body.add(call(PATCH + "MedievalDyes", "fillCreativeTab", "(" + OUTPUT + ")V"));
                body.add(new InsnNode(RETURN));
                });
            });
            patch(jar, out, "items/dye/BottledDyeItem", node -> {
                MethodNode name = new MethodNode(ACC_PUBLIC, "m_7626_", "(" + STACK + ")L" + COMPONENT + ";", null, null);
                name.instructions.add(new VarInsnNode(ALOAD, 1));
                name.instructions.add(call(PATCH + "MedievalDyes", "bottledName", "(" + STACK + ")L" + COMPONENT + ";"));
                name.instructions.add(new InsnNode(ARETURN));
                node.methods.add(name);
            });
            patch(jar, out, "blocks/DyemakingBlock", node -> replace(node, "m_213897_",
                    "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;"
                    + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V",
                    body -> body.add(new InsnNode(RETURN))));
            patch(jar, out, "blocks/DyemakingBlock$1", node -> title(node, "m_5446_"));
            patch(jar, out, "blocks/entities/DyemakingBlockEntity", node -> {
                title(node, "m_6820_");
                MethodNode read = method(node, "m_142466_", "(Lnet/minecraft/nbt/CompoundTag;)V");
                InsnList forgetResult = new InsnList();
                forgetResult.add(new VarInsnNode(ALOAD, 0));
                forgetResult.add(new InsnNode(ICONST_0));
                forgetResult.add(new FieldInsnNode(GETSTATIC, "net/minecraft/world/item/ItemStack", "f_41583_", STACK));
                forgetResult.add(new MethodInsnNode(INVOKEVIRTUAL, node.name, "m_6836_", "(I" + STACK + ")V", false));
                insertBeforeReturn(read, forgetResult);
                replace(node, "m_7155_", "(I" + STACK + "Lnet/minecraft/core/Direction;)Z", body -> {
                    body.add(new VarInsnNode(ILOAD, 1));
                    body.add(new VarInsnNode(ALOAD, 2));
                    body.add(call(PATCH + "MedievalDyes", "mayInsert", "(I" + STACK + ")Z"));
                    body.add(new InsnNode(IRETURN));
                });
                replace(node, "m_7013_", "(I" + STACK + ")Z", body -> {
                    body.add(new VarInsnNode(ILOAD, 1));
                    body.add(new VarInsnNode(ALOAD, 2));
                    body.add(call(PATCH + "MedievalDyes", "mayInsert", "(I" + STACK + ")Z"));
                    body.add(new InsnNode(IRETURN));
                });
            });
            // Retain the discriminator used by the upstream channel. The menu handles production locally.
            patch(jar, out, "data/network/DyemakingNetworkMessage", node -> replace(node, "handler",
                    "(L" + MOD + "data/network/DyemakingNetworkMessage;Ljava/util/function/Supplier;)V", body -> {
                body.add(new VarInsnNode(ALOAD, 1));
                body.add(call(PATCH + "MedievalDyes", "finishLegacyMessage", "(Ljava/util/function/Supplier;)V"));
                body.add(new InsnNode(RETURN));
            }));
            patch(jar, out, "renderers/helpers/RenderingUtils", node -> {
                MethodNode render = method(node, "parseVC", "(Lnet/minecraft/client/renderer/MultiBufferSource;"
                        + "Ljava/lang/String;" + LOCATION + "Ljava/lang/String;ZLorg/joml/Vector3f;)"
                        + "Lcom/mojang/blaze3d/vertex/VertexConsumer;");
                InsnList pattern = new InsnList();
                pattern.add(new VarInsnNode(ALOAD, 2));
                pattern.add(new VarInsnNode(ALOAD, 3));
                pattern.add(call(PATCH + "ClientPalette", "textile", "(Ljava/lang/String;" + LOCATION + ")" + LOCATION));
                pattern.add(new VarInsnNode(ASTORE, 3));
                render.instructions.insert(pattern);
            });
            patch(jar, out, "renderers/helpers/ColorHandlers", node -> replace(node, "handle",
                    "(Ljava/lang/String;IIILnet/minecraft/world/entity/LivingEntity;II)Loshi/util/tuples/Pair;", body -> {
                body.add(new VarInsnNode(ALOAD, 0));
                body.add(new VarInsnNode(ILOAD, 1));
                body.add(new VarInsnNode(ILOAD, 5));
                body.add(call(PATCH + "ClientPalette", "clothingColor", "(Ljava/lang/String;II)Loshi/util/tuples/Pair;"));
                body.add(new InsnNode(ARETURN));
            }));
            patch(jar, out, "gui/screen/DyemakingScreen", PatchClasses::screen);
            patch(jar, out, "gui/screen/ClothcraftingScreen", PatchClasses::clearIdleSequence);
            patch(jar, out, "compat/jei/DyemakingJEIRecipe", node -> replace(node, "makeDyeRecipes", "()Ljava/util/List;", body -> {
                body.add(call(PATCH + "MedievalJei", "recipes", "()Ljava/util/List;"));
                body.add(new InsnNode(ARETURN));
            }));
            patch(jar, out, "compat/jei/DyemakingJEICategory", node -> {
                for (var insn : method(node, "getHeight", "()I").instructions) {
                    if (insn instanceof IntInsnNode size && size.operand == 121) size.operand = 78;
                }
                MethodNode image = node.methods.stream().filter(m -> m.name.equals("draw") && !m.desc.startsWith("(Ljava/lang/Object;"))
                        .findFirst().orElseThrow();
                for (var insn : image.instructions) {
                    if (insn instanceof IntInsnNode size && size.operand == 111) size.operand = 78;
                }
                replace(node, "setRecipe", "(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;L" + MOD
                        + "compat/jei/DyemakingJEIRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V", body -> {
                    body.add(new VarInsnNode(ALOAD, 1));
                    body.add(new VarInsnNode(ALOAD, 2));
                    body.add(call(PATCH + "MedievalJei", "layout", "(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;L"
                            + MOD + "compat/jei/DyemakingJEIRecipe;)V"));
                    body.add(new InsnNode(RETURN));
                });
            });
        }
    }

    /// Wire the linen clothing renderers the same way upstream registers the cotton ones.
    private static void linenRenderers(ClassNode node) {
        MethodNode setup = method(node, "clientSetup", "(Lnet/minecraftforge/fml/event/lifecycle/FMLClientSetupEvent;)V");
        String[][] pairs = {
            {"SHIRT_COTTON", "shirt_linen"}, {"LONG_SLEEVE_COTTON", "long_sleeve_linen"},
            {"PANTS_COTTON", "pants_linen"}, {"COTTON_SKIRT", "skirt_linen"},
        };
        for (String[] pair : pairs) {
            FieldInsnNode cotton = null;
            for (var instruction : setup.instructions) {
                if (instruction instanceof FieldInsnNode field && field.name.equals(pair[0])) {
                    cotton = field;
                    break;
                }
            }
            if (cotton == null) throw new IllegalStateException("Missing Curios registration for " + pair[0]);
            AbstractInsnNode next = cotton.getNext();
            while (!(next instanceof InvokeDynamicInsnNode)) next = next.getNext();
            InvokeDynamicInsnNode factory = (InvokeDynamicInsnNode) next;
            MethodInsnNode register = (MethodInsnNode) factory.getNext();
            if (!register.owner.equals("top/theillusivec4/curios/api/client/CuriosRendererRegistry"))
                throw new IllegalStateException("Missing Curios register call for " + pair[0]);
            InsnList linen = new InsnList();
            linen.add(new LdcInsnNode(pair[1]));
            linen.add(call(PATCH + "LinenItems", "clothing", "(Ljava/lang/String;)Lnet/minecraft/world/item/Item;"));
            linen.add(new InvokeDynamicInsnNode(factory.name, factory.desc, factory.bsm, factory.bsmArgs));
            linen.add(call(register.owner, register.name, register.desc));
            setup.instructions.insert(register, linen);
        }
    }

    /// Drop the arrows typed during a game that ended early, so the next run starts empty.
    static void clearIdleSequence(ClassNode node) {
        MethodNode render = method(node, "m_88315_", "(L" + GFX + ";IIF)V");
        AbstractInsnNode idle = null;
        for (AbstractInsnNode insn : render.instructions) {
            if (insn.getOpcode() == GETSTATIC && ((FieldInsnNode) insn).name.equals("gameStarted")) {
                idle = insn.getNext();
                break;
            }
        }
        if (idle == null || idle.getOpcode() != IFEQ) {
            throw new IllegalStateException("Missing minigame guard in " + render.name);
        }
        AbstractInsnNode body = ((JumpInsnNode) idle).label;
        while (body.getOpcode() == -1) {
            if (body.getNext() == null) {
                throw new IllegalStateException("Empty minigame branch in " + render.name);
            }
            body = body.getNext();
        }
        InsnList reset = new InsnList();
        for (String field : new String[] {"inputOne", "inputTwo", "inputThree", "inputFour", "inputFive"}) {
            reset.add(new VarInsnNode(ALOAD, 0));
            reset.add(new LdcInsnNode(""));
            reset.add(new FieldInsnNode(PUTFIELD, CLOTH, field, "Ljava/lang/String;"));
        }
        render.instructions.insertBefore(body, reset);
    }

    private static void screen(ClassNode node) {
        MethodNode setup = method(node, "<init>", "(L" + MOD + "gui/menu/DyemakingMenu;"
                + "Lnet/minecraft/world/entity/player/Inventory;L" + COMPONENT + ";)V");
        for (var insn : setup.instructions) {
            if (insn instanceof IntInsnNode size && size.operand == 201) size.operand = 174;
        }
        MethodNode background = method(node, "m_7286_", "(L" + GFX + ";FII)V");
        for (var insn : background.instructions) {
            if (insn instanceof IntInsnNode size && size.operand == 200) size.operand = 174;
        }
        replace(node, "m_280003_", "(L" + GFX + ";II)V", body -> {
            label(body, STATION, 8, 8);
            label(body, "weaversparadise.medieval.hint", 8, 66);
            label(body, "container.inventory", 8, 81);
            body.add(new InsnNode(RETURN));
        });
        node.methods.remove(method(node, "<clinit>", "()V"));
        node.fields.removeIf(field -> field.name.equals("guistate"));
    }

    private static void label(InsnList body, String key, int x, int y) {
        body.add(new VarInsnNode(ALOAD, 1));
        body.add(new VarInsnNode(ALOAD, 0));
        body.add(new FieldInsnNode(GETFIELD, SCREEN, "f_96547_", FONT));
        translated(body, key);
        body.add(new LdcInsnNode(x));
        body.add(new LdcInsnNode(y));
        body.add(new LdcInsnNode(0x4B3525));
        body.add(new InsnNode(ICONST_0));
        body.add(new MethodInsnNode(INVOKEVIRTUAL, GFX, "m_280614_", "(" + FONT + "L" + COMPONENT + ";IIIZ)I", false));
        body.add(new InsnNode(POP));
    }

    private static void title(ClassNode node, String name) {
        replace(node, name, "()L" + COMPONENT + ";", body -> {
            translated(body, STATION);
            body.add(new InsnNode(ARETURN));
        });
    }

    private static void translated(InsnList body, String key) {
        body.add(new LdcInsnNode(key));
        var translation = call(COMPONENT, "m_237115_", "(Ljava/lang/String;)L" + MUTABLE + ";");
        translation.itf = true;
        body.add(translation);
    }

    private static MethodInsnNode call(String owner, String name, String desc) {
        return new MethodInsnNode(INVOKESTATIC, owner, name, desc, false);
    }

    private static void insertBeforeReturn(MethodNode method, InsnList instructions) {
        for (AbstractInsnNode insn : method.instructions) {
            if (insn.getOpcode() == RETURN) {
                method.instructions.insertBefore(insn, instructions);
                return;
            }
        }
        throw new IllegalStateException("Missing return from " + method.name);
    }

    private static MethodNode method(ClassNode node, String name, String desc) {
        return node.methods.stream().filter(m -> m.name.equals(name) && m.desc.equals(desc)).findFirst()
                .orElseThrow(() -> new IllegalStateException(node.name + "." + name + desc));
    }

    private static void replace(ClassNode node, String name, String desc, Consumer<InsnList> write) {
        MethodNode method = method(node, name, desc);
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        method.visibleLocalVariableAnnotations = null;
        method.invisibleLocalVariableAnnotations = null;
        write.accept(method.instructions);
    }

    private static void patch(JarFile jar, Path out, String name, Consumer<ClassNode> change) throws Exception {
        String file = MOD + name + ".class";
        ClassNode node = new ClassNode();
        try (var original = jar.getInputStream(jar.getJarEntry(file))) {
            new ClassReader(original).accept(node, 0);
        }
        change.accept(node);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        Path destination = out.resolve(file);
        Files.createDirectories(destination.getParent());
        Files.write(destination, writer.toByteArray());
    }
}
