package dev.radarfcs.gametest;

import static dev.radarfcs.gametest.FcsGameTests.autocannon;
import static dev.radarfcs.gametest.FcsGameTests.block;
import static dev.radarfcs.gametest.FcsGameTests.fcsBare;
import static dev.radarfcs.gametest.FcsGameTests.floor;
import static dev.radarfcs.gametest.FcsGameTests.link;
import static dev.radarfcs.gametest.FcsGameTests.linkMount;
import static dev.radarfcs.gametest.FcsGameTests.movingTarget;

import dev.radarfcs.FcsMod;
import dev.radarfcs.block.FireControlBlockEntity;
import dev.radarfcs.block.RadarMonitorBlock;
import dev.radarfcs.registry.FcsRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Нагрузочная сцена для профилирования (только с {@code -PfcsPerf}, в обычном прогоне - сразу «пройден»): одна радарная
 * сеть - плоский радар Create: Radars, радарный монитор 3x2, 4 вычислителя, 8 автопушек, 2 камеры, 40 подвижных целей;
 * 800 тиков работы. Время тика сервера (среднее и максимум) - в журнал; горячие места - профилем JFR ({@code -PfcsJfr}).
 */
@GameTestHolder(FcsMod.MODID)
@PrefixGameTestTemplate(false)
public class PerfGameTests {
    private static final String ARENA = "arena";

    @BeforeBatch(batch = "perf") public static void b1(ServerLevel l) { FcsGameTests.beforeRadar(l); }
    @AfterBatch(batch = "perf") public static void a1(ServerLevel l) { FcsGameTests.cleanup(l); }

    @GameTest(template = ARENA, batch = "perf", timeoutTicks = 1000)
    public static void perfBigNetwork(GameTestHelper h) {
        if (!Boolean.getBoolean("radar_fcs.perf")) {
            h.succeed();
            return;
        }
        floor(h);
        BlockPos hub = new BlockPos(6, 1, 30), radar = new BlockPos(8, 1, 30);
        FireControlBlockEntity first = fcsBare(h, hub);
        h.setBlock(radar, block("create_radar:plane_radar").defaultBlockState()
                .trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        FcsGameTests.CREATED.add(h.absolutePos(radar));
        link(h, radar, Direction.UP, hub);
        List<FireControlBlockEntity> computers = new ArrayList<>(List.of(first));
        for (int i = 1; i < 4; i++) {
            BlockPos p = new BlockPos(4, 1, 20 + 4 * i);
            computers.add(fcsBare(h, p));
            link(h, p, Direction.UP, hub);
        }
        BlockState mon = FcsRegistry.RADAR_MONITOR.get().defaultBlockState().setValue(RadarMonitorBlock.FACING, Direction.SOUTH);
        for (int x = 1; x <= 3; x++) for (int y = 2; y <= 3; y++) {
            h.setBlock(new BlockPos(x, y, 44), mon);
            FcsGameTests.CREATED.add(h.absolutePos(new BlockPos(x, y, 44)));
        }
        link(h, new BlockPos(3, 3, 44), Direction.UP, hub);
        for (int i = 0; i < 8; i++) {
            BlockPos mount = new BlockPos(12 + (i % 4) * 5, 1, i < 4 ? 14 : 46);
            autocannon(h, mount, Direction.EAST, 3, 512);
            linkMount(h, mount, hub);
        }
        for (int i = 0; i < 2; i++) {
            BlockPos cam = new BlockPos(10, 2, 24 + 8 * i);
            h.setBlock(cam, FcsRegistry.CAMERA.get().defaultBlockState().setValue(dev.radarfcs.block.CameraBlock.FACING, Direction.EAST));
            FcsGameTests.CREATED.add(h.absolutePos(cam));
            link(h, cam, Direction.UP, hub);
        }
        List<Mob> mobs = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            Mob m = movingTarget(h, EntityType.HUSK, new Vec3(40.5 + (i % 8) * 3, 1, 12.5 + (i / 8) * 8), 0.05 + 0.01 * (i % 5), 6);
            mobs.add(SettingsGameTests.tough(m));
        }
        long[] sum = new long[1], max = new long[1];
        int[] n = new int[1];
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            for (Mob m : mobs) if (m.isAlive()) m.setHealth(m.getMaxHealth());   // цели живы до конца
            if (t > 100) {
                long[] times = h.getLevel().getServer().getTickTimesNanos();
                long last = times[(int) ((h.getLevel().getServer().getTickCount() - 1) % times.length)];
                sum[0] += last;
                max[0] = Math.max(max[0], last);
                n[0]++;
            }
            if (t == 800) {
                FcsMod.LOG.info("[radar_fcs perf] ticks {}: server tick avg {} ms, max {} ms; computers {}, targets alive {}", n[0],
                        String.format(java.util.Locale.ROOT, "%.2f", sum[0] / 1e6 / Math.max(1, n[0])),
                        String.format(java.util.Locale.ROOT, "%.2f", max[0] / 1e6), computers.size(),
                        mobs.stream().filter(Mob::isAlive).count());
                h.succeed();
            }
        });
    }
}
