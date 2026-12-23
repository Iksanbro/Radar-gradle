package com.radar.bathhouse.gametest;

import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.plunge.PlungeBenchBlock;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.plunge.PlungeStoveBlock;
import com.radar.bathhouse.plunge.PlungeStoveBlockEntity;
import com.radar.bathhouse.plunge.PlungeThermometerBlock;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.session.PlungeTracker;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import com.radar.bathhouse.stove.StoveStructure;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Load benchmark: hundreds of baths, plunges and players at once. Not part of the normal test run, because it lives in
 * its own namespace: {@code ./gradlew runBenchmark}. Prints lines starting with BENCH.
 */
@GameTestHolder("bathhouse_bench")
@PrefixGameTestTemplate(false)
public class Benchmark {
    private static final int BATHS = 200;
    private static final int PLUNGES = 100;
    private static final int PLAYERS = 40;
    private static final int COLUMNS = 20;
    private static final BlockPos ORIGIN = new BlockPos(3000, 100, 3000);
    private static final com.sun.management.ThreadMXBean THREADS =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    private static long tickStart;
    private static long bytesStart;
    private static long nanos;
    private static long bytes;
    private static int ticks;
    private static final List<Result> RESULTS = new ArrayList<>();

    private record Result(String name, double micros, double kilobytes) {
    }

    /** Builds everything first and takes it away phase by phase, so that every phase runs on warmed-up code. */
    @GameTest(template = "empty", timeoutTicks = 60000)
    public static void load(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BathGaugeBlockEntity> gauges = new ArrayList<>();
        List<StoveBlockEntity> stoves = new ArrayList<>();
        List<Bot> bots = new ArrayList<>();
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, e -> {
            tickStart = System.nanoTime();
            bytesStart = THREADS.getThreadAllocatedBytes(Thread.currentThread().threadId());
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            bots.forEach(Bot::tick);
            nanos += System.nanoTime() - tickStart;
            bytes += THREADS.getThreadAllocatedBytes(Thread.currentThread().threadId()) - bytesStart;
            ticks++;
        });
        level.noSave = true; // chunk saving comes in bursts and would drown the numbers
        List<ChunkPos> chunks = new ArrayList<>();
        for (int x = -1; x <= COLUMNS * 9 / 16 + 1; x++) {
            for (int z = -1; z <= (BATHS + PLUNGES) / COLUMNS * 9 / 16 + 3; z++) {
                ChunkPos chunk = new ChunkPos((ORIGIN.getX() >> 4) + x, (ORIGIN.getZ() >> 4) + z);
                chunks.add(chunk);
                level.setChunkForced(chunk.x, chunk.z, true);
            }
        }

        long t = phase(helper, 200, BATHS + " burning baths, " + PLUNGES + " plunges, " + PLAYERS + " players inside", 4000, () -> {
            for (int i = 0; i < BATHS; i++) {
                BlockPos corner = ORIGIN.offset(i % COLUMNS * 9, 0, i / COLUMNS * 9);
                StoveBlockEntity stove = bath(level, corner);
                stove.setFuel(StoveBlockEntity.MAX_FUEL);
                stoves.add(stove);
                gauges.add((BathGaugeBlockEntity) level.getBlockEntity(corner.offset(3, 2, 1)));
            }
            for (int i = 0; i < PLUNGES; i++) {
                plunge(level, ORIGIN.offset(i % COLUMNS * 9, 0, (BATHS / COLUMNS + i / COLUMNS) * 9));
            }
            for (int i = 0; i < PLAYERS; i++) {
                level.setBlock(outside(i).below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                bots.add(Bot.join(level, Vec3.atBottomCenterOf(ORIGIN.offset(i % COLUMNS * 9 + 1, 1, i / COLUMNS * 9 + 1))));
            }
        });
        t = phase(helper, t, "the players step outside", 200, () -> {
            micro(level, gauges, stoves);
            for (int i = 0; i < PLAYERS; i++) {
                bots.get(i).teleport(level, Vec3.atBottomCenterOf(outside(i)));
            }
        });
        t = phase(helper, t, "no plunges", 200, () -> {
            measure("plunge lookup, " + PLUNGES + " plunges", 50000, () -> PlungeTracker.tick(bots.getFirst().player));
            for (int i = 0; i < PLUNGES; i++) {
                clear(level, ORIGIN.offset(i % COLUMNS * 9, 0, (BATHS / COLUMNS + i / COLUMNS) * 9), 4, 3, 4);
            }
            sweep(level);
        });
        t = phase(helper, t, "no players", 200, () -> {
            bots.forEach(Bot::leave);
            bots.clear();
        });
        t = phase(helper, t, "the baths are cold", 200, () -> {
            stoves.forEach(stove -> {
                stove.setFuel(0);
                stove.setCoreTemperature(14.4);
            });
            gauges.forEach(gauge -> gauge.setClimate(14.4, 50.0, 0.0));
        });
        helper.runAtTickTime(t - 200, () -> chunks.forEach(c -> level.getChunk(c.x, c.z).setUnsaved(false)));
        helper.runAtTickTime(t - 100, () -> print("chunks dirtied by cold baths in 5 s: %d of %d",
                chunks.stream().filter(c -> level.getChunk(c.x, c.z).isUnsaved()).count(), chunks.size()));
        t = phase(helper, t, "empty world", 200, () -> {
            for (int i = 0; i < BATHS; i++) {
                clear(level, ORIGIN.offset(i % COLUMNS * 9, 0, i / COLUMNS * 9), 7, 6, 7);
            }
            sweep(level);
        });
        // What the players cost without the mod having anything to do: the game itself.
        t = phase(helper, t, "empty world with " + PLAYERS + " players", 200, () -> {
            for (int i = 0; i < PLAYERS; i++) {
                bots.add(Bot.join(level, Vec3.atBottomCenterOf(outside(i))));
            }
        });
        helper.runAtTickTime(t, () -> {
            bots.forEach(Bot::leave);
            bots.clear();
            Result empty = RESULTS.get(RESULTS.size() - 2);
            for (Result r : RESULTS) {
                print("%-58s %8.1f us/tick %8.1f KB/tick   over the empty world: %8.1f us %8.1f KB", r.name(), r.micros(), r.kilobytes(),
                        r.micros() - empty.micros(), r.kilobytes() - empty.kilobytes());
            }
            helper.succeed();
        });
    }

    /** Heater stones and charcoal left on the ground are not our business: the game itself spends its time on them. */
    private static void sweep(ServerLevel level) {
        List<ItemEntity> items = new ArrayList<>();
        level.getEntities(EntityType.ITEM, e -> true, items);
        items.forEach(ItemEntity::discard);
    }

    private static BlockPos outside(int player) {
        return ORIGIN.offset(player % COLUMNS * 9 + 7, 0, player / COLUMNS * 9 + 7);
    }

    /** Sets the scene, lets it settle, then measures 2000 ticks. Returns when the next phase starts. */
    private static long phase(GameTestHelper helper, long start, String name, int settle, Runnable setup) {
        int measured = 2000;
        helper.runAtTickTime(start, setup);
        helper.runAtTickTime(start + settle, new Runnable() { // a new object each time: the test keeps its tasks in a map
            @Override
            public void run() {
                nanos = 0;
                bytes = 0;
                ticks = 0;
            }
        });
        helper.runAtTickTime(start + settle + measured, () -> {
            RESULTS.add(new Result(name, nanos / 1000.0 / Math.max(1, ticks), bytes / 1024.0 / Math.max(1, ticks)));
        });
        return start + settle + measured + 20;
    }

    private static void print(String format, Object... args) {
        com.mojang.logging.LogUtils.getLogger().info("BENCH " + String.format(Locale.ROOT, format, args));
    }

    // ------------------------------------------------------------------------------------------------ single operations

    private static void micro(ServerLevel level, List<BathGaugeBlockEntity> gauges, List<StoveBlockEntity> stoves) {
        BathGaugeBlockEntity gauge = gauges.getFirst();
        StoveBlockEntity stove = stoves.getFirst();
        measure("room scan, " + gauge.scan().volume() + " blocks", 20000, gauge::rescan);
        BlockPos hall = ORIGIN.offset(0, 60, 0);
        room(level, hall, 8, 6, 6);
        BlockPos at = hall.offset(1, 2, 1);
        level.setBlock(at, ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
        BathGaugeBlockEntity big = (BathGaugeBlockEntity) level.getBlockEntity(at);
        big.rescan();
        measure("room scan, " + big.scan().volume() + " blocks", 5000, big::rescan);
        measure("simulate + reassess", 50000, () -> {
            gauge.simulate(0.0);
            gauge.reassess();
        });
        measure("stove second", 50000, stove::advanceSecond);
        measure("assemble stove", 50000, () -> StoveStructure.assemble(level, stove.getBlockPos()));
    }

    private static void measure(String name, int count, Runnable operation) {
        for (int i = 0; i < count; i++) {
            operation.run(); // warm up
        }
        long thread = Thread.currentThread().threadId();
        long b = THREADS.getThreadAllocatedBytes(thread);
        long t = System.nanoTime();
        for (int i = 0; i < count; i++) {
            operation.run();
        }
        t = System.nanoTime() - t;
        b = THREADS.getThreadAllocatedBytes(thread) - b;
        print("%-34s %8.2f us/op %10d B/op", name, t / 1000.0 / count, b / count);
    }

    // ------------------------------------------------------------------------------------------------ building

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void clear(ServerLevel level, BlockPos corner, int sx, int sy, int sz) {
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(sx, sy, sz))) {
            set(level, pos, Blocks.AIR.defaultBlockState());
        }
    }

    /** Hollow box with the given interior size; the corner is outside. */
    private static void room(ServerLevel level, BlockPos corner, int sx, int sy, int sz) {
        for (int x = 0; x <= sx + 1; x++) {
            for (int y = 0; y <= sy + 1; y++) {
                for (int z = 0; z <= sz + 1; z++) {
                    boolean wall = x == 0 || y == 0 || z == 0 || x == sx + 1 || y == sy + 1 || z == sz + 1;
                    set(level, corner.offset(x, y, z), wall ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /** A 5x3x5 steam lodge with a full brick stove. */
    private static StoveBlockEntity bath(ServerLevel level, BlockPos corner) {
        room(level, corner, 5, 3, 5);
        BlockPos core = corner.offset(3, 1, 3);
        set(level, core.below(), ModBlocks.ASH_PIT.get().defaultBlockState());
        set(level, core, ModBlocks.BRICK_FIREBOX.get().defaultBlockState().setValue(FireboxBlock.FACING, Direction.NORTH));
        set(level, core.above(), ModBlocks.CLOSED_HEATER.get().defaultBlockState());
        set(level, core.above(2), ModBlocks.DAMPER.get().defaultBlockState());
        for (int y = 3; y <= 5; y++) {
            set(level, core.above(y), ModBlocks.CHIMNEY.get().defaultBlockState());
        }
        ((StovePartBlockEntity) level.getBlockEntity(core.above())).addStones(new ItemStack(Items.BASALT, 12), 12);
        set(level, corner.offset(3, 2, 1), ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.SOUTH));
        return (StoveBlockEntity) level.getBlockEntity(core);
    }

    private static void plunge(ServerLevel level, BlockPos corner) {
        for (int x = 0; x <= 3; x++) {
            for (int y = 0; y <= 2; y++) {
                for (int z = 0; z <= 3; z++) {
                    boolean wall = x == 0 || z == 0 || y == 0 || x == 3 || z == 3;
                    set(level, corner.offset(x, y, z), wall ? ModBlocks.PLUNGE_WALL_WOOD.get().defaultBlockState() : Blocks.WATER.defaultBlockState());
                }
            }
        }
        set(level, corner.offset(1, 1, 1), ModBlocks.PLUNGE_BENCH.get().defaultBlockState().setValue(PlungeBenchBlock.WATERLOGGED, true));
        set(level, corner.offset(3, 1, 1), ModBlocks.PLUNGE_STOVE.get().defaultBlockState().setValue(PlungeStoveBlock.FACING, Direction.EAST));
        set(level, corner.offset(0, 2, 1), ModBlocks.PLUNGE_THERMOMETER.get().defaultBlockState().setValue(PlungeThermometerBlock.FACING, Direction.EAST));
        ((PlungeStoveBlockEntity) level.getBlockEntity(corner.offset(3, 1, 1))).setFuel(PlungeStoveBlockEntity.MAX_FUEL);
        ((PlungeControllerBlockEntity) level.getBlockEntity(corner.offset(0, 2, 1))).setTemperature(30.0);
    }
}
