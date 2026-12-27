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
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Удар снарядов CBC о блоки: поверхность ({@link Ricochet#surface}) - ступенька как треугольный склон со стороны скоса,
 * полублок как полублок, корабль Sable с его поворотом, прочие - грань клетки; рикошет - по правилам CBC (шанс,
 * предельный угол, твёрдость блока).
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
    @AfterBatch(batch = "ricochet_surfaces") public static void a9(ServerLevel l) { FcsGameTests.cleanup(l); }

    /**
     * Как стреляют по мишени: в лоб (+x в стенку на x 40), по касательной 5° (вдоль +z к стенке на x 50), сверху на
     * палубу из полублоков (+x, снижение ~6°), отвесно на склон ступенек.
     */
    private enum Kind { HEAD_ON, GRAZE, SLAB_DECK, SLOPE }

    /** Мишень: вид стрельбы, z0, блок, курс корабля (NaN - блоки на земле, не корабль). */
    private record Target(String name, Kind kind, int z0, BlockState block, double yaw) {
        boolean ship() {
            return !Double.isNaN(yaw);
        }

        String group() {
            return name + switch (kind) {
                case HEAD_ON -> yaw % 90 == 0 || !ship() ? " head-on" : " at " + (int) yaw + " deg";
                case GRAZE -> " graze 5";
                case SLAB_DECK -> " slab deck";
                case SLOPE -> " slope";
            };
        }
    }

    /** Выстрел: точка луча (относительно площадки), скорость, группа, мишень. */
    private record Shot(Vec3 ray, Vec3 vel, String group, Target target) {}

    /** Поверхности без снарядов: нормаль {@link Ricochet#surface} для лучей с разных сторон (оси блока). */
    @GameTest(template = ARENA, batch = "ricochet_geo")
    public static void impactSurfaces(GameTestHelper h) {
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState stairs = Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        BlockState stairsTop = stairs.setValue(StairBlock.HALF, Half.TOP);
        BlockState slab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState slabTop = slab.setValue(SlabBlock.TYPE, SlabType.TOP);
        double r = Math.sqrt(0.5);
        surface(h, "full block from the west", stone, new Vec3(0, .5, .5), new Vec3(1, 0, 0), new Vec3(-1, 0, 0));
        surface(h, "full block from above at a shallow angle", stone, new Vec3(.3, 1, .5), new Vec3(1, -0.05, 0), new Vec3(0, 1, 0));
        // ступенька лицом на восток: высокая часть - восток, склон смотрит на запад и вверх
        surface(h, "stairs: slope side, horizontal", stairs, new Vec3(0, .25, .5), new Vec3(1, 0, 0), new Vec3(-r, r, 0));
        surface(h, "stairs: slope side, from above", stairs, new Vec3(.25, .5, .5), new Vec3(0, -1, 0), new Vec3(-r, r, 0));
        surface(h, "stairs: back", stairs, new Vec3(1, .75, .5), new Vec3(-1, 0, 0), new Vec3(1, 0, 0));
        surface(h, "stairs: from below", stairs, new Vec3(.5, 0, .5), new Vec3(0, 1, 0), new Vec3(0, -1, 0));
        surface(h, "stairs: side", stairs, new Vec3(.75, .25, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1));
        surface(h, "upside-down stairs: slope side", stairsTop, new Vec3(0, .75, .5), new Vec3(1, 0, 0), new Vec3(-r, -r, 0));
        surface(h, "upside-down stairs: from above", stairsTop, new Vec3(.5, 1, .5), new Vec3(0, -1, 0), new Vec3(0, 1, 0));
        surface(h, "slab: side", slab, new Vec3(0, .25, .5), new Vec3(1, 0, 0), new Vec3(-1, 0, 0));
        surface(h, "slab: top from above", slab, new Vec3(.5, .5, .5), new Vec3(0, -1, 0), new Vec3(0, 1, 0));
        surface(h, "slab: top at a shallow angle", slab, new Vec3(.3, .5, .5), new Vec3(1, -0.05, 0), new Vec3(0, 1, 0));
        surface(h, "top slab: from below", slabTop, new Vec3(.5, .5, .5), new Vec3(0, 1, 0), new Vec3(0, -1, 0));
        h.succeed();
    }

    private static void surface(GameTestHelper h, String what, BlockState state, Vec3 loc, Vec3 v, Vec3 expected) {
        Ricochet.Surface s = Ricochet.surface(state, BlockPos.ZERO, loc, v);
        if (s == null || s.normal().distanceTo(expected) > 1e-6) {
            h.fail(what + ": surface " + (s == null ? "none" : s.kind() + " " + s.normal()) + ", expected normal " + expected);
        }
    }

    /**
     * Бронебойные снаряды больших пушек: в лоб в корабли Sable из полных блоков, полублоков (в бок), ступенек (в
     * заднюю стенку), в повёрнутый на 180° корабль и в полублоки и ступеньки на земле - ни одного рикошета (до правки
     * повёрнутый корабль - 2-3 из 9); по касательной 5° к кораблям - почти все (по правилам CBC у железа шанс 100%).
     */
    @GameTest(template = ARENA, batch = "ricochet", timeoutTicks = 500)
    public static void ricochetFollowsCbcOnTrueSurfaces(GameTestHelper h) {
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState slab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState back = Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
        shoot(h, "createbigcannons:ap_shell", List.of(
                new Target("ship_full", Kind.HEAD_ON, 14, iron, 0), new Target("ship_slabs", Kind.HEAD_ON, 24, slab, 0),
                new Target("ship_stairs_back", Kind.HEAD_ON, 34, back, 0), new Target("ship_full_rot180", Kind.HEAD_ON, 44, iron, 180),
                new Target("ground_slabs", Kind.HEAD_ON, 54, slab, Double.NaN), new Target("ground_stairs_back", Kind.HEAD_ON, 64, back, Double.NaN),
                new Target("ship_full", Kind.GRAZE, 14, iron, 0), new Target("ship_full_rot180", Kind.GRAZE, 32, iron, 180),
                new Target("ground_slabs", Kind.GRAZE, 50, slab, Double.NaN)));
    }

    /**
     * Полублок - полублок, ступенька - склон. Бронебойные сверху на палубу из полублоков (снижение ~6°, луч над их
     * верхом): бьются о верх полублока по касательной и рикошетят (раньше грань клетки - удар в лоб, без рикошета).
     * Бронебойные почти отвесно на склон ступенек: отскочившие уходят вбок по склону, а не вверх, как от плоского верха.
     * Корабль Sable и земля.
     */
    @GameTest(template = ARENA, batch = "ricochet_surfaces", timeoutTicks = 400)
    public static void slabDeckAndStairSlope(GameTestHelper h) {
        BlockState slab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState stairs = Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        dev.radarfcs.FcsConfig.RICOCHET_LOG.set(true);                     // каждый удар - в журнал (снимается в конце)
        shoot(h, "createbigcannons:ap_shell", List.of(
                new Target("ship", Kind.SLAB_DECK, 14, slab, 0), new Target("ground", Kind.SLAB_DECK, 24, slab, Double.NaN),
                new Target("ship", Kind.SLOPE, 34, stairs, 0), new Target("ground", Kind.SLOPE, 44, stairs, Double.NaN)));
    }

    /**
     * Снаряды сверху на палубу летящего корабля Sable (как ракета, пикирующая на корабль): фугасные с замедленным
     * взрывателем и бронебойные - отвесно (90°) и под 60° к палубе ни один не отскакивает вверх (у CBC бронебойный
     * рикошетит только под углом примерно до 44°); 60° - в журнал.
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
        Set<Integer> up = new HashSet<>(), stopped = new HashSet<>();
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
                if (e.isRemoved() || up.contains(en.getKey()) || stopped.contains(en.getKey())) continue;
                if (stuck(h, e)) {                                        // остановился в палубе - не рикошет; потом его
                    stopped.add(en.getKey());                             // может подбросить взрыв соседнего фугасного
                    continue;
                }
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
     * Снаряды аддонов (свой расчёт рикошета у каждого класса, поверхность - общая): в лоб в полублоки корабля Sable и в
     * повёрнутый на 180° корабль - ни одного рикошета; по касательной (5°) к кораблю - в журнал. Нет мода снаряда или
     * Sable - пропуск.
     */
    private static void addonRicochet(GameTestHelper h, String type) {
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState slab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        shoot(h, type, List.of(new Target("ship_slabs", Kind.HEAD_ON, 14, slab, 0), new Target("ship_full_rot180", Kind.HEAD_ON, 24, iron, 180),
                new Target("addon_ship_full", Kind.GRAZE, 14, iron, 0)));
    }

    /**
     * Бронебойные снаряды больших пушек в корабли с курсом 90°, 270° и 45° (кубы 3x3x3): 90° и 270° в лоб - ни одного
     * рикошета (поверхность в осях корабля - скорость поворачивается вместе с ним); 45° - грань под 45°, в журнал.
     */
    @GameTest(template = ARENA, batch = "ricochet_turned", timeoutTicks = 300)
    public static void ricochetOnTurnedShips(GameTestHelper h) {
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        shoot(h, "createbigcannons:ap_shell", List.of(new Target("ship_cube_rot90", Kind.HEAD_ON, 14, iron, 90),
                new Target("ship_cube_rot45", Kind.HEAD_ON, 26, iron, 45), new Target("ship_cube_rot270", Kind.HEAD_ON, 38, iron, 270)));
    }

    /**
     * Снаряды type в мишени targets, по 9 на мишень, по одному раз в 3 тика (с CBC Interception снаряды CBC сталкиваются
     * друг с другом). Мишени: в лоб - стенка 1x3x3 на x 40 (у корабля с курсом не кратным 180° - куб 3x3x3), по
     * касательной - стенка на x 50, палуба - полублоки 8x1x3 на x 40..47, склон - ступеньки 3x1x3 на x 40..42 (y 2).
     * Проверки по группам: в лоб - 0 рикошетов; по касательной к кораблю - не меньше 6 из 9 (кроме аддонов - в журнал);
     * палуба - не меньше 5 из 9; склон - ни одного отскока вверх (плоский верх), отскоки вбок по склону - в журнал.
     */
    private static void shoot(GameTestHelper h, String type, List<Target> targets) {
        if (!ModList.get().isLoaded("sable") || EntityType.byString(type).isEmpty()) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        int maxZ = 0;
        for (Target t : targets) maxZ = Math.max(maxZ, t.z0 + 4);
        FcsGameTests.forceArea(h, new BlockPos(20, 0, 0), new BlockPos(64, 0, maxZ + 2));
        FcsGameTests.removeBarriers(h, new BlockPos(20, 1, 0), new BlockPos(64, 12, maxZ + 2));
        for (Target t : targets) {
            BlockPos min, max;
            switch (t.kind) {
                case SLAB_DECK -> {
                    min = new BlockPos(40, 2, t.z0);
                    max = new BlockPos(47, 2, t.z0 + 2);
                }
                case SLOPE -> {
                    min = new BlockPos(40, 2, t.z0);
                    max = new BlockPos(42, 2, t.z0 + 2);
                }
                default -> {
                    int wx = t.kind == Kind.GRAZE ? 50 : 40;
                    int depth = t.ship() && t.yaw % 180 != 0 ? 2 : 0;
                    min = new BlockPos(wx, 2, t.z0);
                    max = new BlockPos(wx + depth, 4, t.z0 + 2);
                }
            }
            for (BlockPos p : BlockPos.betweenClosed(min, max)) h.setBlock(p.immutable(), t.block);
            if (!t.ship()) continue;
            if (t.yaw == 0) SableTestSupport.staticSub(h, min, max);
            else SableTestSupport.staticSubRotated(h, min, max, t.yaw);
        }
        double graze = Math.toRadians(5);
        List<Shot> queue = new ArrayList<>();
        for (Target tg : targets) {
            for (int a = 0; a < 3; a++) for (int b = 0; b < 3; b++) {
                switch (tg.kind) {
                    case HEAD_ON -> queue.add(new Shot(new Vec3(33.5, 2.25 + a, tg.z0 + 0.5 + b), new Vec3(3.0, 0, 0), tg.group(), tg));
                    case GRAZE -> {
                        // 5° к грани x=50, встреча - z0 + 1..2, подлёт 6 блоков (2 тика)
                        Vec3 d = new Vec3(Math.sin(graze), 0, Math.cos(graze));
                        queue.add(new Shot(new Vec3(50.0, 2.4 + a, tg.z0 + 1.0 + 0.5 * b).subtract(d.scale(6)), d.scale(3.0), tg.group(), tg));
                    }
                    // луч над верхом полублоков (2.5) на всём подлёте к палубе, касается его на x 41..45
                    case SLAB_DECK -> queue.add(new Shot(new Vec3(33.5 - a, 3.3, tg.z0 + 0.5 + b), new Vec3(3.0, -0.15, 0), tg.group(), tg));
                    // почти отвесно (5.7° к западу) на склон: встреча на x 40.5..42
                    case SLOPE -> queue.add(new Shot(new Vec3(41.2 + 0.8 * a, 9.0, tg.z0 + 0.5 + b), new Vec3(-0.3, -3.0, 0), tg.group(), tg));
                }
            }
        }
        Map<Integer, Entity> shots = new HashMap<>();
        Map<Integer, Shot> shotOf = new HashMap<>();
        Map<String, int[]> stats = new LinkedHashMap<>();                   // группа -> [выпущено, рикошет, вверх]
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
                    Vec3 p = h.absoluteVec(sh.ray());                       // луч CBC - от позиции снаряда
                    e.moveTo(p.x, p.y, p.z);
                    e.setDeltaMovement(sh.vel());
                    level.addFreshEntity(e);
                    shots.put(e.getId(), e);
                    shotOf.put(e.getId(), sh);
                    stats.computeIfAbsent(sh.group(), k -> new int[3])[0]++;
                }
            }
            for (var it = shots.entrySet().iterator(); it.hasNext(); ) {
                var en = it.next();
                Entity e = en.getValue();
                Shot sh = shotOf.get(en.getKey());
                if (e.isRemoved() || stuck(h, e)) {                       // застрял (в корабле - в его плоте): не рикошет
                    if (!e.isRemoved()) e.discard();
                    it.remove();
                    continue;
                }
                Vec3 v = e.getDeltaMovement();
                Vec3 rp = h.relativeVec(e.position());
                int[] st = stats.get(sh.group());
                boolean done;
                switch (sh.target().kind) {
                    case SLAB_DECK -> {
                        done = v.y > 0.05 && rp.y > 2.0;                    // вверх над палубой (не от пола под ней)
                        if (done) st[1]++;
                        done |= rp.x > 49;
                    }
                    case SLOPE -> {
                        boolean side = v.x < -1.0, up = v.y > 0.5 && Math.abs(v.x) < 0.6;
                        if (side) st[1]++;
                        if (up) st[2]++;
                        if (side || up) FcsMod.LOG.info("[radar_fcs test] slope ricochet {} vel {}", sh.group(), v);
                        done = side || up || rp.y < 1.5;
                    }
                    default -> {
                        done = v.x < 0;                                     // отскочил от грани (x 40 или 50) обратно
                        if (done) st[1]++;
                        double wallX = sh.target().kind == Kind.GRAZE ? 50 : 42;
                        done |= rp.x > wallX + 2.5 || (sh.target().kind == Kind.GRAZE && rp.z > sh.target().z0 + 3.5);
                    }
                }
                if (done) {
                    e.discard();                                            // дальше не летит: сбил бы снаряды соседних мишеней
                    it.remove();
                }
            }
            if (t == end) {
                List<String> lines = new ArrayList<>();
                stats.forEach((k, st) -> lines.add(k + " " + st[1] + "/" + st[0] + (k.endsWith("slope") ? " (up " + st[2] + ")" : "")));
                FcsMod.LOG.info("[radar_fcs test] ricochet {}: {}", type, lines);
                dev.radarfcs.FcsConfig.RICOCHET_LOG.set(false);
                for (Entity e : shots.values()) e.discard();
                int slope = 0, slopeShots = 0;
                for (var en : stats.entrySet()) if (en.getKey().endsWith("slope")) {
                    slope += en.getValue()[1];
                    slopeShots += en.getValue()[0];
                }
                if (slopeShots > 0 && slope == 0) h.fail("no shot ricocheted sideways off the stairs slope (" + slopeShots + " shots)");
                stats.forEach((k, st) -> {
                    if (k.endsWith("head-on") && st[1] > 0) h.fail(type + " head-on shots ricocheted off " + k + ": " + st[1] + "/" + st[0]);
                    if (k.startsWith("ship") && k.endsWith("graze 5") && st[1] < 6) h.fail("shots at 5 deg rarely ricochet off " + k + ": " + st[1] + "/" + st[0]);
                    if (k.endsWith("slab deck") && st[1] < 5) h.fail("shots grazing the top of slabs rarely ricochet (" + k + "): " + st[1] + "/" + st[0]);
                    if (k.endsWith("slope") && st[2] > 0) h.fail("shots bounced straight up off stairs, as off a flat top (" + k + "): " + st[2] + "/" + st[0]);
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
}
