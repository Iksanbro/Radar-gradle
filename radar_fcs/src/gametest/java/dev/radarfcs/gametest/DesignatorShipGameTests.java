package dev.radarfcs.gametest;

import dev.radarfcs.FcsMod;
import dev.radarfcs.block.FireControlBlockEntity;
import dev.radarfcs.block.RadarMonitorBlock;
import dev.radarfcs.block.RadarMonitorBlockEntity;
import dev.radarfcs.compat.Mods;
import dev.radarfcs.compat.SableCompat;
import dev.radarfcs.compat.rocket.NetNoseBlockEntity;
import dev.radarfcs.compat.rocket.RocketGuidance;
import dev.radarfcs.compat.rocket.RocketNoses;
import dev.radarfcs.core.Track;
import dev.radarfcs.fcs.MountState;
import dev.radarfcs.item.LaserDesignatorItem;
import dev.radarfcs.registry.FcsRegistry;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/**
 * Лазерный целеуказатель по кораблю Sable: ткнули в блок на краю длинного корабля - пушки и ракеты сети целятся в этот
 * блок, а не в центр корабля. Точка хранится в координатах плота корабля и переводится в мир по его позе каждый тик.
 */
@GameTestHolder(FcsMod.MODID)
@PrefixGameTestTemplate(false)
public class DesignatorShipGameTests {
    private static final String ARENA = "arena";

    @BeforeBatch(batch = "designator_ship_guns") public static void b1(ServerLevel l) { FcsGameTests.direct(l, 160); }
    @AfterBatch(batch = "designator_ship_guns") public static void a1(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "designator_ship_rocket") public static void b2(ServerLevel l) { FcsGameTests.direct(l, 200); RocketGameTests.clearRockets(l); }
    @AfterBatch(batch = "designator_ship_rocket") public static void a2(ServerLevel l) { FcsGameTests.cleanup(l); }

    /**
     * Пушки: неподвижный корабль - брус 1x2x12 вдоль оси z. Целеуказателем ткнули в торец (крайний блок, 5.5 блока от
     * центра): назначение монитора - с точкой на корабле, трек вычислителя - в этой точке, автопушка бьёт в неё (снаряды
     * приходят к отмеченному блоку, к другому концу корабля - ни один).
     */
    @GameTest(template = ARENA, batch = "designator_ship_guns", timeoutTicks = 500)
    public static void designatorPointOnShipAimsGuns(GameTestHelper h) {
        if (!ModList.get().isLoaded("sable")) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        BlockPos fcsPos = new BlockPos(6, 1, 30), mount = new BlockPos(10, 1, 30);
        FcsGameTests.autocannon(h, mount, Direction.EAST, 4, 64);
        FireControlBlockEntity fcs = FcsGameTests.fcs(h, fcsPos);
        RadarMonitorBlockEntity[] mon = {monitor(h, fcsPos)};
        // брус корабля: x 46, y 6..7, z 20..31; отмечаем крайний блок (46, 6, 31) с торца (с юга)
        for (int z = 20; z <= 31; z++) for (int y = 6; y <= 7; y++) h.setBlock(new BlockPos(46, y, z), Blocks.IRON_BLOCK.defaultBlockState());
        Object sub = SableTestSupport.staticSub(h, new BlockPos(46, 6, 20), new BlockPos(46, 7, 31));
        UUID shipId = SableTestSupport.subId(sub);
        Vec3 farEnd = h.absoluteVec(new Vec3(46.5, 6.5, 20.5));
        Player p = h.makeMockPlayer(GameType.CREATIVE);
        ItemStack stack = new ItemStack(FcsRegistry.LASER_DESIGNATOR.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        LaserDesignatorItem item = FcsRegistry.LASER_DESIGNATOR.get();
        Vec3 eye = h.absoluteVec(new Vec3(46.5, 6.5, 42.5)), look = h.absoluteVec(new Vec3(46.5, 6.5, 32.0));
        AtomicInteger phase = new AtomicInteger();
        Vec3[] point = {null};
        Map<Integer, Vec3> last = new HashMap<>();
        Set<Integer> nearPoint = new HashSet<>(), nearFar = new HashSet<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            long now = level.getGameTime();
            RadarMonitorBlockEntity m = mon[0].master();
            switch (phase.get()) {
                case 0 -> {
                    if (t < 5) return;
                    bind(h, p, item, new BlockPos(2, 3, 44));
                    phase.set(1);
                }
                case 1 -> {                                                     // ткнуть в торец корабля
                    lookAt(p, eye, look);
                    fire(h, p, item);
                    if (!shipId.equals(m.localDesignation(now))) {
                        if (t > 200) h.fail("designator did not designate the ship; designated " + m.localDesignation(now));
                        return;
                    }
                    Vec3 local = m.localDesignationPoint(now);
                    if (local == null) {
                        h.fail("ship designated without the point the designator hit");
                        return;
                    }
                    var ship = SableCompat.find(level, shipId, h.absoluteVec(new Vec3(46.5, 7, 26)), 32);
                    point[0] = ship == null ? null : SableCompat.pointToWorld(ship.access(), local);
                    if (point[0] == null) {
                        h.fail("cannot place the designated point in the world");
                        return;
                    }
                    Vec3 expected = h.absoluteVec(new Vec3(46.5, 6.5, 31.5));
                    if (point[0].distanceTo(expected) > 0.6) h.fail("designated point " + point[0] + " is not the end block " + expected);
                    FcsMod.LOG.info("[radar_fcs test] designator_ship_guns: designated point {} (ship center {})", f(point[0]), f(ship.center()));
                    phase.set(2);
                }
                case 2 -> {
                    Track tr = fcs.sensor().get(shipId.toString());
                    if (tr != null && tr.pos != null && t % 20 == 0) {
                        Vec3 tp = new Vec3(tr.pos.x(), tr.pos.y(), tr.pos.z());
                        if (tp.distanceTo(point[0]) > 1.0) h.fail("computer tracks the ship at " + f(tp) + ", not at the designated point " + f(point[0]));
                    }
                    // снаряды автопушки: к какому концу корабля подходят (отрезок полёта за тик)
                    for (AbstractCannonProjectile pr : level.getEntitiesOfClass(AbstractCannonProjectile.class, new AABB(point[0], point[0]).inflate(60))) {
                        Vec3 prev = last.getOrDefault(pr.getId(), pr.position()), cur = pr.position();
                        last.put(pr.getId(), cur);
                        if (segDist(prev, cur, point[0]) < 1.5) nearPoint.add(pr.getId());
                        if (segDist(prev, cur, farEnd) < 1.5) nearFar.add(pr.getId());
                    }
                    if (!nearFar.isEmpty()) h.fail(nearFar.size() + " round(s) came to the other end of the ship, not to the designated point");
                    if (nearPoint.size() >= 3) {
                        MountState ms = fcs.mountStates().iterator().next();
                        FcsMod.LOG.info("[radar_fcs test] designator_ship_guns: {} rounds at the designated end, 0 at the other end; aim {}",
                                nearPoint.size(), ms.safetyAim);
                        h.succeed();
                    } else if (t > 460) {
                        h.fail("only " + nearPoint.size() + " round(s) reached the designated point");
                    }
                }
                default -> { }
            }
        });
    }

    /**
     * Ракета: программируемый нос на автопуске только по назначенной цели. Корабль - брус 1x2x17 в стороне от оси пуска
     * (центр на оси, торец в 8 блоках от неё); целеуказателем ткнули в торец - ракета захватывает корабль с этой точкой и
     * приходит к ней, а не в центр.
     */
    @GameTest(template = ARENA, batch = "designator_ship_rocket", timeoutTicks = 400)
    public static void designatorPointOnShipGuidesRocket(GameTestHelper h) {
        if (!Mods.ENHANCED_SHELLS || !ModList.get().isLoaded("sable")) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        FcsGameTests.forceArea(h, new BlockPos(0, 0, -40), new BlockPos(160, 0, 70));
        FcsGameTests.removeBarriers(h, new BlockPos(-4, 1, -40), new BlockPos(160, 60, 70));
        BlockPos fcsPos = new BlockPos(6, 1, 50);
        FcsGameTests.fcsBare(h, fcsPos);
        RadarMonitorBlockEntity[] mon = {monitor(h, fcsPos)};
        UUID net = FcsGameTests.networkAt(h, fcsPos);
        BlockPos nosePos = RocketGameTests.rocket(h, new BlockPos(6, 16, 20), Direction.EAST, RocketNoses.NET.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(nosePos)) instanceof NetNoseBlockEntity nose)) {
            h.fail("no programmable nose");
            return;
        }
        nose.setNetwork(net);
        nose.apply(NetNoseBlockEntity.Mode.AUTO_DESIGNATED, -1);
        // брус корабля: x 100, y 15..16, z 12..28 (центр z 20.5 - на оси пуска); отмечаем торец (100, 16, 28) с юга
        for (int z = 12; z <= 28; z++) for (int y = 15; y <= 16; y++) h.setBlock(new BlockPos(100, y, z), Blocks.IRON_BLOCK.defaultBlockState());
        Object sub = SableTestSupport.staticSub(h, new BlockPos(100, 15, 12), new BlockPos(100, 16, 28));
        UUID shipId = SableTestSupport.subId(sub);
        Vec3 center = h.absoluteVec(new Vec3(100.5, 16.0, 20.5));
        Player p = h.makeMockPlayer(GameType.CREATIVE);
        ItemStack stack = new ItemStack(FcsRegistry.LASER_DESIGNATOR.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        LaserDesignatorItem item = FcsRegistry.LASER_DESIGNATOR.get();
        Vec3 eye = h.absoluteVec(new Vec3(100.5, 16.5, 40.5)), look = h.absoluteVec(new Vec3(100.5, 16.5, 29.0));
        AtomicInteger phase = new AtomicInteger();
        Vec3[] point = {null};
        Entity[] rocket = {null};
        double[] minPoint = {Double.POSITIVE_INFINITY}, minCenter = {Double.POSITIVE_INFINITY};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            long now = level.getGameTime();
            RadarMonitorBlockEntity m = mon[0].master();
            switch (phase.get()) {
                case 0 -> {
                    if (t < 5) return;
                    if (!RocketGuidance.guided(level).isEmpty()) h.fail("rocket launched before anything was designated");
                    bind(h, p, item, new BlockPos(2, 3, 44));
                    phase.set(1);
                }
                case 1 -> {
                    lookAt(p, eye, look);
                    fire(h, p, item);
                    if (!shipId.equals(m.localDesignation(now)) || m.localDesignationPoint(now) == null) {
                        if (t > 200) h.fail("designator did not designate the ship with a point; designated " + m.localDesignation(now));
                        return;
                    }
                    var ship = SableCompat.find(level, shipId, center, 32);
                    point[0] = ship == null ? null : SableCompat.pointToWorld(ship.access(), m.localDesignationPoint(now));
                    Vec3 expected = h.absoluteVec(new Vec3(100.5, 16.5, 28.5));
                    if (point[0] == null || point[0].distanceTo(expected) > 0.6) {
                        h.fail("designated point " + point[0] + " is not the end block " + expected);
                        return;
                    }
                    p.discard();                                                // не стоять на пути ракеты
                    phase.set(2);
                }
                case 2 -> {
                    for (RocketGuidance.Guided g : RocketGuidance.guided(level)) {
                        if (rocket[0] == null) {
                            rocket[0] = g.rocket();
                            if (!shipId.toString().equals(g.lock())) h.fail("rocket locked " + g.lock() + ", not the designated ship");
                            if (g.lockPoint() == null) h.fail("rocket locked the ship without the designated point");
                        }
                        if (g.rocket() == rocket[0] && g.aim() != null && g.aim().distanceTo(point[0]) > 0.6) {
                            h.fail("rocket steers to " + f(g.aim()) + ", not to the designated point " + f(point[0]));
                        }
                    }
                    if (rocket[0] == null) {
                        if (t > 260) h.fail("no rocket launched at the designated ship");
                        return;
                    }
                    Entity r = rocket[0];
                    if (!r.isRemoved()) {
                        // нос ракеты - в 4 блоках впереди её позиции (площадка, 2 заряда, ядро, нос)
                        Vec3 v = r.getDeltaMovement();
                        Vec3 tip = v.lengthSqr() > 1e-6 ? r.position().add(v.normalize().scale(4)) : r.position();
                        minPoint[0] = Math.min(minPoint[0], segDist(r.position(), tip, point[0]));
                        minCenter[0] = Math.min(minCenter[0], segDist(r.position(), tip, center));
                        if (t > 380) h.fail("rocket still flying; closest to the point " + f(minPoint[0]));
                        return;
                    }
                    FcsMod.LOG.info("[radar_fcs test] designator_ship_rocket: closest to the designated point {}, to the ship center {}",
                            f(minPoint[0]), f(minCenter[0]));
                    if (minPoint[0] > 2.5) h.fail("rocket ended " + f(minPoint[0]) + " blocks from the designated point");
                    if (minCenter[0] < minPoint[0] + 3) h.fail("rocket came as close to the ship center (" + f(minCenter[0]) + ") as to the point");
                    h.succeed();
                }
                default -> { }
            }
        });
    }

    /** Монитор 2x2 (x 2..3, y 2..3, z 44, экран на юг) в сети вычислителя. */
    private static RadarMonitorBlockEntity monitor(GameTestHelper h, BlockPos fcsPos) {
        BlockState st = FcsRegistry.RADAR_MONITOR.get().defaultBlockState().setValue(RadarMonitorBlock.FACING, Direction.SOUTH);
        for (int x = 2; x <= 3; x++) for (int y = 2; y <= 3; y++) {
            h.setBlock(new BlockPos(x, y, 44), st);
            FcsGameTests.CREATED.add(h.absolutePos(new BlockPos(x, y, 44)));
        }
        FcsGameTests.link(h, new BlockPos(3, 3, 44), Direction.UP, fcsPos);
        if (h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(2, 2, 44))) instanceof RadarMonitorBlockEntity m) return m;
        throw new GameTestAssertException("monitor missing");
    }

    /** Привязать целеуказатель к монитору: Shift+ПКМ по нему. */
    private static void bind(GameTestHelper h, Player p, LaserDesignatorItem item, BlockPos monitorRel) {
        p.setShiftKeyDown(true);
        BlockPos mp = h.absolutePos(monitorRel);
        InteractionResult r = item.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(mp), Direction.SOUTH, mp, false)));
        p.setShiftKeyDown(false);
        if (!r.consumesAction()) throw new GameTestAssertException("designator did not bind: " + r);
    }

    /** ПКМ держать - прицеливание, ЛКМ - назначить, отпустить. */
    private static boolean fire(GameTestHelper h, Player p, LaserDesignatorItem item) {
        item.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        if (!p.isUsingItem()) throw new GameTestAssertException("designator is not aiming after right-click");
        boolean ok = item.fire(h.getLevel(), p, p.getUseItem());
        p.releaseUsingItem();
        return ok;
    }

    /** Поставить игрока глазами в eye и повернуть к точке target. */
    private static void lookAt(Player p, Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        p.moveTo(eye.x, eye.y - p.getEyeHeight(), eye.z, yaw, pitch);
        p.setYHeadRot(yaw);
    }

    /** Расстояние от точки c до отрезка a-b. */
    private static double segDist(Vec3 a, Vec3 b, Vec3 c) {
        Vec3 ab = b.subtract(a);
        double len2 = ab.lengthSqr();
        double k = len2 < 1e-9 ? 0 : Math.max(0, Math.min(1, c.subtract(a).dot(ab) / len2));
        return a.add(ab.scale(k)).distanceTo(c);
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private static String f(Vec3 v) {
        return String.format(Locale.ROOT, "(%.2f %.2f %.2f)", v.x, v.y, v.z);
    }
}
