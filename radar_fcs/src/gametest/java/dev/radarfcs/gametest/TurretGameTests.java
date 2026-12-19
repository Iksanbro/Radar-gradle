package dev.radarfcs.gametest;

import static dev.radarfcs.gametest.FcsGameTests.autocannon;
import static dev.radarfcs.gametest.FcsGameTests.fcsBare;
import static dev.radarfcs.gametest.FcsGameTests.floor;
import static dev.radarfcs.gametest.FcsGameTests.link;
import static dev.radarfcs.gametest.FcsGameTests.movingTarget;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import dev.radarfcs.FcsMod;
import dev.radarfcs.block.FireControlBlockEntity;
import dev.radarfcs.block.GunDriveBlock;
import dev.radarfcs.block.GunLinkBlockEntity;
import dev.radarfcs.block.RadarLinkBlock;
import dev.radarfcs.block.SightBlock;
import dev.radarfcs.block.SightBlockEntity;
import dev.radarfcs.fcs.MountState;
import dev.radarfcs.fcs.Status;
import dev.radarfcs.link.GunLinks;
import dev.radarfcs.link.LinkKind;
import dev.radarfcs.registry.FcsRegistry;
import java.util.List;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Орудия на вращателях: орудийная сеть (прицел, вращатели, станки CBC), обнаружение орудия вычислителем по радарному
 * линку на любой его части. Физика подшипников Sable проверяется в dev-клиенте.
 */
@GameTestHolder(FcsMod.MODID)
@PrefixGameTestTemplate(false)
public class TurretGameTests {
    private static final String ARENA = "arena";

    @BeforeBatch(batch = "turret") public static void b1(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "turret") public static void a1(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "turret_parts") public static void b2(ServerLevel l) { FcsGameTests.direct(l); }
    @BeforeBatch(batch = "turret_bearing") public static void b3(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "turret_bearing") public static void a3(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "drive_cog") public static void bDc(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "drive_cog") public static void aDc(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "turret_bearing_mount") public static void b9(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "turret_bearing_mount") public static void a9(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "turret_bearing_mount2") public static void b10(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "turret_bearing_mount2") public static void a10(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "turret_parts") public static void a2(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "turret_bearing_move") public static void a5(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "turret_bearing_nested") public static void a7(ServerLevel l) { FcsGameTests.cleanup(l); }
    @AfterBatch(batch = "turret_bearing_reuse") public static void a8(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "turret_bearing_three") public static void b6(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "turret_bearing_three") public static void a6(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "turret_bearing_split2") public static void b4(ServerLevel l) { FcsGameTests.direct(l); }
    @AfterBatch(batch = "turret_bearing_split2") public static void a4(ServerLevel l) { FcsGameTests.cleanup(l); }

    static GunLinkBlockEntity gunLink(GameTestHelper h, BlockPos attachedRel, Direction face, UUID net) {
        BlockPos at = attachedRel.relative(face);
        h.setBlock(at, FcsRegistry.GUN_LINK.get().defaultBlockState().setValue(RadarLinkBlock.FACING, face));
        FcsGameTests.CREATED.add(h.absolutePos(at));
        if (!(h.getLevel().getBlockEntity(h.absolutePos(at)) instanceof GunLinkBlockEntity be)) {
            throw new GameTestAssertException("no gun link at " + at);
        }
        be.setNetwork(net);
        return be;
    }

    /**
     * Прицел, привод орудия (без вращения) и автопушка. Радарный линк на прицеле: вычислитель видит орудие (одно
     * состояние на прицеле; прицел уже смотрит на цель - орудие на цели). Станок в орудийной сети - орудие стреляет им (состояние на
     * станке, его углы вычислитель не трогает и валы не блокирует - их могут крутить приводы). Прицел без орудийного
     * линка - орудие без приводов.
     */
    @GameTest(template = ARENA, batch = "turret", timeoutTicks = 400)
    public static void gunTurretGrouping(GameTestHelper h) {
        floor(h);
        BlockPos fcsPos = new BlockPos(6, 1, 28), rot = new BlockPos(10, 1, 30), sight = new BlockPos(12, 1, 30),
                mount = new BlockPos(10, 1, 36);
        autocannon(h, mount, Direction.EAST, 4, 64);
        FireControlBlockEntity be = fcsBare(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));        // цель стоит - иначе «нет целей»
        h.setBlock(rot, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP)
                .setValue(GunDriveBlock.PITCH, false));
        h.setBlock(sight, FcsRegistry.SIGHT.get().defaultBlockState().setValue(SightBlock.FACING, Direction.EAST));
        FcsGameTests.CREATED.add(h.absolutePos(rot));
        FcsGameTests.CREATED.add(h.absolutePos(sight));
        UUID gun = UUID.randomUUID();
        gunLink(h, rot, Direction.WEST, gun);
        gunLink(h, sight, Direction.UP, gun);
        link(h, sight, Direction.NORTH, fcsPos);
        SettingsGameTests.tough(movingTarget(h, EntityType.HUSK, new Vec3(30.5, 1, 30.5), 0, 0));
        BlockPos sAbs = h.absolutePos(sight), mAbs = h.absolutePos(mount), rAbs = h.absolutePos(rot);
        if (LinkKind.at(h.getLevel(), sAbs) != LinkKind.SIGHT || LinkKind.at(h.getLevel(), rAbs) != LinkKind.GUN_DRIVE) {
            throw new GameTestAssertException("sight/drive are not link equipment");
        }
        AtomicInteger phase = new AtomicInteger(), since = new AtomicInteger();
        float[] yaw0 = {Float.NaN};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            List<MountState> ms = be.mountStates();
            switch (phase.get()) {
                case 0 -> {                                         // орудие без станка: состояние на прицеле
                    if (t < 30) return;
                    List<BlockPos> group = GunLinks.group(h.getLevel(), sAbs);
                    if (!group.contains(rAbs)) throw new GameTestAssertException("gun group without drive: " + group);
                    if (ms.size() == 1 && ms.get(0).pos.equals(sAbs) && ms.get(0).turret != null && ms.get(0).mount == null
                            && ms.get(0).turret.drives.contains(rAbs)) {
                        gunLink(h, mount, Direction.NORTH, gun);   // станок в орудие
                        be.requestDiscover();
                        since.set(t);
                        phase.set(1);
                    } else if (t > 120) {
                        throw new GameTestAssertException("turret not discovered: " + describe(ms));
                    }
                }
                case 1 -> {                                         // станок в орудии: состояние на станке
                    MountState m = ms.size() == 1 ? ms.get(0) : null;
                    if (m != null && m.pos.equals(mAbs) && m.turret != null && m.mount != null && m.mount.isAssembled()) {
                        if (Float.isNaN(yaw0[0])) {
                            yaw0[0] = (float) m.mount.yaw();
                            since.set(t);
                        } else if (t - since.get() >= 40) {
                            // цель есть, но станок орудия не поворачивается сам - наводят приводы
                            if (Math.abs(m.mount.yaw() - yaw0[0]) > 0.01) {
                                throw new GameTestAssertException("turret mount was turned: " + yaw0[0] + " -> " + m.mount.yaw());
                            }
                            // валы станка орудия не блокируются: их могут крутить приводы (иначе орудие не наводится)
                            if (m.locked) throw new GameTestAssertException("turret mount shafts are locked");
                            h.setBlock(sight.above(), Blocks.AIR.defaultBlockState());   // прицел из орудия
                            be.requestDiscover();
                            since.set(t);
                            phase.set(2);
                        }
                    } else if (t - since.get() > 150) {
                        throw new GameTestAssertException("mount not part of the turret: " + describe(ms));
                    }
                }
                case 2 -> {                                         // прицел сам по себе: без приводов
                    if (ms.size() == 1 && ms.get(0).pos.equals(sAbs) && ms.get(0).status == Status.TURRET_NO_ROTATOR) {
                        h.succeed();
                    } else if (t - since.get() > 100) {
                        throw new GameTestAssertException("lone sight state wrong: " + describe(ms));
                    }
                }
                default -> { }
            }
        });
    }

    /**
     * Автопушка без контроллеров наводки: её валы крутят приводы орудия (курс - снизу, наклон - сбоку) от моторов
     * 256 об/мин. Станок и приводы - в одной орудийной сети, прицела нет: наводится ствол. Вычислитель должен довести
     * ствол валами CBC до цели (передаточное число учится) и попасть.
     */
    @GameTest(template = ARENA, batch = "turret", timeoutTicks = 600)
    public static void gunDrivesTurnMountByShafts(GameTestHelper h) {
        drivesTurnMount(h, false);
    }

    /**
     * То же вторым вариантом привода - выход валом (вход с одной стороны, выход с другой): приводы стоят на месте
     * контроллеров, моторы за ними, выход - прямо в валы станка.
     */
    @GameTest(template = ARENA, batch = "turret", timeoutTicks = 600)
    public static void gunDriveInlineTurnsMountByShafts(GameTestHelper h) {
        drivesTurnMount(h, true);
    }

    /**
     * Скорость выхода привода (значок на грани): 50 % и реверс у обоих приводов. Вычислитель не выходит за 50 %
     * (выход в кинетике - обратный), всё равно доводит ствол и попадает. Реверс, переключённый посреди работы (и цель
     * перешла на другое место), наведение не сбивает: выученный отклик переворачивается вместе с ним - попадания идут.
     */
    @GameTest(template = ARENA, batch = "turret", timeoutTicks = 900)
    public static void gunDriveSpeedLimitAndReverse(GameTestHelper h) {
        drivesTurnMount(h, false, 50, true);
    }

    private static void drivesTurnMount(GameTestHelper h, boolean inline) {
        drivesTurnMount(h, inline, 100, false);
    }

    private static void drivesTurnMount(GameTestHelper h, boolean inline, int speedPercent, boolean reverse) {
        floor(h);
        BlockPos mount = new BlockPos(10, 1, 32), fcsPos = new BlockPos(6, 1, 28);
        autocannon(h, mount, Direction.EAST, 4, 64);
        // контроллеры наводки -> приводы орудия (моторы на тех же валах остаются)
        BlockPos yawDrive, pitchDrive;
        Direction yawFace;
        if (inline) {
            yawDrive = mount.below();
            pitchDrive = mount.south();
            h.setBlock(yawDrive, FcsRegistry.GUN_DRIVE_INLINE.get().defaultBlockState()
                    .setValue(DirectionalKineticBlock.FACING, Direction.UP).setValue(GunDriveBlock.PITCH, false));
            h.setBlock(pitchDrive, FcsRegistry.GUN_DRIVE_INLINE.get().defaultBlockState()
                    .setValue(DirectionalKineticBlock.FACING, Direction.NORTH).setValue(GunDriveBlock.PITCH, true));
            yawFace = Direction.WEST;
            if (!(h.getLevel().getBlockEntity(h.absolutePos(yawDrive)) instanceof dev.radarfcs.block.GunDriveBlockEntity d)
                    || d.outputCog() != null || d.getType() != FcsRegistry.GUN_DRIVE_INLINE_BE.get()) {
                throw new GameTestAssertException("inline drive has a wrong block entity");
            }
        } else {
            yawDrive = FcsGameTests.gunDrive(h, mount.below(), Direction.UP, false, Direction.EAST, 64);
            pitchDrive = FcsGameTests.gunDrive(h, mount.south(), Direction.NORTH, true, Direction.EAST, 64);
            yawFace = FcsGameTests.driveLinkFace(Direction.WEST, Direction.EAST);
        }
        UUID gun = UUID.randomUUID();
        gunLink(h, mount, Direction.NORTH, gun);
        gunLink(h, yawDrive, yawFace, gun);
        gunLink(h, pitchDrive, Direction.EAST, gun);
        boolean limited = speedPercent < 100 || reverse;
        dev.radarfcs.block.GunDriveBlockEntity[] drv = new dev.radarfcs.block.GunDriveBlockEntity[2];
        if (limited) {
            int i = 0;
            for (BlockPos p : new BlockPos[]{yawDrive, pitchDrive}) {
                if (!(h.getLevel().getBlockEntity(h.absolutePos(p)) instanceof dev.radarfcs.block.GunDriveBlockEntity d)) {
                    throw new GameTestAssertException("no drive at " + p);
                }
                d.speed.set(speedPercent, reverse);
                drv[i++] = d;
            }
        }
        float cap = speedPercent / 100f + 0.001f;
        int[] flip = {-1};                                                 // попаданий к переключению реверса
        FireControlBlockEntity be = FcsGameTests.fcs(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        // цель сбоку и выше: нужен и поворот, и подъём ствола
        var target = SettingsGameTests.tough(movingTarget(h, EntityType.HUSK, new Vec3(28.5, 4, 46.5), 0, 0));
        h.setBlock(new BlockPos(28, 3, 46), Blocks.STONE.defaultBlockState());
        AtomicInteger hits = FcsGameTests.countHits(h, target);
        BlockPos mAbs = h.absolutePos(mount);
        float[] yaw0 = {Float.NaN};
        h.onEachTick(() -> {
            List<MountState> ms = be.mountStates();
            MountState m = ms.isEmpty() ? null : ms.get(0);
            if (limited) for (var d : drv) {
                if (Math.abs(d.output()) > cap) throw new GameTestAssertException("drive output " + d.output() + " above " + speedPercent + "%");
                if (d.output() != 0 && Math.signum(d.kineticOutput()) != (d.speed.reversed() ? -1 : 1) * Math.signum(d.output())) {
                    throw new GameTestAssertException("reverse not applied: output " + d.output() + ", kinetic " + d.kineticOutput());
                }
            }
            if (m == null || m.mount == null || !m.mount.isAssembled()) return;
            if (m.turret == null || !m.pos.equals(mAbs)) throw new GameTestAssertException("mount is not a gun with drives: " + describe(ms));
            if (Float.isNaN(yaw0[0])) yaw0[0] = (float) m.mount.yaw();
            // реверс переключается посреди работы (после первых попаданий), цель переходит на другое место
            if (limited && flip[0] < 0 && hits.get() >= 2) {
                flip[0] = hits.get();
                for (var d : drv) d.speed.set(speedPercent, !reverse);
                h.setBlock(new BlockPos(24, 3, 52), Blocks.STONE.defaultBlockState());
                Vec3 to = h.absoluteVec(new Vec3(24.5, 4, 52.5));
                target.teleportTo(to.x, to.y, to.z);
            }
            if (limited ? flip[0] >= 0 && hits.get() >= flip[0] + 3 : hits.get() >= 3) {
                FcsMod.LOG.info("[radar_fcs test] gun_drives{}: hits {} at t={}, yaw {} -> {}, pitch {}, status {}, miss {}",
                        inline ? " (inline)" : limited ? " (speed " + speedPercent + "%, reverse flipped after " + flip[0] + " hits)" : "", hits.get(),
                        h.getTick(), yaw0[0], String.format(java.util.Locale.ROOT, "%.1f", m.mount.yaw()),
                        String.format(java.util.Locale.ROOT, "%.1f", m.mount.pitch()), m.status,
                        String.format(java.util.Locale.ROOT, "%.2f", m.predictedMiss));
                h.succeed();
            } else if (h.getTick() > (limited ? 860 : 560)) {
                throw new GameTestAssertException("gun drives did not bring the barrel on target: hits " + hits.get() + ", flip " + flip[0] + ", status "
                        + m.status + ", yaw " + m.mount.yaw() + ", pitch " + m.mount.pitch() + ", err " + m.aimError);
            }
        });
    }

    /**
     * Сборка и разборка станка CBC через передатчики на нём (ПКМ пустой рукой): радарный передатчик вычислителя и
     * орудийный. Вычислитель собрал пушку; ПКМ по радарному - разобрана, и вычислитель её сам не собирает (статус
     * «разобрана» 100 тиков); ПКМ по орудийному - собрана, вычислитель снова ею управляет; ещё раз по орудийному -
     * разобрана, по радарному - собрана.
     */
    @GameTest(template = ARENA, batch = "turret", timeoutTicks = 400)
    public static void linksAssembleAndDisassembleMount(GameTestHelper h) {
        floor(h);
        BlockPos mount = new BlockPos(10, 1, 32), fcsPos = new BlockPos(6, 1, 28);
        autocannon(h, mount, Direction.EAST, 4, 64);
        gunLink(h, mount, Direction.NORTH, UUID.randomUUID());
        FireControlBlockEntity be = FcsGameTests.fcs(h, fcsPos);            // радарный передатчик - на свободной грани
        BlockPos mAbs = h.absolutePos(mount);
        BlockPos radarLink = null, gunLinkPos = null;
        for (Direction d : Direction.values()) {
            var at = h.getLevel().getBlockEntity(mAbs.relative(d));
            if (at instanceof dev.radarfcs.block.RadarLinkBlockEntity r && r.attached().equals(mAbs)) radarLink = mAbs.relative(d);
            if (at instanceof GunLinkBlockEntity g && g.attached().equals(mAbs)) gunLinkPos = mAbs.relative(d);
        }
        if (radarLink == null || gunLinkPos == null) throw new GameTestAssertException("links on the mount not found");
        BlockPos rl = radarLink, gl = gunLinkPos;
        net.minecraft.world.entity.player.Player player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        java.util.function.Consumer<BlockPos> click = pos -> {
            net.minecraft.world.level.block.state.BlockState st = h.getLevel().getBlockState(pos);
            st.useWithoutItem(h.getLevel(), player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        };
        AtomicInteger phase = new AtomicInteger(), since = new AtomicInteger();
        List<String> log = new java.util.ArrayList<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            MountState m = be.mountState(mAbs);
            if (m == null || m.mount == null) return;
            boolean assembled = m.mount.isAssembled();
            switch (phase.get()) {
                case 0 -> {                                            // вычислитель собрал - разобрать радарным
                    if (assembled && t > 20) {
                        click.accept(rl);
                        if (m.mount.isAssembled()) h.fail("radar link did not disassemble the mount");
                        log.add("radar link: disassembled at t=" + t);
                        since.set(t);
                        phase.set(1);
                    } else if (t > 150) {
                        h.fail("computer did not assemble the mount");
                    }
                }
                case 1 -> {                                            // вычислитель сам не собирает
                    if (assembled) h.fail("computer reassembled a mount disassembled by a link");
                    if (t - since.get() >= 100) {
                        if (m.status != Status.DISASSEMBLED) h.fail("status " + m.status + ", expected DISASSEMBLED");
                        click.accept(gl);
                        if (!m.mount.isAssembled()) h.fail("gun link did not assemble the mount: " + m.mount.assemblyError());
                        log.add("held 100 ticks, gun link: assembled at t=" + t);
                        since.set(t);
                        phase.set(2);
                    }
                }
                case 2 -> {                                            // снова под вычислителем
                    if (!assembled) h.fail("mount fell apart after assembling by a link");
                    if (m.status != Status.DISASSEMBLED && m.status != Status.NOT_ASSEMBLED && t - since.get() >= 10) {
                        log.add("computer controls again: " + m.status);
                        click.accept(gl);
                        if (m.mount.isAssembled()) h.fail("gun link did not disassemble the mount");
                        click.accept(rl);
                        if (!m.mount.isAssembled()) h.fail("radar link did not assemble the mount");
                        phase.set(3);
                    } else if (t - since.get() > 60) {
                        h.fail("computer did not take the mount back: " + m.status);
                    }
                }
                default -> { }
            }
        });
        h.succeedWhen(() -> {
            if (phase.get() < 3) throw new GameTestAssertException("phase " + phase.get() + ": " + log);
            FcsMod.LOG.info("[radar_fcs test] link assembly: {}", log);
        });
    }

    /**
     * Варианты привода переделываются друг в друга крафтом одного блока (как коробка передач Create и вертикальная):
     * привод -> привод с выходом валом -> привод. Рецепты - только с Aeronautics (без него привод и так с выходом валом).
     */
    @GameTest(template = ARENA, batch = "turret", timeoutTicks = 20)
    public static void gunDriveVariantsCycleByCrafting(GameTestHelper h) {
        net.minecraft.world.item.Item drive = FcsRegistry.GUN_DRIVE_ITEM.get(), inline = FcsRegistry.GUN_DRIVE_INLINE_ITEM.get();
        net.minecraft.world.item.ItemStack a = craftOne(h, drive), b = craftOne(h, inline);
        if (dev.radarfcs.compat.Mods.SIMULATED) {
            if (!a.is(inline) || !b.is(drive)) throw new GameTestAssertException("drive variants do not cycle: " + a + ", " + b);
        } else if (!a.isEmpty() || !b.isEmpty()) {
            throw new GameTestAssertException("drive variant recipes without Aeronautics: " + a + ", " + b);
        }
        h.succeed();
    }

    private static net.minecraft.world.item.ItemStack craftOne(GameTestHelper h, net.minecraft.world.item.Item item) {
        java.util.List<net.minecraft.world.item.ItemStack> grid = new java.util.ArrayList<>(java.util.Collections.nCopies(9, net.minecraft.world.item.ItemStack.EMPTY));
        grid.set(4, new net.minecraft.world.item.ItemStack(item));
        var in = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, grid);
        return h.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, in, h.getLevel())
                .map(r -> r.value().assemble(in, h.getLevel().registryAccess()))
                .orElse(net.minecraft.world.item.ItemStack.EMPTY);
    }

    /**
     * Настройки орудия (Shift+ПКМ по орудийному линку): автоприцел выключен - орудие не ведёт цель и не стреляет
     * (статус «только камера»); стрельба выключена - наводится, но не стреляет; всё включено - попадает.
     * Настройки расходятся на все линки сети, имя - в сводке вычислителя.
     */
    @GameTest(template = ARENA, batch = "turret", timeoutTicks = 700)
    public static void gunSettingsAutoAimAndFire(GameTestHelper h) {
        floor(h);
        BlockPos mount = new BlockPos(10, 1, 32), fcsPos = new BlockPos(6, 1, 28);
        autocannon(h, mount, Direction.EAST, 4, 64);
        BlockPos yawDrive = FcsGameTests.gunDrive(h, mount.below(), Direction.UP, false, Direction.EAST, 64);
        BlockPos pitchDrive = FcsGameTests.gunDrive(h, mount.south(), Direction.NORTH, true, Direction.EAST, 64);
        UUID gun = UUID.randomUUID();
        GunLinkBlockEntity l1 = gunLink(h, mount, Direction.NORTH, gun);
        GunLinkBlockEntity l2 = gunLink(h, yawDrive, FcsGameTests.driveLinkFace(Direction.WEST, Direction.EAST), gun);
        gunLink(h, pitchDrive, Direction.EAST, gun);
        FireControlBlockEntity be = FcsGameTests.fcs(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        var target = SettingsGameTests.tough(movingTarget(h, EntityType.HUSK, new Vec3(28.5, 4, 40.5), 0, 0));
        h.setBlock(new BlockPos(28, 3, 40), Blocks.STONE.defaultBlockState());
        AtomicInteger hits = FcsGameTests.countHits(h, target);
        AtomicInteger phase = new AtomicInteger(), since = new AtomicInteger();
        float[] yaw0 = {Float.NaN};
        boolean[] sawHold = {false};
        List<String> log = new java.util.ArrayList<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            List<MountState> ms = be.mountStates();
            MountState m = ms.isEmpty() ? null : ms.get(0);
            switch (phase.get()) {
                case 0 -> {                                         // автоприцел выключен
                    if (t < 5) return;
                    l1.saveSettings(new dev.radarfcs.fcs.GunSettings(dev.radarfcs.fcs.GunSettings.Type.AUTOCANNON, false, true, "Зенитка-1", 0));
                    if (!l2.settings().name.equals("Зенитка-1") || l2.settings().autoAim) throw new GameTestAssertException("settings not shared: " + l2.settings().write());
                    since.set(t);
                    phase.set(1);
                }
                case 1 -> {
                    if (m == null || m.mount == null || !m.mount.isAssembled()) return;
                    // до сохранения настроек автоприцел был включён: курс - через 20 тиков после выключения
                    if (t - since.get() == 20) yaw0[0] = (float) m.mount.yaw();
                    if (t - since.get() < 80 || Float.isNaN(yaw0[0])) return;
                    if (m.status != Status.GUN_AUTO_OFF || hits.get() > 0 || Math.abs(m.mount.yaw() - yaw0[0]) > 0.5)
                        throw new GameTestAssertException("auto-aim off still engaged: " + m.status + " hits " + hits.get() + " yaw " + yaw0[0] + " -> " + m.mount.yaw());
                    if (!"Зенитка-1".equals(be.summary().getList("Mounts", 10).getCompound(0).getString("G"))) throw new GameTestAssertException("gun name not in summary");
                    log.add("auto-aim off: idle, yaw kept");
                    l2.saveSettings(new dev.radarfcs.fcs.GunSettings(dev.radarfcs.fcs.GunSettings.Type.AUTOCANNON, true, false, "Зенитка-1", 0));
                    since.set(t);
                    phase.set(2);
                }
                case 2 -> {                                         // стрельба выключена - наводится без огня
                    if (m != null && m.status == Status.HOLD) sawHold[0] = true;
                    if (t - since.get() < 100) return;
                    if (hits.get() > 0 || m == null || !sawHold[0] || Math.abs(m.mount.yaw() - yaw0[0]) < 5)
                        throw new GameTestAssertException("fire off: status " + (m == null ? null : m.status) + " hits " + hits.get()
                                + " yaw " + yaw0[0] + " -> " + (m == null ? 0 : m.mount.yaw()) + " pitch " + (m == null ? 0 : m.mount.pitch())
                                + " err " + (m == null ? 0 : m.aimError) + " miss " + (m == null ? 0 : m.predictedMiss) + " tol "
                                + (m == null ? 0 : m.tolerance));
                    log.add("fire off: aimed " + String.format(java.util.Locale.ROOT, "%.1f", m.mount.yaw() - yaw0[0]) + " deg, no shots");
                    l1.saveSettings(new dev.radarfcs.fcs.GunSettings(dev.radarfcs.fcs.GunSettings.Type.AUTOCANNON, true, true, "Зенитка-1", 0));
                    since.set(t);
                    phase.set(3);
                }
                case 3 -> {
                    if (hits.get() >= 2) {
                        log.add("all on: hits " + hits.get() + " after " + (t - since.get()) + " ticks");
                        FcsMod.LOG.info("[radar_fcs test] gun_settings: {}", log);
                        h.succeed();
                    } else if (t - since.get() > 200) {
                        throw new GameTestAssertException("no hits with settings on: " + (m == null ? null : m.status));
                    }
                }
                default -> { }
            }
        });
    }

    /**
     * Основная пушка (Shift+ПКМ по орудийному линку на станке): в орудии два станка без прицела, приводы крутят только
     * второй. Он отмечен основным - вычислитель наводит по его стволу (ключ и ведущий орудия) и попадает.
     */
    @GameTest(template = ARENA, batch = "turret", timeoutTicks = 500)
    public static void gunMainMountIsAimReference(GameTestHelper h) {
        floor(h);
        BlockPos other = new BlockPos(10, 1, 24), mount = new BlockPos(10, 1, 32), fcsPos = new BlockPos(6, 1, 28);
        autocannon(h, other, Direction.EAST, 4, 64);
        autocannon(h, mount, Direction.EAST, 4, 64);
        BlockPos yawDrive = FcsGameTests.gunDrive(h, mount.below(), Direction.UP, false, Direction.EAST, 64);
        BlockPos pitchDrive = FcsGameTests.gunDrive(h, mount.south(), Direction.NORTH, true, Direction.EAST, 64);
        UUID gun = UUID.randomUUID();
        gunLink(h, other, Direction.NORTH, gun);
        GunLinkBlockEntity onMain = gunLink(h, mount, Direction.NORTH, gun);
        gunLink(h, yawDrive, FcsGameTests.driveLinkFace(Direction.WEST, Direction.EAST), gun);
        gunLink(h, pitchDrive, Direction.EAST, gun);
        FireControlBlockEntity be = FcsGameTests.fcs(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        onMain.saveSettings(new dev.radarfcs.fcs.GunSettings(dev.radarfcs.fcs.GunSettings.Type.AUTOCANNON, true, true, "", 0, h.absolutePos(mount)));
        be.requestDiscover();
        var target = SettingsGameTests.tough(movingTarget(h, EntityType.HUSK, new Vec3(28.5, 4, 46.5), 0, 0));
        h.setBlock(new BlockPos(28, 3, 46), Blocks.STONE.defaultBlockState());
        AtomicInteger hits = FcsGameTests.countHits(h, target);
        BlockPos mAbs = h.absolutePos(mount);
        h.onEachTick(() -> {
            MountState lead = null;
            for (MountState m : be.mountStates()) if (m.turret != null && m.pos.equals(m.turret.leader)) lead = m;
            if (lead == null) return;
            if (!lead.pos.equals(mAbs) || !lead.turret.key.equals(mAbs))
                throw new GameTestAssertException("main gun is not the leader: leader " + lead.pos + " key " + lead.turret.key);
            if (hits.get() >= 2) {
                FcsMod.LOG.info("[radar_fcs test] gun_main: main gun leads, hits {} at t={}", hits.get(), h.getTick());
                h.succeed();
            } else if (h.getTick() > 460) {
                throw new GameTestAssertException("main gun did not hit: " + lead.status + " err " + lead.aimError);
            }
        });
    }

    /**
     * Своя поворотная часть сборного орудия - не цель (как в 1.0): прицел на постройке Sable (поворотная часть
     * подшипника), рядом - вторая постройка без блоков мода (платформа между подшипниками). Радар видит обе как
     * корабли; с 1.1-Test корабли - свой-чужой только по транспондеру и неподвижные не сбрасываются, и орудие наводилось
     * на собственную платформу. Орудие должно вести хаска и ни разу не взять свою постройку.
     */
    @GameTest(template = ARENA, batch = "turret_parts", timeoutTicks = 300)
    public static void gunNeverTargetsItsOwnTurretParts(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("sable")) {
            h.succeed();
            return;
        }
        floor(h);
        BlockPos fcsPos = new BlockPos(6, 1, 28), drive = new BlockPos(10, 1, 30), sight = new BlockPos(12, 2, 30);
        FireControlBlockEntity be = fcsBare(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        h.setBlock(drive, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP)
                .setValue(GunDriveBlock.PITCH, false));
        FcsGameTests.CREATED.add(h.absolutePos(drive));
        h.setBlock(sight.below(), Blocks.IRON_BLOCK.defaultBlockState());
        h.setBlock(sight, FcsRegistry.SIGHT.get().defaultBlockState().setValue(SightBlock.FACING, Direction.EAST));
        FcsGameTests.CREATED.add(h.absolutePos(sight));
        UUID gun = UUID.randomUUID();
        gunLink(h, sight, Direction.UP, gun);
        gunLink(h, drive, Direction.EAST, gun);
        link(h, drive, Direction.WEST, fcsPos);
        for (int x = 13; x <= 14; x++) for (int y = 1; y <= 2; y++) h.setBlock(new BlockPos(x, y, 30), Blocks.IRON_BLOCK.defaultBlockState());
        Object part = SableTestSupport.staticSub(h, sight.below(), sight.above());        // поворотная часть с прицелом
        Object platform = SableTestSupport.staticSub(h, new BlockPos(13, 1, 30), new BlockPos(14, 2, 30));   // без блоков мода
        UUID partId = SableTestSupport.subId(part), platformId = SableTestSupport.subId(platform);
        var husk = SettingsGameTests.tough(movingTarget(h, EntityType.HUSK, new Vec3(34.5, 1, 40.5), 0, 0));
        AtomicInteger huskTicks = new AtomicInteger();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (t < 30) return;
            for (MountState m : be.mountStates()) {
                if (m.targetId == null) continue;
                if (m.targetId.equals(partId.toString()) || m.targetId.equals(platformId.toString())) {
                    throw new GameTestAssertException("gun targets its own turret part " + m.targetId + " (" + m.targetName + ")");
                }
                if (m.targetId.equals(husk.getUUID().toString())) huskTicks.incrementAndGet();
            }
            if (t >= 200) {
                if (huskTicks.get() < 20) throw new GameTestAssertException("gun did not engage the husk: " + describe(be.mountStates()));
                h.succeed();
            }
        });
    }

    /**
     * Вал насквозь подшипника орудия: мотор под подшипником, над ним вал (поворотная часть). После сборки вал в плоте
     * поворотной части крутится от мотора через подшипник, а сама поворотная часть стоит (шестерни рядом нет).
     */
    @GameTest(template = ARENA, batch = "turret_bearing_shaft", timeoutTicks = 200)
    public static void gunBearingShaftPassesThrough(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        BlockPos bearing = new BlockPos(20, 2, 20);
        FcsGameTests.motor(h, bearing.below(), Direction.UP, 64);
        h.setBlock(bearing, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        h.setBlock(bearing.above(), FcsGameTests.block("create:shaft").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y));
        h.setBlock(bearing.above(2), FcsGameTests.block("create:andesite_casing").defaultBlockState());
        FcsGameTests.CREATED.add(h.absolutePos(bearing));
        BlockPos a = h.absolutePos(bearing.above());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 1, a.getY() + 2, a.getZ() + 1)));
        net.minecraft.world.entity.player.Player pl = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        pl.setShiftKeyDown(true);
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (!(h.getLevel().getBlockEntity(h.absolutePos(bearing)) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) {
                throw new GameTestAssertException("no gun bearing");
            }
            if (t == 5) {
                g.assembleNow();
                SableTestSupport.trackId(h.getLevel(), g.subLevel());
                if (!g.assembled() || g.plotFront() == null) throw new GameTestAssertException("bearing did not assemble");
                return;
            }
            if (t < 40) return;
            float in = g.getSpeed();
            float out = h.getLevel().getBlockEntity(g.plotFront()) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity k ? k.getSpeed() : 0;
            FcsMod.LOG.info("[radar_fcs test] bearing passthrough t {} bearing {} rpm, shaft on the turning part {} rpm, angle {}", t, in, out,
                    String.format(java.util.Locale.ROOT, "%.2f", g.angle()));
            if (Math.abs(in) < 1 || Math.abs(out) < 1) {
                if (t > 120) throw new GameTestAssertException("shaft does not pass through: bearing " + in + " rpm, turning part " + out + " rpm");
                return;
            }
            if (Math.abs(g.angle()) > 0.5) throw new GameTestAssertException("turning part turned without a cogwheel: " + g.angle());
            h.succeed();
        });
    }

    /**
     * Орудие из отзыва игрока: три станка автопушек на подшипнике орудия (курс), их валы наклона соединены и идут к
     * одному приводу наклона, привод курса крутит шестерню подшипника; прицела нет - наводится ствол ведущего станка.
     * Цель обходит орудие и перескакивает на другую сторону (большие развороты), орудие стреляет (отдача). Привод не
     * должен «переучиться» на неверный знак и раскачивать орудие: после каждого разворота ствол сходится к цели.
     */
    @GameTest(template = ARENA, batch = "turret_bearing_three", timeoutTicks = 3000)
    public static void gunBearingTurretOfThreeMountsHoldsSteady(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        // привод курса - вплотную к подшипнику: его выходная шестерня в зацеплении с кольцом
        BlockPos fcsPos = new BlockPos(6, 1, 22), yaw = new BlockPos(10, 3, 30), yawDrive = yaw.east();
        FcsGameTests.motor(h, yawDrive.below(), Direction.UP, 256);
        h.setBlock(yawDrive, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP)
                .setValue(GunDriveBlock.PITCH, false));
        h.setBlock(yaw, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        var casing = FcsGameTests.block("create:andesite_casing").defaultBlockState();
        for (int x = 8; x <= 12; x++) for (int z = 27; z <= 32; z++) h.setBlock(new BlockPos(x, 4, z), casing);
        // три станка в ряд: вал наклона проходит станки насквозь - один привод наклона на все (шестерня на валу станков)
        List<BlockPos> mounts = List.of(new BlockPos(10, 5, 29), new BlockPos(10, 5, 30), new BlockPos(10, 5, 31));
        for (BlockPos mp : mounts) FcsGameTests.autocannonBare(h, mp, Direction.EAST, 3, 512);
        BlockPos pitchDrive = FcsGameTests.gunDrive(h, new BlockPos(10, 5, 28), Direction.SOUTH, true, Direction.EAST, 64);
        for (BlockPos p : List.of(yawDrive, yaw, pitchDrive)) FcsGameTests.CREATED.add(h.absolutePos(p));
        for (BlockPos p : mounts) FcsGameTests.CREATED.add(h.absolutePos(p));
        UUID gun = UUID.randomUUID();
        for (BlockPos mp : mounts) gunLink(h, mp, Direction.WEST, gun);
        gunLink(h, pitchDrive, FcsGameTests.driveLinkFace(Direction.WEST, Direction.EAST), gun);
        gunLink(h, yawDrive, Direction.EAST, gun);
        FireControlBlockEntity be = fcsBare(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        link(h, yawDrive, Direction.SOUTH, fcsPos);
        BlockPos a = h.absolutePos(new BlockPos(8, 4, 27));
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 7, a.getY() + 5, a.getZ() + 6)));
        var husk = SettingsGameTests.tough(movingTarget(h, EntityType.HUSK, new Vec3(32.5, 2, 30.5), 0, 0));
        husk.setNoGravity(true);
        Vec3 center = h.absoluteVec(new Vec3(10.5, 7, 30.5));
        // цель: прыжок на новую сторону каждые 300 тиков, между прыжками - медленный обход вокруг орудия;
        // с 2400 тика - вплотную внизу, ниже предела наклона станков (ствол упирается)
        double[] jumps = {0, 150, 300, 90, 240, 30, 180, 330};
        double[] ang = {0};
        // тиков «на цели» (< 3°), точно (< 1°), вне цели, наибольшее подряд вне цели
        int[] stats = new int[4];
        int[] since = {0};
        double[] stopPitch = {Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        int[] flipsAtStop = {-1};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (t == 5) {
                if (h.getLevel().getBlockEntity(h.absolutePos(yaw)) instanceof dev.radarfcs.block.GunBearingBlockEntity g) {
                    g.assembleNow();
                    SableTestSupport.trackId(h.getLevel(), g.subLevel());
                    if (!g.assembled()) throw new GameTestAssertException("gun bearing did not assemble");
                } else throw new GameTestAssertException("no gun bearing");
                be.requestDiscover();
                return;
            }
            if (t == 6) {
                for (var e : h.getLevel().getEntitiesOfClass(com.simibubi.create.content.contraptions.glue.SuperGlueEntity.class,
                        new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(64))) e.discard();
                return;
            }
            int seg = t / 300;
            if (t < 2400) {
                if (t % 300 == 0) ang[0] = jumps[seg % jumps.length];
                else ang[0] += (seg % 2 == 0 ? 1 : -1) * 0.6;
                double r = Math.toRadians(ang[0]), height = 2 + (seg % 3) * 5;
                husk.setPos(center.x + 22 * Math.cos(r), center.y - 7 + height, center.z + 22 * Math.sin(r));
            } else {
                husk.setPos(center.x + 5, center.y - 6, center.z);           // ~50° вниз: ниже предела станков
            }
            husk.setDeltaMovement(Vec3.ZERO);
            if (t < 60) return;
            MountState m = null;
            for (MountState ms : be.mountStates()) if (ms.turret != null && ms.pos.equals(ms.turret.leader)) m = ms;
            if (m == null) {
                if (t > 400) throw new GameTestAssertException("turret of three mounts not found: " + describe(be.mountStates()));
                return;
            }
            List<dev.radarfcs.block.GunDriveBlockEntity> drives = m.turret.driveEntities(h.getLevel());
            int flips = 0;
            for (var dr : drives) flips += dr.signFlips();
            if (t % 20 == 0) {
                StringBuilder sb = new StringBuilder();
                for (var dr : drives) sb.append(String.format(java.util.Locale.ROOT, " [%s out %.2f gain %.4f flips %d hold %d blk %s%s]",
                        dr.pitch() ? "P" : "Y", dr.output(), dr.gain(), dr.signFlips(), dr.holdTicks(), dr.blocked(1) ? "+" : "", dr.blocked(-1) ? "-" : ""));
                for (var gb : dev.radarfcs.block.GunBearingBlockEntity.active()) sb.append(String.format(java.util.Locale.ROOT,
                        " {angle %.1f target %.1f}", gb.angle(), gb.target()));
                FcsMod.LOG.info("[radar_fcs test] three_mounts t {} status {} target {} pitch {} mounts {} err {}{}", t, m.status,
                        m.targetName, m.mount == null ? "?" : String.format(java.util.Locale.ROOT, "%.1f", m.mount.pitch()),
                        m.turret.mounts.size(), String.format(java.util.Locale.ROOT, "%.2f", m.aimError), sb);
            }
            if (t >= 2400) {
                // цель ниже предела наклона: ствол стоит у предела, а не качается, знак приводов не переучивается
                if (t == 2500) flipsAtStop[0] = flips;
                if (t >= 2500 && m.mount != null) {
                    stopPitch[0] = Math.min(stopPitch[0], m.mount.pitch());
                    stopPitch[1] = Math.max(stopPitch[1], m.mount.pitch());
                }
                if (t < 2800) return;
                double swing = stopPitch[1] - stopPitch[0];
                FcsMod.LOG.info("[radar_fcs test] three_mounts: on target {} ticks (within 1 deg {}), off {} ticks, longest off {}, "
                                + "sign flips {}, at the pitch stop: status {} swing {} deg, flips {}", stats[0], stats[3], stats[1], stats[2],
                        flips, m.status, String.format(java.util.Locale.ROOT, "%.2f", swing), flips - flipsAtStop[0]);
                if (stats[2] > 60) throw new GameTestAssertException("turret does not settle (dancing): off target " + stats[2]
                        + " ticks in a row, sign flips " + flips);
                if (stats[3] < 0.6 * (stats[0] + stats[1])) {
                    throw new GameTestAssertException("turret lags behind a moving target: within 1 deg only " + stats[3] + " of "
                            + (stats[0] + stats[1]) + " ticks");
                }
                // частые поправки приводов не ломают станки на валу наклона («мерцание» Create): все три станка в орудии
                if (m.turret.mounts.size() != 3) throw new GameTestAssertException("a cannon mount of the turret was lost: " + m.turret.mounts);
                if (swing > 2 || flips != flipsAtStop[0]) {
                    throw new GameTestAssertException("barrel sways at the pitch stop: " + String.format(java.util.Locale.ROOT, "%.2f", swing)
                            + " deg, sign flips there " + (flips - flipsAtStop[0]));
                }
                h.succeed();
                return;
            }
            if (t % 300 < 120) return;                          // после прыжка - время на разворот
            if (m.aimError < 3) {
                stats[0]++;
                if (m.aimError < 1) stats[3]++;
                since[0] = 0;
            } else {
                stats[1]++;
                stats[2] = Math.max(stats[2], ++since[0]);
            }
        });
    }

    /**
     * Отчёт игрока: подшипник орудия, поставленный на уже собранную постройку (под-уровень), собирал свою часть в
     * координатах плота (~28 млн блоков), а не рядом с постройкой. Подшипник курса с колонной собран; на колонне (в
     * плоте) ставятся ещё два подшипника: один с блоком перед гранью, другой с пустой гранью - и собираются. Их новые
     * постройки - рядом с родительской, шарниры стоят; разборка возвращает блок на место в плоте родительской.
     */
    @GameTest(template = ARENA, batch = "turret_bearing_nested", timeoutTicks = 200)
    public static void gunBearingAssemblesOnSubLevel(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        BlockPos yaw = new BlockPos(10, 3, 30);
        h.setBlock(yaw, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        var casing = FcsGameTests.block("create:andesite_casing").defaultBlockState();
        h.setBlock(yaw.above(), casing);
        h.setBlock(yaw.above(2), casing);
        FcsGameTests.CREATED.add(h.absolutePos(yaw));
        BlockPos a = h.absolutePos(yaw.above());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 1, a.getY() + 2, a.getZ() + 1)));
        // BlockEntity[], не GunBearingBlockEntity[]: массив уходит в сигнатуру лямбды, а без Simulated класса подшипника
        // нет - регистрация тестов (getDeclaredMethods) падала бы в сборке без Aeronautics
        net.minecraft.world.level.block.entity.BlockEntity[] nested = new net.minecraft.world.level.block.entity.BlockEntity[2];
        BlockPos[] nestedPos = new BlockPos[2];
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (!(level.getBlockEntity(h.absolutePos(yaw)) instanceof dev.radarfcs.block.GunBearingBlockEntity base)) {
                throw new GameTestAssertException("no gun bearing");
            }
            if (t == 5) {
                base.assembleNow();
                SableTestSupport.trackId(level, base.subLevel());
                if (!base.assembled()) throw new GameTestAssertException("base bearing did not assemble");
                return;
            }
            if (t == 8) {
                // на колонне в плоте: подшипник A на вершине (вбок, перед гранью - блок), подшипник B сбоку (грань пустая)
                BlockPos top = base.platePos().above(2);
                nestedPos[0] = top.above();
                nestedPos[1] = top.north();
                level.setBlock(nestedPos[0], dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState()
                        .setValue(DirectionalKineticBlock.FACING, Direction.EAST), 3);
                level.setBlock(nestedPos[0].east(), casing, 3);
                level.setBlock(nestedPos[1], dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState()
                        .setValue(DirectionalKineticBlock.FACING, Direction.NORTH), 3);
                for (int i = 0; i < 2; i++) {
                    if (!(level.getBlockEntity(nestedPos[i]) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) {
                        throw new GameTestAssertException("could not place a gun bearing on the sub-level at " + nestedPos[i]);
                    }
                    nested[i] = g;
                }
                return;
            }
            if (t == 10) {
                for (var e : nested) {
                    var g = (dev.radarfcs.block.GunBearingBlockEntity) e;
                    g.assembleNow();
                    SableTestSupport.trackId(level, g.subLevel());
                    if (!g.assembled()) throw new GameTestAssertException("gun bearing on the sub-level did not assemble at " + g.getBlockPos());
                }
                return;
            }
            if (t == 14 || t == 40) {
                org.joml.Vector3dc parent = SableTestSupport.subPosition(level, base.subLevel());
                for (int i = 0; i < 2; i++) {
                    var g = (dev.radarfcs.block.GunBearingBlockEntity) nested[i];
                    org.joml.Vector3dc child = SableTestSupport.subPosition(level, g.subLevel());
                    double d = child == null || parent == null ? Double.POSITIVE_INFINITY : child.distance(parent);
                    FcsMod.LOG.info("[radar_fcs test] bearing_nested t {} {}: parent at {}, new part at {} ({} blocks), joint {}, angle {}", t,
                            i == 0 ? "A (block in front)" : "B (empty front)", parent, child, String.format(java.util.Locale.ROOT, "%.1f", d),
                            g.jointed(), String.format(java.util.Locale.ROOT, "%.2f", g.angle()));
                    if (!(d < 8)) throw new GameTestAssertException("new part of bearing " + (i == 0 ? "A" : "B") + " is " + d
                            + " blocks from its structure: " + child + " vs " + parent);
                    if (!g.jointed()) throw new GameTestAssertException("no joint on the nested bearing " + (i == 0 ? "A" : "B"));
                }
                if (t == 40) ((dev.radarfcs.block.GunBearingBlockEntity) nested[0]).assembleNextTick = true;              // ПКМ - разобрать A
                return;
            }
            if (t == 44) {
                if (((dev.radarfcs.block.GunBearingBlockEntity) nested[0]).assembled()) throw new GameTestAssertException("nested bearing A did not disassemble");
                var st = level.getBlockState(nestedPos[0].east());
                if (!st.is(FcsGameTests.block("create:andesite_casing"))) {
                    throw new GameTestAssertException("block of bearing A did not return in front of it on the structure: " + st);
                }
                h.succeed();
            }
        });
    }

    /**
     * То же на повёрнутой постройке (курс 45° - у игрока новая часть уходила на X ≈ 28 млн): палуба 3x3 - неподвижный
     * под-уровень, на ней подшипник A (вверх, сверху блок) и B (вбок, грань пустая). Новые части - у своих подшипников
     * в мире и в ориентации палубы; разборка A возвращает блок на палубу перед ним.
     */
    @GameTest(template = ARENA, batch = "turret_bearing_nested", timeoutTicks = 200)
    public static void gunBearingAssemblesOnRotatedShip(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        var casing = FcsGameTests.block("create:andesite_casing").defaultBlockState();
        BlockPos min = new BlockPos(9, 4, 29), max = new BlockPos(11, 4, 31);
        for (BlockPos p : BlockPos.betweenClosed(min, max)) h.setBlock(p, casing);
        // сразу, а не в onEachTick: помощник сам добавляет обработчики тиков (карта тестов перебирается в этот момент)
        Object[] deck = {SableTestSupport.staticSubRotated(h, min, max, 45)};
        // BlockEntity[], не GunBearingBlockEntity[]: массив уходит в сигнатуру лямбды, а без Simulated класса подшипника
        // нет - регистрация тестов (getDeclaredMethods) падала бы в сборке без Aeronautics
        net.minecraft.world.level.block.entity.BlockEntity[] nested = new net.minecraft.world.level.block.entity.BlockEntity[2];
        BlockPos[] nestedPos = new BlockPos[2];
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (t == 8) {
                BlockPos c = SableTestSupport.plotCenter(deck[0]);          // сюда сборка переносит угол min
                if (!level.getBlockState(c).is(casing.getBlock())) throw new GameTestAssertException("deck corner not at the plot centre: " + level.getBlockState(c));
                nestedPos[0] = c.offset(1, 1, 1);
                nestedPos[1] = c.offset(2, 1, 0);
                level.setBlock(nestedPos[0], dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState()
                        .setValue(DirectionalKineticBlock.FACING, Direction.UP), 3);
                level.setBlock(nestedPos[0].above(), casing, 3);
                level.setBlock(nestedPos[1], dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState()
                        .setValue(DirectionalKineticBlock.FACING, Direction.EAST), 3);
                for (int i = 0; i < 2; i++) {
                    if (!(level.getBlockEntity(nestedPos[i]) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) {
                        throw new GameTestAssertException("could not place a gun bearing on the deck at " + nestedPos[i]);
                    }
                    nested[i] = g;
                }
                return;
            }
            if (t == 10) {
                for (var e : nested) {
                    var g = (dev.radarfcs.block.GunBearingBlockEntity) e;
                    g.assembleNow();
                    SableTestSupport.trackId(level, g.subLevel());
                    if (!g.assembled()) throw new GameTestAssertException("gun bearing on the deck did not assemble at " + g.getBlockPos());
                }
                return;
            }
            if (t == 14 || t == 40) {
                java.util.UUID parent = SableTestSupport.subId(deck[0]);
                for (int i = 0; i < 2; i++) {
                    var g = (dev.radarfcs.block.GunBearingBlockEntity) nested[i];
                    var child = SableTestSupport.subPosition(level, g.subLevel());
                    org.joml.Vector3dc at = SableTestSupport.toWorld(level, parent, nestedPos[i].getCenter());
                    double d = child == null ? Double.POSITIVE_INFINITY : child.distance(at);
                    double turn = SableTestSupport.turnBetween(level, g.subLevel(), parent);
                    FcsMod.LOG.info("[radar_fcs test] bearing_rotated t {} {}: bearing in the world at {}, new part at {} ({} blocks), "
                                    + "turn vs deck {} deg, joint {}", t, i == 0 ? "A (block in front)" : "B (empty front)", at, child,
                            String.format(java.util.Locale.ROOT, "%.1f", d), String.format(java.util.Locale.ROOT, "%.1f", turn), g.jointed());
                    if (!(d < 2.5)) throw new GameTestAssertException("new part of bearing " + (i == 0 ? "A" : "B") + " is " + d
                            + " blocks from the bearing: " + child + " vs " + at);
                    if (!(turn < 3)) throw new GameTestAssertException("new part of bearing " + (i == 0 ? "A" : "B")
                            + " is turned " + turn + " deg from the deck");
                    if (!g.jointed()) throw new GameTestAssertException("no joint on bearing " + (i == 0 ? "A" : "B"));
                }
                if (t == 40) ((dev.radarfcs.block.GunBearingBlockEntity) nested[0]).assembleNextTick = true;
                return;
            }
            if (t == 44) {
                if (((dev.radarfcs.block.GunBearingBlockEntity) nested[0]).assembled()) throw new GameTestAssertException("bearing A did not disassemble");
                var st = level.getBlockState(nestedPos[0].above());
                if (!st.is(casing.getBlock())) throw new GameTestAssertException("block of bearing A did not return onto the deck: " + st);
                h.succeed();
            }
        });
    }

    /**
     * Поворотную часть подшипника X удалили средствами Sable (команда, инструмент) - подшипник остался и помнит место
     * пластины в плоте. Подшипник Y собирается следом, Sable отдаёт ему тот же плот, и его пластина встаёт на то же место.
     * X не должен считать её своей: раньше он цеплял к ней свой шарнир и тянул часть Y к себе.
     */
    @GameTest(template = ARENA, batch = "turret_bearing_reuse", timeoutTicks = 200)
    public static void gunBearingIgnoresPlateOfAnotherBearing(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        var casing = FcsGameTests.block("create:andesite_casing").defaultBlockState();
        BlockPos[] at = {new BlockPos(10, 3, 30), new BlockPos(18, 3, 30)};
        for (BlockPos b : at) {
            h.setBlock(b, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
            h.setBlock(b.above(), casing);
            h.setBlock(b.above(2), casing);
            FcsGameTests.CREATED.add(h.absolutePos(b));
            BlockPos a = h.absolutePos(b.above());
            h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                    new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 1, a.getY() + 2, a.getZ() + 1)));
        }
        BlockPos[] oldPlate = new BlockPos[1];
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (!(level.getBlockEntity(h.absolutePos(at[0])) instanceof dev.radarfcs.block.GunBearingBlockEntity x)
                    || !(level.getBlockEntity(h.absolutePos(at[1])) instanceof dev.radarfcs.block.GunBearingBlockEntity y)) {
                throw new GameTestAssertException("gun bearing is gone at t" + t);
            }
            if (t == 5) {
                x.assembleNow();
                if (!x.assembled()) throw new GameTestAssertException("bearing X did not assemble");
                oldPlate[0] = x.platePos();
                return;
            }
            if (t == 8) {
                SableTestSupport.removeSub(level, x.subLevel());            // как команда Sable: без разборки
                return;
            }
            if (t == 10) {
                y.assembleNow();
                SableTestSupport.trackId(level, y.subLevel());
                if (!y.assembled()) throw new GameTestAssertException("bearing Y did not assemble");
                FcsMod.LOG.info("[radar_fcs test] bearing_reuse: X plate was {}, Y plate is {} ({})", oldPlate[0], y.platePos(),
                        oldPlate[0].equals(y.platePos()) ? "same cell" : "other cell - X is given Y's cell");
                if (!oldPlate[0].equals(y.platePos())) {
                    // плот тот же, а клетка пластины зависит от сборки (±1 по высоте): дать X ровно клетку пластины Y
                    try {
                        var f = dev.radarfcs.block.GunBearingBlockEntity.class.getDeclaredField("platePos");
                        f.setAccessible(true);
                        f.set(x, y.platePos());
                    } catch (ReflectiveOperationException e) {
                        throw new RuntimeException(e);
                    }
                }
                return;
            }
            if (t == 30) {
                org.joml.Vector3dc part = SableTestSupport.subPosition(level, y.subLevel());
                BlockPos yw = h.absolutePos(at[1]);
                double d = part == null ? Double.POSITIVE_INFINITY : part.distance(yw.getX() + 0.5, yw.getY() + 1.5, yw.getZ() + 0.5);
                FcsMod.LOG.info("[radar_fcs test] bearing_reuse t30: X assembled {} sub {}, Y sub {} joint {}, Y part {} blocks from Y",
                        x.assembled(), x.subLevel(), y.subLevel(), y.jointed(), String.format(java.util.Locale.ROOT, "%.1f", d));
                if (y.subLevel() != null && y.subLevel().equals(x.subLevel())) {
                    throw new GameTestAssertException("bearing X took over the turning part of bearing Y");
                }
                if (!(d < 2.5)) throw new GameTestAssertException("turning part of Y is " + d + " blocks from it");
                if (!y.jointed()) throw new GameTestAssertException("no joint on bearing Y");
                h.succeed();
            }
        });
    }

    /**
     * Sable переносит пластину подшипника в другой под-уровень (раскол поворотной части; в 1.1 - «Constraint validation
     * failed: pos2 does not fall within the plot of the second sub-level» каждый тик, сервер падал при каждой загрузке
     * чанка): подшипник держит под-уровень, где теперь пластина, шарнир встаёт к нему, остаток старого под-уровня цел.
     * Мир, сохранённый со старым под-уровнем (после той ошибки), подшипник чинит сам.
     */
    @GameTest(template = ARENA, batch = "turret_bearing_move", timeoutTicks = 200)
    public static void gunBearingFollowsPlateToAnotherSubLevel(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        BlockPos bearing = new BlockPos(20, 2, 20);
        h.setBlock(bearing, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        h.setBlock(bearing.above(), FcsGameTests.block("create:andesite_casing").defaultBlockState());
        h.setBlock(bearing.above().east(), FcsGameTests.block("create:andesite_casing").defaultBlockState());
        FcsGameTests.CREATED.add(h.absolutePos(bearing));
        BlockPos a = h.absolutePos(bearing.above());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 2, a.getY() + 1, a.getZ() + 1)));
        UUID[] ids = new UUID[2];                                     // старый под-уровень, новый (с пластиной)
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            ServerLevel level = h.getLevel();
            if (!(level.getBlockEntity(h.absolutePos(bearing)) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) {
                throw new GameTestAssertException("no gun bearing");
            }
            if (t == 5) {
                g.assembleNow();
                SableTestSupport.trackId(level, g.subLevel());
                if (!g.assembled() || g.platePos() == null) throw new GameTestAssertException("bearing did not assemble");
                ids[0] = g.subLevel();
                return;
            }
            if (t == 15) {
                if (!g.jointed()) throw new GameTestAssertException("no joint after assembly");
                BlockPos plate = g.platePos(), front = plate.above(), side = front.east();
                if (!level.getBlockState(side).is(FcsGameTests.block("create:andesite_casing"))) {
                    throw new GameTestAssertException("turning part layout: no casing at " + side + " in the plot");
                }
                // пластина и блок над ней - в новый под-уровень, боковой блок остаётся в старом
                ids[1] = SableTestSupport.splitOff(level, List.of(plate, front));
                FcsMod.LOG.info("[radar_fcs test] bearing_move: plate {} moved to sub-level {}, now at {}, bearing holds {}",
                        plate, ids[1], g.platePos(), g.subLevel());
                return;
            }
            if (t == 30 || t == 60) {
                if (!ids[1].equals(g.subLevel())) {
                    throw new GameTestAssertException("bearing still holds sub-level " + g.subLevel() + ", plate is in " + ids[1]);
                }
                if (!ids[1].equals(dev.radarfcs.compat.sable.SableRotor.containingId(level, g.platePos()))) {
                    throw new GameTestAssertException("bearing lost its plate: " + g.platePos() + " is "
                            + level.getBlockState(g.platePos()) + " in sub-level "
                            + dev.radarfcs.compat.sable.SableRotor.containingId(level, g.platePos()) + ", loaded " + level.isLoaded(g.platePos())
                            + ", new sub-level exists " + dev.radarfcs.compat.sable.SableRotor.exists(level, ids[1]));
                }
                if (!g.jointed()) throw new GameTestAssertException("no joint to the plate's new sub-level");
                if (Double.isNaN(g.angle())) throw new GameTestAssertException("no angle of the turning part");
                if (!dev.radarfcs.compat.sable.SableRotor.exists(level, ids[0])) {
                    throw new GameTestAssertException("the rest of the old turning part was lost");
                }
            }
            if (t == 30) {
                // мир, сохранённый 1.1 после ошибки: старый под-уровень и новое место пластины, шарнира нет
                try {
                    var f = dev.radarfcs.block.GunBearingBlockEntity.class.getDeclaredField("subLevel");
                    f.setAccessible(true);
                    f.set(g, ids[0]);
                    var hf = dev.radarfcs.block.GunBearingBlockEntity.class.getDeclaredField("handle");
                    hf.setAccessible(true);
                    dev.radarfcs.compat.sable.SableRotor.remove(hf.get(g));
                    hf.set(g, null);
                } catch (ReflectiveOperationException e) {
                    throw new GameTestAssertException("test setup: " + e);
                }
                return;
            }
            if (t == 60) {
                FcsMod.LOG.info("[radar_fcs test] bearing_move: bearing holds {}, plate {}, angle {}", g.subLevel(), g.platePos(),
                        String.format(java.util.Locale.ROOT, "%.2f", g.angle()));
                h.succeed();
            }
        });
    }

    /**
     * Физичная сборка подшипника орудия: шестерня крутит поворотную часть (площадка и рука из камня на 3 блока), на пути
     * руки с обеих сторон - камень. Рука упирается и стоит (шестерня проскальзывает), в камень не входит; камень убрали -
     * поворот продолжается.
     */
    @GameTest(template = ARENA, batch = "turret_bearing_stop", timeoutTicks = 300)
    public static void gunBearingStopsAtBlocks(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        BlockPos bearing = new BlockPos(20, 2, 20), cog = bearing.east();
        FcsGameTests.motor(h, cog.below(), Direction.UP, 16);
        h.setBlock(cog, FcsGameTests.block("create:cogwheel").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y));
        h.setBlock(bearing, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        h.setBlock(bearing.above(), FcsGameTests.block("create:andesite_casing").defaultBlockState());
        for (int i = 1; i <= 3; i++) h.setBlock(bearing.above().east(i), Blocks.STONE.defaultBlockState());
        List<BlockPos> stops = List.of(bearing.above().east(2).south(2), bearing.above().east(2).north(2));
        FcsGameTests.CREATED.add(h.absolutePos(bearing));
        BlockPos a = h.absolutePos(bearing.above());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 4, a.getY() + 1, a.getZ() + 1)));
        net.minecraft.world.entity.player.Player pl = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        pl.setShiftKeyDown(true);
        double[] held = {Double.NaN};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (!(h.getLevel().getBlockEntity(h.absolutePos(bearing)) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) {
                throw new GameTestAssertException("no gun bearing");
            }
            if (t == 5) {
                g.assembleNow();
                SableTestSupport.trackId(h.getLevel(), g.subLevel());
                if (!g.assembled()) throw new GameTestAssertException("bearing did not assemble");
                return;
            }
            if (t == 7) {
                for (var e : h.getLevel().getEntitiesOfClass(com.simibubi.create.content.contraptions.glue.SuperGlueEntity.class,
                        new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(64))) e.discard();
                // камни ставятся после сборки (иначе приклеились бы к руке)
                for (BlockPos p : stops) h.setBlock(p, Blocks.STONE.defaultBlockState());
                return;
            }
            if (t == 100) held[0] = g.angle();
            if (t == 140) {
                double ang = g.angle();
                FcsMod.LOG.info("[radar_fcs test] bearing stop: ring {} rpm, angle {} -> {}", g.ringSpeed(),
                        String.format(java.util.Locale.ROOT, "%.2f", held[0]), String.format(java.util.Locale.ROOT, "%.2f", ang));
                if (Math.abs(g.ringSpeed()) < 1) throw new GameTestAssertException("cogwheel does not turn the bearing");
                if (Math.abs(ang) < 10 || Math.abs(ang) > 70) throw new GameTestAssertException("arm did not stop at the stone: " + ang);
                if (Math.abs(ang - held[0]) > 0.5) throw new GameTestAssertException("blocked arm still turns: " + held[0] + " -> " + ang);
                for (BlockPos p : stops) h.setBlock(p, Blocks.AIR.defaultBlockState());
                return;
            }
            if (t == 200) {
                double ang = g.angle();
                FcsMod.LOG.info("[radar_fcs test] bearing stop: stones removed, angle {}", String.format(java.util.Locale.ROOT, "%.2f", ang));
                if (Math.abs(dev.radarfcs.core.Aim.wrap180(ang - held[0])) < 20) throw new GameTestAssertException("arm did not turn on after the stones were removed: " + ang);
                h.succeed();
            }
        });
    }

    /**
     * Подшипники орудия с приводами (как подшипники Aeronautics в постройке пользователя): мотор -> привод курса ->
     * шестерня рядом с подшипником курса (выход вверх); на его площадке мотор -> привод наклона -> шестерня рядом с
     * подшипником наклона (выход на север);
     * на качающейся части - ствол из 8 блоков камня и прицел. Цель сбоку и выше: вычислитель доводит прицел приводами и
     * держит без раскачки (размах прицела за 60 тиков < 0.5°, ошибка < 2°).
     */
    @GameTest(template = ARENA, batch = "turret_bearing", timeoutTicks = 760)
    public static void gunBearingsAimWithoutWobble(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        // приводы - вплотную к подшипникам: выходная шестерня привода в зацеплении с кольцом; моторы 256 об/мин (полный ход)
        BlockPos fcsPos = new BlockPos(6, 1, 26), yaw = new BlockPos(10, 3, 30), yawDrive = yaw.east(),
                pitch = new BlockPos(10, 6, 30), pitchDrive = pitch.east(), sight = new BlockPos(11, 7, 29);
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
        for (int i = 0; i < 8; i++) h.setBlock(pitch.north().east(i), Blocks.STONE.defaultBlockState());
        h.setBlock(sight, FcsRegistry.SIGHT.get().defaultBlockState().setValue(SightBlock.FACING, Direction.EAST));
        for (BlockPos p : List.of(yawDrive, yaw, pitch, pitchDrive, sight)) FcsGameTests.CREATED.add(h.absolutePos(p));
        UUID gun = UUID.randomUUID();
        gunLink(h, sight, Direction.UP, gun);
        gunLink(h, yawDrive, Direction.EAST, gun);
        gunLink(h, pitchDrive, Direction.UP, gun);
        FireControlBlockEntity be = fcsBare(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        link(h, yawDrive, Direction.SOUTH, fcsPos);
        // клей: площадка с подшипником наклона, его приводом и мотором; ствол с прицелом и линком
        BlockPos a = h.absolutePos(yaw.above()), b = h.absolutePos(pitch.north());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 2, a.getY() + 4, a.getZ() + 3)));
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(b.getX(), b.getY(), b.getZ(), b.getX() + 8, b.getY() + 3, b.getZ() + 1)));
        h.setBlock(new BlockPos(30, 8, 40), Blocks.STONE.defaultBlockState());
        var husk = SettingsGameTests.tough(movingTarget(h, EntityType.HUSK, new Vec3(30.5, 9, 40.5), 0, 0));
        net.minecraft.world.entity.player.Player pl = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        pl.setShiftKeyDown(true);
        List<Vec3> dirs = new java.util.ArrayList<>();
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (t == 5) {
                // сначала наклон (ствол - его поворотная часть), затем курс (площадка с подшипником и приводом наклона)
                for (BlockPos r : List.of(pitch, yaw)) {
                    if (h.getLevel().getBlockEntity(h.absolutePos(r)) instanceof dev.radarfcs.block.GunBearingBlockEntity g) {
                        g.assembleNow();
                        SableTestSupport.trackId(h.getLevel(), g.subLevel());          // убрать после пакета
                    } else throw new GameTestAssertException("no gun bearing at " + r);
                }
                be.requestDiscover();
                return;
            }
            if (t == 6) {
                for (var e : h.getLevel().getEntitiesOfClass(com.simibubi.create.content.contraptions.glue.SuperGlueEntity.class,
                        new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(64))) e.discard();
                return;
            }
            if (t < 20) return;
            MountState m = be.mountStates().isEmpty() ? null : be.mountStates().get(0);
            SightBlockEntity se = m == null || m.turret == null ? null : m.turret.sightEntity(h.getLevel());
            if (se == null) {
                if (t > 300) throw new GameTestAssertException("turret with sight not found: " + describe(be.mountStates()));
                return;
            }
            if (t % 40 == 0) {
                StringBuilder sb = new StringBuilder();
                for (var dr : m.turret.driveEntities(h.getLevel())) sb.append(String.format(java.util.Locale.ROOT, " [%s out %.3f rate %.3f]",
                        dr.pitch() ? "P" : "Y", dr.output(), dr.rate()));
                for (var gb : dev.radarfcs.block.GunBearingBlockEntity.active()) sb.append(String.format(java.util.Locale.ROOT, " {%s ring %.2f t %.2f}",
                        gb.facing(), gb.ringSpeed(), gb.target()));
                FcsMod.LOG.info("[radar_fcs test] gun_bearings t {} status {} target {} err {}{}", t, m.status, m.targetName,
                        String.format(java.util.Locale.ROOT, "%.2f", m.aimError), sb);
            }
            if (t < 640) return;
            dirs.add(se.worldDirection());
            if (dirs.size() < 60) return;
            Vec3 mean = Vec3.ZERO;
            for (Vec3 d : dirs) mean = mean.add(d);
            mean = mean.normalize();
            double wobble = 0;
            for (Vec3 d : dirs) wobble = Math.max(wobble, Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, d.dot(mean))))));
            FcsMod.LOG.info("[radar_fcs test] gun_bearings: status {} target {} err {} wobble {} deg", m.status, m.targetName,
                    String.format(java.util.Locale.ROOT, "%.2f", m.aimError), String.format(java.util.Locale.ROOT, "%.3f", wobble));
            if (!husk.getUUID().toString().equals(m.targetId)) throw new GameTestAssertException("gun is not on the husk: " + m.targetName);
            if (wobble > 0.5) throw new GameTestAssertException("turret sways: " + String.format(java.util.Locale.ROOT, "%.2f", wobble)
                    + " deg, err " + m.aimError + ", status " + m.status);
            if (!(m.aimError < 2)) throw new GameTestAssertException("turret not on target: err " + m.aimError + ", status " + m.status);
            h.succeed();
        });
    }

    /**
     * Постройка игрока (видео «результат ремонта»): подшипник курса, на его площадке подшипник наклона, на поворотной части
     * наклона - станок CBC с автопушкой (ориентир наводки - станок, прицела нет); сначала собран наклон, потом курс,
     * клей раздельный. Вычислитель должен довести ствол до цели и держать, а не мотать курс туда-обратно.
     */
    @GameTest(template = ARENA, batch = "turret_bearing_mount", timeoutTicks = 900)
    public static void gunBearingTurretWithCbcMount(GameTestHelper h) {
        bearingMountTurret(h, false);
    }

    /**
     * То же, но привод курса крутит кольцо через промежуточную шестерню, а привод наклона - большую шестерню по
     * диагонали от кольца (как на видео игрока): привод должен узнать кольцо подшипника и за этими шестернями.
     */
    @GameTest(template = ARENA, batch = "turret_bearing_mount2", timeoutTicks = 900)
    public static void gunBearingTurretThroughIdlerAndLargeCog(GameTestHelper h) {
        bearingMountTurret(h, true);
    }

    private static void bearingMountTurret(GameTestHelper h, boolean chain) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        // прямо: выходные шестерни приводов в зацеплении с кольцами подшипников. Цепочкой (как на видео игрока): курс -
        // через промежуточную шестерню, наклон - большой шестернёй по диагонали между кольцом и шестерней привода
        BlockPos fcsPos = new BlockPos(6, 1, 26), yaw = new BlockPos(10, 3, 30), yawCog = yaw.east(),
                yawDrive = chain ? yaw.east(2) : yaw.east(), pitch = new BlockPos(10, 6, 30),
                pitchCog = pitch.east().above(), pitchDrive = chain ? pitch.east(2) : pitch.east(), mount = pitch.north(2);
        FcsGameTests.motor(h, yawDrive.below(), Direction.UP, 256);
        h.setBlock(yawDrive, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP)
                .setValue(GunDriveBlock.PITCH, false));
        if (chain) h.setBlock(yawCog, FcsGameTests.block("create:cogwheel").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y));
        h.setBlock(yaw, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        var casing = FcsGameTests.block("create:andesite_casing").defaultBlockState();
        h.setBlock(yaw.above(), casing);
        h.setBlock(yaw.above(2), casing);
        h.setBlock(pitch, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH));
        if (chain) h.setBlock(pitchCog, FcsGameTests.block("create:large_cogwheel").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Z));
        h.setBlock(pitchDrive, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH)
                .setValue(GunDriveBlock.PITCH, true));
        FcsGameTests.motor(h, pitchDrive.south(), Direction.NORTH, 256);
        // перед подшипником наклона - корпус, за ним станок, ствол на восток: наклон поворачивает его вверх-вниз
        // (станок вплотную к подшипнику сцепился бы входом наклона с валом насквозь)
        h.setBlock(pitch.north(), casing);
        FcsGameTests.autocannonBare(h, mount, Direction.EAST, 3, 512);
        for (BlockPos p : List.of(yawDrive, yaw, pitch, pitchDrive, mount)) FcsGameTests.CREATED.add(h.absolutePos(p));
        UUID gun = UUID.randomUUID();
        gunLink(h, mount, Direction.WEST, gun);
        gunLink(h, yawDrive, Direction.EAST, gun);
        gunLink(h, pitchDrive, Direction.UP, gun);
        FireControlBlockEntity be = fcsBare(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        link(h, yawDrive, Direction.SOUTH, fcsPos);
        // клей раздельно: площадка курса (подшипник наклона, шестерни, привод, мотор) и часть наклона (станок, пушка, линк)
        BlockPos a = h.absolutePos(yaw.above()), b = h.absolutePos(mount.west());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 3, a.getY() + 5, a.getZ() + 3)));
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(b.getX(), b.getY(), b.getZ(), b.getX() + 6, b.getY() + 3, b.getZ() + 2)));
        var husk = SettingsGameTests.tough(movingTarget(h, EntityType.HUSK, new Vec3(32.5, 11, 40.5), 0, 0));
        husk.setInvulnerable(true);
        husk.setNoGravity(true);
        Vec3 center = h.absoluteVec(new Vec3(10.5, 8, 30.5));
        double[] jumps = {30, 150, 270, 90};
        double[] ang = {30};
        int[] onTarget = {0}, samples = {0};
        double[] lastYaw = {Double.NaN};
        double[] travel = {0}, worst = {0};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            // цель летает: облёт вокруг орудия 0.6°/тик, каждые 200 тиков - прыжок на другую сторону
            if (t % 200 == 0) ang[0] = jumps[(t / 200) % jumps.length];
            else ang[0] += 0.6;
            double rad = Math.toRadians(ang[0]);
            husk.setPos(center.x + 22 * Math.cos(rad), center.y + 4 + 3 * Math.sin(t * 0.03), center.z + 22 * Math.sin(rad));
            husk.setDeltaMovement(Vec3.ZERO);
            if (t == 2) {
                // сначала наклон, потом курс (кольцо курса от привода собрало бы его само раньше)
                for (BlockPos r : List.of(pitch, yaw)) {
                    if (h.getLevel().getBlockEntity(h.absolutePos(r)) instanceof dev.radarfcs.block.GunBearingBlockEntity g) {
                        g.assembleNow();
                        SableTestSupport.trackId(h.getLevel(), g.subLevel());
                        if (!g.assembled()) throw new GameTestAssertException("gun bearing did not assemble at " + r);
                    } else throw new GameTestAssertException("no gun bearing at " + r);
                }
                be.requestDiscover();
                return;
            }
            if (t == 6) {
                for (var e : h.getLevel().getEntitiesOfClass(com.simibubi.create.content.contraptions.glue.SuperGlueEntity.class,
                        new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(64))) e.discard();
                return;
            }
            if (t < 20) return;
            MountState m = be.mountStates().isEmpty() ? null : be.mountStates().get(0);
            if (m == null || m.turret == null) {
                if (t > 300) throw new GameTestAssertException("turret not found: " + describe(be.mountStates()));
                return;
            }
            double yawAngle = Double.NaN;
            for (var gb : dev.radarfcs.block.GunBearingBlockEntity.active()) if (gb.facing() == Direction.UP) yawAngle = gb.angle();
            if (!Double.isNaN(lastYaw[0]) && !Double.isNaN(yawAngle) && t >= 200) travel[0] += Math.abs(dev.radarfcs.core.Aim.wrap180(yawAngle - lastYaw[0]));
            lastYaw[0] = yawAngle;
            if (t % 20 == 0) {
                StringBuilder sb = new StringBuilder();
                for (var dr : m.turret.driveEntities(h.getLevel())) sb.append(String.format(java.util.Locale.ROOT, " [%s out %.3f rate %.3f flips %d]",
                        dr.pitch() ? "P" : "Y", dr.output(), dr.rate(), dr.signFlips()));
                for (var gb : dev.radarfcs.block.GunBearingBlockEntity.active()) sb.append(String.format(java.util.Locale.ROOT, " {%s ring %.2f a %.2f}",
                        gb.facing(), gb.ringSpeed(), gb.angle()));
                FcsMod.LOG.info("[radar_fcs test] bearing_mount{} t {} status {} target {} err {}{}", chain ? " (idler cog, large cog)" : "", t, m.status, m.targetName,
                        String.format(java.util.Locale.ROOT, "%.2f", m.aimError), sb);
            }
            // через 40 тиков после прыжка (доворот) - ведёт цель
            if (t < 200 || t % 200 < 40) return;
            samples[0]++;
            if (m.aimError < 2) onTarget[0]++;
            if (!Double.isNaN(m.aimError)) worst[0] = Math.max(worst[0], m.aimError);
            if (t < 880) return;
            // нужный ход курса с 200 тика: облёт 0.6°/тик и три прыжка по 120°/180° - около 700°; мотание - много больше
            FcsMod.LOG.info("[radar_fcs test] bearing_mount{}: on target {} of {} ticks, worst err {}, yaw travel since t200 {} deg",
                    chain ? " (idler cog, large cog)" : "", onTarget[0], samples[0], String.format(java.util.Locale.ROOT, "%.1f", worst[0]),
                    String.format(java.util.Locale.ROOT, "%.1f", travel[0]));
            if (!husk.getUUID().toString().equals(m.targetId)) throw new GameTestAssertException("gun is not on the husk: " + m.targetName);
            if (onTarget[0] < samples[0] * 0.8) throw new GameTestAssertException("turret not on target: " + onTarget[0] + " of "
                    + samples[0] + " ticks within 2 deg, worst " + worst[0] + ", status " + m.status);
            if (travel[0] > 1200) throw new GameTestAssertException("yaw swings: " + travel[0] + " deg since t200");
            // частые поправки не должны сломать промежуточную шестерню курса («мерцание» Create; шестерня наклона - на
            // площадке курса, в плоте: наклон без неё и не навёлся бы)
            if (chain && !h.getLevel().getBlockState(h.absolutePos(yawCog)).is(FcsGameTests.block("create:cogwheel"))) {
                throw new GameTestAssertException("the idler cog between the yaw drive and the bearing ring is broken");
            }
            h.succeed();
        });
    }

    // ---- замер предельной устойчивой скорости орудия на подшипниках (только явно: -PfcsTests=speedsweep) ----

    private static double sweepDefault = Double.NaN;

    /** Предел скорости подшипника для пакета замера (v < 0 - вернуть прежний). */
    private static void sweepSpeed(double v) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) return;
        if (Double.isNaN(sweepDefault)) sweepDefault = dev.radarfcs.block.GunBearingBlockEntity.maxDegPerTick;
        dev.radarfcs.block.GunBearingBlockEntity.maxDegPerTick = v < 0 ? sweepDefault : v;
    }

    @BeforeBatch(batch = "speed_sweep_10") public static void sweepB10(ServerLevel l) { FcsGameTests.direct(l); sweepSpeed(10); }
    @AfterBatch(batch = "speed_sweep_10") public static void sweepA10(ServerLevel l) { FcsGameTests.cleanup(l); sweepSpeed(-1); }
    @GameTest(template = ARENA, batch = "speed_sweep_10", timeoutTicks = 1100)
    public static void bearingSpeedSweep10(GameTestHelper h) { speedSweep(h, 10); }
    @BeforeBatch(batch = "speed_sweep_15") public static void sweepB15(ServerLevel l) { FcsGameTests.direct(l); sweepSpeed(15); }
    @AfterBatch(batch = "speed_sweep_15") public static void sweepA15(ServerLevel l) { FcsGameTests.cleanup(l); sweepSpeed(-1); }
    @GameTest(template = ARENA, batch = "speed_sweep_15", timeoutTicks = 1100)
    public static void bearingSpeedSweep15(GameTestHelper h) { speedSweep(h, 15); }
    @BeforeBatch(batch = "speed_sweep_20") public static void sweepB20(ServerLevel l) { FcsGameTests.direct(l); sweepSpeed(20); }
    @AfterBatch(batch = "speed_sweep_20") public static void sweepA20(ServerLevel l) { FcsGameTests.cleanup(l); sweepSpeed(-1); }
    @GameTest(template = ARENA, batch = "speed_sweep_20", timeoutTicks = 1100)
    public static void bearingSpeedSweep20(GameTestHelper h) { speedSweep(h, 20); }
    @BeforeBatch(batch = "speed_sweep_30") public static void sweepB30(ServerLevel l) { FcsGameTests.direct(l); sweepSpeed(30); }
    @AfterBatch(batch = "speed_sweep_30") public static void sweepA30(ServerLevel l) { FcsGameTests.cleanup(l); sweepSpeed(-1); }
    @GameTest(template = ARENA, batch = "speed_sweep_30", timeoutTicks = 1100)
    public static void bearingSpeedSweep30(GameTestHelper h) { speedSweep(h, 30); }

    /**
     * Замер: турель (подшипник курса, на нём подшипник наклона со станком CBC), моторы приводов 256 об/мин - полный
     * выход привода = предельная скорость подшипника v. Цель облетает орудие 1.5°/тик и прыгает на другую сторону
     * каждые 150 тиков. Пишет в журнал: время доворота после прыжков, перелёт, долю тиков слежения в пределах 1°,
     * наибольшую скорость курса, смены направления курса на доворотах. Падает только если орудие не держит цель.
     */
    private static void speedSweep(GameTestHelper h, double v) {
        if (!dev.radarfcs.compat.Mods.SIMULATED || !System.getProperty("radar_fcs.tests", "").toLowerCase(java.util.Locale.ROOT).contains("speedsweep")) {
            h.succeed();
            return;
        }
        floor(h);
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
        for (BlockPos p : List.of(yawDrive, yaw, pitch, pitchDrive, mount)) FcsGameTests.CREATED.add(h.absolutePos(p));
        UUID gun = UUID.randomUUID();
        gunLink(h, mount, Direction.WEST, gun);
        gunLink(h, yawDrive, Direction.EAST, gun);
        gunLink(h, pitchDrive, Direction.UP, gun);
        FireControlBlockEntity be = fcsBare(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        link(h, yawDrive, Direction.SOUTH, fcsPos);
        BlockPos a = h.absolutePos(yaw.above()), b = h.absolutePos(mount.west());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 2, a.getY() + 5, a.getZ() + 3)));
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(b.getX(), b.getY(), b.getZ(), b.getX() + 6, b.getY() + 3, b.getZ() + 2)));
        var husk = SettingsGameTests.tough(movingTarget(h, EntityType.HUSK, new Vec3(32.5, 11, 40.5), 0, 0));
        husk.setInvulnerable(true);
        husk.setNoGravity(true);
        Vec3 center = h.absoluteVec(new Vec3(10.5, 8, 30.5));
        double[] jumps = {30, 190, 340, 120, 260, 60};
        double[] ang = {30};
        double[] lastYaw = {Double.NaN}, lastRate = {0}, maxRate = {0};
        // по прыжку: время доворота (до 1° на 10 тиков), перелёт (наибольшая ошибка после первого входа в 1°), смены направления курса
        java.util.List<String> jumpsLog = new java.util.ArrayList<>();
        int[] settle = {-1}, inside = {0}, reversals = {0}, track = {0}, trackOk = {0}, trackOk2 = {0}, start = {-1};
        double[] overshoot = {0};
        boolean[] entered = {false};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            boolean jump = t >= 200 && (t - 200) % 150 == 0;
            if (jump) ang[0] = jumps[((t - 200) / 150) % jumps.length];
            else if (t > 200) ang[0] += 1.5;
            double rad = Math.toRadians(ang[0]);
            husk.setPos(center.x + 22 * Math.cos(rad), center.y + 4 + 3 * Math.sin(t * 0.03), center.z + 22 * Math.sin(rad));
            husk.setDeltaMovement(Vec3.ZERO);
            if (t == 2) {
                for (BlockPos r : List.of(pitch, yaw)) {
                    if (h.getLevel().getBlockEntity(h.absolutePos(r)) instanceof dev.radarfcs.block.GunBearingBlockEntity g) {
                        g.assembleNow();
                        SableTestSupport.trackId(h.getLevel(), g.subLevel());
                    }
                }
                be.requestDiscover();
                return;
            }
            if (t == 6) {
                for (var e : h.getLevel().getEntitiesOfClass(com.simibubi.create.content.contraptions.glue.SuperGlueEntity.class,
                        new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(64))) e.discard();
                return;
            }
            if (t < 20) return;
            MountState m = be.mountStates().isEmpty() ? null : be.mountStates().get(0);
            if (m == null || m.turret == null) return;
            double yawAngle = Double.NaN;
            if (h.getLevel().getBlockEntity(h.absolutePos(yaw)) instanceof dev.radarfcs.block.GunBearingBlockEntity g) yawAngle = g.angle();
            if (!Double.isNaN(lastYaw[0]) && !Double.isNaN(yawAngle)) {
                double rate = dev.radarfcs.core.Aim.wrap180(yawAngle - lastYaw[0]);
                if (t >= 200) maxRate[0] = Math.max(maxRate[0], Math.abs(rate));
                if (t >= 200 && start[0] < 0 && Math.abs(rate) > 0.5) start[0] = (t - 200) % 150;
                if (t >= 200 && Math.abs(rate) > 0.3 && Math.abs(lastRate[0]) > 0.3 && Math.signum(rate) != Math.signum(lastRate[0]) && settle[0] < 0) reversals[0]++;
                if (Math.abs(rate) > 0.3) lastRate[0] = rate;
            }
            lastYaw[0] = yawAngle;
            if (t < 200) return;
            int since = (t - 200) % 150;
            double err = m.aimError;
            if (since == 0) {
                settle[0] = -1;
                inside[0] = 0;
                overshoot[0] = 0;
                entered[0] = false;
                reversals[0] = 0;
                start[0] = -1;
            }
            if (!Double.isNaN(err)) {
                if (err < 1 && since >= 5) {
                    entered[0] = true;
                    if (++inside[0] >= 10 && settle[0] < 0) settle[0] = since - 9;
                } else if (err >= 1) {
                    inside[0] = 0;
                    if (entered[0] && settle[0] < 0) overshoot[0] = Math.max(overshoot[0], err);
                }
                if (since >= 60) {
                    track[0]++;
                    if (err < 1) trackOk[0]++;
                    if (err < 2) trackOk2[0]++;
                }
            }
            // по тикам после прыжка: возвышение ствола и нужное, выход и отклик приводов, углы подшипников
            if (since < 30 && m.predictedDir != null && m.predictedLaunch != null) {
                var pd = m.predictedDir;
                double el = Math.toDegrees(Math.asin(pd.y() / Math.sqrt(pd.x() * pd.x() + pd.y() * pd.y() + pd.z() * pd.z())));
                Vec3 to = husk.position().add(0, 1, 0).subtract(m.predictedLaunch.x(), m.predictedLaunch.y(), m.predictedLaunch.z());
                double want = Math.toDegrees(Math.asin(to.y / to.length()));
                StringBuilder sb = new StringBuilder();
                for (var dr : m.turret.driveEntities(h.getLevel())) sb.append(String.format(java.util.Locale.ROOT, " [%s out %.3f rate %.2f blk %s%s]",
                        dr.pitch() ? "P" : "Y", dr.output(), dr.rate(), dr.blocked(1) ? "+" : "", dr.blocked(-1) ? "-" : ""));
                for (var g : dev.radarfcs.block.GunBearingBlockEntity.active()) {
                    sb.append(String.format(java.util.Locale.ROOT, " {%s ring %.1f a %.1f t %.1f}", g.facing(), g.ringSpeed(), g.angle(), g.target()));
                }
                FcsMod.LOG.info("[radar_fcs test] speed_sweep jump +{}: err {} elev {} want {}{}", since,
                        String.format(java.util.Locale.ROOT, "%.1f", err), String.format(java.util.Locale.ROOT, "%.1f", el),
                        String.format(java.util.Locale.ROOT, "%.1f", want), sb);
            }
            if (since == 149) jumpsLog.add(String.format(java.util.Locale.ROOT, "[start %d, settle %d, overshoot %.1f, reversals %d]",
                    start[0], settle[0], overshoot[0], reversals[0]));
            if (t < 1048) return;
            FcsMod.LOG.info("[radar_fcs test] speed_sweep v {} deg/tick: jumps {}; tracking within 1 deg {} of {}, within 2 deg {}; max yaw rate {} deg/tick; status {}",
                    v, jumpsLog, trackOk[0], track[0], trackOk2[0], String.format(java.util.Locale.ROOT, "%.2f", maxRate[0]), m.status);
            h.succeed();
        });
    }

    /**
     * Привод с выходной шестернёй (при Simulated): мотор 256 об/мин -> привод (вал вверх насквозь) -> вал выше крутится
     * со скоростью входа; шестерня рядом с приводом - вход x выход (с обратным знаком, как у шестерён). Выход меняется
     * каждый тик - вал насквозь при этом не проходит через ноль («мерцание» Create у него 0), шестерня - да.
     */
    @GameTest(template = ARENA, batch = "drive_cog", timeoutTicks = 200)
    public static void gunDriveShaftPassesThroughCogOutputs(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        BlockPos drive = new BlockPos(5, 2, 5);
        FcsGameTests.motor(h, drive.below(), Direction.UP, 256);
        h.setBlock(drive, FcsRegistry.GUN_DRIVE.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP)
                .setValue(GunDriveBlock.PITCH, false));
        h.setBlock(drive.above(), FcsGameTests.block("create:shaft").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y));
        h.setBlock(drive.above(2), FcsGameTests.block("create:shaft").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y));
        h.setBlock(drive.east(), FcsGameTests.block("create:cogwheel").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y));
        float[] outs = {0.5f, -0.25f, 1f, 0.1f, 0f, -1f, 0.75f};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            var level = h.getLevel();
            if (!(level.getBlockEntity(h.absolutePos(drive)) instanceof dev.radarfcs.block.GunDriveBlockEntity d)
                    || !(level.getBlockEntity(h.absolutePos(drive.above(2))) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity shaft)
                    || !(level.getBlockEntity(h.absolutePos(drive.east())) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity cog)) {
                throw new GameTestAssertException("blocks missing at t" + t);
            }
            if (t < 10) return;
            if (d.outputCog() == null) throw new GameTestAssertException("drive has no output cog");
            // выход меняется каждый тик (команда держится 2 тика)
            float out = t < 160 ? outs[(t / 4) % outs.length] * (t % 2 == 0 ? 1 : 0.9f) : 0.5f;
            d.command(out);
            if (t % 20 == 0) FcsMod.LOG.info("[radar_fcs test] drive_cog t {}: out {} shaft {} rpm (flicker {}), cog {} rpm, drive input {}",
                    t, d.output(), shaft.getSpeed(), shaft.getFlickerScore(), cog.getSpeed(), d.inputRpm());
            if (Math.abs(Math.abs(shaft.getSpeed()) - 256) > 0.01) throw new GameTestAssertException("shaft beyond the drive turns at "
                    + shaft.getSpeed() + " rpm instead of 256 (t" + t + ", out " + d.output() + ")");
            if (shaft.getFlickerScore() > 0) throw new GameTestAssertException("shaft beyond the drive passed through zero: flicker "
                    + shaft.getFlickerScore() + " at t" + t);
            if (t >= 170) {
                float want = 256 * 0.5f;
                if (Math.abs(Math.abs(cog.getSpeed()) - want) > 0.5) throw new GameTestAssertException("cog next to the drive turns at "
                        + cog.getSpeed() + " rpm, want " + want);
                h.succeed();
            }
        });
    }

    @GameTest(template = ARENA, batch = "turret_bearing_split2", timeoutTicks = 900)
    public static void gunTurretDisassemblesWhileAiming(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        // приводы - вплотную к подшипникам: выходная шестерня привода в зацеплении с кольцом; моторы 256 об/мин (полный ход)
        BlockPos fcsPos = new BlockPos(6, 1, 26), yaw = new BlockPos(10, 3, 30), yawDrive = yaw.east(),
                pitch = new BlockPos(10, 6, 30), pitchDrive = pitch.east(), sight = new BlockPos(11, 7, 29);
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
        for (int i = 0; i < 8; i++) h.setBlock(pitch.north().east(i), Blocks.STONE.defaultBlockState());
        h.setBlock(sight, FcsRegistry.SIGHT.get().defaultBlockState().setValue(SightBlock.FACING, Direction.EAST));
        for (BlockPos p : List.of(yawDrive, yaw, pitch, pitchDrive, sight)) FcsGameTests.CREATED.add(h.absolutePos(p));
        UUID gun = UUID.randomUUID();
        gunLink(h, sight, Direction.UP, gun);
        gunLink(h, yawDrive, Direction.EAST, gun);
        gunLink(h, pitchDrive, Direction.UP, gun);
        FireControlBlockEntity be = fcsBare(h, fcsPos);
        SettingsGameTests.configure(be, st -> st.setDropStatic(false));
        link(h, yawDrive, Direction.SOUTH, fcsPos);
        // клей: площадка с подшипником наклона, его приводом и мотором; ствол с прицелом и линком
        BlockPos a = h.absolutePos(yaw.above()), b = h.absolutePos(pitch.north());
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 2, a.getY() + 4, a.getZ() + 3)));
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(b.getX(), b.getY(), b.getZ(), b.getX() + 8, b.getY() + 3, b.getZ() + 1)));
        h.setBlock(new BlockPos(30, 8, 40), Blocks.STONE.defaultBlockState());
        var husk = SettingsGameTests.tough(movingTarget(h, EntityType.HUSK, new Vec3(30.5, 9, 40.5), 0, 0));
        net.minecraft.world.entity.player.Player pl = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        pl.setShiftKeyDown(true);
        int[] split = {-1, -1};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            var level = h.getLevel();
            if (t == 5) {
                for (BlockPos r : List.of(pitch, yaw)) {
                    if (level.getBlockEntity(h.absolutePos(r)) instanceof dev.radarfcs.block.GunBearingBlockEntity g) {
                        g.assembleNow();
                        SableTestSupport.trackId(level, g.subLevel());
                    } else throw new GameTestAssertException("no gun bearing at " + r);
                }
                be.requestDiscover();
                return;
            }
            if (t < 7) return;
            if (!(level.getBlockEntity(h.absolutePos(yaw)) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) {
                throw new GameTestAssertException("no yaw bearing");
            }
            MountState ms = be.mountStates().isEmpty() ? null : be.mountStates().get(0);
            if (split[0] < 0) {                                                 // наводка идёт - разобрать курс (ПКМ)
                if (t < 40 || Math.abs(g.ringSpeed()) < 0.1 && Math.abs(g.angle()) < 8) {
                    if (t > 400) throw new GameTestAssertException("turret does not turn");
                    return;
                }
                FcsMod.LOG.info("[radar_fcs test] turret split: disassembling yaw at angle {} ring {}",
                        String.format(java.util.Locale.ROOT, "%.1f", g.angle()), g.ringSpeed());
                g.assembleNextTick = true;
                split[0] = t;
                return;
            }
            int dt = t - split[0];
            if (split[1] < 0) {
                if (dt < 40) {
                    if (g.assembled()) throw new GameTestAssertException("yaw bearing re-assembled by itself " + dt + " ticks after a manual disassembly");
                    return;
                }
                // разобрано: блоки курса в мире на своих местах, ствол на подшипнике наклона (он теперь в мире)
                for (BlockPos r : List.of(yaw.above(), yaw.above(2), pitchDrive)) {
                    if (level.getBlockState(h.absolutePos(r)).isAir()) throw new GameTestAssertException("block lost on disassembly at " + r);
                }
                if (!(level.getBlockEntity(h.absolutePos(pitch)) instanceof dev.radarfcs.block.GunBearingBlockEntity pg) || !pg.assembled()
                        || pg.plotFront() == null) throw new GameTestAssertException("pitch bearing lost on disassembly");
                Vec3 w = dev.radarfcs.compat.SableCompat.toWorld(level, Vec3.atCenterOf(pg.plotFront()));
                double off = w.distanceTo(Vec3.atCenterOf(h.absolutePos(pitch.north())));
                FcsMod.LOG.info("[radar_fcs test] turret split: disassembled, ring {} barrel off {}", g.ringSpeed(),
                        String.format(java.util.Locale.ROOT, "%.2f", off));
                if (off > 3) throw new GameTestAssertException("barrel not on its bearing after disassembly: " + off);
                g.assembleNextTick = true;                                      // снова ПКМ - собрать
                split[1] = t;
                return;
            }
            int dr = t - split[1];
            if (dr == 1 && !g.assembled()) throw new GameTestAssertException("yaw bearing did not re-assemble on right-click");
            if (dr % 20 == 0 && ms != null) FcsMod.LOG.info("[radar_fcs test] turret split: re-assembled +{} status {} err {} angle {}", dr, ms.status,
                    String.format(java.util.Locale.ROOT, "%.2f", ms.aimError), String.format(java.util.Locale.ROOT, "%.1f", g.angle()));
            if (ms != null && ms.aimError < 2 && dr > 20) {
                h.succeed();
                return;
            }
            if (dr > 300) throw new GameTestAssertException("turret did not aim again after re-assembly: err " + (ms == null ? "-" : ms.aimError));
        });
    }

    /**
     * Разборка подшипника орудия на ходу: шестерня крутит поворотную часть (рука из камня на 3 блока, на её конце -
     * подшипник второй поворотной части со своим камнем). На повороте ~40° подшипник разбирают (ПКМ): блоки руки
     * возвращаются в мир на свои места, вторая поворотная часть остаётся на своём подшипнике, ничего не пропадает.
     */
    @GameTest(template = ARENA, batch = "turret_bearing_split", timeoutTicks = 300)
    public static void gunBearingDisassemblesWhileTurning(GameTestHelper h) {
        if (!dev.radarfcs.compat.Mods.SIMULATED) {
            h.succeed();
            return;
        }
        floor(h);
        BlockPos bearing = new BlockPos(20, 2, 20), cog = bearing.east(), arm = bearing.above(), sub = arm.east(3).above();
        h.setBlock(cog, FcsGameTests.block("create:cogwheel").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y));
        h.setBlock(bearing, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        h.setBlock(arm, FcsGameTests.block("create:andesite_casing").defaultBlockState());
        for (int i = 1; i <= 3; i++) h.setBlock(arm.east(i), Blocks.STONE.defaultBlockState());
        h.setBlock(sub, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        h.setBlock(sub.above(), Blocks.GOLD_BLOCK.defaultBlockState());
        FcsGameTests.CREATED.add(h.absolutePos(bearing));
        FcsGameTests.CREATED.add(h.absolutePos(sub));
        BlockPos a = h.absolutePos(arm);
        h.getLevel().addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(h.getLevel(),
                new net.minecraft.world.phys.AABB(a.getX(), a.getY(), a.getZ(), a.getX() + 4, a.getY() + 2, a.getZ() + 1)));
        net.minecraft.world.entity.player.Player pl = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        pl.setShiftKeyDown(true);
        int[] split = {-1};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            var level = h.getLevel();
            // сначала вторая поворотная часть, потом мотор (закрутившееся кольцо собирает первый подшипник само)
            if (t == 1 && level.getBlockEntity(h.absolutePos(sub)) instanceof dev.radarfcs.block.GunBearingBlockEntity g2) {
                g2.assembleNow();
                if (!g2.assembled()) throw new GameTestAssertException("second bearing did not assemble");
                SableTestSupport.trackId(level, g2.subLevel());
                return;
            }
            if (t == 2) {
                FcsGameTests.motor(h, cog.below(), Direction.UP, 16);
                return;
            }
            if (t == 5) {
                for (BlockPos r : List.of(bearing)) {
                    if (level.getBlockEntity(h.absolutePos(r)) instanceof dev.radarfcs.block.GunBearingBlockEntity g) {
                        g.assembleNow();
                        if (!g.assembled()) throw new GameTestAssertException("bearing did not assemble at " + r);
                        SableTestSupport.trackId(level, g.subLevel());
                    } else throw new GameTestAssertException("no gun bearing at " + r + ": " + level.getBlockState(h.absolutePos(r))
                            + " / " + level.getBlockEntity(h.absolutePos(r)));
                }
                return;
            }
            if (t == 6) {
                for (var e : level.getEntitiesOfClass(com.simibubi.create.content.contraptions.glue.SuperGlueEntity.class,
                        new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(64))) e.discard();
                return;
            }
            if (t < 7) return;
            if (split[0] < 0) {
                if (!(level.getBlockEntity(h.absolutePos(bearing)) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) {
                    throw new GameTestAssertException("no gun bearing");
                }
                if (Math.abs(g.angle()) < 40) {
                    if (t > 200) throw new GameTestAssertException("bearing does not turn: " + g.angle());
                    return;
                }
                FcsMod.LOG.info("[radar_fcs test] bearing split: disassembling at angle {}", String.format(java.util.Locale.ROOT, "%.1f", g.angle()));
                g.assembleNextTick = true;                                     // ПКМ пустой рукой
                split[0] = t;
                return;
            }
            if (t - split[0] < 20) return;
            StringBuilder sb = new StringBuilder();
            boolean ok = true;
            for (int i = 0; i <= 3; i++) {
                net.minecraft.world.level.block.state.BlockState st = level.getBlockState(h.absolutePos(arm.east(i)));
                sb.append(' ').append(i).append('=').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath());
                if (st.isAir()) ok = false;
            }
            net.minecraft.world.level.block.state.BlockState subState = level.getBlockState(h.absolutePos(sub));
            sb.append(" sub=").append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(subState.getBlock()).getPath());
            String subInfo = "-";
            if (level.getBlockEntity(h.absolutePos(sub)) instanceof dev.radarfcs.block.GunBearingBlockEntity sg && sg.assembled()
                    && sg.plotFront() != null) {
                Vec3 w = dev.radarfcs.compat.SableCompat.toWorld(level, Vec3.atCenterOf(sg.plotFront()));
                Vec3 want = Vec3.atCenterOf(h.absolutePos(sub.above()));
                subInfo = String.format(java.util.Locale.ROOT, "gold at %.2f %.2f %.2f, off %.2f", w.x, w.y, w.z, w.distanceTo(want));
                if (w.distanceTo(want) > 0.6) ok = false;
            } else ok = false;
            if (level.getBlockEntity(h.absolutePos(bearing)) instanceof dev.radarfcs.block.GunBearingBlockEntity g && g.assembled()) {
                sb.append(" yaw still assembled");
                ok = false;
            }
            FcsMod.LOG.info("[radar_fcs test] bearing split: {} ticks after:{} | second part {}", t - split[0], sb, subInfo);
            if (ok) {
                h.succeed();
                return;
            }
            if (t - split[0] > 60) throw new GameTestAssertException("turning part lost on disassembly:" + sb + " | second part " + subInfo);
        });
    }

    private static String describe(List<MountState> ms) {
        StringBuilder sb = new StringBuilder();
        for (MountState m : ms) sb.append(m.pos.toShortString()).append(' ').append(m.status).append(m.turret != null ? " turret" : "")
                .append(m.mount != null ? " mount" : "").append("; ");
        return sb.toString();
    }
}
