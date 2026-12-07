import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

/** Loads (and therefore verifies) the given classes of a jar without initialising them. */
public final class Verify {
    public static void main(String[] args) throws Exception {
        Path jar = Path.of(args[0]);
        List<String> names = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            zip.stream().map(e -> e.getName())
                    .filter(n -> n.endsWith(".class"))
                    .filter(n -> n.startsWith("net/mirrorloong/chineseweapons/procedures/")
                            || n.startsWith("net/mirrorloong/chineseweapons/item/"))
                    .forEach(n -> names.add(n.substring(0, n.length() - 6).replace('/', '.')));
        }
        List<URL> urls = new ArrayList<>();
        urls.add(jar.toUri().toURL());
        for (String extra : args[1].split(File.pathSeparator)) {
            if (!extra.isBlank()) urls.add(Path.of(extra).toUri().toURL());
        }
        URLClassLoader loader = new URLClassLoader(urls.toArray(new URL[0]),
                Verify.class.getClassLoader());
        int ok = 0, bad = 0;
        for (String name : names) {
            try {
                Class.forName(name, false, loader);
                ok++;
            } catch (Throwable t) {
                bad++;
                System.out.println("FAIL " + name + ": " + t);
            }
        }
        System.out.println("VERIFY classes=" + names.size() + " ok=" + ok + " bad=" + bad);
    }
}
