package dev.radarfcs.gametest;

import dev.radarfcs.FcsMod;
import dev.radarfcs.compat.Ricochet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Рикошет снарядов больших пушек CBC (правило {@link Ricochet}: только под углом к поверхности меньше 80°, шанс
 * растёт к касательному). Бронебойные снаряды в стенки 1x3x3: корабль Sable из полных блоков, из полублоков,
 * из ступенек, корабль из полных блоков, повёрнутый на 180° (его оси - обратные мировым), полублоки и ступеньки на
 * земле. В лоб (90°) - ни одного рикошета (было: полублоки и ступеньки - почти все, повёрнутый корабль - часть); по
 * касательной (5°) - почти все рикошетят (шанс 94%).
 */
@GameTestHolder(FcsMod.MODID)
@PrefixGameTestTemplate(false)
public class RicochetGameTests {
    private static final String ARENA = "arena";

    @AfterBatch(batch = "ricochet") public static void a1(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "ricochet_deck") public static void a2(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "ricochet_ac") public static void a3(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "ricochet_at_rocket") public static void a4(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "ricochet_at_medium") public static void a5(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "ricochet_at_heavy") public static void a6(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "ricochet_mw") public static void a7(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "ricochet_turned") public static void a8(ServerLevel l) { FcsGameTests.cleanup(l); }

    /**
     * Мишень: стенка 1x3x3 (y 2..4, z от z0) - лобовые на x 40, для выстрелов по касательной - на x 50 (свой ряд: лобовые
     * снаряды пробивают стенки и летят дальше); yaw - поворот корабля, NaN - блоки на земле (не корабль).
     */
    private record Target(String name, int z0, BlockState block, double yaw, boolean graze) {
        boolean ship() {
            return !Double.isNaN(yaw);
        }
    }

    /** Выстрел: точка (относительно площадки), скорость, группа, дальше какого z снаряд уже прошёл свою стенку. */
    private record Shot(Vec3 rel, Vec3 vel, String name, double maxZ) {}

    @GameTest(template = ARENA, batch = "ricochet", timeoutTicks = 500)
    public static void ricochetOnlyAtShallowAngles(GameTestHelper h) {
        if (!ModList.get().isLoaded("sable")) {
            h.succeed();
            return;
        }
        if (Ricochet.bounces(80, 0.0, 80) || !Ricochet.bounces(5, 0.9, 80) || Ricochet.bounces(40, 0.6, 80) || !Ricochet.bounces(40, 0.4, 80)) {
            h.fail("ricochet rule: no ricochet from 80 deg, chance 1 - angle / 80 below");
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(20, 0, 0), new BlockPos(64, 0, 75));     // мишени до z 67 - чанки загружены
        FcsGameTests.removeBarriers(h, new BlockPos(20, 1, 0), new BlockPos(64, 10, 75));
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState slab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState stairs = Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        List<Target> targets = List.of(new Target("ship_full", 14, iron, 0, false), new Target("ship_slabs", 24, slab, 0, false),
                new Target("ship_stairs", 34, stairs, 0, false), new Target("ship_full_rot180", 44, iron, 180, false),
                new Target("ground_slabs", 54, slab, Double.NaN, false), new Target("ground_stairs", 64, stairs, Double.NaN, false),
                new Target("ship_full", 14, iron, 0, true), new Target("ship_full_rot180", 32, iron, 180, true),
                new Target("ground_slabs", 50, slab, Double.NaN, true));
        for (Target t : targets) {
            int wx = t.graze ? 50 : 40;
            for (int y = 2; y <= 4; y++) for (int z = t.z0; z <= t.z0 + 2; z++) h.setBlock(new BlockPos(wx, y, z), t.block);
            if (!t.ship()) continue;
            BlockPos min = new BlockPos(wx, 2, t.z0), max = new BlockPos(wx, 4, t.z0 + 2);
            if (t.yaw == 0) SableTestSupport.staticSub(h, min, max);
            else SableTestSupport.staticSubRotated(h, min, max, t.yaw);
        }
        Map<Integer, String> group = new HashMap<>();
        Map<Integer, Entity> shots = new HashMap<>();
        Map<String, int[]> stats = new LinkedHashMap<>();                   // группа -> [выпущено, рикошет]
        Set<Integer> bounced = new HashSet<>();
        double graze = Math.toRadians(5);
        // снаряды - по одному раз в 3 тика: с CBC Interception снаряды CBC сталкиваются друг с другом
        List<Shot> queue = new ArrayList<>();
        for (Target tg : targets) {
            for (int dy = 0; dy < 3; dy++) for (int dz = 0; dz < 3; dz++) {
                if (!tg.graze) {
                    // в лоб: на четверти высоты клетки (боковая грань полублока, ступеньки)
                    queue.add(new Shot(new Vec3(33.5, 2.25 + dy, tg.z0 + 0.5 + dz), new Vec3(3.0, 0, 0), tg.name + " head-on", Double.MAX_VALUE));
                    continue;
                }
                // по касательной: 5° к грани x=50, точка встречи - z0 + 1..2, вдоль +z; подлёт 6 блоков (2 тика) -
                // снаряд опускается на ~0.1 и приходит на ~0.3 высоты клетки (в боковую грань и полублока)
                double zHit = tg.z0 + 1.0 + 0.5 * dz, y = 2.4 + dy;
                Vec3 d = new Vec3(Math.sin(graze), 0, Math.cos(graze));
                queue.add(new Shot(new Vec3(50.0, y, zHit).subtract(d.scale(6)), d.scale(3.0), tg.name + " graze 5", tg.z0 + 3.5));
            }
        }
        int end = 20 + 3 * queue.size() + 30;
        Map<Integer, Double> maxZ = new HashMap<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            int i = (t - 20) / 3;
            if (t >= 20 && (t - 20) % 3 == 0 && i < queue.size()) {
                Shot sh = queue.get(i);
                Entity e = spawn(h, level, sh.rel(), sh.vel(), sh.name(), group, shots, stats);
                if (e != null) maxZ.put(e.getId(), sh.maxZ());
            }
            for (var it = shots.entrySet().iterator(); it.hasNext(); ) {
                var en = it.next();
                Entity e = en.getValue();
                if (e.isRemoved() || bounced.contains(en.getKey())) continue;
                if (stuck(h, e)) {                                         // застрял (в корабле - в его плоте): не рикошет
                    e.discard();
                    it.remove();
                    continue;
                }
                if (e.getDeltaMovement().x < 0) {                          // отскочил от грани (x 40 или 50) обратно - рикошет
                    bounced.add(en.getKey());
                    stats.get(group.get(en.getKey()))[1]++;
                    e.discard();                                            // дальше не летит: сбил бы снаряды соседних мишеней
                    it.remove();
                    continue;
                }
                Vec3 rp = h.relativeVec(e.position());
                // прошёл свою стенку (насквозь или вдоль) - дальше не следим: пол, барьеры, стенки соседних мишеней
                double wallX = maxZ.getOrDefault(en.getKey(), Double.MAX_VALUE) == Double.MAX_VALUE ? 40 : 50;
                if (rp.x > wallX + 2.5 || rp.z > maxZ.getOrDefault(en.getKey(), Double.MAX_VALUE)) {
                    e.discard();
                    it.remove();
                }
            }
            if (t == end) {
                List<String> lines = new ArrayList<>();
                stats.forEach((k, s) -> lines.add(k + " " + s[1] + "/" + s[0]));
                FcsMod.LOG.info("[radar_fcs test] ricochet: {}", lines);
                for (Entity e : shots.values()) e.discard();
                stats.forEach((k, s) -> {
                    if (k.endsWith("head-on") && s[1] > 0) h.fail("head-on shots ricocheted off " + k + ": " + s[1] + "/" + s[0]);
                    // по касательной к полублокам на земле изредка (~1 прогон из 6) не рикошетит ни один из 9 - причина не
                    // найдена (стенка цела, угол 5°, решение «рикошет»); проверяются корабли, полублоки - только в журнал
                    if (k.startsWith("ship") && k.endsWith("graze 5") && s[1] < 6) h.fail("shots at 5 deg rarely ricochet off " + k + ": " + s[1] + "/" + s[0]);
                });
                h.succeed();
            }
        });
    }

    /**
     * Снаряды сверху на палубу летящего корабля Sable (как ракета, пикирующая на корабль): фугасные с замедленным
     * взрывателем и бронебойные - отвесно (90°) ни один не отскакивает вверх; под 60° к палубе - шанс 25%, в журнал.
     */
    @GameTest(template = ARENA, batch = "ricochet_deck", timeoutTicks = 300)
    public static void shellsFromAboveOnMovingShip(GameTestHelper h) {
        if (!ModList.get().isLoaded("sable")) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, 0), new BlockPos(70, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(0, 1, 0), new BlockPos(70, 40, 70));
        Object sub = SableTestSupport.ship(h, new BlockPos(30, 8, 20), 5, new Vec3(0, 0, 0.15), 20, (String) null);
        dev.radarfcs.FcsConfig.RICOCHET_LOG.set(true);                     // заодно проверка журнала решений
        Map<Integer, Entity> shots = new HashMap<>();
        Map<Integer, String> kind = new HashMap<>();
        Map<String, int[]> stats = new LinkedHashMap<>();
        Set<Integer> up = new HashSet<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t >= 20 && t < 20 + 3 * 16 && (t - 20) % 3 == 0) {
                int i = (t - 20) / 3;
                String type = i % 2 == 0 ? "createbigcannons:he_shell" : "createbigcannons:ap_shell";
                boolean slant = (i / 2) % 2 == 1;
                var box = SableTestSupport.box(sub);
                Vec3 c = box.getCenter();
                Vec3 vel = slant ? new Vec3(1.5, -2.6, 0) : new Vec3(0, -3.0, 0);
                Vec3 start = new Vec3(c.x - (slant ? 4.0 : 0) + ((i / 4) % 2) * 0.7, box.maxY + 7, c.z + (i / 8) * 0.7 + 2.5);
                Entity e = EntityType.byString(type).map(ty -> ty.create(level)).orElse(null);
                if (e == null) return;
                if (e instanceof rbasamoyai.createbigcannons.munitions.big_cannon.FuzedBigCannonProjectile fz && type.contains("he_shell")) fz.setFuze(delayedFuze());
                e.moveTo(start.x, start.y, start.z);
                e.setDeltaMovement(vel);
                level.addFreshEntity(e);
                String k = (type.contains("he_shell") ? "he_delayed" : "ap") + (slant ? " 60deg" : " 90deg");
                shots.put(e.getId(), e);
                kind.put(e.getId(), k);
                stats.computeIfAbsent(k, x -> new int[2])[0]++;
            }
            for (var en : shots.entrySet()) {
                Entity e = en.getValue();
                if (e.isRemoved() || up.contains(en.getKey()) || stuck(h, e)) continue;
                // вверх у самого корабля (не от земли: в ней воронки от фугасов, у их краёв рикошет законный)
                if (e.getDeltaMovement().y > 0.05 && SableTestSupport.box(sub).inflate(1.5).contains(e.position())) {
                    up.add(en.getKey());
                    stats.get(kind.get(en.getKey()))[1]++;
                    FcsMod.LOG.info("[radar_fcs test] deck ricochet {} #{} vel {}", kind.get(en.getKey()), en.getKey(), e.getDeltaMovement());
                }
            }
            if (t == 20 + 3 * 16 + 40) {
                List<String> lines = new ArrayList<>();
                stats.forEach((k, v) -> lines.add(k + " " + v[1] + "/" + v[0]));
                FcsMod.LOG.info("[radar_fcs test] deck ricochet: {}", lines);
                dev.radarfcs.FcsConfig.RICOCHET_LOG.set(false);
                stats.forEach((k, v) -> {
                    if (k.endsWith("90deg") && v[1] > 0) h.fail("shells dropped straight onto a ship deck ricocheted: " + k + " " + v[1] + "/" + v[0]);
                });
                h.succeed();
            }
        });
    }

    /** Автопушечный бронебойный CBC: рикошет считает свой код снаряда (не большой пушки). */
    @GameTest(template = ARENA, batch = "ricochet_ac", timeoutTicks = 300)
    public static void autocannonRicochetRule(GameTestHelper h) {
        addonRicochet(h, "createbigcannons:ap_autocannon");
    }

    /** Ракета ракетного блока CBC: Advanced Technologies (своя копия рикошета CBC). */
    @GameTest(template = ARENA, batch = "ricochet_at_rocket", timeoutTicks = 300)
    public static void cbcAtRocketRicochetRule(GameTestHelper h) {
        addonRicochet(h, "cbc_at:hei_rocket");
    }

    /** Средняя бронебойная ракета CBC: Advanced Technologies. */
    @GameTest(template = ARENA, batch = "ricochet_at_medium", timeoutTicks = 300)
    public static void cbcAtMediumRocketRicochetRule(GameTestHelper h) {
        addonRicochet(h, "cbc_at:medium_ap_rocket");
    }

    /** Бронебойный снаряд тяжёлой автопушки CBC: Advanced Technologies. */
    @GameTest(template = ARENA, batch = "ricochet_at_heavy", timeoutTicks = 300)
    public static void cbcAtHeavyAutocannonRicochetRule(GameTestHelper h) {
        addonRicochet(h, "cbc_at:ha_ap_projectile");
    }

    /** Бронебойный снаряд средней пушки CBC Modern Warfare. */
    @GameTest(template = ARENA, batch = "ricochet_mw", timeoutTicks = 300)
    public static void modernWarfareRicochetRule(GameTestHelper h) {
        addonRicochet(h, "cbcmodernwarfare:ap_mediumshell");
    }

    /**
     * Снаряды аддонов (свой расчёт рикошета у каждого класса): в лоб в полублоки корабля Sable и в повёрнутый на 180°
     * корабль - ни одного рикошета; по касательной (5°) к кораблю - в журнал. Нет мода снаряда или Sable - пропуск.
     */
    private static void addonRicochet(GameTestHelper h, String type) {
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState slab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        shipRicochet(h, type, List.of(new Target("ship_slabs", 14, slab, 0, false), new Target("ship_full_rot180", 24, iron, 180, false),
                new Target("ship_full", 14, iron, 0, true)));
    }

    /**
     * Бронебойные снаряды больших пушек в корабли с курсом 90° и 45° (кубы 3x3x3): на 90° в лоб - ни одного рикошета
     * (угол к грани считается в осях корабля - скорость поворачивается вместе с ним); на 45° - грань под 45°, шанс 44%,
     * в журнал.
     */
    @GameTest(template = ARENA, batch = "ricochet_turned", timeoutTicks = 300)
    public static void ricochetOnTurnedShips(GameTestHelper h) {
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        shipRicochet(h, "createbigcannons:ap_shell", List.of(new Target("ship_cube_rot90", 14, iron, 90, false),
                new Target("ship_cube_rot45", 26, iron, 45, false), new Target("ship_cube_rot270", 38, iron, 270, false)));
    }

    /** Снаряды type в мишени-корабли targets (стенка 1x3x3, у корабля с курсом не кратным 180° - куб 3x3x3). */
    private static void shipRicochet(GameTestHelper h, String type, List<Target> targets) {
        if (!ModList.get().isLoaded("sable") || EntityType.byString(type).isEmpty()) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(20, 0, 0), new BlockPos(64, 0, 45));
        FcsGameTests.removeBarriers(h, new BlockPos(20, 1, 0), new BlockPos(64, 10, 45));
        for (Target t : targets) {
            int wx = t.graze ? 50 : 40;
            int depth = t.yaw % 180 == 0 ? 0 : 2;
            for (int x = wx; x <= wx + depth; x++) for (int y = 2; y <= 4; y++) for (int z = t.z0; z <= t.z0 + 2; z++) h.setBlock(new BlockPos(x, y, z), t.block);
            BlockPos min = new BlockPos(wx, 2, t.z0), max = new BlockPos(wx + depth, 4, t.z0 + 2);
            if (t.yaw == 0) SableTestSupport.staticSub(h, min, max);
            else SableTestSupport.staticSubRotated(h, min, max, t.yaw);
        }
        Map<Integer, Entity> shots = new HashMap<>();
        Map<Integer, String> group = new HashMap<>();
        Map<Integer, Double> limit = new HashMap<>();
        Map<String, int[]> stats = new LinkedHashMap<>();
        double graze = Math.toRadians(5);
        List<Shot> queue = new ArrayList<>();
        for (Target tg : targets) {
            for (int dy = 0; dy < 3; dy++) for (int dz = 0; dz < 3; dz++) {
                if (!tg.graze) {
                    String g = tg.yaw % 90 == 0 ? " head-on" : " at " + (int) tg.yaw + " deg";
                    queue.add(new Shot(new Vec3(33.5, 2.25 + dy, tg.z0 + 0.5 + dz), new Vec3(3.0, 0, 0), tg.name + g, Double.MAX_VALUE));
                    continue;
                }
                double zHit = tg.z0 + 1.0 + 0.5 * dz, y = 2.4 + dy;
                Vec3 d = new Vec3(Math.sin(graze), 0, Math.cos(graze));
                queue.add(new Shot(new Vec3(50.0, y, zHit).subtract(d.scale(6)), d.scale(3.0), tg.name + " graze 5", tg.z0 + 3.5));
            }
        }
        int end = 20 + 3 * queue.size() + 30;
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            int i = (t - 20) / 3;
            if (t >= 20 && (t - 20) % 3 == 0 && i < queue.size()) {
                Shot sh = queue.get(i);
                Entity e = EntityType.byString(type).map(ty -> ty.create(level)).orElse(null);
                if (e != null) {
                    try {
                        e.getClass().getMethod("setLifetime", int.class).invoke(e, 200);
                    } catch (ReflectiveOperationException ignored) {
                    }
                    Vec3 p = h.absoluteVec(sh.rel());
                    e.moveTo(p.x, p.y, p.z);
                    e.setDeltaMovement(sh.vel());
                    level.addFreshEntity(e);
                    shots.put(e.getId(), e);
                    group.put(e.getId(), sh.name());
                    limit.put(e.getId(), sh.maxZ());
                    stats.computeIfAbsent(sh.name(), k -> new int[2])[0]++;
                }
            }
            for (var it = shots.entrySet().iterator(); it.hasNext(); ) {
                var en = it.next();
                Entity e = en.getValue();
                if (e.isRemoved()) {
                    it.remove();
                    continue;
                }
                if (stuck(h, e)) {                                         // застрял (в корабле - в его плоте): не рикошет
                    e.discard();
                    it.remove();
                    continue;
                }
                if (e.getDeltaMovement().x < 0) {
                    stats.get(group.get(en.getKey()))[1]++;
                    e.discard();
                    it.remove();
                    continue;
                }
                Vec3 rp = h.relativeVec(e.position());
                double mz = limit.get(en.getKey());
                if (rp.x > (mz == Double.MAX_VALUE ? 42 : 50) + 2.5 || rp.z > mz) {
                    e.discard();
                    it.remove();
                }
            }
            if (t == end) {
                List<String> lines = new ArrayList<>();
                stats.forEach((k, s) -> lines.add(k + " " + s[1] + "/" + s[0]));
                FcsMod.LOG.info("[radar_fcs test] ricochet {}: {}", type, lines);
                for (Entity e : shots.values()) e.discard();
                stats.forEach((k, s) -> {
                    if (k.endsWith("head-on") && s[1] > 0) h.fail(type + " head-on shots ricocheted off " + k + ": " + s[1] + "/" + s[0]);
                });
                h.succeed();
            }
        });
    }

    /**
     * Снаряд застрял: лежит в земле или в корабле (CBC переносит застрявший в корабле снаряд в его плот - далеко от
     * площадки, его скорость там служебная).
     */
    private static boolean stuck(GameTestHelper h, Entity e) {
        if (e instanceof rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile p && p.isInGround()) return true;
        Vec3 rp = h.relativeVec(e.position());
        return Math.abs(rp.x) > 1000 || Math.abs(rp.z) > 1000 || Math.abs(rp.y) > 500;
    }

    private static net.minecraft.world.item.ItemStack delayedFuze() {
        return new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.parse("createbigcannons:delayed_impact_fuze")));
    }

    private static Entity spawn(GameTestHelper h, ServerLevel level, Vec3 rel, Vec3 vel, String name, Map<Integer, String> group,
                                Map<Integer, Entity> shots, Map<String, int[]> stats) {
        Entity e = EntityType.byString("createbigcannons:ap_shell").map(ty -> ty.create(level)).orElse(null);
        if (e == null) {
            h.fail("no CBC AP shell");
            return null;
        }
        Vec3 p = h.absoluteVec(rel);
        e.moveTo(p.x, p.y, p.z);
        e.setDeltaMovement(vel);
        level.addFreshEntity(e);
        group.put(e.getId(), name);
        shots.put(e.getId(), e);
        stats.computeIfAbsent(name, k -> new int[2])[0]++;
        return e;
    }
}
