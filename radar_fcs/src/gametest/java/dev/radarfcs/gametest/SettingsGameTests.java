package dev.radarfcs.gametest;

import static dev.radarfcs.gametest.FcsGameTests.autocannon;
import static dev.radarfcs.gametest.FcsGameTests.countHits;
import static dev.radarfcs.gametest.FcsGameTests.fcs;
import static dev.radarfcs.gametest.FcsGameTests.floor;
import static dev.radarfcs.gametest.FcsGameTests.logEvery;
import static dev.radarfcs.gametest.FcsGameTests.movingTarget;

import dev.radarfcs.FcsMod;
import dev.radarfcs.block.FireControlBlockEntity;
import dev.radarfcs.core.EngageSettings;
import dev.radarfcs.fcs.MountState;
import dev.radarfcs.fcs.Status;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/**
 * Настройки вычислителя в игре: режимы огня (одиночный, очередь), типы целей, сброс статичных и после N выстрелов,
 * приоритет «наиболее дальняя», переключение после N выстрелов. У каждого теста своя партия: вычислитель видит
 * на 80 блоков и иначе стрелял бы по целям соседних тестов.
 */
@GameTestHolder(FcsMod.MODID)
@PrefixGameTestTemplate(false)
public class SettingsGameTests {

    private static final String ARENA = "arena";
    private static final BlockPos MOUNT = new BlockPos(10, 1, 32);
    private static final BlockPos FCS = new BlockPos(6, 1, 28);

    @BeforeBatch(batch = "set_drop4") public static void bD4(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_drop4") public static void aD4(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_drop3") public static void bD3(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_drop3") public static void aD3(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_drop_type") public static void bDt1(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_drop_type") public static void aDt1(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_drop_type2") public static void bDt2(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_drop_type2") public static void aDt2(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_drop_moving") public static void bDm(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_drop_moving") public static void aDm(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_net_priority") public static void bNp(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_net_priority") public static void aNp(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_burst") public static void b1(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_burst") public static void a1(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_stopped") public static void b20(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_stopped") public static void a20(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_single") public static void b2(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_single") public static void a2(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_mounts") public static void b12(ServerLevel l) { FcsGameTests.direct(l); }
    @BeforeBatch(batch = "set_mounts_des") public static void b12d(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_mounts_des") public static void a12d(ServerLevel l) { FcsGameTests.cleanup(l); }
    @net.minecraft.gametest.framework.AfterBatch(batch = "set_mounts") public static void a12(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_speed") public static void b11(ServerLevel l) { FcsGameTests.direct(l); }
    @net.minecraft.gametest.framework.AfterBatch(batch = "set_speed") public static void a11(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_types") public static void b3(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_types") public static void a3(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_static") public static void b4(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_static") public static void a4(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_drop") public static void b5(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_drop") public static void a5(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_priority") public static void b6(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_priority") public static void a6(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_burst_rotary") public static void b8(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_burst_rotary") public static void a8(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_burst_medium") public static void b9(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_burst_medium") public static void a9(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_static_time") public static void b10(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_static_time") public static void a10(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "set_switch") public static void b7(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "set_switch") public static void a7(ServerLevel l) { FcsGameTests.cleanup(l); }

    // ----------------------------------------------------------------- помощники

    /** Изменить настройки вычислителя тем же путём, что и экран настроек. */
    static void configure(FireControlBlockEntity be, Consumer<EngageSettings> change) {
        EngageSettings s = be.settings().copy();
        change.accept(s);
        be.applySettings(s, null);
    }

    /** Цель, которую автопушка не убьёт за время теста. */
    static Mob tough(Mob m) {
        var hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(1000);
        m.setHealth(m.getMaxHealth());
        return m;
    }

    /** Тики, в которые из пушки вылетели снаряды (снаряд впервые замечен у станка). */
    static List<Long> roundTicks(GameTestHelper h, BlockPos mountRel) {
        List<Long> out = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        Vec3 c = h.absoluteVec(Vec3.atCenterOf(mountRel));
        h.onEachTick(() -> {
            for (AbstractCannonProjectile p : h.getLevel().getEntitiesOfClass(AbstractCannonProjectile.class, new AABB(c, c).inflate(160))) {
                if (seen.add(p.getId()) && p.position().distanceTo(c) < FcsGameTests.MUZZLE_ZONE) out.add(h.getTick());
            }
        });
        return out;
    }

    /** Выстрелы, разбитые на очереди: новая очередь - после перерыва больше gap тиков. */
    static List<List<Long>> salvos(List<Long> ticks, long gap) {
        List<List<Long>> out = new ArrayList<>();
        for (long t : ticks) {
            if (out.isEmpty() || t - out.get(out.size() - 1).get(out.get(out.size() - 1).size() - 1) > gap) out.add(new ArrayList<>());
            out.get(out.size() - 1).add(t);
        }
        return out;
    }

    /** Все очереди, кроме последней (она может быть не закончена), - ровно по size выстрелов, перерывы не короче pause. */
    static void checkSalvos(GameTestHelper h, String name, List<Long> ticks, long gap, int size, long pause, int minSalvos) {
        List<List<Long>> g = salvos(ticks, gap);
        FcsMod.LOG.info("[radar_fcs test] {}: rounds at {} -> salvos {}", name, ticks, g);
        if (g.size() < minSalvos) h.fail(name + ": only " + g.size() + " salvos: " + g);
        for (int i = 0; i + 1 < g.size(); i++) {
            List<Long> s = g.get(i);
            if (s.size() != size) h.fail(name + ": salvo " + i + " has " + s.size() + " rounds, expected " + size + ": " + g);
            long br = g.get(i + 1).get(0) - s.get(s.size() - 1);
            if (br < pause) h.fail(name + ": pause after salvo " + i + " is " + br + " ticks, expected >= " + pause + ": " + g);
        }
    }

    // ------------------------------------------------------------------- тесты

    /** Очередь: по 4 выстрела, пауза 40 тиков. */
    @GameTest(template = ARENA, batch = "set_burst", timeoutTicks = 520)
    public static void burstModeFiresBurstsWithPauses(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 128);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> { s.fireMode = EngageSettings.FireMode.BURST; s.burstLength = 4; s.pauseTicks = 40; });
        tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 24.5), 0.15, 16));
        List<Long> rounds = roundTicks(h, MOUNT);
        logEvery(h, be, "set_burst", 40);
        h.runAtTickTime(480, () -> {
            checkSalvos(h, "set_burst", rounds, 25, 4, 40, 4);
            h.succeed();
        });
    }

    /** Очередь роторной пушки CBC Neo Warfare (стреляет каждый тик, пока есть сигнал): по 6 выстрелов, пауза 30 тиков. */
    @GameTest(template = ARENA, batch = "set_burst_rotary", timeoutTicks = 440)
    public static void burstModeRotaryCannon(GameTestHelper h) {
        floor(h);
        if (!FcsGameTests.rotaryCannon(h, MOUNT, Direction.EAST, "bronze", 3, 512)) {
            h.succeed();                                                       // без Neo Warfare тест не применим
            return;
        }
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> { s.fireMode = EngageSettings.FireMode.BURST; s.burstLength = 6; s.pauseTicks = 30; });
        tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 24.5), 0.15, 16));
        List<Long> rounds = roundTicks(h, MOUNT);
        logEvery(h, be, "set_burst_rotary", 40);
        h.runAtTickTime(400, () -> {
            checkSalvos(h, "set_burst_rotary", rounds, 20, 6, 30, 5);
            h.succeed();
        });
    }

    /** Очередь средней пушки CBC Neo Warfare (выстрел по фронту сигнала, автомат заряжания 5 тиков): по 3, пауза 40. */
    @GameTest(template = ARENA, batch = "set_burst_medium", timeoutTicks = 440)
    public static void burstModeMediumCannon(GameTestHelper h) {
        floor(h);
        if (!FcsGameTests.mediumCannon(h, MOUNT, Direction.EAST, "nethersteel", 3)) {
            h.succeed();
            return;
        }
        FcsGameTests.mediumAutoloader(h, MOUNT, 5);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> { s.fireMode = EngageSettings.FireMode.BURST; s.burstLength = 3; s.pauseTicks = 40; });
        tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 24.5), 0.15, 16));
        List<Long> rounds = roundTicks(h, MOUNT);
        logEvery(h, be, "set_burst_medium", 40);
        h.runAtTickTime(400, () -> {
            checkSalvos(h, "set_burst_medium", rounds, 25, 3, 40, 4);
            h.succeed();
        });
    }

    /** Одиночный: по одному выстрелу, пауза 30 тиков. */
    @GameTest(template = ARENA, batch = "set_single", timeoutTicks = 400)
    public static void singleModeFiresOneRoundPerPause(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 64);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> { s.fireMode = EngageSettings.FireMode.SINGLE; s.pauseTicks = 30; });
        tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 24.5), 0.15, 16));
        List<Long> rounds = roundTicks(h, MOUNT);
        logEvery(h, be, "set_single", 40);
        h.runAtTickTime(360, () -> {
            checkSalvos(h, "set_single", rounds, 15, 1, 30, 5);
            h.succeed();
        });
    }

    /**
     * Приоритет вычислителей в сети: первый вычислитель сети получает 1, подключённый позже - 2; пушкой сети управляет
     * главный (1), второй - запасной (у его станка «другой вычислитель»). Номер, заданный игроком, меняет главного:
     * первому - 5, и пушка переходит ко второму (2); автоматически номер игрока не переназначается.
     */
    @GameTest(template = ARENA, batch = "set_net_priority", timeoutTicks = 260)
    public static void computerPriorityPicksMasterInNetwork(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 3, 512);
        FireControlBlockEntity a = fcs(h, FCS);
        BlockPos bPos = new BlockPos(6, 1, 36);
        FireControlBlockEntity[] b = {null};
        tough(movingTarget(h, EntityType.HUSK, new Vec3(34.5, 1, 32.5), 0, 0));
        SettingsGameTests.configure(a, st -> st.setDropStatic(false));
        h.runAtTickTime(30, () -> {                                        // второй вычислитель подключается позже
            b[0] = FcsGameTests.fcsBare(h, bPos);
            SettingsGameTests.configure(b[0], st -> st.setDropStatic(false));
            FcsGameTests.link(h, bPos, Direction.UP, FCS);
        });
        h.runAtTickTime(110, () -> {
            MountState ma = a.mountStates().isEmpty() ? null : a.mountStates().get(0);
            MountState mb = b[0].mountStates().isEmpty() ? null : b[0].mountStates().get(0);
            FcsMod.LOG.info("[radar_fcs test] net_priority: a {} master {} mount {}, b {} master {} mount {}", a.networkPriority(), a.isMaster(),
                    ma == null ? null : ma.status, b[0].networkPriority(), b[0].isMaster(), mb == null ? null : mb.status);
            if (a.networkPriority() != 1 || b[0].networkPriority() != 2) {
                h.fail("priorities: first " + a.networkPriority() + ", second " + b[0].networkPriority() + " (expected 1 and 2)");
            }
            if (!a.isMaster() || b[0].isMaster()) h.fail("master: first " + a.isMaster() + ", second " + b[0].isMaster());
            if (ma == null || mb == null) h.fail("both computers must see the mount");
            if (ma.status == Status.OTHER_FCS || mb.status != Status.OTHER_FCS) h.fail("mount must be controlled by the first computer: "
                    + ma.status + " / " + mb.status);
            a.setNetworkPriority(5);                                        // игрок: первому - 5
        });
        h.runAtTickTime(220, () -> {
            MountState ma = a.mountStates().get(0), mb = b[0].mountStates().get(0);
            FcsMod.LOG.info("[radar_fcs test] net_priority after 5: a {} master {} mount {}, b {} master {} mount {}", a.networkPriority(),
                    a.isMaster(), ma.status, b[0].networkPriority(), b[0].isMaster(), mb.status);
            if (a.networkPriority() != 5) h.fail("player's priority was reassigned: " + a.networkPriority());
            if (a.isMaster() || !b[0].isMaster()) h.fail("master after the change: first " + a.isMaster() + ", second " + b[0].isMaster());
            if (mb.status == Status.OTHER_FCS || ma.status != Status.OTHER_FCS) h.fail("mount must pass to the second computer: "
                    + ma.status + " / " + mb.status);
            h.succeed();
        });
    }

    /**
     * Отзыв игрока: «выстрелил, перезарядился и стреляет, только когда моб сдвинется», «если пушка не заряжена, когда
     * цель взята, - не стреляет, пока не сменишь цель». Настройки по умолчанию (статичные цели сбрасываются).
     * Большая пушка без заряда; хаск идёт, затем встаёт и больше не двигается. Пушку заряжают, когда хаск стоит дольше
     * «времени стояния» (1 с), - выстрел; после выстрела заряжают снова - второй выстрел. Цель, по которой пушка уже
     * работает, за остановку не сбрасывается.
     */
    @GameTest(template = ARENA, batch = "set_stopped", timeoutTicks = 420)
    public static void bigCannonKeepsFiringAtStoppedTarget(GameTestHelper h) {
        floor(h);
        Direction dir = Direction.EAST;
        FcsGameTests.bigCannon(h, MOUNT, dir, 2, 4, false);
        FireControlBlockEntity be = fcs(h, FCS);
        if (!be.settings().dropStatic[EngageSettings.Category.MOBS.ordinal()]) throw new GameTestAssertException("setup: static targets must be dropped by default");
        Mob husk = tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 30.5), 0, 0));
        Vec3 start = h.absoluteVec(new Vec3(40.5, 1, 30.5));
        List<Long> rounds = roundTicks(h, MOUNT);
        long[] loadedAt = {-1, -1};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            // идёт 50 тиков, потом стоит на месте (отдача от попадания его не сдвигает)
            double off = Math.min(t, 50) * 0.12;
            husk.setPos(start.x, start.y, start.z + off);
            husk.setDeltaMovement(Vec3.ZERO);
            MountState m = be.mountStates().isEmpty() ? null : be.mountStates().get(0);
            if (t % 20 == 0 && m != null) FcsMod.LOG.info("[radar_fcs test] stopped_target t {} status {} target {} err {} miss {} tol {} rounds {}", t, m.status,
                    m.targetName, String.format(java.util.Locale.ROOT, "%.3f", m.aimError), String.format(java.util.Locale.ROOT, "%.6f", m.predictedMiss),
                    String.format(java.util.Locale.ROOT, "%.3f", m.tolerance) + " hold " + m.holdReason, rounds);
            if (t == 110) {                                      // хаск стоит 60 тиков; пушка заряжается
                FcsGameTests.loadBigCannon(h, MOUNT, dir, 2);
                loadedAt[0] = t;
            }
            if (loadedAt[1] < 0 && rounds.size() >= 1 && t - rounds.get(0) >= 40) {
                FcsGameTests.loadBigCannon(h, MOUNT, dir, 2);  // перезарядка после выстрела
                loadedAt[1] = t;
            }
            if (rounds.size() >= 2) {
                FcsMod.LOG.info("[radar_fcs test] stopped_target: rounds at {} (loaded at {} and {})", rounds, loadedAt[0], loadedAt[1]);
                h.succeed();
                return;
            }
            if (t == 400) {
                throw new GameTestAssertException("gun did not keep firing at the stopped target: rounds " + rounds + ", loaded at "
                        + loadedAt[0] + " and " + loadedAt[1] + ", status " + (m == null ? null : m.status));
            }
        });
    }

    /**
     * Окно скорости - у каждого типа своё: хаск идёт ~3 м/с; у мобов «от 5 м/с» - не цель (хотя у сущностей окна нет),
     * у сущностей «от 5 м/с», у мобов «от 0,1» - цель, огонь. Старые настройки (общее окно, секунды переключения)
     * переносятся во все типы и в тики.
     */
    @GameTest(template = ARENA, batch = "set_speed", timeoutTicks = 500)
    public static void speedWindowPerCategory(GameTestHelper h) {
        // перенос старого формата
        net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
        old.putDouble("SpeedMin", 7.5);
        old.putDouble("SpeedMax", 40);
        old.putInt("SwitchSeconds", 3);
        EngageSettings mig = dev.radarfcs.fcs.SettingsNbt.read(old);
        for (EngageSettings.Category c : EngageSettings.Category.values()) {
            if (mig.speedMin[c.ordinal()] != 7.5 || mig.speedMax[c.ordinal()] != 40) h.fail("old speed window not applied to " + c);
        }
        if (mig.switchTicks != 60) h.fail("old switch seconds -> " + mig.switchTicks + " ticks");
        EngageSettings rt = new EngageSettings();
        rt.speedMin[EngageSettings.Category.ROCKETS.ordinal()] = 0.3;
        rt.pauseTicks = 2;
        rt = dev.radarfcs.fcs.SettingsNbt.read(dev.radarfcs.fcs.SettingsNbt.write(rt));
        if (rt.speedMin[EngageSettings.Category.ROCKETS.ordinal()] != 0.3 || rt.speedMin[0] != 0 || rt.pauseTicks != 2) {
            h.fail("per-category speed window not saved");
        }

        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 64);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> s.speedMin[EngageSettings.Category.MOBS.ordinal()] = 5);
        // без разворота за время теста (на развороте оценка скорости на миг скачет)
        tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 8.5), 0.15, 48));
        List<Long> rounds = roundTicks(h, MOUNT);
        logEvery(h, be, "set_speed", 40);
        h.runAtTickTime(150, () -> {
            if (!rounds.isEmpty()) h.fail("fired at a mob slower than the mob speed window: " + rounds);
            if (be.sensor().all().isEmpty()) h.fail("target was not seen at all");
            configure(be, s -> {
                s.speedMin[EngageSettings.Category.MOBS.ordinal()] = 0.1;
                s.speedMin[EngageSettings.Category.ENTITIES.ordinal()] = 5;
            });
        });
        h.succeedWhen(() -> {
            if (h.getTick() <= 150 || rounds.isEmpty()) throw new GameTestAssertException("no fire after lowering the mob speed window yet");
        });
    }

    /**
     * Свои цели пушек: у вычислителя сущности выключены; автопушке A разрешены только мобы, автопушке B - только
     * сущности (уровень 5). A ведёт хаска и никогда лодку, B - лодку и никогда хаска. Настройки пушек сохраняются.
     */
    @GameTest(template = ARENA, batch = "set_mounts", timeoutTicks = 400)
    public static void perMountTargets(GameTestHelper h) {
        floor(h);
        BlockPos mountB = new BlockPos(10, 1, 22);
        autocannon(h, MOUNT, Direction.EAST, 4, 64);
        autocannon(h, mountB, Direction.EAST, 4, 64);
        FireControlBlockEntity be = fcs(h, FCS);
        long keyA = h.absolutePos(MOUNT).asLong(), keyB = h.absolutePos(mountB).asLong();
        int mobs = EngageSettings.Category.MOBS.ordinal(), ent = EngageSettings.Category.ENTITIES.ordinal();
        configure(be, s -> {
            s.enabled[ent] = false;
            dev.radarfcs.core.MountTargets a = dev.radarfcs.core.MountTargets.from(s);
            a.enabled[ent] = false;
            s.mountTargets.put(keyA, a);
            dev.radarfcs.core.MountTargets b = dev.radarfcs.core.MountTargets.from(s);
            b.enabled[mobs] = false;
            b.enabled[ent] = true;
            b.level[ent] = 5;
            s.mountTargets.put(keyB, b);
        });
        var saved = dev.radarfcs.fcs.SettingsNbt.read(dev.radarfcs.fcs.SettingsNbt.write(be.settings()));
        if (saved.mountTargets.size() != 2 || !saved.mountTargets.get(keyB).enabled[ent] || saved.mountTargets.get(keyB).level[ent] != 5) {
            h.fail("mount targets not saved");
        }
        Mob husk = tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 40.5), 0.12, 12));
        net.minecraft.world.entity.vehicle.Boat boat = new net.minecraft.world.entity.vehicle.Boat(EntityType.BOAT, h.getLevel());
        Vec3 start = h.absoluteVec(new Vec3(40.5, 1, 10.5));
        boat.setPos(start);
        h.getLevel().addFreshEntity(boat);
        java.util.concurrent.atomic.AtomicInteger tick = new java.util.concurrent.atomic.AtomicInteger();
        h.onEachTick(() -> {
            if (!boat.isAlive()) return;
            double off = (tick.getAndIncrement() % 100) * 0.12;
            boat.setPos(start.x, start.y, start.z + off);
            boat.setDeltaMovement(Vec3.ZERO);
        });
        String huskId = husk.getUUID().toString(), boatId = boat.getUUID().toString();
        java.util.Set<String> aTargets = new java.util.HashSet<>(), bTargets = new java.util.HashSet<>();
        logEvery(h, be, "set_mounts", 40);
        h.onEachTick(() -> {
            for (dev.radarfcs.fcs.MountState m : be.mountStates()) {
                if (m.targetId == null) continue;
                if (m.pos.asLong() == keyA) aTargets.add(m.targetId);
                if (m.pos.asLong() == keyB) bTargets.add(m.targetId);
            }
            if (aTargets.contains(boatId)) throw new GameTestAssertException("cannon A (mobs only) aimed at the boat");
            if (bTargets.contains(huskId)) throw new GameTestAssertException("cannon B (entities only) aimed at the husk");
        });
        h.succeedWhen(() -> {
            if (!aTargets.contains(huskId)) throw new GameTestAssertException("cannon A has not taken the husk yet");
            if (!bTargets.contains(boatId)) throw new GameTestAssertException("cannon B has not taken the boat yet");
        });
    }

    /**
     * Назначенная вручную цель и свои цели пушек: на мониторе назначен хаск. Автопушке A со своими целями мобы не
     * разрешены (только сущности) - она хаска не берёт никогда, даже назначенного; автопушка B без своих целей берёт
     * назначенного хаска, как раньше.
     */
    @GameTest(template = ARENA, batch = "set_mounts_des", timeoutTicks = 400)
    public static void designatedTargetRespectsOwnTargets(GameTestHelper h) {
        floor(h);
        BlockPos mountB = new BlockPos(10, 1, 22);
        autocannon(h, MOUNT, Direction.EAST, 4, 64);
        autocannon(h, mountB, Direction.EAST, 4, 64);
        FireControlBlockEntity be = fcs(h, FCS);
        long keyA = h.absolutePos(MOUNT).asLong(), keyB = h.absolutePos(mountB).asLong();
        int mobs = EngageSettings.Category.MOBS.ordinal(), ent = EngageSettings.Category.ENTITIES.ordinal();
        configure(be, s -> {
            dev.radarfcs.core.MountTargets a = dev.radarfcs.core.MountTargets.from(s);
            a.enabled[mobs] = false;
            a.enabled[ent] = true;
            s.mountTargets.put(keyA, a);
        });
        // монитор 2x2 в сети вычислителя: на нём назначается хаск
        var monState = dev.radarfcs.registry.FcsRegistry.RADAR_MONITOR.get().defaultBlockState()
                .setValue(dev.radarfcs.block.RadarMonitorBlock.FACING, Direction.SOUTH);
        for (int x = 2; x <= 3; x++) for (int y = 2; y <= 3; y++) {
            h.setBlock(new BlockPos(x, y, 44), monState);
            FcsGameTests.CREATED.add(h.absolutePos(new BlockPos(x, y, 44)));
        }
        FcsGameTests.link(h, new BlockPos(3, 3, 44), Direction.UP, FCS);
        Mob husk = tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 30.5), 0.12, 10));
        String huskId = husk.getUUID().toString();
        int[] designatedAt = {-1};
        boolean[] bTook = {false};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (!(h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(2, 2, 44))) instanceof dev.radarfcs.block.RadarMonitorBlockEntity mon)) {
                h.fail("monitor missing");
                return;
            }
            long now = h.getLevel().getGameTime();
            if (!husk.getUUID().equals(mon.master().localDesignation(now))) {
                if (!mon.master().designateTracked(husk.getUUID(), null) && t > 200) h.fail("monitor does not see the husk to designate it");
                return;
            }
            if (designatedAt[0] < 0) designatedAt[0] = t;
            for (MountState m : be.mountStates()) {
                if (m.pos.asLong() == keyA && huskId.equals(m.targetId)) h.fail("cannon A (own targets: entities only) took the designated husk");
                if (m.pos.asLong() == keyB && huskId.equals(m.targetId)) bTook[0] = true;
            }
            if (bTook[0] && t >= designatedAt[0] + 80) {
                FcsMod.LOG.info("[radar_fcs test] set_mounts_des: designated husk - cannon B (common targets) engages, cannon A (own targets without mobs) never");
                h.succeed();
            } else if (t > 380) {
                h.fail("cannon B (common targets) did not take the designated husk");
            }
        });
    }

    /** Мобы выключены в типах целей - огня нет; включили - огонь. */
    @GameTest(template = ARENA, batch = "set_types", timeoutTicks = 500)
    public static void disabledTargetTypeIsIgnored(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 64);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> s.enabled[EngageSettings.Category.MOBS.ordinal()] = false);
        tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 24.5), 0.15, 16));
        List<Long> rounds = roundTicks(h, MOUNT);
        logEvery(h, be, "set_types", 40);
        h.runAtTickTime(150, () -> {
            if (!rounds.isEmpty()) h.fail("fired at a disabled target type: " + rounds);
            if (!be.sensor().active().isEmpty()) h.fail("disabled target type is active");
            if (be.sensor().all().isEmpty()) h.fail("target was not seen at all");
            configure(be, s -> s.enabled[EngageSettings.Category.MOBS.ordinal()] = true);
        });
        h.succeedWhen(() -> {
            if (h.getTick() <= 150 || rounds.isEmpty()) throw new GameTestAssertException("no fire after enabling mobs yet");
        });
    }

    /** «Сбрасывать статичные» выключено - огонь по стоящей цели (по умолчанию её не трогают, см. stationaryTargetIgnored). */
    @GameTest(template = ARENA, batch = "set_static", timeoutTicks = 400)
    public static void staticTargetEngagedWhenAllowed(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 64);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> s.setDropStatic(false));
        Mob husk = tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 32.5), 0, 0));
        AtomicInteger hits = countHits(h, husk);
        logEvery(h, be, "set_static", 40);
        h.succeedWhen(() -> {
            if (hits.get() == 0) throw new GameTestAssertException("static target not hit yet");
        });
    }

    /**
     * «Сбрасывать движущиеся цели» (статичные - не сбрасывать): идущий хаск - не цель, стоящий - цель. Снаряды
     * этой настройкой не сбрасываются - см. {@code InterceptGameTests.interceptSettingDropMoving}.
     */
    @GameTest(template = ARENA, batch = "set_drop_moving", timeoutTicks = 300)
    public static void dropMovingSkipsMovingMob(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 128);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> { s.setDropMoving(true); s.setDropStatic(false); });
        Mob walking = tough(movingTarget(h, EntityType.HUSK, new Vec3(36.5, 1, 24.5), 0.15, 12));
        Mob standing = tough(movingTarget(h, EntityType.HUSK, new Vec3(44.5, 1, 38.5), 0, 0));
        AtomicInteger hitsWalking = countHits(h, walking), hitsStanding = countHits(h, standing), onWalking = new AtomicInteger();
        h.onEachTick(() -> {
            for (MountState m : be.mountStates()) if (walking.getUUID().toString().equals(m.targetId)) onWalking.incrementAndGet();
        });
        logEvery(h, be, "set_drop_moving", 40);
        h.runAtTickTime(280, () -> {
            FcsMod.LOG.info("[radar_fcs test] set_drop_moving: hits walking {}, standing {}, ticks on the walking one {}", hitsWalking.get(),
                    hitsStanding.get(), onWalking.get());
            if (onWalking.get() > 0 || hitsWalking.get() > 0) h.fail("moving target engaged: " + onWalking.get() + " ticks, " + hitsWalking.get() + " hits");
            if (hitsStanding.get() == 0) h.fail("standing target not hit");
            h.succeed();
        });
    }

    /**
     * «Сброс после N выстрелов» (N = 3): пушка отстреливает 3 выстрела по цели и уходит на следующую; прежняя цель
     * не сбрасывается, а становится последней в своей группе - пушка ходит по кругу между двумя хасками.
     */
    @GameTest(template = ARENA, batch = "set_drop", timeoutTicks = 400)
    public static void targetDemotedAfterShots(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 128);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> s.setDropAfterShots(3));
        Mob a = tough(movingTarget(h, EntityType.HUSK, new Vec3(36.5, 1, 22.5), 0.15, 8));
        Mob b = tough(movingTarget(h, EntityType.HUSK, new Vec3(44.5, 1, 38.5), 0.15, 8));
        AtomicInteger hitsA = countHits(h, a), hitsB = countHits(h, b), switches = new AtomicInteger();
        List<Long> rounds = roundTicks(h, MOUNT);
        String[] last = {null};
        List<Integer> stint = new ArrayList<>();                         // выстрелов по цели между сменами
        int[] roundsAtSwitch = {0};
        h.onEachTick(() -> {
            for (MountState m : be.mountStates()) {
                if (m.targetId != null && !m.targetId.equals(last[0])) {
                    if (last[0] != null) {
                        switches.incrementAndGet();
                        stint.add(rounds.size() - roundsAtSwitch[0]);
                    }
                    roundsAtSwitch[0] = rounds.size();
                    last[0] = m.targetId;
                }
            }
        });
        logEvery(h, be, "set_drop", 40);
        h.runAtTickTime(380, () -> {
            boolean bothActive = be.sensor().active().stream().filter(t -> t.id.equals(a.getUUID().toString()) || t.id.equals(b.getUUID().toString())).count() == 2;
            FcsMod.LOG.info("[radar_fcs test] set_drop: switches {}, rounds per stint {}, hits {}/{}, both still targets {}", switches.get(), stint,
                    hitsA.get(), hitsB.get(), bothActive);
            if (switches.get() < 4) h.fail("gun did not alternate targets after 3 shots: " + switches.get() + " switches, stints " + stint);
            for (int n : stint.subList(Math.min(1, stint.size()), stint.size())) if (n > 4) h.fail("more than 3 shots before switching: " + stint);
            if (hitsA.get() == 0 || hitsB.get() == 0) h.fail("hits " + hitsA.get() + "/" + hitsB.get());
            if (!bothActive) h.fail("a target shot at was dropped (it must stay a target)");
            h.succeed();
        });
    }

    /**
     * «Сброс после N выстрелов» по единственной цели, две пушки: цель понижается для обеих, но других целей нет - обе
     * возвращаются к ней; цель не сбрасывается, огонь продолжается.
     */
    @GameTest(template = ARENA, batch = "set_drop2", timeoutTicks = 400)
    public static void dropAfterShotsPerGun(GameTestHelper h) {
        floor(h);
        BlockPos m2 = new BlockPos(10, 1, 40);
        autocannon(h, MOUNT, Direction.EAST, 4, 64);
        autocannon(h, m2, Direction.EAST, 4, 64);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> s.setDropAfterShots(5));
        Mob husk = tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 24.5), 0.15, 16));
        java.util.Map<BlockPos, Integer> shots = new java.util.HashMap<>();
        h.onEachTick(() -> {
            for (MountState m : be.mountStates()) shots.put(m.pos, m.shotsFired);
        });
        logEvery(h, be, "set_drop2", 40);
        h.runAtTickTime(360, () -> {
            boolean active = be.sensor().get(husk.getUUID().toString()) != null
                    && be.sensor().active().stream().anyMatch(t -> t.id.equals(husk.getUUID().toString()));
            FcsMod.LOG.info("[radar_fcs test] set_drop2: shots per gun {}, still a target {}", shots.values(), active);
            if (shots.size() != 2) h.fail("expected 2 guns, got " + shots);
            for (int n : shots.values()) if (n <= 5) h.fail("each gun must come back to the only target after 5 shots: " + shots.values());
            if (!active) h.fail("the only target was dropped");
            h.succeed();
        });
    }

    /**
     * Приоритеты общие для всех пушек: две пушки, два хаска, сброс после 3 выстрелов. Отстреляв 3 выстрела, любая
     * пушка понижает цель для всех - обе уходят на другую цель вместе (а не каждая по своему счёту).
     */
    @GameTest(template = ARENA, batch = "set_drop4", timeoutTicks = 400)
    public static void demotionSharedByAllGuns(GameTestHelper h) {
        floor(h);
        BlockPos m2 = new BlockPos(10, 1, 40);
        autocannon(h, MOUNT, Direction.EAST, 4, 128);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> s.setDropAfterShots(3));
        // вторая пушка подключается позже: при своём счёте у каждой она меняла бы цели не в такт с первой
        h.runAtTickTime(57, () -> {
            autocannon(h, m2, Direction.EAST, 4, 128);
            FcsGameTests.linkMount(h, m2, FCS);
        });
        Mob a = tough(movingTarget(h, EntityType.HUSK, new Vec3(36.5, 1, 26.5), 0.15, 8));
        Mob b = tough(movingTarget(h, EntityType.HUSK, new Vec3(44.5, 1, 44.5), 0.15, 8));
        AtomicInteger both = new AtomicInteger(), together = new AtomicInteger(), switches = new AtomicInteger();
        String[] last = {null};
        h.onEachTick(() -> {
            List<MountState> ms = be.mountStates();
            if (ms.size() < 2 || ms.get(0).targetId == null || ms.get(1).targetId == null) return;
            both.incrementAndGet();
            if (ms.get(0).targetId.equals(ms.get(1).targetId)) together.incrementAndGet();
            if (!ms.get(0).targetId.equals(last[0])) {
                if (last[0] != null) switches.incrementAndGet();
                last[0] = ms.get(0).targetId;
            }
        });
        logEvery(h, be, "set_drop4", 40);
        h.runAtTickTime(380, () -> {
            boolean bothActive = be.sensor().active().stream().filter(t -> t.id.equals(a.getUUID().toString()) || t.id.equals(b.getUUID().toString())).count() == 2;
            FcsMod.LOG.info("[radar_fcs test] set_drop4: ticks with both guns on targets {}, on the same target {}, switches {}, both still targets {}",
                    both.get(), together.get(), switches.get(), bothActive);
            if (switches.get() < 4) h.fail("guns did not move on after 3 shots: " + switches.get() + " switches");
            if (together.get() < both.get() * 0.8) h.fail("priorities are not shared: same target in only " + together.get() + " of " + both.get() + " ticks");
            if (!bothActive) h.fail("a target shot at was dropped");
            h.succeed();
        });
    }

    /**
     * Понижённая цель остаётся выше целей более низкого уровня: два хаска (мобы, уровень 4) и лодка (сущности,
     * уровень 1), сброс после 3 выстрелов - пушка ходит между хасками, лодку не берёт.
     */
    @GameTest(template = ARENA, batch = "set_drop3", timeoutTicks = 400)
    public static void demotedTargetStaysAboveLowerGroups(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 128);
        FireControlBlockEntity be = fcs(h, FCS);
        int mobs = EngageSettings.Category.MOBS.ordinal(), ent = EngageSettings.Category.ENTITIES.ordinal();
        configure(be, s -> {
            s.setDropAfterShots(3);
            s.enabled[ent] = true;
            s.level[ent] = 1;
            s.level[mobs] = 4;
            s.setDropStatic(false);
        });
        Mob a = tough(movingTarget(h, EntityType.HUSK, new Vec3(36.5, 1, 22.5), 0.15, 8));
        Mob b = tough(movingTarget(h, EntityType.HUSK, new Vec3(44.5, 1, 38.5), 0.15, 8));
        net.minecraft.world.entity.vehicle.Boat boat = new net.minecraft.world.entity.vehicle.Boat(EntityType.BOAT, h.getLevel());
        boat.setPos(h.absoluteVec(new Vec3(30.5, 1, 32.5)));
        h.getLevel().addFreshEntity(boat);
        String boatId = boat.getUUID().toString();
        Set<String> engaged = new HashSet<>();
        AtomicInteger onBoat = new AtomicInteger();
        h.onEachTick(() -> {
            for (MountState m : be.mountStates()) {
                if (m.targetId == null) continue;
                engaged.add(m.targetId);
                if (m.targetId.equals(boatId)) onBoat.incrementAndGet();
            }
        });
        logEvery(h, be, "set_drop3", 40);
        h.runAtTickTime(360, () -> {
            boolean boatTracked = be.sensor().active().stream().anyMatch(t -> t.id.equals(boatId));
            FcsMod.LOG.info("[radar_fcs test] set_drop3: engaged {} targets, ticks on the boat {}, boat tracked {}", engaged.size(), onBoat.get(), boatTracked);
            if (!engaged.contains(a.getUUID().toString()) || !engaged.contains(b.getUUID().toString())) h.fail("gun did not alternate between the husks");
            if (!boatTracked) h.fail("setup: the boat must be a target (lower level)");
            if (onBoat.get() > 0) h.fail("demoted husks fell below the lower-level boat: " + onBoat.get() + " ticks on it");
            h.succeed();
        });
    }

    /**
     * Сброс у каждого типа свой: стоящие мобы сбрасываются, стоящие сущности (лодка) - нет; пушка берёт только лодку, а
     * разбив её, стоящего хаска не трогает, хотя он остаётся единственной целью.
     */
    @GameTest(template = ARENA, batch = "set_drop_type", timeoutTicks = 300)
    public static void dropStaticPerTypeKeepsEntities(GameTestHelper h) {
        dropStaticPerType(h, true, "set_drop_type1");
    }

    /** То же наоборот: стоящие сущности сбрасываются, стоящие мобы - нет; пушка берёт только хаска. */
    @GameTest(template = ARENA, batch = "set_drop_type2", timeoutTicks = 300)
    public static void dropStaticPerTypeKeepsMobs(GameTestHelper h) {
        dropStaticPerType(h, false, "set_drop_type2");
    }

    private static void dropStaticPerType(GameTestHelper h, boolean dropMobs, String tag) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 128);
        FireControlBlockEntity be = fcs(h, FCS);
        int mobs = EngageSettings.Category.MOBS.ordinal(), ent = EngageSettings.Category.ENTITIES.ordinal();
        configure(be, s -> {
            s.enabled[ent] = true;
            s.level[ent] = 1;
            s.level[mobs] = 1;
            s.dropStatic[mobs] = dropMobs;
            s.dropStatic[ent] = !dropMobs;
        });
        Mob husk = tough(movingTarget(h, EntityType.HUSK, new Vec3(40.5, 1, 30.5), 0, 0));
        net.minecraft.world.entity.vehicle.Boat boat = new net.minecraft.world.entity.vehicle.Boat(EntityType.BOAT, h.getLevel());
        boat.setPos(h.absoluteVec(new Vec3(36.5, 1, 26.5)));
        h.getLevel().addFreshEntity(boat);
        String keep = dropMobs ? boat.getUUID().toString() : husk.getUUID().toString();
        String drop = dropMobs ? husk.getUUID().toString() : boat.getUUID().toString();
        AtomicInteger onKeep = new AtomicInteger(), onDrop = new AtomicInteger();
        h.onEachTick(() -> {
            for (MountState m : be.mountStates()) {
                if (keep.equals(m.targetId)) onKeep.incrementAndGet();
                if (drop.equals(m.targetId)) onDrop.incrementAndGet();
            }
        });
        logEvery(h, be, tag, 40);
        h.runAtTickTime(200, () -> {
            boolean dropTracked = be.sensor().active().stream().anyMatch(t -> t.id.equals(drop));
            FcsMod.LOG.info("[radar_fcs test] {}: ticks on the kept type {}, on the dropped type {}, dropped one active {}",
                    tag, onKeep.get(), onDrop.get(), dropTracked);
            // лодку разбивает первое же попадание - дальше стоящий хаск остаётся единственной целью и всё равно не берётся
            if (onKeep.get() == 0) h.fail("gun did not engage the static target of the type that is not dropped");
            if (onDrop.get() > 0 || dropTracked) h.fail("static target of the dropped type was engaged: " + onDrop.get() + " ticks");
            h.succeed();
        });
    }

    /** Старые настройки сброса (одна на все типы, до 1.5) переносятся на каждый тип; новые - сохраняются по типам. */
    @GameTest(template = ARENA, batch = "set_drop_nbt", timeoutTicks = 20)
    public static void dropSettingsNbtPerTypeAndMigration(GameTestHelper h) {
        int ships = EngageSettings.Category.SHIPS.ordinal(), mobs = EngageSettings.Category.MOBS.ordinal(),
                ent = EngageSettings.Category.ENTITIES.ordinal(), shells = EngageSettings.Category.SHELLS.ordinal();
        net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
        old.putBoolean("DropStatic", true);
        old.putInt("StaticTicks", 40);
        old.putBoolean("DropMoving", true);
        old.putInt("DropShots", 4);
        EngageSettings o = dev.radarfcs.fcs.SettingsNbt.read(old);
        if (o.dropStatic[ships] || !o.dropStatic[mobs] || !o.dropStatic[ent] || o.dropStatic[shells])
            h.fail("old drop-static not migrated: " + java.util.Arrays.toString(o.dropStatic));
        if (!o.dropMoving[mobs] || o.dropMoving[shells] || o.staticTicks[ent] != 40 || o.dropAfterShots[shells] != 4)
            h.fail("old drop settings not migrated");
        EngageSettings n = new EngageSettings();
        n.dropStatic[mobs] = false;
        n.dropMoving[ent] = true;
        n.staticTicks[mobs] = 60;
        n.dropAfterShots[shells] = 2;
        EngageSettings r = dev.radarfcs.fcs.SettingsNbt.read(dev.radarfcs.fcs.SettingsNbt.write(n));
        if (r.dropStatic[mobs] || !r.dropStatic[ent] || !r.dropMoving[ent] || r.dropMoving[mobs]
                || r.staticTicks[mobs] != 60 || r.staticTicks[ent] != 20 || r.dropAfterShots[shells] != 2 || r.dropAfterShots[mobs] != 0)
            h.fail("per-type drop settings not saved");
        h.succeed();
    }

    /** Приоритет «наиболее дальняя»: пушка держит дальнюю цель, ближнюю не трогает. */
    @GameTest(template = ARENA, batch = "set_priority", timeoutTicks = 400)
    public static void farthestPriorityPicksFarTarget(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 64);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> s.priority = EngageSettings.Priority.FARTHEST);
        Mob near = tough(movingTarget(h, EntityType.HUSK, new Vec3(26.5, 1, 42.5), 0.15, 6));
        Mob far = tough(movingTarget(h, EntityType.HUSK, new Vec3(46.5, 1, 20.5), 0.15, 10));
        AtomicInteger nearHits = countHits(h, near), farHits = countHits(h, far);
        // ближнюю можно брать, только пока дальняя не годится (манекен на развороте на пару тиков стоит - статичная)
        String nearId = near.getUUID().toString(), farId = far.getUUID().toString();
        AtomicInteger violations = new AtomicInteger(), nearTicks = new AtomicInteger();
        long[] farActiveSince = {Long.MAX_VALUE};
        h.onEachTick(() -> {
            boolean farActive = false;
            for (var t : be.sensor().active()) if (t.id.equals(farId)) farActive = true;
            if (!farActive) farActiveSince[0] = Long.MAX_VALUE;
            else if (farActiveSince[0] == Long.MAX_VALUE) farActiveSince[0] = h.getTick();
            for (MountState m : be.mountStates()) {
                if (!nearId.equals(m.targetId)) continue;
                nearTicks.incrementAndGet();
                if (h.getTick() - farActiveSince[0] > 3) violations.incrementAndGet();
            }
        });
        logEvery(h, be, "set_priority", 40);
        h.runAtTickTime(300, () -> {
            FcsMod.LOG.info("[radar_fcs test] set_priority: far hits {}, near hits {}, near targeted {} ticks ({} while far was available)",
                    farHits.get(), nearHits.get(), nearTicks.get(), violations.get());
            if (farHits.get() == 0) h.fail("far target not hit");
            if (violations.get() > 0) h.fail("mount aimed at the near target while the far one was available");
            h.succeed();
        });
    }

    /**
     * Время стояния до сброса (1 с по умолчанию): цель остановилась на 8 тиков - остаётся целью. Встала надолго, а
     * пушка по ней работает - остаётся (пушка её добивает, 1.5-beta); огонь остановили («не стрелять») - стоящая цель
     * сброшена. Движение: 60 тиков вперёд, 8 стоит, 60 вперёд, дальше стоит; «не стрелять» - на 180 тике.
     */
    @GameTest(template = ARENA, batch = "set_static_time", timeoutTicks = 300)
    public static void briefStopIsNotStatic(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 64);
        FireControlBlockEntity be = fcs(h, FCS);
        Mob husk = tough(h.spawn(EntityType.HUSK, new Vec3(40.5, 1, 22.5)));
        husk.setNoAi(true);
        Vec3 start = h.absoluteVec(new Vec3(40.5, 1, 22.5));
        String id = husk.getUUID().toString();
        net.minecraft.world.entity.player.Player op = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        AtomicInteger lostOnBriefStop = new AtomicInteger(), lostWhileEngaged = new AtomicInteger(), keptWhenHeld = new AtomicInteger(),
                activeTicks = new AtomicInteger();
        h.onEachTick(() -> {
            long t = h.getTick();
            double moved = t < 60 ? t : t < 68 ? 60 : t < 128 ? t - 8 : 120;
            husk.setPos(start.x, start.y, start.z + 0.15 * moved);
            husk.setDeltaMovement(Vec3.ZERO);
            if (t == 180) be.toggleHold(op);                                // огонь остановлен
            boolean active = false;
            for (var tr : be.sensor().active()) if (tr.id.equals(id)) active = true;
            if (active) activeTicks.incrementAndGet();
            if (t >= 45 && t < 128 && !active) lostOnBriefStop.incrementAndGet();
            if (t >= 128 && t < 180 && !active) lostWhileEngaged.incrementAndGet();
            if (t >= 225 && active) keptWhenHeld.incrementAndGet();
        });
        logEvery(h, be, "set_static_time", 20);
        h.runAtTickTime(280, () -> {
            FcsMod.LOG.info("[radar_fcs test] set_static_time: active {} ticks, lost during brief stop {}, lost while engaged {}, "
                    + "active when parked and held {}", activeTicks.get(), lostOnBriefStop.get(), lostWhileEngaged.get(), keptWhenHeld.get());
            if (lostOnBriefStop.get() > 0) h.fail("target dropped during a brief stop for " + lostOnBriefStop.get() + " ticks");
            if (lostWhileEngaged.get() > 0) h.fail("parked target dropped while the gun engages it, for " + lostWhileEngaged.get() + " ticks");
            if (keptWhenHeld.get() > 0) h.fail("parked target still active with fire held, for " + keptWhenHeld.get() + " ticks");
            h.succeed();
        });
    }

    /** Переключение после 3 выстрелов: огонь ходит между двумя целями, обе получают попадания. */
    @GameTest(template = ARENA, batch = "set_switch", timeoutTicks = 600)
    public static void switchAfterShotsAlternatesTargets(GameTestHelper h) {
        floor(h);
        autocannon(h, MOUNT, Direction.EAST, 4, 128);
        FireControlBlockEntity be = fcs(h, FCS);
        configure(be, s -> { s.switchMode = EngageSettings.SwitchMode.AFTER_SHOTS; s.switchShots = 3; });
        Mob a = tough(movingTarget(h, EntityType.HUSK, new Vec3(36.5, 1, 22.5), 0.15, 8));
        Mob b = tough(movingTarget(h, EntityType.HUSK, new Vec3(44.5, 1, 38.5), 0.15, 8));
        AtomicInteger hitsA = countHits(h, a), hitsB = countHits(h, b);
        AtomicInteger switches = new AtomicInteger();
        String[] last = {null};
        h.onEachTick(() -> {
            for (MountState m : be.mountStates()) {
                if (m.targetId != null && !m.targetId.equals(last[0])) {
                    if (last[0] != null) switches.incrementAndGet();
                    last[0] = m.targetId;
                }
            }
        });
        logEvery(h, be, "set_switch", 40);
        h.succeedWhen(() -> {
            if (switches.get() < 4 || hitsA.get() == 0 || hitsB.get() == 0) {
                throw new GameTestAssertException("switches " + switches.get() + ", hits " + hitsA.get() + "/" + hitsB.get());
            }
            FcsMod.LOG.info("[radar_fcs test] set_switch: switches {}, hits {}/{}", switches.get(), hitsA.get(), hitsB.get());
        });
    }
}
