package dev.radarfcs.gametest;

import dev.radarfcs.FcsMod;
import dev.radarfcs.block.FireControlBlockEntity;
import dev.radarfcs.compat.Mods;
import dev.radarfcs.compat.rocket.HeatNoseBlockEntity;
import dev.radarfcs.compat.rocket.NetNoseBlockEntity;
import dev.radarfcs.compat.rocket.RocketGuidance;
import dev.radarfcs.compat.rocket.RocketNoses;
import dev.radarfcs.core.EngageSettings.Category;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Носы ракет CBC Enchanced Shells: настоящая стартовая площадка (площадка, 2 заряда, ядро, нос) смотрит на восток, цель
 * - моб в стороне от оси пуска (без наведения ракета прошла бы мимо на ~10 блоков). Тепловая головка сама захватывает
 * моба; программируемый нос - цель сети вычислителя (автопуск и пуск по редстоуну), и цель не меняется, даже когда
 * вычислитель её больше не ведёт. Каждый тест - в своём пакете: ракеты летят далеко за площадку.
 */
@GameTestHolder(FcsMod.MODID)
@PrefixGameTestTemplate(false)
public class RocketGameTests {
    private static final String ARENA = "arena";
    /** Промах «попадания»: ближе этого к центру моба ракета прошла - попала (ядро бьёт по габариту моба). */
    private static final double HIT = 2.5;

    @BeforeBatch(batch = "rocket_heat") public static void b1(ServerLevel l) { FcsGameTests.direct(l); clearRockets(l); }
    @AfterBatch(batch = "rocket_heat") public static void a1(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_heat_ship") public static void b4(ServerLevel l) { FcsGameTests.direct(l); clearRockets(l); }
    @AfterBatch(batch = "rocket_heat_ship") public static void a4(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_heat_core") public static void b17(ServerLevel l) { FcsGameTests.direct(l); clearRockets(l); }
    @AfterBatch(batch = "rocket_heat_core") public static void a17(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_net") public static void b2(ServerLevel l) { FcsGameTests.direct(l, 200); clearRockets(l); }
    @AfterBatch(batch = "rocket_net") public static void a2(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_net_rs") public static void b3(ServerLevel l) { FcsGameTests.direct(l, 200); clearRockets(l); }
    @AfterBatch(batch = "rocket_net_rs") public static void a3(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_salvo_single") public static void b6(ServerLevel l) { FcsGameTests.direct(l, 200); clearRockets(l); }
    @AfterBatch(batch = "rocket_salvo_single") public static void a6(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_salvo_queue") public static void b7(ServerLevel l) { FcsGameTests.direct(l, 200); clearRockets(l); }
    @AfterBatch(batch = "rocket_salvo_queue") public static void a7(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_net_des") public static void b5(ServerLevel l) { FcsGameTests.direct(l, 200); clearRockets(l); }
    @AfterBatch(batch = "rocket_net_des") public static void a5(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_heat_fov") public static void b10(ServerLevel l) { FcsGameTests.direct(l); clearRockets(l); }
    @AfterBatch(batch = "rocket_heat_fov") public static void a10(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_heat_delay") public static void b11(ServerLevel l) { FcsGameTests.direct(l); clearRockets(l); }
    @AfterBatch(batch = "rocket_heat_delay") public static void a11(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_targets") public static void b12(ServerLevel l) { FcsGameTests.direct(l, 200); clearRockets(l); }
    @AfterBatch(batch = "rocket_targets") public static void a12(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_no_projectiles") public static void b13(ServerLevel l) { FcsGameTests.direct(l); clearRockets(l); }
    @AfterBatch(batch = "rocket_no_projectiles") public static void a13(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_burnout") public static void b8(ServerLevel l) { FcsGameTests.direct(l); clearRockets(l); }
    @AfterBatch(batch = "rocket_burnout") public static void a8(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_straight") public static void b14(ServerLevel l) { FcsGameTests.direct(l); clearRockets(l); }
    @AfterBatch(batch = "rocket_straight") public static void a14(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_warhead") public static void b15(ServerLevel l) { FcsGameTests.direct(l); clearRockets(l); }
    @AfterBatch(batch = "rocket_warhead") public static void a15(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_salvo_reset") public static void b9(ServerLevel l) { FcsGameTests.direct(l, 200); clearRockets(l); }
    @AfterBatch(batch = "rocket_salvo_reset") public static void a9(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "rocket_silo") public static void b16(ServerLevel l) { FcsGameTests.direct(l, 200); clearRockets(l); }
    @AfterBatch(batch = "rocket_silo") public static void a16(ServerLevel l) { FcsGameTests.cleanup(l); }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    /**
     * Убрать ракеты CBC Enchanced Shells прошлых пакетов: под тягой ракеты с нашими носами летят прямо и далеко, и
     * недолетевшая ракета прошлого теста иначе попадает в соседний (тест берёт её за свою, головка - чужого моба).
     * Ракета, улетевшая в незагруженные чанки, «спрятана»: её нет в getAllEntities и общей чистке пакета, но объект жив
     * и снова полетит, когда следующий тест загрузит эти чанки, - такие берутся из списка наведения.
     */
    static void clearRockets(ServerLevel l) {
        if (!Mods.ENHANCED_SHELLS) return;
        java.util.Set<net.minecraft.world.entity.Entity> doomed = new java.util.LinkedHashSet<>();
        for (var e : l.getAllEntities()) if (Es.isRocket(e)) doomed.add(e);
        for (RocketGuidance.Guided g : RocketGuidance.guided(l)) if (!g.rocket().isRemoved()) doomed.add(g.rocket());
        doomed.forEach(net.minecraft.world.entity.Entity::discard);
        if (!doomed.isEmpty()) FcsMod.LOG.info("[radar_fcs test] cleared {} leftover rocket(s) before the batch", doomed.size());
    }

    /** Ракета на стартовой площадке: площадка в base, 2 заряда, ядро, нос - вдоль dir. Возвращает позицию носа. */
    static BlockPos rocket(GameTestHelper h, BlockPos base, Direction dir, Block nose) {
        return rocket(h, base, dir, nose, 2);
    }

    /** То же с charges зарядами (заряд - 30 тиков тяги). */
    static BlockPos rocket(GameTestHelper h, BlockPos base, Direction dir, Block nose, int charges) {
        for (int y = 1; y < base.getY(); y++) h.setBlock(new BlockPos(base.getX(), y, base.getZ()), Blocks.STONE.defaultBlockState());
        h.setBlock(base, block("cbc_enhanced_shells:rocket_base").defaultBlockState().setValue(BlockStateProperties.FACING, dir));
        BlockPos p = base;
        for (int i = 0; i < charges; i++) {
            p = p.relative(dir);
            h.setBlock(p, block("createbigcannons:powder_charge").defaultBlockState().trySetValue(BlockStateProperties.AXIS, dir.getAxis()));
        }
        p = p.relative(dir);
        h.setBlock(p, block("createbigcannons:solid_shot").defaultBlockState().setValue(BlockStateProperties.FACING, dir));
        p = p.relative(dir);
        h.setBlock(p, nose.defaultBlockState().setValue(BlockStateProperties.FACING, dir));
        FcsGameTests.CREATED.add(h.absolutePos(p));
        return p;
    }

    /** Доступ к ракете ES - отдельным классом: грузится только с установленным модом. */
    private static final class Es {
        static int thrust(net.minecraft.world.entity.Entity rocket) {
            return ((com.example.cbcenhancedshells.rocket.RocketEntity) rocket).getThrustRemaining();
        }

        static boolean isRocket(net.minecraft.world.entity.Entity e) {
            return e instanceof com.example.cbcenhancedshells.rocket.RocketEntity;
        }
    }

    /**
     * Под тягой ракеты с нашими носами летят прямо: тепловая головка (целей нет), программируемый нос (без сети) -
     * высота и курс не меняются, пока есть топливо, после выгорания ракета падает. Ракеты с носами самого
     * CBC Enchanced Shells - управляемым (без цели) и обычным - под тягой проседают по баллистике, как в моде.
     */
    @GameTest(template = ARENA, batch = "rocket_straight", timeoutTicks = 240)
    public static void nosedRocketsFlyStraightUnderThrust(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 70, 70));
        String[] names = {"heat seeker", "programmable", "guided (ES)", "plain (ES)"};
        Block[] noses = {RocketNoses.HEAT.get(), RocketNoses.NET.get(), block("cbc_enhanced_shells:guided_nose_cone"),
                block("cbc_enhanced_shells:nose_cone_steel")};
        int ours = 2;                                                               // первые - наши носы
        int n = noses.length;
        int[] zs = new int[n];
        for (int i = 0; i < n; i++) {
            zs[i] = 14 + 8 * i;
            BlockPos nose = rocket(h, new BlockPos(6, 50, zs[i]), Direction.EAST, noses[i], 1);
            if (i == 0) quick(h, nose);
        }
        net.minecraft.world.entity.Entity[] rockets = new net.minecraft.world.entity.Entity[n];
        Vec3[] start = new Vec3[n];
        double[] drift = new double[n];
        int[] burnAt = new int[n];
        java.util.Arrays.fill(burnAt, -1);
        boolean[] fell = new boolean[n];
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t == 10) for (int z : zs) h.setBlock(new BlockPos(6, 50, z - 1), Blocks.REDSTONE_BLOCK.defaultBlockState());
            if (t < 11) return;
            for (int i = 0; i < n; i++) {
                if (rockets[i] == null) {
                    Vec3 c = h.absoluteVec(new Vec3(8, 50.5, zs[i] + 0.5));
                    for (var e : level.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(c, c).inflate(4), Es::isRocket)) {
                        rockets[i] = e;
                        start[i] = e.position();
                    }
                    if (rockets[i] == null) {
                        if (t > 16) h.fail(names[i] + " rocket did not launch");
                        continue;
                    }
                }
                var e = rockets[i];
                if (burnAt[i] < 0) {
                    if (e.isRemoved()) h.fail(names[i] + " rocket ended under thrust");
                    Vec3 d = e.position().subtract(start[i]);
                    drift[i] = Math.max(drift[i], Math.max(Math.abs(d.y), Math.abs(d.z)));
                    if (Es.thrust(e) <= 0) {
                        burnAt[i] = t;
                        FcsMod.LOG.info("[radar_fcs test] rocket_straight {}: burned out after {} blocks, drift {} (nograv {})",
                                names[i], f(d.x), f(drift[i]), e.isNoGravity());
                        boolean steered = i < ours;
                        if (steered && drift[i] > 0.3) h.fail(names[i] + " rocket did not fly straight under thrust: drift " + f(drift[i]));
                        if (!steered && drift[i] < 3) h.fail(names[i] + " rocket flew straight too (drift " + f(drift[i]) + "): its nose must keep the mod's own flight");
                        if (d.x < 20) h.fail(names[i] + " rocket flew only " + f(d.x) + " blocks under thrust");
                    }
                    continue;
                }
                if (t - burnAt[i] >= 2 && e.isNoGravity()) h.fail(names[i] + " burned-out rocket has no gravity");
                if (e.getDeltaMovement().y < -0.1) fell[i] = true;
            }
            boolean done = true;
            for (int i = 0; i < n; i++) if (burnAt[i] < 0 || t - burnAt[i] < 15) done = false;
            if (!done) return;
            for (int i = 0; i < n; i++) if (!fell[i]) h.fail(names[i] + " rocket did not fall after burnout");
            for (var e : rockets) e.discard();
            h.succeed();
        });
    }

    /**
     * Боевая часть ракеты, попавшей в корабль Sable, летит дальше по направлению ракеты при любом курсе корабля. ES 1.2.x
     * ставил её в точку удара в координатах корабля, Sable выталкивал её в мир и поворачивал скорость на курс корабля:
     * у корабля, развёрнутого на 180°, боевая часть летела назад к пусковой («рикошет при ударе в лоб»), на 90° - вбок;
     * в ES 1.5 это исправлено (мод требует ES 1.5.1+) - проверка, что так и есть.
     * Ракеты с программируемым носом (без сети - прямо) в лоб в стенки кораблей с курсом 0°, 90°, 180°, 45°; ядро ракеты
     * (бронебойное) - боевая часть: её скорость - вдоль полёта ракеты, при ударе в лоб (0°, 90°, 180°) назад не летит.
     */
    @GameTest(template = ARENA, batch = "rocket_warhead", timeoutTicks = 200)
    public static void rocketWarheadKeepsDirectionOnRotatedShips(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS || !Mods.SABLE) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, 0), new BlockPos(70, 0, 75));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, 0), new BlockPos(70, 70, 75));
        int[] rows = {14, 24, 34, 44};
        double[] yaw = {0, 90, 180, 45};
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        for (int i = 0; i < rows.length; i++) {
            int z = rows[i];
            rocket(h, new BlockPos(6, 50, z), Direction.EAST, RocketNoses.NET.get(), 2);
            for (int x = 36; x <= 38; x++) for (int y = 48; y <= 52; y++) for (int dz = -2; dz <= 2; dz++) h.setBlock(new BlockPos(x, y, z + dz), iron);
            SableTestSupport.staticSubRotated(h, new BlockPos(36, 48, z - 2), new BlockPos(38, 52, z + 2), yaw[i], 0);
        }
        net.minecraft.world.entity.Entity[] warhead = new net.minecraft.world.entity.Entity[rows.length];
        boolean[] back = new boolean[rows.length];
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t == 10) for (int z : rows) h.setBlock(new BlockPos(6, 50, z - 1), Blocks.REDSTONE_BLOCK.defaultBlockState());
            var shot = EntityType.byString("createbigcannons:shot").orElse(null);
            var area = new net.minecraft.world.phys.AABB(h.absoluteVec(new Vec3(0, 30, 0)), h.absoluteVec(new Vec3(70, 75, 52)));
            for (var e : level.getEntities((net.minecraft.world.entity.Entity) null, area, x -> x.getType() == shot)) {
                Vec3 rp = h.relativeVec(e.position());
                for (int i = 0; i < rows.length; i++) {
                    if (Math.abs(rp.z - rows[i] - 0.5) > 4 || warhead[i] != null) continue;
                    warhead[i] = e;
                    Vec3 v = e.getDeltaMovement();
                    FcsMod.LOG.info("[radar_fcs test] warhead on ship yaw {}: t={} at {} vel {}", yaw[i], t, rp, v);
                    if (v.lengthSqr() < 1e-4 || v.normalize().x < 0.95) h.fail("warhead of a rocket hitting a ship turned " + yaw[i] + " deg flies " + v + ", not along the rocket (+x)");
                    if (rp.x < 28 || rp.x > 38 || Math.abs(rp.z - rows[i] - 0.5) > 1.5) h.fail("warhead of a rocket hitting a ship turned " + yaw[i] + " deg appeared at " + rp + ", not at the hit");
                }
            }
            for (int i = 0; i < rows.length; i++) {
                var e = warhead[i];
                if (e == null || e.isRemoved() || yaw[i] == 45) continue;               // 45°: удар под углом - рикошет по правилу
                if (e.getDeltaMovement().x < -0.05 && !back[i]) {
                    back[i] = true;
                    h.fail("warhead bounced back off a ship turned " + yaw[i] + " deg after a head-on hit: " + e.getDeltaMovement());
                }
            }
            if (t == 70) {
                for (int i = 0; i < rows.length; i++) if (warhead[i] == null) h.fail("rocket at ship turned " + yaw[i] + " deg released no warhead");
                for (var e : warhead) if (e != null) e.discard();
                h.succeed();
            }
        });
    }

    /** Ближайший подход ракет к мобу и захваченные ими цели. */
    static final class Watch {
        double min = Double.POSITIVE_INFINITY;
        String lock;
        int rocketId = -1;
        int launchedAt = -1;

        void tick(ServerLevel level, Mob target, int t) {
            for (RocketGuidance.Guided g : RocketGuidance.guided(level)) {
                if (rocketId < 0) {
                    rocketId = g.rocket().getId();
                    launchedAt = t;
                }
                if (g.rocket().getId() != rocketId) continue;
                if (g.lock() != null) lock = g.lock();
                double d = g.rocket().position().distanceTo(target.getBoundingBox().getCenter());
                min = Math.min(min, d);
            }
        }
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    /**
     * Тепловая головка: после пуска сама захватывает враждебного моба впереди (мирную корову рядом с осью - нет) и
     * доводит ракету до него.
     */
    @GameTest(template = ARENA, batch = "rocket_heat", timeoutTicks = 300)
    public static void heatSeekerNoseLocksAndHits(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));   // ракеты летят за площадку
        BlockPos nose = rocket(h, new BlockPos(6, 16, 20), Direction.EAST, RocketNoses.HEAT.get());
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(100.5, 14, 30.5), 0, 0));
        // корова у оси полёта (в обзоре), но по другую сторону от пути к хаску: под тягой ракета летит прямо и задела бы её
        Mob cow = FcsGameTests.movingTarget(h, EntityType.COW, new Vec3(60.5, 15, 17.5), 0, 0);
        if (!(h.getLevel().getBlockEntity(h.absolutePos(nose)) instanceof HeatNoseBlockEntity be)) {
            h.fail("no heat seeker nose");
            return;
        }
        if ((be.categories() & HeatNoseBlockEntity.bit(Category.MOBS)) == 0) h.fail("mobs are not a default heat seeker target");
        if (be.seekDelay() != 40) h.fail("default thermal imager delay is not 2 s: " + be.seekDelay());
        be.setSettings(be.categories(), QUICK);
        Watch w = new Watch();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t == 10) h.setBlock(new BlockPos(6, 16, 19), Blocks.REDSTONE_BLOCK.defaultBlockState());   // пуск - сигнал на площадку
            w.tick(level, husk, t);
            if (t == 12 && w.rocketId < 0) h.fail("rocket did not launch");
            if (w.lock != null && w.lock.equals(cow.getUUID().toString())) h.fail("heat seeker locked on a passive cow");
            if (t % 20 == 0) FcsMod.LOG.info("[radar_fcs test] rocket_heat t {} lock {} min {}", t, w.lock, f(w.min));
            if (w.min < HIT) {
                if (!husk.getUUID().toString().equals(w.lock)) h.fail("rocket reached the husk without a lock: " + w.lock);
                FcsMod.LOG.info("[radar_fcs test] rocket_heat: hit, closest {} after {} ticks", f(w.min), t - w.launchedAt);
                h.succeed();
            } else if (t > 260) {
                h.fail("heat seeker rocket missed: closest " + f(w.min) + ", lock " + w.lock);
            }
        });
    }

    /**
     * Обзор тепловой головки - 180° по горизонтали и вертикали от носа: моб сбоку-сзади (~100° от носа) не захватывается
     * (прежние 110° его видели), моб высоко над второй ракетой (~80° вверх) - захватывается.
     */
    @GameTest(template = ARENA, batch = "rocket_heat_fov", timeoutTicks = 200)
    public static void heatSeekerFieldOfView(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 80));
        quick(h, rocket(h, new BlockPos(6, 16, 20), Direction.EAST, RocketNoses.HEAT.get()));
        quick(h, rocket(h, new BlockPos(6, 16, 4), Direction.EAST, RocketNoses.HEAT.get()));
        Mob aside = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(0.5, 16, 75.5), 0, 0));
        Mob[] above = {null};
        int[] first = {-1}, second = {-1};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t == 10) h.setBlock(new BlockPos(6, 16, 19), Blocks.REDSTONE_BLOCK.defaultBlockState());
            if (t == 60) above[0] = standingHusk(h, new Vec3(16.5, 52, 4.5));
            if (t == 70) h.setBlock(new BlockPos(6, 16, 3), Blocks.REDSTONE_BLOCK.defaultBlockState());
            for (RocketGuidance.Guided g : RocketGuidance.guided(level)) {
                int id = g.rocket().getId();
                if (first[0] < 0) first[0] = id;
                else if (second[0] < 0 && id != first[0] && t >= 70) second[0] = id;
                if (aside.getUUID().toString().equals(g.lock())) {
                    h.fail("heat seeker locked a mob outside its view (" + (id == first[0] ? "first" : "second") + " rocket)");
                }
                if (id == second[0] && g.lock() != null) {
                    if (above[0] == null || !above[0].getUUID().toString().equals(g.lock())) h.fail("second rocket locked another target: " + g.lock());
                    FcsMod.LOG.info("[radar_fcs test] rocket_heat_fov: side mob ~100 deg not locked, mob 80 deg above locked after {} ticks", t - 70);
                    h.succeed();
                }
            }
            if (t == 14 && first[0] < 0) h.fail("first rocket did not launch");
            if (t == 76 && second[0] < 0) h.fail("second rocket did not launch");
            if (t > 110) h.fail("second rocket did not lock the mob above it");
        });
    }

    /** Тепловизор головок в тестах наведения - через 6 тиков (0.3 с), как до настройки задержки. */
    static final int QUICK = 6;

    /**
     * Неподвижный крепкий хаск без ИИ - для появления цели посреди теста (внутри onEachTick). Не movingTarget: тот сам
     * добавляет onEachTick, а новая задача внутри обхода задач теста ломает обход Minecraft (падение сервера).
     */
    static Mob standingHusk(GameTestHelper h, Vec3 rel) {
        Mob m = h.spawn(EntityType.HUSK, rel);
        m.setNoAi(true);
        m.setPersistenceRequired();
        return SettingsGameTests.tough(m);
    }

    private static void quick(GameTestHelper h, BlockPos nose) {
        if (h.getLevel().getBlockEntity(h.absolutePos(nose)) instanceof HeatNoseBlockEntity be) be.setSettings(be.categories(), QUICK);
        else h.fail("no heat seeker nose at " + nose);
    }

    /**
     * Тепловизор включается через заданное время после старта: моб впереди в обзоре с самого пуска, но нос по умолчанию
     * (2 с) берёт его не раньше 40-го тика полёта, нос с задержкой 0.5 с - не раньше 10-го; до этого целей не ищет.
     */
    @GameTest(template = ARENA, batch = "rocket_heat_delay", timeoutTicks = 300)
    public static void heatSeekerTurnsOnAfterDelay(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));
        rocket(h, new BlockPos(6, 40, 20), Direction.EAST, RocketNoses.HEAT.get(), 3);              // по умолчанию - 2 с
        BlockPos fast = rocket(h, new BlockPos(6, 40, 26), Direction.EAST, RocketNoses.HEAT.get(), 3);
        if (!(h.getLevel().getBlockEntity(h.absolutePos(fast)) instanceof HeatNoseBlockEntity fb)) {
            h.fail("no heat seeker nose");
            return;
        }
        fb.setSettings(fb.categories(), 10);                                                       // 0.5 с
        SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(110.5, 30, 23.5), 0, 0));
        java.util.Map<Integer, Integer> lockAge = new java.util.HashMap<>(), startZ = new java.util.HashMap<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (t == 10) {
                h.setBlock(new BlockPos(6, 40, 19), Blocks.REDSTONE_BLOCK.defaultBlockState());
                h.setBlock(new BlockPos(6, 40, 27), Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
            for (RocketGuidance.Guided g : RocketGuidance.guided(h.getLevel())) {
                int id = g.rocket().getId();
                startZ.computeIfAbsent(id, k -> (int) Math.floor(g.rocket().getZ() - h.absolutePos(BlockPos.ZERO).getZ()));
                if (g.lock() != null && !lockAge.containsKey(id)) lockAge.put(id, g.rocket().tickCount);
            }
            if (lockAge.size() == 2) {
                for (var e : lockAge.entrySet()) {
                    int z = startZ.get(e.getKey()), age = e.getValue(), delay = z >= 26 ? 10 : 40;
                    if (age < delay || age > delay + 4) h.fail("rocket from z " + z + " locked at " + age + " ticks, imager delay " + delay);
                }
                FcsMod.LOG.info("[radar_fcs test] rocket_heat_delay: lock ages {} (z {}), imager delays 40 / 10", lockAge.values(), startZ.values());
                // ракеты с 3 зарядами улетели бы за загруженные чанки и «ожили» бы в соседних тестах
                for (RocketGuidance.Guided g : RocketGuidance.guided(h.getLevel())) g.rocket().discard();
                h.succeed();
            } else if (t > 120) {
                h.fail("rockets did not lock the mob: " + lockAge + " " + startZ);
            }
        });
    }

    /**
     * Ракеты не перехватывают снаряды и ракеты: у тепловой головки их не включить, допустимая цель программируемого носа
     * «снаряды»/«ракеты» становится «любая», в целях ракет вычислителя они выключены; головка со всеми типами не берёт
     * снаряд CBC, висящий впереди в обзоре, а моба, появившегося потом, - берёт.
     */
    @GameTest(template = ARENA, batch = "rocket_no_projectiles", timeoutTicks = 300)
    public static void rocketsNeverTargetProjectiles(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));
        BlockPos nosePos = rocket(h, new BlockPos(6, 16, 20), Direction.EAST, RocketNoses.HEAT.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(nosePos)) instanceof HeatNoseBlockEntity be)) {
            h.fail("no heat seeker nose");
            return;
        }
        be.setSettings(-1, QUICK);                                                  // все типы, какие можно
        int intercept = HeatNoseBlockEntity.bit(Category.SHELLS) | HeatNoseBlockEntity.bit(Category.ROCKETS);
        if ((be.categories() & intercept) != 0) h.fail("heat seeker can be set to shells or rockets: " + be.categories());
        if (NetNoseBlockEntity.validTrigger(Category.SHELLS.ordinal()) != -1 || NetNoseBlockEntity.validTrigger(Category.ROCKETS.ordinal()) != -1
                || NetNoseBlockEntity.validTrigger(Category.MOBS.ordinal()) != Category.MOBS.ordinal()) {
            h.fail("network nose accepts shells or rockets as its allowed target");
        }
        var st = new dev.radarfcs.core.EngageSettings();
        st.rocketTargets = dev.radarfcs.core.MountTargets.from(st);
        java.util.Arrays.fill(st.rocketTargets.enabled, true);
        st.sanitize();
        if (st.rocketTargets.enabled[Category.SHELLS.ordinal()] || st.rocketTargets.enabled[Category.ROCKETS.ordinal()]) {
            h.fail("rocket targets of the computer keep shells or rockets");
        }
        // снаряд CBC висит впереди на высоте полёта, в обзоре головки
        net.minecraft.world.entity.Entity shot = EntityType.byString("createbigcannons:shot").map(t -> t.create(h.getLevel())).orElse(null);
        if (shot == null) {
            h.fail("no CBC shot entity");
            return;
        }
        Vec3 sp = h.absoluteVec(new Vec3(50.5, 16, 21.5));
        shot.moveTo(sp.x, sp.y, sp.z);
        shot.setNoGravity(true);
        shot.setDeltaMovement(Vec3.ZERO);
        h.getLevel().addFreshEntity(shot);
        Mob[] husk = {null};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (t == 10) h.setBlock(new BlockPos(6, 16, 19), Blocks.REDSTONE_BLOCK.defaultBlockState());
            for (RocketGuidance.Guided g : RocketGuidance.guided(h.getLevel())) {
                int age = g.rocket().tickCount;
                if (g.lock() != null && g.lock().equals(shot.getUUID().toString())) h.fail("heat seeker locked a CBC shell");
                if (age == 14 && !shot.isAlive()) h.fail("the shell is gone before the seeker could see it");
                if (age == 16 && husk[0] == null) {
                    if (g.lock() != null) h.fail("heat seeker locked something: " + g.lock());
                    husk[0] = standingHusk(h, new Vec3(100.5, 14, 24.5));
                }
                if (husk[0] != null && husk[0].getUUID().toString().equals(g.lock())) {
                    FcsMod.LOG.info("[radar_fcs test] rocket_no_projectiles: shell in view ignored, husk locked at age {}", age);
                    g.rocket().discard();
                    shot.discard();
                    h.succeed();
                    return;
                }
            }
            if (t > 100) h.fail("heat seeker did not lock the husk" + (husk[0] == null ? " (husk not spawned)" : ""));
        });
    }

    /**
     * Тепловая головка только на корабли: берёт постройку Sable (летящий корабль из железа), моба у оси полёта
     * пропускает, ракета доходит до корабля.
     */
    @GameTest(template = ARENA, batch = "rocket_heat_ship", timeoutTicks = 300)
    public static void heatSeekerNoseTargetsShips(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS || !net.neoforged.fml.ModList.get().isLoaded("sable")) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));
        BlockPos nose = rocket(h, new BlockPos(6, 16, 20), Direction.EAST, RocketNoses.HEAT.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(nose)) instanceof HeatNoseBlockEntity be)) {
            h.fail("no heat seeker nose");
            return;
        }
        be.setSettings(HeatNoseBlockEntity.bit(Category.SHIPS), QUICK);
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(70.5, 15, 21.5), 0, 0));
        Object ship = SableTestSupport.ship(h, new BlockPos(98, 13, 28), 3, new Vec3(0, 0, 0.05), 10, false);
        UUID shipId = SableTestSupport.subId(ship);
        double[] min = {Double.POSITIVE_INFINITY};
        String[] lock = {null};
        int[] rocketId = {-1};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t == 10) h.setBlock(new BlockPos(6, 16, 19), Blocks.REDSTONE_BLOCK.defaultBlockState());
            var box = SableTestSupport.box(ship);
            for (RocketGuidance.Guided g : RocketGuidance.guided(level)) {
                if (rocketId[0] < 0) rocketId[0] = g.rocket().getId();
                if (g.rocket().getId() != rocketId[0]) continue;
                if (g.lock() != null) lock[0] = g.lock();
                min[0] = Math.min(min[0], Math.sqrt(box.distanceToSqr(g.rocket().position())));
            }
            if (lock[0] != null && lock[0].equals(husk.getUUID().toString())) h.fail("ships-only heat seeker locked on a mob");
            if (t % 20 == 0) FcsMod.LOG.info("[radar_fcs test] rocket_heat_ship t {} lock {} gap {}", t, lock[0], f(min[0]));
            if (min[0] < 1.0) {
                if (!shipId.toString().equals(lock[0])) h.fail("rocket reached the ship without a ship lock: " + lock[0]);
                FcsMod.LOG.info("[radar_fcs test] rocket_heat_ship: reached the ship, gap {}", f(min[0]));
                h.succeed();
            } else if (t > 260) {
                h.fail("ships-only heat seeker missed the ship: gap " + f(min[0]) + ", lock " + lock[0]);
            }
        });
    }

    /**
     * Тепловая головка по постройке с пустой серединой: повёрнутая рамка 9x9 из полублоков, в центре масс - воздух. Ракета
     * целит не в центр (пролетела бы насквозь) и не в полублоки, а в полноценный блок ближе к центру; его сломали в
     * полёте - в следующий полноценный, и попадает в него.
     */
    @GameTest(template = ARENA, batch = "rocket_heat_core", timeoutTicks = 300)
    public static void heatSeekerNoseAimsAtFullBlockOfHollowShip(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS || !net.neoforged.fml.ModList.get().isLoaded("sable")) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));
        BlockPos nose = rocket(h, new BlockPos(6, 26, 20), Direction.EAST, RocketNoses.HEAT.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(nose)) instanceof HeatNoseBlockEntity be)) {
            h.fail("no heat seeker nose");
            return;
        }
        be.setSettings(HeatNoseBlockEntity.bit(Category.SHIPS), QUICK);
        BlockPos min = new BlockPos(100, 22, 24), max = min.offset(0, 8, 8);
        BlockPos near = new BlockPos(0, 4, 8), far = new BlockPos(0, 0, 1);                       // от угла рамки
        for (int y = 0; y <= 8; y++) for (int z = 0; z <= 8; z++) {
            if (y > 0 && y < 8 && z > 0 && z < 8) continue;
            BlockPos o = new BlockPos(0, y, z);
            h.setBlock(min.offset(o), (o.equals(near) || o.equals(far) ? Blocks.IRON_BLOCK : Blocks.OAK_SLAB).defaultBlockState());
        }
        Object ship = SableTestSupport.staticSubRotated(h, min, max, 25);
        UUID shipId = SableTestSupport.subId(ship);
        BlockPos corner = SableTestSupport.plotCenter(ship);
        net.minecraft.world.entity.Entity[] rocket = {null};
        int[] aimedAt = {-1};
        boolean[] broken = {false};
        double[] closest = {Double.POSITIVE_INFINITY};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t == 5) for (BlockPos o : new BlockPos[]{near, far}) {
                if (!level.getBlockState(corner.offset(o)).is(Blocks.IRON_BLOCK)) h.fail("test setup: no iron block of the ship at " + o);
            }
            if (t == 10) h.setBlock(new BlockPos(6, 26, 19), Blocks.REDSTONE_BLOCK.defaultBlockState());
            var goal = SableTestSupport.toWorld(level, shipId, Vec3.atCenterOf(corner.offset(broken[0] ? far : near)));
            if (goal == null) {
                h.fail("the ship is gone");
                return;
            }
            Vec3 want = new Vec3(goal.x(), goal.y(), goal.z());
            for (RocketGuidance.Guided g : RocketGuidance.guided(level)) {
                if (rocket[0] == null) rocket[0] = g.rocket();
                if (g.rocket() != rocket[0] || g.lock() == null || g.rocket().isRemoved()) continue;
                if (!shipId.toString().equals(g.lock())) h.fail("heat seeker locked " + g.lock() + ", not the ship");
                if (g.aim() == null) continue;
                if (aimedAt[0] < 0) aimedAt[0] = t;
                boolean settled = !broken[0] || t - aimedAt[0] > 18;                                // после поломки - время на новый поиск
                if (settled && g.aim().distanceTo(want) > 0.7) {
                    h.fail("rocket steers to " + g.aim() + ", not to the full block " + want + (broken[0] ? " (second)" : ""));
                }
            }
            if (rocket[0] == null) {
                if (t > 20) h.fail("rocket did not launch");
                return;
            }
            if (!broken[0] && aimedAt[0] >= 0 && t - aimedAt[0] == 10) {
                level.setBlockAndUpdate(corner.offset(near), Blocks.OAK_SLAB.defaultBlockState());
                broken[0] = true;
            }
            // нос ракеты - в 4 блоках впереди её позиции (площадка, 2 заряда, ядро, нос)
            Vec3 p = rocket[0].position(), v = rocket[0].getDeltaMovement();
            Vec3 tip = v.lengthSqr() > 1e-6 ? p.add(v.normalize().scale(4)) : p;
            if (broken[0]) closest[0] = Math.min(closest[0], DesignatorShipGameTests.segDist(p, tip, want));
            if (!rocket[0].isRemoved()) {
                if (t > 200) h.fail("rocket still flying; closest to the full block " + f(closest[0]));
                return;
            }
            FcsMod.LOG.info("[radar_fcs test] rocket_heat_core: ended {} blocks from the full block", f(closest[0]));
            if (!broken[0]) h.fail("rocket ended before it aimed at a full block");
            if (closest[0] > 2.5) h.fail("rocket ended " + f(closest[0]) + " blocks from the full block");
            h.succeed();
        });
    }

    /**
     * Программируемый нос, автопуск: вычислитель сети ведёт моба (автопушка), нос с допустимой целью «любая» пускает
     * ракету сам и передаёт ей эту цель; нос с допустимой целью «корабли» не пускает («не тот тип»). После пуска
     * вычислитель убирают и рядом с осью ставят второго моба - ракета всё равно летит в первого.
     */
    @GameTest(template = ARENA, batch = "rocket_net", timeoutTicks = 400)
    public static void networkNoseAutoLaunchKeepsTarget(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));   // ракеты летят за площадку
        BlockPos fcsPos = new BlockPos(6, 1, 50), mount = new BlockPos(10, 1, 50);
        FcsGameTests.autocannon(h, mount, Direction.EAST, 4, 64);
        FireControlBlockEntity fcs = FcsGameTests.fcs(h, fcsPos);
        SettingsGameTests.configure(fcs, st -> st.setDropStatic(false));          // моб в тесте неподвижен
        UUID net = FcsGameTests.networkAt(h, fcsPos);
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(100.5, 14, 30.5), 0, 0));
        BlockPos nose = rocket(h, new BlockPos(6, 16, 20), Direction.EAST, RocketNoses.NET.get());
        BlockPos other = rocket(h, new BlockPos(6, 16, 10), Direction.EAST, RocketNoses.NET.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(nose)) instanceof NetNoseBlockEntity be)
                || !(h.getLevel().getBlockEntity(h.absolutePos(other)) instanceof NetNoseBlockEntity ships)) {
            h.fail("no network nose");
            return;
        }
        if (net == null) {
            h.fail("no radar network at the computer");
            return;
        }
        be.setNetwork(net);
        ships.setNetwork(net);
        ships.apply(NetNoseBlockEntity.Mode.AUTO, Category.SHIPS.ordinal());
        Watch w = new Watch();
        Mob[] decoy = {null};
        AtomicInteger phase = new AtomicInteger();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            w.tick(level, husk, t);
            if (t % 20 == 0) FcsMod.LOG.info("[radar_fcs test] rocket_net t {} phase {} nose {} other {} lock {} min {}", t, phase.get(),
                    level.getBlockEntity(h.absolutePos(nose)) instanceof NetNoseBlockEntity n ? n.state() : "launched",
                    level.getBlockEntity(h.absolutePos(other)) instanceof NetNoseBlockEntity n2 ? n2.state() : "launched", w.lock, f(w.min));
            switch (phase.get()) {
                case 0 -> {                                                 // ждём, пока вычислитель возьмёт моба, - тогда автопуск
                    if (t == 5) be.apply(NetNoseBlockEntity.Mode.AUTO, -1);
                    if (w.rocketId >= 0) {
                        phase.set(1);
                    } else if (t > 200) {
                        h.fail("network nose did not launch: " + be.state());
                    }
                }
                case 1 -> {
                    if (w.lock == null) {
                        h.fail("network nose rocket has no target");
                        return;
                    }
                    if (!w.lock.equals(husk.getUUID().toString())) h.fail("rocket target is not the computer's target: " + w.lock);
                    // второй нос (допустимая цель - корабли) видит моба и не пускает
                    if (ships.state() != NetNoseBlockEntity.State.WRONG_TYPE) {
                        if (t - w.launchedAt > 40) h.fail("nose with trigger 'ships' is not WRONG_TYPE: " + ships.state());
                        return;
                    }
                    // вычислитель больше не ведёт цель: убрать его; второй моб - ближе к оси полёта
                    h.setBlock(fcsPos, Blocks.AIR.defaultBlockState());
                    decoy[0] = standingHusk(h, new Vec3(80.5, 15, 22.5));
                    phase.set(2);
                }
                default -> {
                    if (!husk.getUUID().toString().equals(w.lock)) h.fail("rocket target changed after launch: " + w.lock);
                    if (!(level.getBlockEntity(h.absolutePos(other)) instanceof NetNoseBlockEntity n2)) {
                        h.fail("nose with trigger 'ships' launched at a mob");
                        return;
                    }
                    if (w.min < HIT) {
                        FcsMod.LOG.info("[radar_fcs test] rocket_net: hit the first target, closest {}, other nose {}", f(w.min), n2.state());
                        h.succeed();
                    } else if (t - w.launchedAt > 200) {
                        h.fail("network nose rocket missed: closest " + f(w.min));
                    }
                }
            }
        });
    }

    /** Программируемый нос, пуск по редстоуну: без сигнала не уходит, сигнал на нос - ракета на цель сети. */
    @GameTest(template = ARENA, batch = "rocket_net_rs", timeoutTicks = 400)
    public static void networkNoseRedstoneLaunch(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));   // ракеты летят за площадку
        BlockPos fcsPos = new BlockPos(6, 1, 50), mount = new BlockPos(10, 1, 50);
        FcsGameTests.autocannon(h, mount, Direction.EAST, 4, 64);
        SettingsGameTests.configure(FcsGameTests.fcs(h, fcsPos), st -> st.setDropStatic(false));
        UUID net = FcsGameTests.networkAt(h, fcsPos);
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(100.5, 14, 30.5), 0, 0));
        BlockPos nose = rocket(h, new BlockPos(6, 16, 20), Direction.EAST, RocketNoses.NET.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(nose)) instanceof NetNoseBlockEntity be) || net == null) {
            h.fail("no network nose or network");
            return;
        }
        be.setNetwork(net);
        be.apply(NetNoseBlockEntity.Mode.REDSTONE, -1);
        Watch w = new Watch();
        int[] signalAt = {-1};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            w.tick(level, husk, t);
            if (signalAt[0] < 0) {
                if (w.rocketId >= 0) h.fail("redstone-mode nose launched without a signal");
                if (be.state() == NetNoseBlockEntity.State.READY && t > 60) {
                    h.setBlock(nose.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    signalAt[0] = t;
                } else if (t > 250) {
                    h.fail("network has no target for the nose: " + be.state());
                }
                return;
            }
            if (t - signalAt[0] == 3 && w.rocketId < 0) h.fail("redstone signal did not launch the rocket");
            if (w.rocketId >= 0 && !husk.getUUID().toString().equals(w.lock)) h.fail("rocket target is not the network target: " + w.lock);
            if (w.min < HIT) {
                FcsMod.LOG.info("[radar_fcs test] rocket_net_rs: hit, closest {}", f(w.min));
                h.succeed();
            } else if (t - signalAt[0] > 200) {
                h.fail("redstone-launched rocket missed: closest " + f(w.min));
            }
        });
    }

    /**
     * Программируемый нос в шахте: ракета стартует вверх, цель сбоку и выше. Наведение через 1.4 с (настройка носа): до
     * этого ракета летит строго вверх по оси шахты (не разворачивается к цели в стенку), наведения нет; потом доворачивает и
     * попадает. Долгая задержка разгоняет ракету: на скорости 4 бл/тик радиус её разворота - десятки блоков, близкую цель
     * она облетает (свойство ракет Enchanced Shells).
     */
    @GameTest(template = ARENA, batch = "rocket_silo", timeoutTicks = 500)
    public static void networkNoseGuidanceDelayClearsSilo(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 120, 70));  // ракета уходит вверх
        BlockPos fcsPos = new BlockPos(6, 1, 50), mount = new BlockPos(10, 1, 50);
        FcsGameTests.autocannon(h, mount, Direction.EAST, 4, 64);
        SettingsGameTests.configure(FcsGameTests.fcs(h, fcsPos), st -> st.setDropStatic(false));
        UUID net = FcsGameTests.networkAt(h, fcsPos);
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(140.5, 80, 20.5), 0, 0));
        // шахта: ракета вверх (3 заряда - больше Enchanced Shells не берёт, 4.5 с тяги), стенки вокруг до высоты 14
        BlockPos base = new BlockPos(40, 2, 20);
        BlockPos nose = rocket(h, base, Direction.UP, RocketNoses.NET.get(), 3);
        for (int y = 2; y <= 14; y++) {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) h.setBlock(new BlockPos(40 + dx, y, 20 + dz), Blocks.STONE.defaultBlockState());
            }
        }
        if (!(h.getLevel().getBlockEntity(h.absolutePos(nose)) instanceof NetNoseBlockEntity be) || net == null) {
            h.fail("no network nose or network");
            return;
        }
        int delay = 28;                                                    // 1.4 с: только выйти из шахты
        be.setNetwork(net);
        be.apply(NetNoseBlockEntity.Mode.REDSTONE, -1, delay);
        Watch w = new Watch();
        int[] signalAt = {-1}, guidedFrom = {-1};
        double[] axis = {Double.NaN, Double.NaN}, maxOff = {0}, topY = {Double.NEGATIVE_INFINITY};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            w.tick(level, husk, t);
            if (signalAt[0] < 0) {
                if (be.state() == NetNoseBlockEntity.State.READY && t > 60) {
                    h.setBlock(nose.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());     // в стенке шахты у носа
                    signalAt[0] = t;
                } else if (t > 250) {
                    h.fail("network has no target for the nose: " + be.state());
                }
                return;
            }
            for (RocketGuidance.Guided g : RocketGuidance.guided(level)) {
                if (g.rocket().getId() != w.rocketId) continue;
                Vec3 p = g.rocket().position();
                int age = g.rocket().tickCount;
                if (Double.isNaN(axis[0])) {
                    axis[0] = p.x;
                    axis[1] = p.z;
                }
                if (age < delay) {                                          // до наведения - строго вверх, без цели
                    maxOff[0] = Math.max(maxOff[0], Math.hypot(p.x - axis[0], p.z - axis[1]));
                    topY[0] = Math.max(topY[0], p.y);
                    if (g.aim() != null) h.fail("network nose guided before its delay: age " + age);
                } else if (guidedFrom[0] < 0 && g.aim() != null) {
                    guidedFrom[0] = age;
                }
                if (age % 5 == 0) FcsMod.LOG.info("[radar_fcs test] rocket_silo age {}: pos {} {} {}, vel {}, thrust {}, aim {}", age,
                        f(p.x - axis[0]), f(p.y), f(p.z - axis[1]), f(g.rocket().getDeltaMovement().length()), Es.thrust(g.rocket()), g.aim());
            }
            if (t - signalAt[0] == 3 && w.rocketId < 0) h.fail("redstone signal did not launch the rocket");
            if (maxOff[0] > 0.3) h.fail("rocket left the silo axis before guidance: " + f(maxOff[0]) + " blocks");
            if (w.min < HIT) {
                double rise = topY[0] - h.absolutePos(nose).getY();
                if (guidedFrom[0] < delay) h.fail("guidance started at age " + guidedFrom[0] + ", expected " + delay);
                if (rise < 5) h.fail("rocket did not clear the silo before guidance: rose " + f(rise));
                FcsMod.LOG.info("[radar_fcs test] rocket_silo: straight up {} blocks (off axis {}), guided from age {}, hit, closest {}",
                        f(rise), f(maxOff[0]), guidedFrom[0], f(w.min));
                h.succeed();
            } else if (t - signalAt[0] > 300) {
                h.fail("silo rocket missed: closest " + f(w.min) + ", guided from " + guidedFrom[0] + ", rose " + f(topY[0]));
            }
        });
    }

    /**
     * Программируемый нос, автопуск только по назначенной цели: вычислитель ведёт ближнего моба, но без ручного
     * назначения нос не пускает («нет цели, назначенной вручную»); на мониторе сети назначают дальнего моба (как ПКМ по
     * отметке или целеуказателем) - ракета уходит сама и попадает именно в него.
     */
    @GameTest(template = ARENA, batch = "rocket_net_des", timeoutTicks = 400)
    public static void networkNoseAutoLaunchOnDesignationOnly(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));
        BlockPos fcsPos = new BlockPos(6, 1, 50), mount = new BlockPos(10, 1, 50);
        FcsGameTests.autocannon(h, mount, Direction.EAST, 4, 64);
        FireControlBlockEntity fcs = FcsGameTests.fcs(h, fcsPos);
        SettingsGameTests.configure(fcs, st -> st.setDropStatic(false));
        UUID net = FcsGameTests.networkAt(h, fcsPos);
        // монитор радара (стена 2x2) в той же сети
        BlockState mon = dev.radarfcs.registry.FcsRegistry.RADAR_MONITOR.get().defaultBlockState()
                .setValue(dev.radarfcs.block.RadarMonitorBlock.FACING, Direction.SOUTH);
        for (int x = 2; x <= 3; x++) for (int y = 2; y <= 3; y++) {
            h.setBlock(new BlockPos(x, y, 44), mon);
            FcsGameTests.CREATED.add(h.absolutePos(new BlockPos(x, y, 44)));
        }
        FcsGameTests.link(h, new BlockPos(3, 3, 44), Direction.UP, fcsPos);
        Mob near = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(100.5, 14, 30.5), 0, 0));
        Mob far = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(104.5, 14, 10.5), 0, 0));
        BlockPos nose = rocket(h, new BlockPos(6, 16, 20), Direction.EAST, RocketNoses.NET.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(nose)) instanceof NetNoseBlockEntity be) || net == null) {
            h.fail("no network nose or network");
            return;
        }
        be.setNetwork(net);
        be.apply(NetNoseBlockEntity.Mode.AUTO_DESIGNATED, -1);
        Watch w = new Watch();
        int[] designatedAt = {-1};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            w.tick(level, far, t);
            if (designatedAt[0] < 0) {
                if (w.rocketId >= 0) h.fail("nose launched without a target designated by hand: " + w.lock);
                if (t < 80) return;
                var computer = dev.radarfcs.fcs.NetworkTargets.of(level, net);
                if (computer == null) {
                    if (t > 250) h.fail("the computer has no target - test setup");
                    return;
                }
                if (be.state() != NetNoseBlockEntity.State.NO_DESIGNATION) h.fail("expected NO_DESIGNATION, got " + be.state());
                if (!(level.getBlockEntity(h.absolutePos(new BlockPos(2, 2, 44))) instanceof dev.radarfcs.block.RadarMonitorBlockEntity m)) {
                    h.fail("no radar monitor");
                    return;
                }
                FcsMod.LOG.info("[radar_fcs test] rocket_net_des: computer target {}, nose {} - designating the far husk", computer.name(), be.state());
                if (!m.master().designateTracked(far.getUUID(), null)) {
                    if (t > 250) h.fail("monitor does not see the far husk");
                    return;
                }
                designatedAt[0] = t;
                return;
            }
            if (t - designatedAt[0] == 30 && w.rocketId < 0) h.fail("nose did not launch on the designated target: " + be.state());
            if (w.lock != null && !w.lock.equals(far.getUUID().toString())) h.fail("rocket target is not the designated one: " + w.lock);
            if (w.min < HIT) {
                FcsMod.LOG.info("[radar_fcs test] rocket_net_des: hit the designated target, closest {}", f(w.min));
                h.succeed();
            } else if (t - designatedAt[0] > 220) {
                h.fail("rocket missed the designated target: closest " + f(w.min));
            }
        });
    }

    /** Ракеты сети: когда каждая появилась и когда пропала (тики теста). */
    static final class Launches {
        final java.util.Map<Integer, int[]> seen = new java.util.LinkedHashMap<>();

        void tick(ServerLevel level, int t) {
            java.util.Set<Integer> alive = new java.util.HashSet<>();
            for (RocketGuidance.Guided g : RocketGuidance.guided(level)) {
                if (g.rocket().isRemoved()) continue;
                alive.add(g.rocket().getId());
                seen.computeIfAbsent(g.rocket().getId(), k -> new int[]{t, -1});
            }
            for (var e : seen.entrySet()) if (e.getValue()[1] < 0 && !alive.contains(e.getKey())) e.getValue()[1] = t;
        }

        List<int[]> list() {
            return new java.util.ArrayList<>(seen.values());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            for (int[] v : seen.values()) sb.append(" [").append(v[0]).append("..").append(v[1]).append(']');
            return sb.toString();
        }
    }

    /** Сеть с вычислителем (автопушка) и программируемыми носами на автопуске на площадках pads; цель - один моб. */
    private static List<NetNoseBlockEntity> salvoSetup(GameTestHelper h, java.util.function.Consumer<dev.radarfcs.core.EngageSettings> cfg,
                                                       BlockPos... pads) {
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));
        BlockPos fcsPos = new BlockPos(6, 1, 50), mount = new BlockPos(10, 1, 50);
        FcsGameTests.autocannon(h, mount, Direction.EAST, 4, 64);
        FireControlBlockEntity fcs = FcsGameTests.fcs(h, fcsPos);
        SettingsGameTests.configure(fcs, st -> {
            st.setDropStatic(false);
            cfg.accept(st);
        });
        UUID net = FcsGameTests.networkAt(h, fcsPos);
        List<NetNoseBlockEntity> out = new java.util.ArrayList<>();
        for (BlockPos pad : pads) {
            BlockPos nose = rocket(h, pad, Direction.EAST, RocketNoses.NET.get());
            if (h.getLevel().getBlockEntity(h.absolutePos(nose)) instanceof NetNoseBlockEntity be) {
                be.setNetwork(net);
                be.apply(NetNoseBlockEntity.Mode.AUTO, -1);
                out.add(be);
            }
        }
        return out;
    }

    /**
     * Свои цели ракет (вкладка «Ракеты» вычислителя): ракетам разрешены только игроки - вычислитель ведёт хаска
     * пушкой, а программируемый нос на автопуске стоит без цели и не пускает; ракетам разрешили мобов - ракета уходит
     * и захватывает хаска. Игроки, а не корабли: корабль Sable, оставшийся в тестовом мире, - законная цель ракет.
     */
    @GameTest(template = ARENA, batch = "rocket_targets", timeoutTicks = 400)
    public static void rocketTargetsLimitNetworkNose(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        List<NetNoseBlockEntity> noses = salvoSetup(h, st -> {
            st.rocketTargets = dev.radarfcs.core.MountTargets.from(st);
            java.util.Arrays.fill(st.rocketTargets.enabled, false);
            st.rocketTargets.enabled[Category.PLAYERS.ordinal()] = true;               // игроков на сервере тестов нет
        }, new BlockPos(6, 16, 20));
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(100.5, 14, 30.5), 0, 0));
        if (noses.size() != 1 || !(h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(6, 1, 50))) instanceof FireControlBlockEntity fcs)) {
            h.fail("setup failed");
            return;
        }
        NetNoseBlockEntity nose = noses.get(0);
        int[] allowedAt = {-1};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            List<RocketGuidance.Guided> flying = RocketGuidance.guided(h.getLevel());
            if (allowedAt[0] < 0) {
                if (!flying.isEmpty()) h.fail("rocket launched at " + flying.get(0).lock() + " while rockets may take only players");
                if (t == 80) {
                    if (nose.state() != NetNoseBlockEntity.State.NO_TARGET) h.fail("nose is not without a target: " + nose.state());
                    boolean gunOnHusk = fcs.mountStates().stream().anyMatch(m -> husk.getUUID().toString().equals(m.targetId));
                    if (!gunOnHusk) h.fail("the computer does not track the husk with its gun");
                    SettingsGameTests.configure(fcs, st -> st.rocketTargets.enabled[Category.MOBS.ordinal()] = true);
                    allowedAt[0] = t;
                }
                return;
            }
            for (RocketGuidance.Guided g : flying) {
                if (!husk.getUUID().toString().equals(g.lock())) h.fail("rocket locked " + g.lock() + ", not the husk");
                FcsMod.LOG.info("[radar_fcs test] rocket_targets: players only - no launch; mobs allowed - launched after {} ticks",
                        t - allowedAt[0]);
                g.rocket().discard();
                h.succeed();
                return;
            }
            if (t > allowedAt[0] + 80) h.fail("no rocket after mobs were allowed: nose " + nose.state());
        });
    }

    /**
     * Ракеты вычислителя «одиночные»: два носа на автопуске, одна цель (живучий моб) - второй ждёт («ждёт»), пока
     * первая ракета летит, и уходит только после неё.
     */
    @GameTest(template = ARENA, batch = "rocket_salvo_single", timeoutTicks = 500)
    public static void rocketSalvoSingleOnePerTarget(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        List<NetNoseBlockEntity> noses = salvoSetup(h, st -> {
            st.rocketMode = dev.radarfcs.core.EngageSettings.RocketMode.SINGLE;
            st.rocketIntervalTicks = 10;
        }, new BlockPos(6, 16, 20), new BlockPos(6, 16, 14));
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(100.5, 14, 30.5), 0, 0));
        if (noses.size() != 2) {
            h.fail("noses not set up");
            return;
        }
        Launches l = new Launches();
        boolean[] held = {false};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            l.tick(h.getLevel(), t);
            List<int[]> r = l.list();
            if (r.size() == 1 && r.get(0)[1] < 0) {
                for (NetNoseBlockEntity n : noses) if (!n.isRemoved() && n.state() == NetNoseBlockEntity.State.HOLD) held[0] = true;
            }
            if (t % 40 == 0) FcsMod.LOG.info("[radar_fcs test] rocket_single t {} rockets{} husk alive {}", t, l, husk.isAlive());
            if (r.size() >= 2) {
                int[] a = r.get(0), b = r.get(1);
                if (a[1] < 0 || b[0] < a[1]) h.fail("second rocket launched while the first was still flying:" + l);
                if (!held[0]) h.fail("second nose was not in HOLD while the first rocket flew");
                FcsMod.LOG.info("[radar_fcs test] rocket_single: one rocket at a time:{}", l);
                h.succeed();
            } else if (t > 460) {
                h.fail("expected two rockets one after another:" + l + ", husk alive " + husk.isAlive());
            }
        });
    }

    /**
     * Ракеты вычислителя «очередь» из 2, задержка между ракетами 1 с, пауза между очередями 0.5 с: три носа - два
     * уходят подряд (через 20-30 тиков один после другого), третий ждёт, пока они летят, и уходит новой очередью, когда
     * они долетели.
     */
    @GameTest(template = ARENA, batch = "rocket_salvo_queue", timeoutTicks = 500)
    public static void rocketSalvoQueueOfTwo(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        List<NetNoseBlockEntity> noses = salvoSetup(h, st -> {
            st.rocketMode = dev.radarfcs.core.EngageSettings.RocketMode.QUEUE;
            st.rocketQueue = 2;
            st.rocketQueueDelayTicks = 20;
            st.rocketIntervalTicks = 10;
        }, new BlockPos(6, 16, 20), new BlockPos(6, 16, 14), new BlockPos(6, 16, 26));
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(100.5, 14, 30.5), 0, 0));
        if (noses.size() != 3) {
            h.fail("noses not set up");
            return;
        }
        Launches l = new Launches();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            l.tick(h.getLevel(), t);
            List<int[]> r = l.list();
            if (t % 40 == 0) FcsMod.LOG.info("[radar_fcs test] rocket_queue t {} rockets{} husk alive {}", t, l, husk.isAlive());
            if (r.size() >= 2) {
                int gap = r.get(1)[0] - r.get(0)[0];
                if (gap < 20) h.fail("delay between rockets of the queue below 1 s:" + l);
                if (gap > 35) h.fail("second rocket of the queue came too late:" + l);
            }
            if (r.size() >= 3) {
                int[] third = r.get(2);
                if (r.get(0)[1] < 0 || r.get(1)[1] < 0 || third[0] < Math.max(r.get(0)[1], r.get(1)[1])) {
                    h.fail("third rocket launched before the queue of two was done:" + l);
                }
                FcsMod.LOG.info("[radar_fcs test] rocket_queue: queue of two, then a new queue:{}", l);
                h.succeed();
            } else if (t > 460) {
                h.fail("expected a queue of two and then a third rocket:" + l + ", husk alive " + husk.isAlive());
            }
        });
    }

    /**
     * Топливо кончилось - ракета падает: тепловая головка с одним зарядом (30 тиков тяги) захватывает моба в ~95 блоках
     * в стороне от оси, но выгорает раньше. После выгорания ракета сразу выходит из наведения, курс больше не меняется
     * (ракета не доворачивает и не наматывает дуги), она снижается по баллистике.
     */
    @GameTest(template = ARENA, batch = "rocket_burnout", timeoutTicks = 300)
    public static void rocketWithoutFuelFalls(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));
        quick(h, rocket(h, new BlockPos(6, 40, 20), Direction.EAST, RocketNoses.HEAT.get(), 1));   // высоко: без тяги ракета проседает
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(100.5, 30, 34.5), 0, 0));
        net.minecraft.world.entity.Entity[] rocket = {null};                  // тип ES - не в сигнатурах (без ES тесты сканируются)
        int[] burnAt = {-1};
        double[] heading = {Double.NaN};
        boolean[] fell = {false}, locked = {false};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t == 10) h.setBlock(new BlockPos(6, 40, 19), Blocks.REDSTONE_BLOCK.defaultBlockState());
            if (rocket[0] == null) for (RocketGuidance.Guided g : RocketGuidance.guided(level)) rocket[0] = g.rocket();
            if (rocket[0] == null) {
                if (t > 14) h.fail("rocket did not launch");
                return;
            }
            var e = rocket[0];
            for (RocketGuidance.Guided g : RocketGuidance.guided(level)) if (g.rocket() == e && g.lock() != null) locked[0] = true;
            boolean guided = RocketGuidance.guided(level).stream().anyMatch(g -> g.rocket() == e);
            if (burnAt[0] < 0) {
                if (e.isRemoved()) h.fail("rocket ended before it burned out (closest to the husk " + f(e.position().distanceTo(husk.position())) + ")");
                if (Es.thrust(e) <= 0) burnAt[0] = t;
                return;
            }
            int k = t - burnAt[0];
            if (k == 0 && !locked[0]) h.fail("heat seeker locked nothing before burnout");
            if (k >= 2 && guided) h.fail("burned-out rocket is still guided");
            Vec3 v = e.getDeltaMovement();
            double hd = Math.toDegrees(Math.atan2(v.z, v.x));
            if (k == 3) heading[0] = hd;
            if (k > 3 && !e.isRemoved() && Math.abs(hd - heading[0]) > 0.5) {
                h.fail("burned-out rocket still turns: heading " + f(heading[0]) + " -> " + f(hd) + " after " + k + " ticks");
            }
            if (k > 3 && v.y < -0.05) fell[0] = true;
            if (k % 10 == 0) FcsMod.LOG.info("[radar_fcs test] rocket_burnout k {} pos {} vel {} guided {}", k, e.position(), v, guided);
            if (e.isRemoved() || k >= 40) {
                if (k < 4) h.fail("rocket ended right after burnout, nothing checked");
                if (!fell[0] && !e.isRemoved()) h.fail("burned-out rocket is not falling: vel " + v);
                FcsMod.LOG.info("[radar_fcs test] rocket_burnout: falls after burnout at tick {}, course kept {} ticks", burnAt[0], k);
                h.succeed();
            }
        });
    }

    /**
     * Сброс очереди: очередь из 3, а ракета на площадке одна - ушла одна, ракеты кончились. Площадки перезарядили (3
     * ракеты), когда первая долетела: новая очередь - снова полная, все 3 подряд (а не 2 «оставшиеся» прошлой очереди и
     * третья только после них).
     */
    @GameTest(template = ARENA, batch = "rocket_salvo_reset", timeoutTicks = 600)
    public static void rocketSalvoQueueResetsAfterRunningOut(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS) {
            h.succeed();
            return;
        }
        List<NetNoseBlockEntity> noses = salvoSetup(h, st -> {
            st.rocketMode = dev.radarfcs.core.EngageSettings.RocketMode.QUEUE;
            st.rocketQueue = 3;
            st.rocketQueueDelayTicks = 10;
            st.rocketIntervalTicks = 10;
        }, new BlockPos(6, 16, 20));
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(100.5, 14, 30.5), 0, 0));
        if (noses.size() != 1 || noses.get(0).network() == null) {
            h.fail("nose not set up");
            return;
        }
        UUID net = noses.get(0).network();
        if (!(h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(6, 1, 50))) instanceof FireControlBlockEntity fcs)) {
            h.fail("no fire control computer");
            return;
        }
        BlockPos[] pads = {new BlockPos(6, 16, 20), new BlockPos(6, 16, 14), new BlockPos(6, 16, 26)};
        Launches l = new Launches();
        int[] reloadAt = {-1};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            l.tick(h.getLevel(), t);
            // ракеты сети - свои для её вычислителя: автопушка (перехват с CBC Interception) их не сбивает
            for (RocketGuidance.Guided g : RocketGuidance.guided(h.getLevel())) {
                String rid = g.rocket().getUUID().toString();
                var tr = fcs.sensor().get(rid);
                if (tr != null && !tr.friendly) h.fail("the computer treats its network's rocket as hostile");
                for (var ms : fcs.mountStates()) if (rid.equals(ms.targetId)) h.fail("a cannon of the network aims at its own rocket");
            }
            List<int[]> r = l.list();
            if (t % 40 == 0) FcsMod.LOG.info("[radar_fcs test] rocket_reset t {} rockets{} husk alive {}", t, l, husk.isAlive());
            if (reloadAt[0] < 0 && r.size() > 1) h.fail("more than one rocket before the reload:" + l);
            // ракеты кончились; первая долетела - перезарядка: 3 ракеты на площадках
            if (reloadAt[0] < 0 && r.size() == 1 && r.get(0)[1] >= 0 && t >= r.get(0)[0] + 50) {
                reloadAt[0] = t;
                for (BlockPos pad : pads) {
                    BlockPos nose = rocket(h, pad, Direction.EAST, RocketNoses.NET.get());
                    if (h.getLevel().getBlockEntity(h.absolutePos(nose)) instanceof NetNoseBlockEntity be) {
                        be.setNetwork(net);
                        be.apply(NetNoseBlockEntity.Mode.AUTO, -1);
                    }
                }
            }
            if (r.size() >= 4) {
                int[] a = r.get(1), c = r.get(3);
                if (c[0] - a[0] > 40 || (a[1] >= 0 && c[0] >= a[1])) {
                    h.fail("queue after the reload is not a full one (third rocket waited for the first ones):" + l);
                }
                FcsMod.LOG.info("[radar_fcs test] rocket_reset: one rocket, reload, then a full queue of three:{}", l);
                h.succeed();
            } else if (t > 560) {
                h.fail("expected one rocket and then a full queue of three:" + l + ", reload at " + reloadAt[0]);
            }
        });
    }
}
