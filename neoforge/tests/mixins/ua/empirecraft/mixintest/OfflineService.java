package ua.empirecraft.mixintest;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.launch.platform.container.ContainerHandleVirtual;
import org.spongepowered.asm.launch.platform.container.IContainerHandle;
import org.spongepowered.asm.logging.ILogger;
import org.spongepowered.asm.logging.Level;
import org.spongepowered.asm.logging.LoggerAdapterAbstract;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.IMixinTransformerFactory;
import org.spongepowered.asm.service.IClassBytecodeProvider;
import org.spongepowered.asm.service.IClassProvider;
import org.spongepowered.asm.service.IClassTracker;
import org.spongepowered.asm.service.IMixinAuditTrail;
import org.spongepowered.asm.service.ITransformerProvider;
import org.spongepowered.asm.service.MixinServiceAbstract;

/** Lets the Mixin library read classes straight from the class path, without a game around it. */
public final class OfflineService extends MixinServiceAbstract implements IClassProvider, IClassBytecodeProvider {
    /** Everything Mixin complained about since the last look. */
    static final List<String> COMPLAINTS = new ArrayList<>();
    static OfflineService instance;

    public OfflineService() { instance = this; }

    IMixinTransformer transformer() { return getInternal(IMixinTransformerFactory.class).createTransformer(); }

    static byte[] read(String name) throws IOException {
        try (InputStream in = OfflineService.class.getClassLoader().getResourceAsStream(name.replace('.', '/') + ".class")) {
            return in == null ? null : in.readAllBytes();
        }
    }

    @Override public ClassNode getClassNode(String name) throws ClassNotFoundException, IOException { return getClassNode(name, true, 0); }
    @Override public ClassNode getClassNode(String name, boolean transform) throws ClassNotFoundException, IOException { return getClassNode(name, transform, 0); }

    @Override
    public ClassNode getClassNode(String name, boolean transform, int flags) throws ClassNotFoundException, IOException {
        byte[] bytes = read(name);
        var node = new ClassNode();
        if (bytes != null) {
            new ClassReader(bytes).accept(node, flags);
            return node;
        }
        String path = name.replace('.', '/');
        if (!Main.clientOnly(path)) throw new ClassNotFoundException(name);
        // The client half of Minecraft is not here; an empty class is enough to name it.
        node.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, path, null, "java/lang/Object", null);
        return node;
    }

    @Override public String getName() { return "offline"; }
    @Override public boolean isValid() { return true; }
    @Override public MixinEnvironment.CompatibilityLevel getMinCompatibilityLevel() { return MixinEnvironment.CompatibilityLevel.JAVA_8; }
    @Override public MixinEnvironment.CompatibilityLevel getMaxCompatibilityLevel() { return MixinEnvironment.CompatibilityLevel.JAVA_21; }
    @Override public IClassProvider getClassProvider() { return this; }
    @Override public IClassBytecodeProvider getBytecodeProvider() { return this; }
    @Override public ITransformerProvider getTransformerProvider() { return null; }
    @Override public IClassTracker getClassTracker() { return null; }
    @Override public IMixinAuditTrail getAuditTrail() { return null; }
    @Override public Collection<String> getPlatformAgents() { return List.of(); }
    @Override public IContainerHandle getPrimaryContainer() { return new ContainerHandleVirtual("offline"); }
    @Override public InputStream getResourceAsStream(String name) { return getClass().getClassLoader().getResourceAsStream(name); }
    @Override public URL[] getClassPath() { return new URL[0]; }
    @Override public Class<?> findClass(String name) throws ClassNotFoundException { return Class.forName(name); }
    @Override public Class<?> findClass(String name, boolean init) throws ClassNotFoundException { return Class.forName(name, init, getClass().getClassLoader()); }
    @Override public Class<?> findAgentClass(String name, boolean init) throws ClassNotFoundException { return findClass(name, init); }
    @Override protected ILogger createLogger(String name) { return new Log(name); }

    private static final class Log extends LoggerAdapterAbstract {
        Log(String name) { super(name); }

        @Override public String getType() { return "offline"; }
        @Override public void catching(Level level, Throwable error) { add(level, String.valueOf(error)); }
        @Override public <T extends Throwable> T throwing(T error) { add(Level.ERROR, String.valueOf(error)); return error; }
        @Override public void log(Level level, String text, Throwable error) { add(level, text + " " + error); }

        @Override
        public void log(Level level, String text, Object... values) {
            for (Object value : values) text = text.replaceFirst("\\{\\}", java.util.regex.Matcher.quoteReplacement(String.valueOf(value)));
            add(level, text);
        }

        private static void add(Level level, String text) {
            if (level == Level.WARN || level == Level.ERROR || level == Level.FATAL) COMPLAINTS.add(level + " " + text);
        }
    }
}
