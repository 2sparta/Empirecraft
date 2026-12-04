import java.nio.file.*;
import java.util.zip.ZipFile;
import jdk.internal.org.objectweb.asm.ClassReader;
import jdk.internal.org.objectweb.asm.ClassWriter;
import jdk.internal.org.objectweb.asm.Opcodes;
import jdk.internal.org.objectweb.asm.tree.*;

/** Rewrites the 1.21.1 NeoForge (Mojang-mapped) screen: no remapping, native names. */
public final class Patch21 implements Opcodes {
    static final String OWNER = "com/epicdeathscreen/client/CinematicDeathScreen";
    static final String FILES = "com/epicdeathscreen/client/ClientFiles";
    static final String HELPER = "com/epicdeathscreen/client/EmpirecraftDeaths";

    static void require(boolean ok) { if (!ok) throw new IllegalStateException("Unexpected 1.21.1 screen layout"); }

    static ClassNode read(ZipFile zip, String name) throws Exception {
        var node = new ClassNode();
        new ClassReader(zip.getInputStream(zip.getEntry(name))).accept(node, 0);
        return node;
    }

    static void save(Path out, String name, ClassNode type) throws Exception {
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(writer);
        Path file = out.resolve(name);
        Files.createDirectories(file.getParent());
        Files.write(file, writer.toByteArray());
    }

    public static void main(String[] args) throws Exception {
        try (var zip = new ZipFile(args[0])) {
            var out = Path.of(args[1]);
            var screen = read(zip, OWNER + ".class");
            screen.fields.add(new FieldNode(ACC_PRIVATE, "empirecraft$sound", "Ljava/lang/String;", null, null));
            int ctors = 0, phrases = 0, cues = 0;
            for (var method : screen.methods) {
                if (method.name.equals("<init>"))
                    for (var insn : method.instructions.toArray())
                        if (insn.getOpcode() == RETURN) {
                            var code = new InsnList();
                            code.add(new VarInsnNode(ALOAD, 0));
                            code.add(new MethodInsnNode(INVOKESTATIC, HELPER, "capture", "()Ljava/lang/String;", false));
                            code.add(new FieldInsnNode(PUTFIELD, OWNER, "empirecraft$sound", "Ljava/lang/String;"));
                            method.instructions.insertBefore(insn, code);
                            ctors++;
                        }
                if (method.name.equals("tick"))
                    for (var insn : method.instructions.toArray())
                        if (insn instanceof LdcInsnNode ldc && "cassette".equals(ldc.cst)) {
                            var code = new InsnList();
                            code.add(new VarInsnNode(ALOAD, 0));
                            code.add(new FieldInsnNode(GETFIELD, OWNER, "empirecraft$sound", "Ljava/lang/String;"));
                            code.add(new MethodInsnNode(INVOKESTATIC, HELPER, "cueOr",
                                    "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", false));
                            method.instructions.insert(ldc, code);
                            cues++;
                        }
                for (var insn : method.instructions.toArray())
                    if (insn instanceof MethodInsnNode call && call.owner.equals(FILES) && call.name.equals("phrase")) {
                        call.owner = HELPER;
                        phrases++;
                    }
            }
            System.out.println("counts constructor=" + ctors + " phrase=" + phrases + " cue=" + cues);
            require(ctors == 1 && phrases == 1 && cues == 1);            save(out, OWNER + ".class", screen);

            var files = read(zip, FILES + ".class");
            int reloads = 0;
            for (var method : files.methods)
                if (method.name.equals("reload"))
                    for (var insn : method.instructions.toArray())
                        if (insn.getOpcode() == RETURN) {
                            method.instructions.insertBefore(insn,
                                    new MethodInsnNode(INVOKESTATIC, HELPER, "ensureUkrainianFile", "()V", false));
                            reloads++;
                        }
            require(reloads == 1);
            save(out, FILES + ".class", files);
            System.out.println("DEATH_SCREEN_PATCH_PASS constructor=1 phrase=1 cue=1 locale=1");
        }
    }
}
