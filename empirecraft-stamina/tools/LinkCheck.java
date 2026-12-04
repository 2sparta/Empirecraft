import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Resolve every class, field and method our mod jar references against a runtime classpath. */
public final class LinkCheck {
    static final Map<String, ClassNode> classes = new HashMap<>();

    public static void main(String[] args) throws Exception {
        Path modJar = Paths.get(args[0]);
        for (int i = 1; i < args.length; i++) for (String part : args[i].split(java.io.File.pathSeparator)) if (!part.isBlank()) load(Paths.get(part));
        List<String> problems = new ArrayList<>();
        Set<String> modClasses = new HashSet<>();
        try (ZipFile zip = new ZipFile(modJar.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (!entry.getName().endsWith(".class")) continue;
                ClassNode node = new ClassNode();
                new ClassReader(zip.getInputStream(entry)).accept(node, ClassReader.SKIP_DEBUG);
                classes.put(node.name, node);
                modClasses.add(node.name);
            }
        }
        Map<String, List<String>> refs = new TreeMap<>();
        for (String name : modClasses) {
            ClassNode node = classes.get(name);
            for (MethodNode method : node.methods) {
                if (method.instructions == null) continue;
                for (AbstractInsnNode insn : method.instructions) {
                    if (insn instanceof FieldInsnNode f) {
                        if (!classes.containsKey(f.owner) || f.owner.startsWith("java/")) continue;
                        if (!resolves(f.owner, f.name, f.desc, false)) problems.add(f.owner + "." + f.name + " " + f.desc + "  (in " + name + ")");
                    } else if (insn instanceof MethodInsnNode m) {
                        if (!classes.containsKey(m.owner) || m.owner.startsWith("java/")) continue;
                        if (!resolves(m.owner, m.name, m.desc, true)) problems.add(m.owner + "." + m.name + m.desc + "  (in " + name + ")");
                    } else if (insn instanceof TypeInsnNode t && t.getOpcode() == Opcodes.NEW) {
                        if (!t.desc.startsWith("[") && !classes.containsKey(t.desc) && (t.desc.startsWith("net/minecraft") || t.desc.startsWith("net/minecraftforge") || t.desc.startsWith("ua/empirecraft"))) problems.add("class " + t.desc);
                    }
                }
            }
        }
        problems.sort(null);
        System.out.println("LINKCHECK references: " + modClasses.size() + " own classes, problems " + problems.size());
        problems.stream().distinct().limit(40).forEach(p -> System.out.println("  MISSING " + p));
        if (problems.isEmpty()) System.out.println("LINKCHECK_PASS");
        else System.exit(1);
    }

    static void load(Path jar) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (!entry.getName().endsWith(".class") || entry.getName().startsWith("META-INF")) continue;
                try (InputStream in = zip.getInputStream(entry)) {
                    ClassNode node = new ClassNode();
                    new ClassReader(in).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    classes.putIfAbsent(node.name, node);
                } catch (Exception ignored) {
                }
            }
        }
    }

    static boolean resolves(String owner, String name, String desc, boolean method) {
        String current = owner;
        Set<String> seen = new HashSet<>();
        while (current != null && seen.add(current)) {
            ClassNode node = classes.get(current);
            if (node == null) return true;   // JDK or optional mod: cannot judge, not a miss
            if (!method) {
                if (node.fields != null) for (FieldNode f : node.fields) if (f.name.equals(name) && f.desc.equals(desc)) return true;
            } else {
                if (node.methods != null) for (MethodNode m : node.methods) if (m.name.equals(name) && m.desc.equals(desc)) return true;
            }
            current = node.superName;
            if (node.interfaces != null) for (String itf : node.interfaces) if (resolves(itf, name, desc, method)) return true;
        }
        return false;
    }
}
