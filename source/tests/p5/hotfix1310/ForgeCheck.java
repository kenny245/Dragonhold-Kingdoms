package realm.kingdoms;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.loading.ServerModLoader;

/**
 * Headless GameTestServer checks for 1.3.10 hotfixes:
 * 1. SurfaceSpacing Mixin actually applied to Ice and Fire IafWorldRegistry (when installed).
 * 2. Human.aimArrow rejects zero/degenerate/NaN/Infinity vectors without NaN rotation.
 * 3. TownFeature builtColumns concurrency, snapshot isolation, and ProtoChunk identity checks.
 * 4. Ice and Fire dragon bodies and skeletons do not stop work or draw guard fire.
 */
public final class ForgeCheck {
    private static void ok(boolean value, String why) {
        if (!value) throw new AssertionError(why);
    }

    private static void checkSurfaceSpacing(boolean ice) throws Exception {
        if (!ice) {
            System.out.println("CHECK HOTFIX1310 vanilla soft-dep boot without Ice and Fire OK");
            return;
        }
        Class<?> iaf = Class.forName("com.github.alexthe666.iceandfire.world.IafWorldRegistry");
        boolean injected = false;
        for (var m : iaf.getDeclaredMethods()) {
            if (m.getName().contains("dragonkingdoms$reserveSurface")) {
                injected = true;
                break;
            }
        }
        ok(injected, "SurfaceSpacing mixin handler not found on IafWorldRegistry");
        System.out.println("CHECK HOTFIX1310 SurfaceSpacing mixin injected into IafWorldRegistry OK");
    }

    private static void checkDragonRemains(ServerLevel w, boolean ice) throws Exception {
        var site = new BlockPos(4, 64, 4);
        w.getChunkAt(site);
        ok(!Watch.nearDragon(w, site, 34), "no dragon in fresh arena");
        if (!ice) return;

        var type = ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse("iceandfire:fire_dragon"));
        var dragon = (Mob) Objects.requireNonNull(type).create(w);
        dragon.getClass().getMethod("setAgeInDays", int.class).invoke(dragon, 50);
        dragon.setNoAi(true);
        dragon.moveTo(4.5, 64, 4.5, 0, 0);
        ok(w.addFreshEntity(dragon), "spawn wild dragon");
        var guard = Human.create(w);
        guard.muster(0, Human.RANGER, 1, site, site, false);
        ok(Watch.nearDragon(w, site, 34) && guard.opponent(dragon) && Human.hostileMob(dragon),
            "a living dragon with AI disabled still stops work");

        ok(dragon.hurt(w.damageSources().generic(), 10000f), "lethal damage");
        dragon.tick();
        ok(dragon.isAlive() && dragon.isDeadOrDying() && Court.wildDragon(dragon), "harvestable body retains identity");
        ok(!Watch.nearDragon(w, site, 34) && !guard.opponent(dragon) && !Human.hostileMob(dragon),
            "unharvested remains");
        dragon.getClass().getMethod("setDeathStage", int.class).invoke(dragon, 1);
        ok(!Watch.nearDragon(w, site, 34), "partial harvest");
        // World-generated skeletons can have full health while model-dead.
        dragon.setHealth(dragon.getMaxHealth());
        ok(!dragon.isDeadOrDying() && (boolean) dragon.getClass().getMethod("isMobDead").invoke(dragon),
            "positive-health skeleton fixture");
        ok(!Watch.nearDragon(w, site, 34) && !guard.opponent(dragon) && !Human.hostileMob(dragon),
            "skeletons are neither hazards nor combat targets");

        var tame = (TamableAnimal) type.create(w);
        tame.setTame(true);
        tame.moveTo(8.5, 64, 4.5, 0, 0);
        ok(w.addFreshEntity(tame) && Watch.nearDragon(w, site, 34) && !guard.opponent(tame),
            "a living tame dragon still stops work beside remains without drawing fire");
        tame.discard();
        dragon.discard();
        ok(!Watch.nearDragon(w, site, 34), "removed dragons");
        System.out.println("CHECK HOTFIX1310 dragon hazards and guard targets OK");
    }

    private static void checkAimArrow(ServerLevel w) {
        var shooter = Human.create(w);
        ok(shooter != null, "create Human archer");
        shooter.moveTo(0.5, 64.0, 0.5, 0f, 0f);

        // Zero vector
        var zero = new Human.WatchArrow(w, shooter);
        ok(!Human.aimArrow(zero, 0.0, 0.0, 0.0, false), "zero vector must be rejected");
        ok(zero.isRemoved(), "zero-vector arrow must be discarded");

        // Sub-epsilon degenerate vector
        var tiny = new Human.WatchArrow(w, shooter);
        ok(!Human.aimArrow(tiny, 1.0E-6, 0.0, -1.0E-6, false), "tiny vector must be rejected");
        ok(tiny.isRemoved(), "tiny-vector arrow must be discarded");

        // NaN and Infinity vectors
        var nan = new Human.WatchArrow(w, shooter);
        ok(!Human.aimArrow(nan, Double.NaN, 1.0, 2.0, false), "NaN vector must be rejected");
        ok(nan.isRemoved(), "NaN arrow must be discarded");

        var inf = new Human.WatchArrow(w, shooter);
        ok(!Human.aimArrow(inf, Double.POSITIVE_INFINITY, 0.0, 0.0, true), "Infinity vector must be rejected");
        ok(inf.isRemoved(), "Infinity arrow must be discarded");

        // Valid shots (normal & dragon)
        var normal = new Human.WatchArrow(w, shooter);
        ok(Human.aimArrow(normal, 12.0, 0.5, -5.0, false), "valid normal shot must succeed");
        ok(!normal.isRemoved() && Float.isFinite(normal.getYRot()) && Float.isFinite(normal.getXRot()),
            "valid normal shot must produce finite rotations");

        var vsDragon = new Human.WatchArrow(w, shooter);
        ok(Human.aimArrow(vsDragon, 20.0, 8.0, 10.0, true), "valid dragon shot must succeed");
        ok(!vsDragon.isRemoved() && Float.isFinite(vsDragon.getYRot()) && Float.isFinite(vsDragon.getXRot()),
            "valid dragon shot must produce finite rotations");

        System.out.println("CHECK HOTFIX1310 Human.aimArrow zero/tiny/NaN/Inf rejection & finite rotation OK");
    }

    private static void checkTownFeatureConcurrency(ServerLevel w) throws Exception {
        var biomes = w.registryAccess().registryOrThrow(Registries.BIOME);
        var pos = new ChunkPos(17, -23);
        var chunkA = new ProtoChunk(pos, UpgradeData.EMPTY, w, biomes, null);
        var chunkB = new ProtoChunk(pos, UpgradeData.EMPTY, w, biomes, null);

        long[] bitsA = {1L, 2L, 4L, 8L};
        TownFeature.recordBuilt(chunkA, bitsA);
        bitsA[0] = 0L; // Caller mutating source array must not affect stored snapshot
        long[] snapA = TownFeature.builtSnapshot(chunkA);
        ok(snapA != null && snapA.length == 4 && snapA[0] == 1L && snapA[3] == 8L, "snapshot must be isolated");
        ok(TownFeature.builtSnapshot(chunkB) == null, "distinct ProtoChunk at same ChunkPos must not match");
        TownFeature.dropBuilt(chunkA);
        ok(TownFeature.builtSnapshot(chunkA) == null, "dropBuilt must clear chunk entry");

        // Multi-threaded stress on recordBuilt / builtSnapshot / dropBuilt
        int threads = 8;
        var pool = Executors.newFixedThreadPool(threads);
        var errors = new ConcurrentLinkedQueue<Throwable>();
        var keep = new ArrayList<ProtoChunk>();
        for (int i = 0; i < 64; i++) {
            keep.add(new ProtoChunk(new ChunkPos(100 + i, -100 - i), UpgradeData.EMPTY, w, biomes, null));
        }
        try {
            var latch = new CountDownLatch(threads);
            for (int t = 0; t < threads; t++) {
                final int tid = t;
                pool.submit(() -> {
                    try {
                        for (int r = 0; r < 200; r++) {
                            var c = keep.get((tid * 7 + r) % keep.size());
                            long marker = 1L << (tid % 60);
                            TownFeature.recordBuilt(c, new long[]{marker, marker, 0L, 0L});
                            long[] read = TownFeature.builtSnapshot(c);
                            if (read != null && (read.length == 0 || read.length > 4)) {
                                throw new AssertionError("corrupt snapshot length " + read.length);
                            }
                            if ((r & 15) == 0) TownFeature.dropBuilt(c);
                        }
                    } catch (Throwable ex) {
                        errors.add(ex);
                    } finally {
                        latch.countDown();
                    }
                });
            }
            ok(latch.await(20, TimeUnit.SECONDS), "concurrency stress timed out");
            ok(errors.isEmpty(), "concurrency errors: " + errors.peek());
        } finally {
            pool.shutdownNow();
            for (var c : keep) TownFeature.dropBuilt(c);
        }
        ok(TownFeature.canWrite(w, new BlockPos(0, 64, 0)), "ServerLevel write guard must pass");
        System.out.println("CHECK HOTFIX1310 TownFeature builtColumns concurrency & isolation OK");
    }

    public static void run() {
        try {
            ok(Boolean.getBoolean("java.awt.headless")
                && Path.of("").toAbsolutePath().equals(Path.of(System.getProperty("check.where"))),
                "temporary fixture");
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            Bootstrap.validate();
            ServerModLoader.load();
            var arena = Path.of(System.getProperty("check.sandbox"));
            var access = LevelStorageSource.createDefault(arena).createAccess("court");
            var packs = ServerPacksSource.createPackRepository(access);
            var batch = List.of(new GameTestBatch("regression",
                List.of(new TestFunction("regression", "district", "empty", 1200, 0L, true, h -> h.succeed())),
                null, null));
            var server = GameTestServer.create(Thread.currentThread(), access, packs, batch, new BlockPos(0, 6, 0));
            ok(server.initServer(), "GameTestServer init");
            boolean ice = Boolean.parseBoolean(System.getProperty("check.ice", "false"));
            checkSurfaceSpacing(ice);
            checkDragonRemains(server.overworld(), ice);
            checkAimArrow(server.overworld());
            checkTownFeatureConcurrency(server.overworld());
            server.stopServer();
            System.out.println("CHECK FINISHED");
            System.exit(0);
        } catch (Throwable e) {
            e.printStackTrace();
            System.exit(4);
        }
    }
}
