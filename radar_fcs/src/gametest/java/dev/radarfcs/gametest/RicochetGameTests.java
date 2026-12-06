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
 * растёт к касательному). Бронебойные снаряды в стенки 1x3x3 (x=40): корабль Sable из полных блоков, из полублоков,
 * из ступенек, корабль из полных блоков, повёрнутый на 180° (его оси - обратные мировым), полублоки и ступеньки на
 * земле. В лоб (90°) - ни одного рикошета (было: полублоки и ступеньки - почти все, повёрнутый корабль - часть); по
 * касательной (5°) - почти все рикошетят (шанс 94%).
 */
@GameTestHolder(FcsMod.MODID)
@PrefixGameTestTemplate(false)
public class RicochetGameTests {
    private static final String ARENA = "arena";

    @AfterBatch(batch = "ricochet") public static void a1(ServerLevel l) { FcsGameTests.cleanup(l); }

    /**
     * Мишень: стенка x 40, y 2..4, z от z0 (1x3x3); yaw - поворот корабля, NaN - блоки на земле (не корабль); graze -
     * стенка для выстрелов по касательной (свои стенки: лобовые снаряды пробивают стенку раньше).
     */
    private record Target(String name, int z0, BlockState block, double yaw, boolean graze) {
        boolean ship() {
            return !Double.isNaN(yaw);
        }
    }

    /** Выстрел: точка (относительно площадки), скорость, группа. */
    private record Shot(Vec3 rel, Vec3 vel, String name) {}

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
        FcsGameTests.removeBarriers(h, new BlockPos(20, 1, 0), new BlockPos(60, 10, 70));
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState slab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState stairs = Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        List<Target> targets = List.of(new Target("ship_full", 14, iron, 0, false), new Target("ship_slabs", 24, slab, 0, false),
                new Target("ship_stairs", 34, stairs, 0, false), new Target("ship_full_rot180", 44, iron, 180, false),
                new Target("ground_slabs", 54, slab, Double.NaN, false), new Target("ground_stairs", 64, stairs, Double.NaN, false),
                new Target("ship_full", 19, iron, 0, true), new Target("ship_full_rot180", 49, iron, 180, true),
                new Target("ground_slabs", 59, slab, Double.NaN, true));
        for (Target t : targets) {
            for (int y = 2; y <= 4; y++) for (int z = t.z0; z <= t.z0 + 2; z++) h.setBlock(new BlockPos(40, y, z), t.block);
            if (!t.ship()) continue;
            BlockPos min = new BlockPos(40, 2, t.z0), max = new BlockPos(40, 4, t.z0 + 2);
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
                    queue.add(new Shot(new Vec3(33.5, 2.25 + dy, tg.z0 + 0.5 + dz), new Vec3(3.0, 0, 0), tg.name + " head-on"));
                    continue;
                }
                // по касательной: 5° к грани x=40, точка встречи - z0 + 1..2, вдоль +z; подлёт 6 блоков (2 тика) -
                // снаряд опускается на ~0.1 и приходит на ~0.3 высоты клетки (в боковую грань и полублока)
                double zHit = tg.z0 + 1.0 + 0.5 * dz, y = 2.4 + dy;
                Vec3 d = new Vec3(Math.sin(graze), 0, Math.cos(graze));
                queue.add(new Shot(new Vec3(40.0, y, zHit).subtract(d.scale(6)), d.scale(3.0), tg.name + " graze 5"));
            }
        }
        int end = 20 + 3 * queue.size() + 30;
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            int i = (t - 20) / 3;
            if (t >= 20 && (t - 20) % 3 == 0 && i < queue.size()) {
                Shot sh = queue.get(i);
                spawn(h, level, sh.rel(), sh.vel(), sh.name(), group, shots, stats);
            }
            for (var it = shots.entrySet().iterator(); it.hasNext(); ) {
                var en = it.next();
                Entity e = en.getValue();
                if (e.isRemoved() || bounced.contains(en.getKey())) continue;
                double rx = h.relativeVec(e.position()).x;
                if (rx > 42.5) {                                            // прошёл стенку - дальше не следим (пол, барьеры)
                    e.discard();
                    it.remove();
                    continue;
                }
                if (e.getDeltaMovement().x < 0) {                          // отскочил от грани x=40 обратно - рикошет
                    bounced.add(en.getKey());
                    stats.get(group.get(en.getKey()))[1]++;
                    e.discard();                                            // дальше не летит: сбил бы снаряды соседних мишеней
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
                    if (k.endsWith("graze 5") && s[1] < 6) h.fail("shots at 5 deg rarely ricochet off " + k + ": " + s[1] + "/" + s[0]);
                });
                h.succeed();
            }
        });
    }

    private static void spawn(GameTestHelper h, ServerLevel level, Vec3 rel, Vec3 vel, String name, Map<Integer, String> group,
                              Map<Integer, Entity> shots, Map<String, int[]> stats) {
        Entity e = EntityType.byString("createbigcannons:ap_shell").map(ty -> ty.create(level)).orElse(null);
        if (e == null) {
            h.fail("no CBC AP shell");
            return;
        }
        Vec3 p = h.absoluteVec(rel);
        e.moveTo(p.x, p.y, p.z);
        e.setDeltaMovement(vel);
        level.addFreshEntity(e);
        group.put(e.getId(), name);
        shots.put(e.getId(), e);
        stats.computeIfAbsent(name, k -> new int[2])[0]++;
    }
}
