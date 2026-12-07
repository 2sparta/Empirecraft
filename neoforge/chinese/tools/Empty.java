import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Applies the 1.20.1 Empirecraft class policy to the Chinese Weapons 1.21.1 jar:
 * MCreator procedures are emptied and lose their event annotations, and the
 * item classes lose their tooltip, on-hit, entity-interaction, swing and
 * throwing overrides.
 */
public final class Empty {
    private static final String PREFIX = "net/mirrorloong/chineseweapons/";
    private static final String[] EVENT_ANNOTATIONS = {
            "Lnet/neoforged/fml/common/EventBusSubscriber;",
            "Lnet/neoforged/bus/api/SubscribeEvent;",
            "Lnet/minecraftforge/eventbus/api/SubscribeEvent;",
            "Lnet/minecraftforge/fml/common/Mod$EventBusSubscriber;",
    };
    private static final String[] KEEP = {"DyeableItem", "SectionBanner"};
    private static final Set<String> ITEM_ROOTS = Set.of(
            "net/minecraft/world/item/Item",
            "net/minecraft/world/item/ArmorItem",
            "net/minecraft/world/item/ShieldItem",
            "net/minecraft/world/item/HorseArmorItem");
    private static final Set<String> ITEM_METHODS = Set.of(
            "appendHoverText", "hurtEnemy", "interactLivingEntity", "onEntitySwing");

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("usage: Empty in.jar out.jar");
        Path in = Path.of(args[0]), out = Path.of(args[1]);
        Map<String, byte[]> files = new HashMap<>();
        Map<String, Long> times = new HashMap<>();
        try (ZipFile zip = new ZipFile(in.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                try (InputStream stream = zip.getInputStream(entry)) {
                    files.put(entry.getName(), stream.readAllBytes());
                }
                times.put(entry.getName(), entry.getTime());
            }
        }
        Map<String, String> supers = new HashMap<>();
        for (Map.Entry<String, byte[]> file : files.entrySet()) {
            if (!file.getKey().endsWith(".class")) continue;
            ClassNode node = new ClassNode();
            new ClassReader(file.getValue()).accept(node, ClassReader.SKIP_CODE);
            supers.put(node.name, node.superName);
        }
        int procedures = 0, items = 0;
        for (Map.Entry<String, byte[]> file : files.entrySet()) {
            String name = file.getKey();
            if (!name.endsWith(".class")) continue;
            String clean = name.substring(0, name.length() - ".class".length());
            if (targeted(clean)) {
                file.setValue(empty(file.getValue(), false));
                procedures++;
            } else if (clean.startsWith(PREFIX) && isItem(clean, supers)) {
                file.setValue(empty(file.getValue(), true));
                items++;
            }
        }
        try (ZipOutputStream write = new ZipOutputStream(Files.newOutputStream(out))) {
            for (Map.Entry<String, byte[]> file : files.entrySet()) {
                ZipEntry copy = new ZipEntry(file.getKey());
                if (times.get(file.getKey()) != null) copy.setTime(times.get(file.getKey()));
                write.putNextEntry(copy);
                write.write(file.getValue());
                write.closeEntry();
            }
        }
        System.out.println("EMPTY procedures=" + procedures + " item_classes=" + items
                + " classes=" + supers.size());
    }

    private static boolean isItem(String name, Map<String, String> supers) {
        String current = name;
        for (int depth = 0; current != null && depth < 24; depth++) {
            if (ITEM_ROOTS.contains(current)) return true;
            current = supers.get(current);
        }
        return false;
    }

    private static boolean targeted(String clean) {
        for (String keep : KEEP) {
            if (clean.contains(keep)) return false;
        }
        if (clean.startsWith(PREFIX + "procedures/")) {
            String rest = clean.substring((PREFIX + "procedures/").length());
            return rest.startsWith("weapon/") || rest.startsWith("armor/") || !rest.contains("/");
        }
        return clean.equals(PREFIX + "ChineseweaponsMod$ForgeEvent");
    }

    private static byte[] empty(byte[] original, boolean stripItems) {
        ClassReader reader = new ClassReader(original);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        strip(node.visibleAnnotations);
        strip(node.invisibleAnnotations);
        boolean glaive = node.name.toLowerCase().contains("glaive")
                || node.name.toLowerCase().contains("daggeraxe");
        List<MethodNode> drop = new ArrayList<>();
        for (MethodNode method : node.methods) {
            strip(method.visibleAnnotations);
            strip(method.invisibleAnnotations);
            if (method.name.startsWith("<")) continue;
            if (stripItems) {
                if (ITEM_METHODS.contains(method.name) || (glaive && method.name.equals("releaseUsing"))) {
                    drop.add(method);
                } else {
                    continue;
                }
            }
            method.instructions = new InsnList();
            method.tryCatchBlocks = new ArrayList<>();
            method.localVariables = null;
            appendReturn(method.instructions, method.desc.substring(method.desc.indexOf(')') + 1));
        }
        node.methods.removeAll(drop);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void appendReturn(InsnList list, String type) {
        switch (type.charAt(0)) {
            case 'V':
                list.add(new InsnNode(Opcodes.RETURN));
                break;
            case 'J':
                list.add(new InsnNode(Opcodes.LCONST_0));
                list.add(new InsnNode(Opcodes.LRETURN));
                break;
            case 'D':
                list.add(new InsnNode(Opcodes.DCONST_0));
                list.add(new InsnNode(Opcodes.DRETURN));
                break;
            case 'F':
                list.add(new InsnNode(Opcodes.FCONST_0));
                list.add(new InsnNode(Opcodes.FRETURN));
                break;
            case 'L':
            case '[':
                list.add(new InsnNode(Opcodes.ACONST_NULL));
                list.add(new InsnNode(Opcodes.ARETURN));
                break;
            default:
                list.add(new InsnNode(Opcodes.ICONST_0));
                list.add(new InsnNode(Opcodes.IRETURN));
                break;
        }
    }

    private static void strip(List<AnnotationNode> annotations) {
        if (annotations == null) return;
        annotations.removeIf(a -> {
            for (String event : EVENT_ANNOTATIONS) {
                if (event.equals(a.desc)) return true;
            }
            return false;
        });
    }
}
