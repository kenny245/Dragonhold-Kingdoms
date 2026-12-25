package realm.kingdoms.mixin;

import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Verifies CompatMixinPlugin detects Ice and Fire without loading its Mixin
 * target class (which would trigger Mixin's "was loaded too early" failure).
 */
public final class Hotfix1310Checks {
    private static final String TARGET_CLASS = "com.github.alexthe666.iceandfire.world.IafWorldRegistry";
    private static final String TARGET_RES = "com/github/alexthe666/iceandfire/world/IafWorldRegistry.class";

    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    public static void main(String[] args) throws Exception {
        Path dummy = Files.createTempFile("iaf-registry-", ".class");
        try {
            URL dummyUrl = dummy.toUri().toURL();
            AtomicInteger loadCalls = new AtomicInteger();

            ClassLoader presentWithoutLoading = new ClassLoader(null) {
                @Override protected URL findResource(String name) {
                    return TARGET_RES.equals(name) ? dummyUrl : null;
                }
                @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                    if (name.contains("IafWorldRegistry")) {
                        loadCalls.incrementAndGet();
                        throw new AssertionError("CompatMixinPlugin must not load target class: " + name);
                    }
                    return super.loadClass(name, resolve);
                }
                @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
                    if (name.contains("IafWorldRegistry")) {
                        loadCalls.incrementAndGet();
                        throw new AssertionError("CompatMixinPlugin must not load target class: " + name);
                    }
                    throw new ClassNotFoundException(name);
                }
            };

            ClassLoader absentLoader = new ClassLoader(null) {
                @Override protected URL findResource(String name) {
                    return null;
                }
            };

            check(CompatMixinPlugin.present(presentWithoutLoading), "expected Ice and Fire resource detection");
            check(loadCalls.get() == 0, "target class was loaded: " + loadCalls.get());
            check(!CompatMixinPlugin.present(absentLoader), "absent loader must report false");
            check(!CompatMixinPlugin.present(null), "null loader must report false");

            var plugin = new CompatMixinPlugin();
            plugin.onLoad("realm.kingdoms.mixin");
            check(!plugin.shouldApplyMixin(TARGET_CLASS, "realm.kingdoms.mixin.SurfaceSpacing"),
                "standalone JVM without Ice and Fire must disable SurfaceSpacing safely");

            System.out.println("Hotfix1310 CompatMixinPlugin: resource probe without class loading & soft-dep safety PASS");
        } finally {
            Files.deleteIfExists(dummy);
        }
    }
}
