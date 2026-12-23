package ua.empirecraft.mixintest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;

/**
 * Applies every mixin of the given jars to the classes that are really in the pack.
 * arguments: jar=config[,config...] ...
 */
public final class Main {
    static boolean clientOnly(String path) {
        return path.startsWith("net/minecraft/client/") || path.startsWith("com/mojang/blaze3d/") || path.startsWith("net/minecraft/realms/");
    }

    public static void main(String[] args) throws Exception {
        MixinBootstrap.init();
        MixinEnvironment.getDefaultEnvironment().setSide(MixinEnvironment.Side.CLIENT);
        var targets = new TreeMap<String, TreeSet<String>>();
        for (String arg : args) {
            String jar = arg.substring(0, arg.indexOf('='));
            for (String config : arg.substring(arg.indexOf('=') + 1).split(",")) {
                collect(new File(jar), config, targets);
                Mixins.addConfiguration(config);
            }
        }
        var phase = MixinEnvironment.class.getDeclaredMethod("gotoPhase", MixinEnvironment.Phase.class);
        phase.setAccessible(true);
        phase.invoke(null, MixinEnvironment.Phase.DEFAULT);
        var transformer = OfflineService.instance.transformer();

        int applied = 0, absent = 0, failed = 0;
        // The first class makes Mixin read every config; what is said then belongs to no target.
        transformer.transformClassBytes("java.lang.Object", "java.lang.Object", OfflineService.read("java.lang.Object"));
        for (String complaint : OfflineService.COMPLAINTS) {
            // Mixins for mods that are not in the pack are listed below as ABSENT.
            if (complaint.matches("(?s).*(Error loading class: |@Mixin target \\S+ was not found).*")) continue;
            failed++;
            System.out.println("FAIL " + complaint);
        }
        for (Map.Entry<String, TreeSet<String>> entry : targets.entrySet()) {
            String target = entry.getKey();
            byte[] before = OfflineService.read(target);
            if (before == null) {
                boolean client = clientOnly(target.replace('.', '/'));
                System.out.println((client ? "SKIP client class " : "ABSENT ") + target + " <- " + entry.getValue());
                absent++;
                continue;
            }
            OfflineService.COMPLAINTS.clear();
            String problem = null;
            try {
                byte[] after = transformer.transformClassBytes(target, target, before);
                if (after == before) problem = "nothing was applied";
            } catch (Throwable error) {
                var text = new StringBuilder();
                for (Throwable cause = error; cause != null; cause = cause.getCause()) text.append("\n    ").append(cause);
                problem = text.toString();
            }
            if (problem == null && !OfflineService.COMPLAINTS.isEmpty()) problem = String.join("\n    ", OfflineService.COMPLAINTS);
            if (problem == null) {
                applied++;
            } else {
                failed++;
                System.out.println("FAIL " + target + " <- " + entry.getValue() + " " + problem);
            }
        }
        System.out.println((failed == 0 ? "MIXINS_PASS" : "MIXINS_FAIL") + " applied=" + applied + " skipped=" + absent + " failed=" + failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    /** Target class -> mixins, read from the @Mixin annotation. */
    private static void collect(File file, String config, Map<String, TreeSet<String>> targets) throws Exception {
        try (var jar = new JarFile(file)) {
            JsonObject json = JsonParser.parseString(new String(jar.getInputStream(jar.getEntry(config)).readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            var names = new JsonArray();
            for (String list : List.of("mixins", "client")) if (json.has(list)) names.addAll(json.getAsJsonArray(list));
            for (var name : names) {
                String type = json.get("package").getAsString() + "." + name.getAsString();
                var entry = jar.getEntry(type.replace('.', '/') + ".class");
                if (entry == null) throw new IllegalStateException(config + " names " + type + " which is not in " + file.getName());
                var node = new ClassNode();
                new ClassReader(jar.getInputStream(entry).readAllBytes()).accept(node, ClassReader.SKIP_CODE);
                for (var annotation : node.invisibleAnnotations) {
                    if (!annotation.desc.endsWith("/Mixin;")) continue;
                    for (int i = 0; i < annotation.values.size(); i += 2) {
                        if (!List.of("value", "targets").contains((String) annotation.values.get(i))) continue;
                        for (Object target : (List<?>) annotation.values.get(i + 1)) {
                            String full = target instanceof Type t ? t.getClassName() : String.valueOf(target).replace('/', '.');
                            targets.computeIfAbsent(full, key -> new TreeSet<>()).add(type);
                        }
                    }
                }
            }
        }
    }
}
