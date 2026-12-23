package dev.radarfcs.gametest;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import dev.radarfcs.FcsMod;
import dev.radarfcs.block.FireControlBlockEntity;
import dev.radarfcs.block.GunDriveBlock;
import dev.radarfcs.fcs.MountState;
import dev.radarfcs.registry.FcsRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Стресс-тесты: попытки сломать мод нештатными действиями игрока и окружения - цели, которых нельзя достать, перепутанные
 * и сломанные части орудия, частые сборка и разборка, смена вычислителей. Проверяется, что ничего не падает, не
 * теряются и не множатся блоки, а после восстановления всё снова работает.
 */
@GameTestHolder(FcsMod.MODID)
@PrefixGameTestTemplate(false)
public class StressGameTests {
    private static final String ARENA = "arena";

    @BeforeBatch(batch = "stress_shaft") public static void bShaft(ServerLevel l) { FcsGameTests.direct(l, 120); }
    @AfterBatch(batch = "stress_shaft") public static void aShaft(ServerLevel l) { FcsGameTests.cleanup(l); }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    /** Блоки пушки CBC рядом с точкой (казённик, пружина, стволы) - для проверки, что ничего не пропало и не задвоилось. */
    private static int[] cannonBlocks(GameTestHelper h, BlockPos centerRel, int r) {
        int breech = 0, spring = 0, barrel = 0;
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
            BlockPos p = centerRel.offset(dx, dy, dz);
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(h.getBlockState(p).getBlock()).getPath();
            if (id.endsWith("_autocannon_breech")) breech++;
            else if (id.endsWith("_autocannon_recoil_spring")) spring++;
            else if (id.endsWith("_autocannon_barrel")) barrel++;
        }
        return new int[]{breech, spring, barrel};
    }

    /**
     * Сборное орудие на приводах (валы станка CBC) под пыткой: цель телепортируется куда попало каждый тик, встаёт
     * прямо над стволом, в саму пушку, уходит за 600 блоков; приводы курса и наклона перепутаны на 100 тиков; 25 раз
     * подряд станок собирают и разбирают передатчиком (блоки пушки не теряются и не множатся); у привода курса отнимают
     * мотор; вычислитель заменяют вторым. После каждого восстановления орудие снова попадает.
     */
    @GameTest(template = ARENA, batch = "stress_shaft", timeoutTicks = 2000)
    public static void stressShaftTurretChaos(GameTestHelper h) {
        FcsGameTests.floor(h);
        BlockPos mount = new BlockPos(10, 1, 32), fcsPos = new BlockPos(6, 1, 28), fcs2Pos = new BlockPos(6, 1, 36);
        BlockPos pivot = mount.above(2);
        FcsGameTests.autocannon(h, mount, Direction.EAST, 4, 1024);
        BlockPos yawDrive = FcsGameTests.gunDrive(h, mount.below(), Direction.UP, false, Direction.EAST, 64);
        BlockPos pitchDrive = FcsGameTests.gunDrive(h, mount.south(), Direction.NORTH, true, Direction.EAST, 64);
        BlockPos yawMotor = yawDrive.below();
        UUID gun = UUID.randomUUID();
        TurretGameTests.gunLink(h, mount, Direction.NORTH, gun);
        TurretGameTests.gunLink(h, yawDrive, FcsGameTests.driveLinkFace(Direction.WEST, Direction.EAST), gun);
        TurretGameTests.gunLink(h, pitchDrive, Direction.EAST, gun);
        FireControlBlockEntity[] fcs = {FcsGameTests.fcs(h, fcsPos)};
        SettingsGameTests.configure(fcs[0], st -> st.setDropStatic(false));
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(28.5, 4, 46.5), 0, 0));
        husk.setNoGravity(true);
        h.setBlock(new BlockPos(28, 3, 46), Blocks.STONE.defaultBlockState());
        Vec3 home = h.absoluteVec(new Vec3(28.5, 4, 46.5));
        AtomicInteger hits = FcsGameTests.countHits(h, husk);
        BlockPos mAbs = h.absolutePos(mount);
        BlockPos radarLink = null;
        for (Direction d : Direction.values()) {
            if (h.getLevel().getBlockEntity(mAbs.relative(d)) instanceof dev.radarfcs.block.RadarLinkBlockEntity r && r.attached().equals(mAbs)) {
                radarLink = mAbs.relative(d);
            }
        }
        if (radarLink == null) throw new GameTestAssertException("no radar link on the mount");
        net.minecraft.world.entity.player.Player player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        Random rnd = new Random(7);
        int[] mark = {0}, nan = {0}, toggles = {0}, firstHit = {-1};
        Vec3[] spot = {home};
        List<String> log = new ArrayList<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            FireControlBlockEntity be = fcs[0];
            MountState m = be == null ? null : be.mountState(mAbs);
            if (m != null && m.mount != null && m.mount.isValid() && m.mount.isAssembled()
                    && (Double.isNaN(m.mount.yaw()) || Double.isNaN(m.mount.pitch()))) nan[0]++;
            if (t % 25 == 0) {
                StringBuilder sb = new StringBuilder();
                for (BlockPos dp : new BlockPos[]{yawDrive, pitchDrive}) {
                    if (level.getBlockEntity(h.absolutePos(dp)) instanceof dev.radarfcs.block.GunDriveBlockEntity d) {
                        sb.append(String.format(Locale.ROOT, " [%s out %.3f gain %.4f rate %.4f flips %d in %.0f block+%s block-%s]",
                                d.pitch() ? "P" : "Y", d.output(), d.gain(), d.rate(), d.signFlips(), d.inputRpm(),
                                d.blocked(1), d.blocked(-1)));
                    }
                }
                FcsMod.LOG.info("[radar_fcs test] stress_shaft t {} status {} target {} err {} hits {} yaw {} pitch {}{}", t,
                        m == null ? null : m.status, m == null ? null : m.targetName, m == null ? "-" : f(m.aimError), hits.get(),
                        m == null || m.mount == null ? "-" : f(m.mount.yaw()), m == null || m.mount == null ? "-" : f(m.mount.pitch()), sb);
            }
            // цель: 120-220 - куда попало каждый тик, 220-260 - прямо над стволом, 260-290 - в пушке, 290-320 - за 600 блоков
            Vec3 at = spot[0];
            Vec3 pv = h.absoluteVec(Vec3.atCenterOf(pivot));
            if (t >= 120 && t < 220) {
                double a = rnd.nextDouble() * Math.PI * 2, r = 12 + rnd.nextDouble() * 30;
                at = pv.add(r * Math.cos(a), rnd.nextDouble() * 18 - 2, r * Math.sin(a));
            } else if (t >= 220 && t < 260) {
                at = pv.add(0, 12, 0);
            } else if (t >= 260 && t < 290) {
                at = pv.add(0, -0.5, 0);
            } else if (t >= 290 && t < 320) {
                at = pv.add(600, 4, 0);
            }
            if (husk.position().distanceToSqr(at) > 1e-4) husk.teleportTo(at.x, at.y, at.z);
            husk.setDeltaMovement(Vec3.ZERO);
            if (husk.getHealth() < 500) husk.setHealth(husk.getMaxHealth());       // цель не должна погибнуть за тест
            switch (t) {
                case 115 -> {
                    if (hits.get() < 2) throw new GameTestAssertException("baseline: the gun does not hit before the stress (" + hits.get() + ")");
                    log.add("baseline hits " + hits.get());
                }
                case 320 -> {                                               // приводы перепутаны
                    swapMode(h, yawDrive);
                    swapMode(h, pitchDrive);
                    log.add("drives swapped");
                }
                case 420 -> {
                    swapMode(h, yawDrive);
                    swapMode(h, pitchDrive);
                    mark[0] = hits.get();
                    log.add("drives restored");
                }
                case 600 -> {
                    if (hits.get() <= mark[0]) throw new GameTestAssertException("no hits after the drives were restored: "
                            + (m == null ? null : m.status) + ", err " + (m == null ? "-" : f(m.aimError)));
                    log.add("recovered after swap: hits " + (hits.get() - mark[0]));
                }
                case 780 -> {                                               // пушку разобрать и пересчитать блоки
                    if (m != null && m.mount != null && m.mount.isAssembled()) toggle(level, mAbs, player, toggles);
                }
                case 784 -> {
                    int[] c = cannonBlocks(h, pivot, 6);
                    log.add("after " + toggles[0] + " toggles, disassembled: breech " + c[0] + ", spring " + c[1] + ", barrels " + c[2]);
                    if (c[0] != 1 || c[1] != 1 || c[2] != 4) {
                        throw new GameTestAssertException("cannon blocks lost or duplicated after assembly spam: breech " + c[0]
                                + ", spring " + c[1] + ", barrels " + c[2]);
                    }
                    toggle(level, mAbs, player, toggles);                  // собрать снова
                    mark[0] = hits.get();
                }
                case 830 -> {                                               // у привода курса нет мотора (до этого - время довернуться)
                    h.setBlock(yawMotor, Blocks.AIR.defaultBlockState());
                }
                case 860 -> {
                    if (hits.get() <= mark[0]) throw new GameTestAssertException("no hits after the assembly spam: "
                            + (m == null ? null : m.status));
                    FcsGameTests.motor(h, yawMotor, Direction.UP, 64);
                    mark[0] = hits.get();
                    log.add("motor removed and restored");
                }
                case 900 -> {                                               // второй вычислитель, первый убрать
                    FireControlBlockEntity b2 = FcsGameTests.fcsBare(h, fcs2Pos);
                    FcsGameTests.link(h, fcs2Pos, Direction.UP, fcsPos);
                    SettingsGameTests.configure(b2, st -> st.setDropStatic(false));
                    fcs[0] = b2;
                }
                case 960 -> h.setBlock(fcsPos, Blocks.AIR.defaultBlockState());
                case 1000 -> mark[0] = hits.get();                          // дальше попадания - только второго вычислителя
                case 1100 -> {
                    if (hits.get() <= mark[0] + 2 || be != fcs[0] || !fcs[0].getBlockPos().equals(h.absolutePos(fcs2Pos))) {
                        throw new GameTestAssertException("no hits after the motor and computer swap: " + log + ", status "
                                + (m == null ? null : m.status));
                    }
                    log.add("computer swapped: hits +" + (hits.get() - mark[0]));
                    // игрок развернул моторы: вход приводов крутится в обратную сторону
                    reverseMotor(h, yawMotor);
                    reverseMotor(h, pitchDrive.south().equals(yawMotor) ? null : pitchMotor(h, pitchDrive));
                    mark[0] = hits.get();
                    firstHit[0] = -1;
                    spot[0] = home.add(-14, 6, -30);                            // и цель - в другую сторону
                }
                case 1400 -> {
                    if (hits.get() <= mark[0]) throw new GameTestAssertException("no hits after the motors were reversed: " + log
                            + ", status " + (m == null ? null : m.status) + ", err " + (m == null ? "-" : f(m.aimError)));
                    log.add("motors reversed: first hit after " + firstHit[0] + " ticks, hits +" + (hits.get() - mark[0]));
                    // курс - 256 об/мин, наклон - 8 об/мин
                    FcsGameTests.motor(h, yawMotor, Direction.UP, 256);
                    BlockPos pm = pitchMotor(h, pitchDrive);
                    if (pm != null && h.getLevel().getBlockEntity(h.absolutePos(pm))
                            instanceof com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity cm) cm.generatedSpeed.setValue(8);
                    mark[0] = hits.get();
                    firstHit[0] = -1;
                    spot[0] = home;
                }
                default -> { }
            }
            if (firstHit[0] < 0 && t > 1100 && hits.get() > mark[0]) firstHit[0] = t - (t >= 1400 ? 1400 : 1100);
            // 600-780: сборка-разборка передатчиком каждые 7 тиков
            if (t >= 600 && t < 776 && t % 7 == 0) toggle(level, mAbs, player, toggles);
            if (t >= 1700) {
                if (nan[0] > 0) throw new GameTestAssertException("mount angles became NaN in " + nan[0] + " ticks");
                if (hits.get() <= mark[0]) throw new GameTestAssertException("no hits at 256/8 rpm: " + log + ", status "
                        + (m == null ? null : m.status) + ", err " + (m == null ? "-" : f(m.aimError)));
                log.add("256/8 rpm: first hit after " + firstHit[0] + " ticks, hits +" + (hits.get() - mark[0]));
                FcsMod.LOG.info("[radar_fcs test] stress_shaft: {}", log);
                h.succeed();
            }
        });
    }

    @BeforeBatch(batch = "stress_bearing") public static void bBearing(ServerLevel l) { FcsGameTests.direct(l, 120); }
    @AfterBatch(batch = "stress_bearing") public static void aBearing(ServerLevel l) { FcsGameTests.cleanup(l); }

    /** Блоки в кубе r вокруг точки (мир или плот), без воздуха, пола и пластин подшипников. */
    private static void census(ServerLevel level, BlockPos c, int r, java.util.Map<String, Integer> into) {
        census(level, c, r, into, new java.util.HashSet<>());
    }

    /** То же; seen - уже посчитанные контрапшены (Sable отдаёт сущности плота и в запросах по миру - не считать дважды). */
    private static void census(ServerLevel level, BlockPos c, int r, java.util.Map<String, Integer> into, java.util.Set<UUID> seen) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
            p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
            if (!level.isLoaded(p)) continue;
            BlockState st = level.getBlockState(p);
            if (st.isAir() || st.is(Blocks.SMOOTH_STONE)) continue;
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
            if (id.equals("radar_fcs:gun_bearing_plate")) continue;
            into.merge(id, 1, Integer::sum);
        }
        // собранные пушки CBC (и прочие контрапшены) - сущности: их блоки тоже считаются
        for (var e : level.getEntitiesOfClass(com.simibubi.create.content.contraptions.AbstractContraptionEntity.class,
                new net.minecraft.world.phys.AABB(c).inflate(r))) {
            if (e.getContraption() == null || !seen.add(e.getUUID())) continue;
            for (var info : e.getContraption().getBlocks().values()) {
                if (info.state().isAir()) continue;
                into.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(info.state().getBlock()).toString(), 1, Integer::sum);
            }
        }
    }

    /** Пластина собранного подшипника орудия в позиции pos или null (класс подшипника - только в теле: без Simulated его нет). */
    private static BlockPos plateOf(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof dev.radarfcs.block.GunBearingBlockEntity g ? g.platePos() : null;
    }

    /** Под-уровень подшипника орудия в pos или null. */
    private static UUID subOf(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof dev.radarfcs.block.GunBearingBlockEntity g ? g.subLevel() : null;
    }

    /** Подшипник орудия в кубе r вокруг c, кроме except (мир или плот), или null. */
    private static BlockPos findBearing(ServerLevel level, BlockPos c, int r, BlockPos except) {
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
            BlockPos p = c.offset(dx, dy, dz);
            if (!p.equals(except) && level.isLoaded(p) && level.getBlockEntity(p) instanceof dev.radarfcs.block.GunBearingBlockEntity) return p;
        }
        return null;
    }

    /** ПКМ по подшипнику: собрать или разобрать в следующем тике. */
    private static boolean toggleBearing(ServerLevel level, BlockPos pos) {
        if (pos != null && level.getBlockEntity(pos) instanceof dev.radarfcs.block.GunBearingBlockEntity g) {
            g.assembleNextTick = true;
            return true;
        }
        return false;
    }

    private static String bearingInfo(ServerLevel level, BlockPos pos) {
        if (pos == null || !(level.getBlockEntity(pos) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) return "none";
        return String.format(Locale.ROOT, "%s asm %s joint %s angle %.1f ring %.1f exc %s", g.facing(), g.assembled(), g.jointed(),
                g.angle(), g.ringSpeed(), g.getLastAssemblyException() == null ? "-" : g.getLastAssemblyException().getMessage());
    }

    /**
     * Турель на подшипниках орудия (Sable) под пыткой: цель прямо над осью курса, внутри самой турели, телепортируется
     * куда попало каждый тик; у привода курса отнимают мотор; наклон разбирают и собирают; курс разбирают с собранным
     * наклоном на нём и собирают снова; 20 раз подряд щёлкают подшипник курса. После каждой разборки считаются блоки
     * (ничего не пропало и не задвоилось), поворотная часть наклона не улетает, в конце турель снова ведёт цель.
     */
    @GameTest(template = ARENA, batch = "stress_bearing", timeoutTicks = 1100)
    public static void stressBearingTurretChaos(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        BlockPos fcsPos = new BlockPos(6, 1, 26), yaw = new BlockPos(10, 3, 30), yawDrive = yaw.east(),
                pitch = new BlockPos(10, 6, 30), pitchDrive = pitch.east(), mount = pitch.north(2);
        BlockPos yawMotor = yawDrive.below();
        FcsGameTests.motor(h, yawMotor, Direction.UP, 256);
        h.setBlock(yawDrive, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP)
                .setValue(GunDriveBlock.PITCH, false));
        h.setBlock(yaw, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        var casing = FcsGameTests.block("create:andesite_casing").defaultBlockState();
        h.setBlock(yaw.above(), casing);
        h.setBlock(yaw.above(2), casing);
        h.setBlock(pitch, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH));
        h.setBlock(pitchDrive, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH)
                .setValue(GunDriveBlock.PITCH, true));
        FcsGameTests.motor(h, pitchDrive.south(), Direction.NORTH, 256);
        h.setBlock(pitch.north(), casing);
        FcsGameTests.autocannonBare(h, mount, Direction.EAST, 3, 512);
        for (BlockPos q : List.of(yawDrive, yaw, pitch, pitchDrive, mount)) FcsGameTests.CREATED.add(h.absolutePos(q));
        UUID gun = UUID.randomUUID();
        TurretGameTests.gunLink(h, mount, Direction.WEST, gun);
        TurretGameTests.gunLink(h, yawDrive, Direction.EAST, gun);
        TurretGameTests.gunLink(h, pitchDrive, Direction.UP, gun);
        FireControlBlockEntity be = FcsGameTests.fcsBare(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        FcsGameTests.link(h, yawDrive, Direction.SOUTH, fcsPos);
        BlockPos ga = h.absolutePos(yaw.above()), gb = h.absolutePos(mount.west());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(ga.getX(), ga.getY(), ga.getZ(), ga.getX() + 3, ga.getY() + 5, ga.getZ() + 3)));
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(gb.getX(), gb.getY(), gb.getZ(), gb.getX() + 6, gb.getY() + 3, gb.getZ() + 2)));
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(32.5, 11, 40.5), 0, 0));
        husk.setInvulnerable(true);
        husk.setNoGravity(true);
        Vec3 center = h.absoluteVec(new Vec3(10.5, 8, 30.5));
        BlockPos yawAbs = h.absolutePos(yaw), worldBox = h.absolutePos(new BlockPos(10, 7, 30));
        Random rnd = new Random(11);
        java.util.Map<String, Integer> base = new java.util.TreeMap<>();
        int[] onTarget = {0}, samples = {0}, nan = {0}, toggles = {0}, ownAim = {0};
        double[] far = {0};
        List<String> log = new ArrayList<>(), ownLog = new ArrayList<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            // цель: облёт; 140-180 - над осью курса; 180-200 - в самой турели; 200-320 - куда попало каждый тик
            double ang = Math.toRadians(30 + 0.6 * t);
            Vec3 at = new Vec3(center.x + 22 * Math.cos(ang), center.y + 4, center.z + 22 * Math.sin(ang));
            if (t >= 140 && t < 180) at = center.add(0, 22, 0);
            else if (t >= 180 && t < 200) at = h.absoluteVec(Vec3.atCenterOf(pitch));
            else if (t >= 200 && t < 320) {
                double a = rnd.nextDouble() * Math.PI * 2, r = 8 + rnd.nextDouble() * 32;
                at = center.add(r * Math.cos(a), rnd.nextDouble() * 28 - 4, r * Math.sin(a));
            }
            husk.setPos(at.x, at.y, at.z);
            husk.setDeltaMovement(Vec3.ZERO);
            BlockPos yawPlate = plateOf(level, yawAbs);
            BlockPos pitchAbs = findBearing(level, yawPlate != null ? yawPlate.above(3) : worldBox, 6, yawAbs);
            if (pitchAbs == null && yawPlate != null) pitchAbs = findBearing(level, yawPlate, 9, yawAbs);
            if (pitchAbs == null) pitchAbs = findBearing(level, worldBox, 8, yawAbs);
            for (BlockPos bp : new BlockPos[]{yawAbs, pitchAbs}) {
                if (bp != null && level.getBlockEntity(bp) instanceof dev.radarfcs.block.GunBearingBlockEntity g && g.assembled()
                        && g.jointed() && Double.isNaN(g.angle())) nan[0]++;
            }
            // часть наклона не улетает: казённик пушки в мире - рядом с турелью
            UUID ps = pitchAbs == null ? null : subOf(level, pitchAbs);
            BlockPos pPlate = pitchAbs == null ? null : plateOf(level, pitchAbs);
            if (ps != null && pPlate != null) {
                var w = SableTestSupport.toWorld(level, ps, Vec3.atCenterOf(pPlate));
                if (w != null) far[0] = Math.max(far[0], new Vec3(w.x(), w.y(), w.z()).distanceTo(center));
            }
            if (t == 1) {
                census(level, worldBox, 9, base);
                log.add("base " + base.values().stream().mapToInt(Integer::intValue).sum() + " blocks");
                return;
            }
            if (t == 2) {
                for (BlockPos r : List.of(pitch, yaw)) {
                    if (level.getBlockEntity(h.absolutePos(r)) instanceof dev.radarfcs.block.GunBearingBlockEntity g) {
                        g.assembleNow();
                        SableTestSupport.trackId(level, g.subLevel());
                        if (!g.assembled()) throw new GameTestAssertException("gun bearing did not assemble at " + r);
                    }
                }
                be.requestDiscover();
                return;
            }
            MountState m = be.mountStates().isEmpty() ? null : be.mountStates().get(0);
            // единственная цель - хаск: свои поворотные части орудия (постройки Sable) целью быть не должны
            for (MountState ms : be.mountStates()) {
                if (ms.targetId != null && !ms.targetId.equals(husk.getUUID().toString())) {
                    ownAim[0]++;
                    if (ownLog.size() < 8) ownLog.add("t" + t + " " + ms.status + " " + ms.targetName);
                    if (ownAim[0] == 1) {
                        try {
                            FcsMod.LOG.info("[radar_fcs test] stress_own target sub: {}", SableTestSupport.describeSub(level, UUID.fromString(ms.targetId)));
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    if (ownAim[0] <= 3 || ownAim[0] % 20 == 0) {
                        FcsMod.LOG.info("[radar_fcs test] stress_own t {} target {} {} mount {} mounts {} drives {} ownShips {} yawSub {} pitchSub {}", t,
                                ms.targetName, ms.targetId, ms.pos, ms.turret == null ? null : ms.turret.mounts,
                                ms.turret == null ? null : ms.turret.drives, ms.ownShips, subOf(level, yawAbs),
                                pitchAbs == null ? null : subOf(level, pitchAbs));
                    }
                }
            }
            if (t % 20 == 0) {
                FcsMod.LOG.info("[radar_fcs test] stress_bearing t {} status {} target {} err {} | yaw {} | pitch {} | far {}", t,
                        m == null ? null : m.status, m == null ? null : m.targetName, m == null ? "-" : f(m.aimError),
                        bearingInfo(level, yawAbs), bearingInfo(level, pitchAbs), f(far[0]));
            }
            boolean toggled = false;
            switch (t) {
                case 140 -> {
                    if (m == null || m.turret == null) throw new GameTestAssertException("turret not found: " + (m == null ? null : m.status));
                    log.add("baseline on target " + onTarget[0] + "/" + samples[0]);
                    if (onTarget[0] < samples[0] / 2) throw new GameTestAssertException("baseline: turret does not track ("
                            + onTarget[0] + " of " + samples[0] + ")");
                }
                case 330 -> h.setBlock(yawMotor, Blocks.AIR.defaultBlockState());
                case 370 -> FcsGameTests.motor(h, yawMotor, Direction.UP, 256);
                case 400, 410 -> toggled = toggleBearing(level, pitchAbs);
                case 440, 460 -> toggled = toggleBearing(level, yawAbs);
                case 404, 446, 466, 546, 1000 -> {
                    java.util.Map<String, Integer> now = new java.util.TreeMap<>();
                    java.util.Set<UUID> seen = new java.util.HashSet<>();
                    census(level, worldBox, 9, now, seen);
                    if (yawPlate != null) census(level, yawPlate, 9, now, seen);
                    if (pPlate != null) census(level, pPlate, 9, now, seen);
                    // поворотная часть наклона без пластины стоит в плоте курса - и плот не обходится дважды
                    if (!now.equals(base)) {
                        java.util.Map<String, Integer> diff = new java.util.TreeMap<>();
                        for (String k : base.keySet()) if (!base.get(k).equals(now.get(k))) diff.put(k, now.getOrDefault(k, 0) - base.get(k));
                        for (String k : now.keySet()) if (!base.containsKey(k)) diff.put(k, now.get(k));
                        throw new GameTestAssertException("t " + t + ": blocks lost or duplicated " + diff + "; yaw "
                                + bearingInfo(level, yawAbs) + "; pitch " + bearingInfo(level, pitchAbs));
                    }
                    log.add("t" + t + " census ok");
                }
                default -> { }
            }
            // 480-540: подшипник курса щёлкают каждые 3 тика (20 раз - в конце собран)
            if (t >= 480 && t < 540 && (t - 480) % 3 == 0) toggled = toggleBearing(level, yawAbs);
            if (toggled) {
                toggles[0]++;
                be.requestDiscover();
            }
            if (t >= 60 && t < 140 || t >= 760) {
                samples[0]++;
                if (m != null && m.aimError < 2) onTarget[0]++;
            }
            if (far[0] > 14) throw new GameTestAssertException("pitch part flew away: " + f(far[0]) + " blocks from the turret, t " + t);
            if (t == 1000) {
                if (nan[0] > 0) throw new GameTestAssertException("bearing angle NaN in " + nan[0] + " ticks");
                if (ownAim[0] > 0) throw new GameTestAssertException("the computer took its own turret parts for a target in "
                        + ownAim[0] + " ticks: " + ownLog);
                int last = samples[0] - 80;
                log.add("final on target " + onTarget[0] + "/" + samples[0] + ", toggles " + toggles[0] + ", farthest " + f(far[0]));
                FcsMod.LOG.info("[radar_fcs test] stress_bearing: {}", log);
                if (m == null || m.turret == null || onTarget[0] < samples[0] * 0.6) {
                    throw new GameTestAssertException("turret does not recover: " + log + "; status " + (m == null ? null : m.status)
                            + "; yaw " + bearingInfo(level, yawAbs) + "; pitch " + bearingInfo(level, pitchAbs) + " last " + last);
                }
                h.succeed();
            }
        });
    }

    @BeforeBatch(batch = "stress_zenith") public static void bZenith(ServerLevel l) { FcsGameTests.direct(l, 120); }
    @AfterBatch(batch = "stress_zenith") public static void aZenith(ServerLevel l) { FcsGameTests.cleanup(l); }

    /**
     * Ствол сборного орудия на валах задран ровно в зенит (90°): курс и ось наклона не определены - раньше оба нужных
     * поворота были 0, и орудие так и стояло стволом вверх (стресс-тест, минимальная сборка). Должно опустить ствол и
     * попасть.
     */
    @GameTest(template = ARENA, batch = "stress_zenith", timeoutTicks = 500)
    public static void stressShaftTurretFromZenith(GameTestHelper h) {
        FcsGameTests.floor(h);
        BlockPos mount = new BlockPos(10, 1, 32), fcsPos = new BlockPos(6, 1, 28);
        FcsGameTests.autocannon(h, mount, Direction.EAST, 4, 1024);
        BlockPos yawDrive = FcsGameTests.gunDrive(h, mount.below(), Direction.UP, false, Direction.EAST, 64);
        BlockPos pitchDrive = FcsGameTests.gunDrive(h, mount.south(), Direction.NORTH, true, Direction.EAST, 64);
        UUID gun = UUID.randomUUID();
        TurretGameTests.gunLink(h, mount, Direction.NORTH, gun);
        TurretGameTests.gunLink(h, yawDrive, FcsGameTests.driveLinkFace(Direction.WEST, Direction.EAST), gun);
        TurretGameTests.gunLink(h, pitchDrive, Direction.EAST, gun);
        BlockPos mAbs = h.absolutePos(mount);
        int[] hits = {0}, zenith = {-1};
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(28.5, 4, 46.5), 0, 0));
        h.setBlock(new BlockPos(28, 3, 46), Blocks.STONE.defaultBlockState());
        AtomicInteger count = FcsGameTests.countHits(h, husk);
        FireControlBlockEntity[] fcs = {null};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            var cm = dev.radarfcs.compat.CbcMount.of(level.getBlockEntity(mAbs));
            if (t < 20) {
                // пушка собрана, ствол - в зенит, вычислителя ещё нет
                if (cm != null) {
                    if (!cm.isAssembled()) cm.assemble();
                    cm.setAngles(cm.yaw(), 90);
                }
                return;
            }
            if (t == 20) {
                if (cm == null || !cm.isAssembled()) throw new GameTestAssertException("cannon not assembled");
                zenith[0] = (int) Math.round(cm.pitch());
                fcs[0] = FcsGameTests.fcs(h, fcsPos);
                SettingsGameTests.configure(fcs[0], st -> st.setDropStatic(false));
                return;
            }
            hits[0] = count.get();
            if (t % 10 == 0) {
                MountState m = fcs[0].mountState(mAbs);
                StringBuilder sb = new StringBuilder();
                for (BlockPos dp : new BlockPos[]{yawDrive, pitchDrive}) {
                    if (level.getBlockEntity(h.absolutePos(dp)) instanceof dev.radarfcs.block.GunDriveBlockEntity d) {
                        sb.append(String.format(Locale.ROOT, " [%s out %.3f rate %.3f flips %d in %.0f blk+ %s blk- %s]", d.pitch() ? "P" : "Y",
                                d.output(), d.rate(), d.signFlips(), d.inputRpm(), d.blocked(1), d.blocked(-1)));
                    }
                }
                var bd = cm == null ? null : cm.localBarrelDirection();
                FcsMod.LOG.info("[radar_fcs test] stress_zenith t {} status {} pitch {} hits {} barrel {} turret {}{}", t, m == null ? null : m.status,
                        cm == null ? "-" : f(cm.pitch()), hits[0], bd, m == null ? null : m.turret != null, sb);
            }
            if (hits[0] >= 3) {
                FcsMod.LOG.info("[radar_fcs test] stress_zenith: started at pitch {}, {} hits by t {}", zenith[0], hits[0], t);
                h.succeed();
            } else if (t >= 480) {
                MountState m = fcs[0].mountState(mAbs);
                throw new GameTestAssertException("the gun stays at the zenith (started at pitch " + zenith[0] + "): status "
                        + (m == null ? null : m.status) + ", pitch " + (cm == null ? "-" : f(cm.pitch())));
            }
        });
    }

    @BeforeBatch(batch = "stress_glue") public static void bGlue(ServerLevel l) { FcsGameTests.direct(l, 120); }
    @AfterBatch(batch = "stress_glue") public static void aGlue(ServerLevel l) { FcsGameTests.cleanup(l); }

    /** CBC выдаёт Sable пустую клетку между станком и пушкой за твёрдую (с 5.11.4+) - без этого пушка на постройке отпадает. */
    private static boolean cbcKnowsSable() {
        try {
            Class.forName("rbasamoyai.createbigcannons.compat.sable.CBCSableConnectivityUtils", false, StressGameTests.class.getClassLoader());
            return dev.radarfcs.compat.Mods.SABLE;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private static int glueNear(ServerLevel level, BlockPos p) {
        return level.getEntitiesOfClass(com.simibubi.create.content.contraptions.glue.SuperGlueEntity.class,
                new net.minecraft.world.phys.AABB(p).inflate(6)).size();
    }

    /**
     * Восемь подшипников наклона со станком и пушкой CBC на суперклее: сборка пушки не должна переносить поворотную часть
     * в другой под-уровень (Sable принимал её за отколовшуюся примерно в трети случаев, суперклей пропадал). Затем
     * подшипники разбирают и собирают - станок с пушкой снова уходят вместе с частью.
     */
    @GameTest(template = ARENA, batch = "stress_glue", timeoutTicks = 200)
    public static void stressCannonAssemblyKeepsTurretPartGlued(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED || !cbcKnowsSable()) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        int n = 8;
        BlockPos[] bearing = new BlockPos[n];
        UUID[] sub = new UUID[n];
        int[] glue = new int[n];
        for (int i = 0; i < n; i++) {
            BlockPos b = new BlockPos(6 + 9 * (i % 4), 3, 14 + 12 * (i / 4)), mount = b.north(2);
            h.setBlock(b, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH));
            h.setBlock(b.north(), FcsGameTests.block("create:andesite_casing").defaultBlockState());
            FcsGameTests.autocannonBare(h, mount, Direction.EAST, 3, 16);
            BlockPos g = h.absolutePos(mount.west());
            h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                    new net.minecraft.world.phys.AABB(g.getX(), g.getY(), g.getZ(), g.getX() + 6, g.getY() + 3, g.getZ() + 2)));
            bearing[i] = h.absolutePos(b);
        }
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            List<String> bad = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if (!(level.getBlockEntity(bearing[i]) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) {
                    throw new GameTestAssertException("no gun bearing " + i);
                }
                BlockPos worldMount = bearing[i].north(2), plate = g.platePos();
                switch (t) {
                    case 2 -> {
                        g.assembleNow();
                        SableTestSupport.trackId(level, g.subLevel());
                        if (!g.assembled()) throw new GameTestAssertException("gun bearing " + i + " did not assemble");
                        sub[i] = g.subLevel();
                        glue[i] = glueNear(level, g.platePos());
                    }
                    case 5 -> {
                        var m = dev.radarfcs.compat.CbcMount.of(level.getBlockEntity(plate.north(2)));
                        if (m == null || !m.assemble()) throw new GameTestAssertException("cannon " + i + " did not assemble: "
                                + (m == null ? "no mount" : m.assemblyError()));
                    }
                    case 25 -> {
                        if (!sub[i].equals(g.subLevel())) bad.add(i + ": moved to another sub-level");
                        else if (glueNear(level, plate) < glue[i]) bad.add(i + ": super glue lost");
                        else if (!g.jointed()) bad.add(i + ": no joint");
                    }
                    case 30 -> g.assembleNextTick = true;
                    case 35 -> {
                        if (g.assembled()) bad.add(i + ": still assembled");
                        else if (level.getBlockState(worldMount).isAir() || level.getBlockState(worldMount.above(2)).isAir()) bad.add(i + ": mount or cannon did not return");
                    }
                    case 40 -> {
                        g.assembleNow();
                        SableTestSupport.trackId(level, g.subLevel());
                    }
                    case 45 -> {
                        if (!g.assembled()) bad.add(i + ": not assembled again");
                        else if (!level.getBlockState(worldMount).isAir() || !level.getBlockState(worldMount.above(2)).isAir()) bad.add(i + ": mount or cannon left behind");
                    }
                    default -> { }
                }
            }
            if (!bad.isEmpty()) throw new GameTestAssertException("t " + t + ": " + bad.size() + " of " + n + " turret parts broken " + bad);
            if (t == 50) h.succeed();
        });
    }

    /**
     * Корабль Sable со станком CBC, корень карты связности Sable - на стволе: после сборки пушки корабль остаётся в своём
     * под-уровне, суперклей на месте (раньше Sable целиком переносил его в новый, а клей пропадал).
     */
    @GameTest(template = ARENA, batch = "stress_glue", timeoutTicks = 200)
    public static void stressCannonAssemblyKeepsShipWhole(GameTestHelper h) {
        if (!cbcKnowsSable()) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        BlockPos mount = new BlockPos(20, 6, 20), pivot = mount.above(2);
        for (BlockPos p : BlockPos.betweenClosed(mount.offset(-2, -1, -2), mount.offset(2, -1, 2))) {
            h.setBlock(p, Blocks.OAK_PLANKS.defaultBlockState());
        }
        FcsGameTests.autocannonBare(h, mount, Direction.EAST, 3, 16);
        List<BlockPos> order = new ArrayList<>(List.of(pivot.east(3), mount));          // корень - конец ствола, станок раньше казённика
        for (int i = -1; i <= 2; i++) order.add(pivot.east(i));
        for (BlockPos p : BlockPos.betweenClosed(mount.offset(-2, -1, -2), mount.offset(2, -1, 2))) order.add(p.immutable());
        // корабль - до первого тика: staticSubInOrder заводит свою задачу теста, а из другой задачи этого делать нельзя
        BlockPos plotMount = SableTestSupport.plotCenter(SableTestSupport.staticSubInOrder(h, order)).offset(mount.subtract(order.get(0)));
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(plotMount.getX() - 2, plotMount.getY() - 1, plotMount.getZ() - 2,
                        plotMount.getX() + 3, plotMount.getY() + 1, plotMount.getZ() + 3)));
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t == 8) {
                // сигнал сборки, как от редстоуна: вычислителя на корабле нет
                if (!(level.getBlockEntity(plotMount) instanceof rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity m)) {
                    throw new GameTestAssertException("no mount on the ship");
                }
                m.onRedstoneUpdate(true, false, false, false, 0);
                if (!m.isRunning()) throw new GameTestAssertException("cannon did not assemble: " + m.getLastAssemblyException());
            }
            if (t == 30) {
                int planks = 0;
                for (BlockPos p : BlockPos.betweenClosed(plotMount.offset(-2, -1, -2), plotMount.offset(2, -1, 2))) {
                    if (level.getBlockState(p).is(Blocks.OAK_PLANKS)) planks++;
                }
                var m = dev.radarfcs.compat.CbcMount.of(level.getBlockEntity(plotMount));
                if (planks != 25 || m == null || !m.isAssembled() || glueNear(level, plotMount) == 0) {
                    throw new GameTestAssertException("the ship moved to another sub-level: planks left " + planks + " of 25, mount "
                            + (m == null ? "gone" : "here, cannon assembled " + m.isAssembled()) + ", glue " + glueNear(level, plotMount));
                }
                h.succeed();
            }
        });
    }

    /**
     * Настоящий раскол по-прежнему работает: на четырёх подшипниках случайные постройки, из них 12 раз вынимают по три
     * случайных блока. После каждого раза на поворотной части остаются ровно блоки, связанные с пластиной (тот же обход,
     * что у Sable: грани и рёбра), остальные Sable уносит в свои под-уровни; сама часть под-уровня не меняет.
     */
    @GameTest(template = ARENA, batch = "stress_glue", timeoutTicks = 400)
    public static void stressRealSplitsKeepPlatePart(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        int n = 4;
        Random rnd = new Random(5);
        BlockPos[] bearing = new BlockPos[n];
        UUID[] sub = new UUID[n];
        List<java.util.Set<BlockPos>> cells = new ArrayList<>();                          // блоки относительно подшипника
        for (int i = 0; i < n; i++) {
            BlockPos b = new BlockPos(10 + 20 * (i % 2), 1, 10 + 20 * (i / 2));
            h.setBlock(b, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
            List<BlockPos> blob = new ArrayList<>(List.of(BlockPos.ZERO.above()));
            while (blob.size() < 70) {
                BlockPos p = blob.get(rnd.nextInt(blob.size())).relative(Direction.getRandom(net.minecraft.util.RandomSource.create(rnd.nextLong())));
                if (p.getY() < 1 || p.getY() > 8 || Math.abs(p.getX()) > 4 || Math.abs(p.getZ()) > 4 || blob.contains(p)) continue;
                if (p.getY() == 1 && Math.abs(p.getX()) + Math.abs(p.getZ()) > 0) continue; // у самого подшипника - только середина
                blob.add(p);
            }
            for (BlockPos p : blob) h.setBlock(b.offset(p), FcsGameTests.block("create:andesite_casing").defaultBlockState());
            BlockPos g = h.absolutePos(b);
            h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                    new net.minecraft.world.phys.AABB(g.getX() - 4, g.getY() + 1, g.getZ() - 4, g.getX() + 5, g.getY() + 9, g.getZ() + 5)));
            bearing[i] = g;
            cells.add(new java.util.HashSet<>(blob));
        }
        java.util.Set<UUID> before = SableTestSupport.allSubs(h.getLevel());
        int[] cut = {0};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            for (int i = 0; i < n; i++) {
                if (!(level.getBlockEntity(bearing[i]) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) {
                    throw new GameTestAssertException("no gun bearing " + i);
                }
                if (t == 2) {
                    g.assembleNow();
                    sub[i] = g.subLevel();
                }
                if (t < 10 || t > 190) continue;
                java.util.Set<BlockPos> own = cells.get(i);
                if (t % 15 == 10) {
                    if (!sub[i].equals(g.subLevel())) throw new GameTestAssertException("t " + t + ": part " + i + " moved to another sub-level");
                    java.util.Set<BlockPos> there = new java.util.HashSet<>();
                    for (BlockPos p : BlockPos.betweenClosed(new BlockPos(-6, 1, -6), new BlockPos(6, 10, 6))) {
                        if (!level.getBlockState(g.platePos().offset(p)).isAir()) there.add(p.immutable());
                    }
                    if (!there.equals(own)) {
                        java.util.Set<BlockPos> lost = new java.util.HashSet<>(own), extra = new java.util.HashSet<>(there);
                        lost.removeAll(there);
                        extra.removeAll(own);
                        throw new GameTestAssertException("t " + t + ": part " + i + " lost " + lost + ", kept loose " + extra);
                    }
                }
                if (t % 15 == 11 && own.size() > 6) {
                    List<BlockPos> list = new ArrayList<>(own);
                    java.util.Collections.sort(list);
                    for (int k = 0; k < 3; k++) {
                        BlockPos p = list.remove(rnd.nextInt(list.size()));
                        own.remove(p);
                        level.setBlock(g.platePos().offset(p), Blocks.AIR.defaultBlockState(), 3);
                    }
                    // что осталось связано с пластиной
                    java.util.Set<BlockPos> reach = new java.util.HashSet<>(List.of(BlockPos.ZERO));
                    java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>(reach);
                    while (!queue.isEmpty()) {
                        BlockPos p = queue.poll();
                        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                            if (q.distManhattan(p) <= 2 && own.contains(q) && reach.add(q.immutable())) queue.add(q.immutable());
                        }
                    }
                    reach.remove(BlockPos.ZERO);
                    cut[0] += own.size() - reach.size();
                    own.retainAll(reach);
                }
            }
            if (t >= 2) for (UUID id : SableTestSupport.allSubs(level)) if (before.add(id)) SableTestSupport.trackId(level, id);
            if (t == 195) {
                FcsMod.LOG.info("[radar_fcs test] stress_glue real splits: {} blocks split off, left on the parts {}", cut[0],
                        cells.stream().map(java.util.Set::size).toList());
                if (cut[0] < 10) throw new GameTestAssertException("too few real splits to check: " + cut[0] + " blocks");
                h.succeed();
            }
        });
    }

    @BeforeBatch(batch = "stress_split") public static void bSplit(ServerLevel l) { FcsGameTests.direct(l, 120); }
    @AfterBatch(batch = "stress_split") public static void aSplit(ServerLevel l) { FcsGameTests.cleanup(l); }

    /**
     * Sable переносит поворотную часть наклона (станок с собранной пушкой CBC) в новый под-уровень - как при расколе
     * постройки. Блоки пушки не теряются и не множатся, вычислитель находит перенесённый станок и снова наводит.
     */
    @GameTest(template = ARENA, batch = "stress_split", timeoutTicks = 700)
    public static void stressSableMovesTurretWithAssembledCannon(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        BlockPos fcsPos = new BlockPos(6, 1, 26), yaw = new BlockPos(10, 3, 30), yawDrive = yaw.east(),
                pitch = new BlockPos(10, 6, 30), pitchDrive = pitch.east(), mount = pitch.north(2);
        FcsGameTests.motor(h, yawDrive.below(), Direction.UP, 256);
        h.setBlock(yawDrive, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP)
                .setValue(GunDriveBlock.PITCH, false));
        h.setBlock(yaw, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        var casing = FcsGameTests.block("create:andesite_casing").defaultBlockState();
        h.setBlock(yaw.above(), casing);
        h.setBlock(yaw.above(2), casing);
        h.setBlock(pitch, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH));
        h.setBlock(pitchDrive, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH)
                .setValue(GunDriveBlock.PITCH, true));
        FcsGameTests.motor(h, pitchDrive.south(), Direction.NORTH, 256);
        h.setBlock(pitch.north(), casing);
        FcsGameTests.autocannonBare(h, mount, Direction.EAST, 3, 512);
        for (BlockPos q : List.of(yawDrive, yaw, pitch, pitchDrive, mount)) FcsGameTests.CREATED.add(h.absolutePos(q));
        UUID gun = UUID.randomUUID();
        TurretGameTests.gunLink(h, mount, Direction.WEST, gun);
        TurretGameTests.gunLink(h, yawDrive, Direction.EAST, gun);
        TurretGameTests.gunLink(h, pitchDrive, Direction.UP, gun);
        FireControlBlockEntity be = FcsGameTests.fcsBare(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        FcsGameTests.link(h, yawDrive, Direction.SOUTH, fcsPos);
        BlockPos ga = h.absolutePos(yaw.above()), gb = h.absolutePos(mount.west());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(ga.getX(), ga.getY(), ga.getZ(), ga.getX() + 3, ga.getY() + 5, ga.getZ() + 3)));
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(gb.getX(), gb.getY(), gb.getZ(), gb.getX() + 6, gb.getY() + 3, gb.getZ() + 2)));
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(32.5, 11, 40.5), 0, 0));
        husk.setInvulnerable(true);
        husk.setNoGravity(true);
        Vec3 center = h.absoluteVec(new Vec3(10.5, 8, 30.5));
        BlockPos yawAbs = h.absolutePos(yaw), worldBox = h.absolutePos(new BlockPos(10, 7, 30));
        java.util.Map<String, Integer> base = new java.util.TreeMap<>();
        int[] onTarget = {0}, samples = {0}, fire = {0};
        List<String> log = new ArrayList<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            double ang = Math.toRadians(30 + 0.4 * t);
            husk.setPos(center.x + 22 * Math.cos(ang), center.y + 4, center.z + 22 * Math.sin(ang));
            husk.setDeltaMovement(Vec3.ZERO);
            BlockPos yawPlate = plateOf(level, yawAbs);
            BlockPos pitchAbs = yawPlate == null ? null : findBearing(level, yawPlate.above(3), 6, yawAbs);
            BlockPos pPlate = pitchAbs == null ? null : plateOf(level, pitchAbs);
            if (t == 1) {
                census(level, worldBox, 9, base);
                return;
            }
            if (t == 2) {
                for (BlockPos r : List.of(pitch, yaw)) {
                    if (level.getBlockEntity(h.absolutePos(r)) instanceof dev.radarfcs.block.GunBearingBlockEntity g) {
                        g.assembleNow();
                        SableTestSupport.trackId(level, g.subLevel());
                    }
                }
                be.requestDiscover();
                return;
            }
            MountState m = be.mountStates().isEmpty() ? null : be.mountStates().get(0);
            if (m != null && m.status == dev.radarfcs.fcs.Status.FIRE) fire[0]++;
            if (t % 20 == 0) {
                FcsMod.LOG.info("[radar_fcs test] stress_split t {} status {} note {} err {} assembled {} | pitch {}", t, m == null ? null : m.status,
                        m == null ? null : m.note, m == null ? "-" : f(m.aimError),
                        m == null || m.mount == null ? null : m.mount.isAssembled() + "/" + m.mount.isValid(), bearingInfo(level, pitchAbs));
            }
            if (t == 200) {
                if (fire[0] == 0) throw new GameTestAssertException("baseline: the turret never fired, status " + (m == null ? null : m.status));
                // все блоки поворотной части наклона (станок, корпус, пластина...) - в новый под-уровень, как раскол Sable
                UUID ps = pitchAbs == null ? null : subOf(level, pitchAbs);
                if (ps == null || pPlate == null) throw new GameTestAssertException("pitch part not found");
                List<BlockPos> blocks = new ArrayList<>();
                for (int dx = -8; dx <= 8; dx++) for (int dy = -8; dy <= 8; dy++) for (int dz = -8; dz <= 8; dz++) {
                    BlockPos q = pPlate.offset(dx, dy, dz);
                    if (!level.getBlockState(q).isAir() && ps.equals(dev.radarfcs.compat.SableCompat.containingId(level, q))) blocks.add(q);
                }
                UUID moved = SableTestSupport.splitOffLikeSable(level, blocks);
                log.add("moved " + blocks.size() + " blocks of the pitch part to " + moved);
                fire[0] = 0;
                return;
            }
            if (t == 206 || t == 690) {
                java.util.Map<String, Integer> now = new java.util.TreeMap<>();
                java.util.Set<UUID> seen = new java.util.HashSet<>();
                census(level, worldBox, 9, now, seen);
                if (yawPlate != null) census(level, yawPlate, 9, now, seen);
                if (pPlate != null) census(level, pPlate, 9, now, seen);
                java.util.Map<String, Integer> diff = new java.util.TreeMap<>();
                for (String k : base.keySet()) if (!base.get(k).equals(now.get(k))) diff.put(k, now.getOrDefault(k, 0) - base.get(k));
                for (String k : now.keySet()) if (!base.containsKey(k)) diff.put(k, now.get(k));
                log.add("t" + t + " census diff " + diff);
                if (!diff.isEmpty()) throw new GameTestAssertException("t " + t + ": blocks lost or duplicated after Sable moved the turret: "
                        + diff + "; " + log);
            }
            if (t >= 400) {
                samples[0]++;
                if (m != null && m.aimError < 2) onTarget[0]++;
            }
            if (t == 690) {
                log.add("after the move: fire ticks " + fire[0] + ", on target " + onTarget[0] + "/" + samples[0]);
                FcsMod.LOG.info("[radar_fcs test] stress_split: {}", log);
                if (fire[0] == 0 || onTarget[0] < samples[0] * 0.6) throw new GameTestAssertException("the turret does not recover after "
                        + "Sable moved its pitch part: " + log + ", status " + (m == null ? null : m.status) + ", note " + (m == null ? null : m.note));
                h.succeed();
            }
        });
    }

    @BeforeBatch(batch = "stress_twin") public static void bTwin(ServerLevel l) { FcsGameTests.direct(l, 120); }
    @AfterBatch(batch = "stress_twin") public static void aTwin(ServerLevel l) { FcsGameTests.cleanup(l); }

    /**
     * Два привода курса на одном кольце подшипника орудия (с двух сторон, у каждого свой мотор): игроки ставят так ради
     * мощности. Приводы учатся каждый сам - если их выходы разойдутся по направлению, Create ломает блок (вращение в
     * две стороны). Цель облетает турель с прыжками; ничего не должно сломаться, турель - вести цель.
     */
    @GameTest(template = ARENA, batch = "stress_twin", timeoutTicks = 1000)
    public static void stressTwoYawDrivesOnOneRing(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        FcsGameTests.floor(h);
        BlockPos fcsPos = new BlockPos(6, 1, 26), yaw = new BlockPos(10, 3, 30), yawDrive = yaw.east(), yawDrive2 = yaw.west(),
                pitch = new BlockPos(10, 6, 30), pitchDrive = pitch.east(), mount = pitch.north(2);
        FcsGameTests.motor(h, yawDrive.below(), Direction.UP, 256);
        FcsGameTests.motor(h, yawDrive2.below(), Direction.UP, 256);
        for (BlockPos d : List.of(yawDrive, yawDrive2)) {
            h.setBlock(d, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP)
                    .setValue(GunDriveBlock.PITCH, false));
        }
        h.setBlock(yaw, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        var casing = FcsGameTests.block("create:andesite_casing").defaultBlockState();
        h.setBlock(yaw.above(), casing);
        h.setBlock(yaw.above(2), casing);
        h.setBlock(pitch, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH));
        h.setBlock(pitchDrive, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH)
                .setValue(GunDriveBlock.PITCH, true));
        FcsGameTests.motor(h, pitchDrive.south(), Direction.NORTH, 256);
        h.setBlock(pitch.north(), casing);
        FcsGameTests.autocannonBare(h, mount, Direction.EAST, 3, 512);
        for (BlockPos q : List.of(yawDrive, yawDrive2, yaw, pitch, pitchDrive, mount)) FcsGameTests.CREATED.add(h.absolutePos(q));
        UUID gun = UUID.randomUUID();
        TurretGameTests.gunLink(h, mount, Direction.WEST, gun);
        TurretGameTests.gunLink(h, yawDrive, Direction.EAST, gun);
        TurretGameTests.gunLink(h, yawDrive2, Direction.WEST, gun);
        TurretGameTests.gunLink(h, pitchDrive, Direction.UP, gun);
        FireControlBlockEntity be = FcsGameTests.fcsBare(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        FcsGameTests.link(h, yawDrive, Direction.SOUTH, fcsPos);
        BlockPos ga = h.absolutePos(yaw.above()), gb = h.absolutePos(mount.west());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(ga.getX(), ga.getY(), ga.getZ(), ga.getX() + 3, ga.getY() + 5, ga.getZ() + 3)));
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(gb.getX(), gb.getY(), gb.getZ(), gb.getX() + 6, gb.getY() + 3, gb.getZ() + 2)));
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(32.5, 11, 40.5), 0, 0));
        husk.setInvulnerable(true);
        husk.setNoGravity(true);
        Vec3 center = h.absoluteVec(new Vec3(10.5, 8, 30.5));
        double[] jumps = {30, 150, 270, 90};
        double[] ang = {30};
        int[] onTarget = {0, 0}, samples = {0, 0};
        List<BlockPos> parts = List.of(yawDrive, yawDrive2, yawDrive2.below(), yaw);
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t % 150 == 0) ang[0] = jumps[(t / 150) % jumps.length];
            else ang[0] += 0.6;
            double rad = Math.toRadians(ang[0]);
            husk.setPos(center.x + 22 * Math.cos(rad), center.y + 4, center.z + 22 * Math.sin(rad));
            husk.setDeltaMovement(Vec3.ZERO);
            if (t == 2) {
                for (BlockPos r : List.of(pitch, yaw)) {
                    if (level.getBlockEntity(h.absolutePos(r)) instanceof dev.radarfcs.block.GunBearingBlockEntity g) {
                        g.assembleNow();
                        SableTestSupport.trackId(level, g.subLevel());
                    }
                }
                be.requestDiscover();
                return;
            }
            if (t == 450) h.setBlock(yawDrive.below(), Blocks.AIR.defaultBlockState());   // у первого привода пропал мотор
            // ничего не сломано: приводы, их моторы, подшипник курса
            for (BlockPos q : parts) {
                if (level.getBlockState(h.absolutePos(q)).isAir()) {
                    throw new GameTestAssertException("t " + t + ": block broken at " + q + " (two drives on one ring)");
                }
            }
            MountState m = be.mountStates().isEmpty() ? null : be.mountStates().get(0);
            if (t % 25 == 0 && m != null && m.turret != null) {
                StringBuilder sb = new StringBuilder();
                for (var dr : m.turret.driveEntities(level)) sb.append(String.format(Locale.ROOT, " [%s %s out %.3f rate %.3f flips %d]",
                        dr.pitch() ? "P" : "Y", dr.getBlockPos().toShortString(), dr.output(), dr.rate(), dr.signFlips()));
                FcsMod.LOG.info("[radar_fcs test] stress_twin t {} status {} err {}{}", t, m.status, f(m.aimError), sb);
            }
            if (t < 150 || t % 150 < 40) return;
            boolean late = t >= 490;
            samples[late ? 1 : 0]++;
            if (m != null && m.aimError < 2) onTarget[late ? 1 : 0]++;
            if (t < 950) return;
            FcsMod.LOG.info("[radar_fcs test] stress_twin: on target {} of {} ticks; after the first drive lost its motor {} of {}",
                    onTarget[0], samples[0], onTarget[1], samples[1]);
            if (onTarget[0] < samples[0] * 0.7) throw new GameTestAssertException("two yaw drives: on target only " + onTarget[0]
                    + " of " + samples[0] + " ticks");
            if (onTarget[1] < samples[1] * 0.7) throw new GameTestAssertException("the spare drive did not take over: on target "
                    + onTarget[1] + " of " + samples[1] + " ticks, status " + (m == null ? null : m.status));
            h.succeed();
        });
    }

    @BeforeBatch(batch = "stress_twin_shaft") public static void bTwinShaft(ServerLevel l) { FcsGameTests.direct(l, 120); }
    @AfterBatch(batch = "stress_twin_shaft") public static void aTwinShaft(ServerLevel l) { FcsGameTests.cleanup(l); }

    /**
     * Два привода наклона с выходом валом на одной линии (через пару шестерён: второму нужна обратная сторона), у каждого
     * свой мотор; работает и без Aeronautics. Цель прыгает вверх-вниз - наклон разворачивается. Ничего не ломается,
     * пушка попадает; у первого отняли мотор - подхватывает второй.
     */
    @GameTest(template = ARENA, batch = "stress_twin_shaft", timeoutTicks = 900)
    public static void stressTwoShaftDrivesOnOneLine(GameTestHelper h) {
        FcsGameTests.floor(h);
        BlockPos mount = new BlockPos(10, 1, 32), fcsPos = new BlockPos(6, 1, 28);
        FcsGameTests.autocannon(h, mount, Direction.EAST, 4, 1024);
        BlockPos yawDrive = FcsGameTests.gunDrive(h, mount.below(), Direction.UP, false, Direction.EAST, 64);
        BlockPos cog1 = mount.south(), cog2 = cog1.east(), drive1 = cog1.south(), drive2 = cog2.south();
        var cog = FcsGameTests.block("create:cogwheel").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Z);
        for (BlockPos c : List.of(cog1, cog2)) h.setBlock(c, cog);
        for (BlockPos d : List.of(drive1, drive2)) {
            h.setBlock(d, FcsRegistry.GUN_DRIVE_INLINE.get().defaultBlockState()
                    .setValue(DirectionalKineticBlock.FACING, Direction.NORTH).setValue(GunDriveBlock.PITCH, true));
            FcsGameTests.motor(h, d.south(), Direction.NORTH, 64);
            FcsGameTests.CREATED.add(h.absolutePos(d));
        }
        UUID gun = UUID.randomUUID();
        TurretGameTests.gunLink(h, mount, Direction.NORTH, gun);
        TurretGameTests.gunLink(h, yawDrive, FcsGameTests.driveLinkFace(Direction.WEST, Direction.EAST), gun);
        TurretGameTests.gunLink(h, drive1, Direction.WEST, gun);
        TurretGameTests.gunLink(h, drive2, Direction.EAST, gun);
        FireControlBlockEntity be = FcsGameTests.fcs(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        Mob husk = SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(28.5, 4, 46.5), 0, 0));
        husk.setNoGravity(true);
        AtomicInteger hits = FcsGameTests.countHits(h, husk);
        List<BlockPos> parts = List.of(cog1, cog2, drive1, drive2);
        BlockPos mAbs = h.absolutePos(mount);
        int[] mark = {0};
        BlockPos[] stopped = {null};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            Vec3 at = h.absoluteVec(new Vec3(28.5, (t / 60) % 2 == 0 ? 4 : 16, 46.5));
            husk.setPos(at.x, at.y, at.z);
            husk.setDeltaMovement(Vec3.ZERO);
            if (husk.getHealth() < 500) husk.setHealth(husk.getMaxHealth());
            for (BlockPos q : parts) {
                if (h.getBlockState(q).isAir()) throw new GameTestAssertException("t " + t + ": block broken at " + q + " (two drives on one shaft line)");
            }
            MountState m = be.mountState(mAbs);
            if (t % 40 == 0 && m != null && m.turret != null) {
                StringBuilder sb = new StringBuilder();
                for (var d : m.turret.driveEntities(level)) if (d.pitch()) sb.append(String.format(Locale.ROOT, " [%s out %.3f flips %d coupled %d]",
                        d.getBlockPos().toShortString(), d.output(), d.signFlips(), d.coupledDrives().size()));
                FcsMod.LOG.info("[radar_fcs test] stress_twin_shaft t {} status {} hits {}{}", t, m.status, hits.get(), sb);
            }
            if (t == 400) {
                if (hits.get() < 10) throw new GameTestAssertException("two shaft drives: only " + hits.get() + " hits, status " + (m == null ? null : m.status));
                // мотор отнять у того, кто крутит: он раньше в списке орудия
                for (var d : m.turret.driveEntities(level)) {
                    if (!d.pitch()) continue;
                    stopped[0] = d.getBlockPos();
                    level.setBlock(d.getBlockPos().south(), Blocks.AIR.defaultBlockState(), 3);
                    break;
                }
            }
            if (t == 460) mark[0] = hits.get();                            // снаряды в полёте - не в счёт
            if (t == 860) {
                FcsMod.LOG.info("[radar_fcs test] stress_twin_shaft: hits {} with both, +{} after {} lost its motor", mark[0], hits.get() - mark[0],
                        stopped[0]);
                if (hits.get() - mark[0] < 10) throw new GameTestAssertException("the spare shaft drive did not take over: +" + (hits.get() - mark[0])
                        + " hits, status " + (m == null ? null : m.status));
                h.succeed();
            }
        });
    }

    /** Мотор за приводом наклона (сборка FcsGameTests.gunDrive ставит его за приводом или рядом). */
    private static BlockPos pitchMotor(GameTestHelper h, BlockPos drive) {
        for (Direction d : Direction.values()) {
            BlockPos q = drive.relative(d);
            if (h.getLevel().getBlockEntity(h.absolutePos(q)) instanceof com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) return q;
        }
        return null;
    }

    /** Мотор крутит в обратную сторону (игрок перещёлкнул значение). */
    private static void reverseMotor(GameTestHelper h, BlockPos motor) {
        if (motor != null && h.getLevel().getBlockEntity(h.absolutePos(motor))
                instanceof com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity m) {
            m.generatedSpeed.setValue(-m.generatedSpeed.getValue());
        }
    }

    private static void swapMode(GameTestHelper h, BlockPos drive) {
        BlockState s = h.getBlockState(drive);
        if (s.getBlock() instanceof GunDriveBlock) h.setBlock(drive, s.setValue(GunDriveBlock.PITCH, !s.getValue(GunDriveBlock.PITCH)));
    }

    private static void toggle(ServerLevel level, BlockPos mountAbs, net.minecraft.world.entity.player.Player player, int[] count) {
        if (dev.radarfcs.fcs.MountHolds.toggle(level, mountAbs, player)) count[0]++;
    }

    @SuppressWarnings("unused")
    private static Block block(String id) {
        return FcsGameTests.block(id);
    }
}
