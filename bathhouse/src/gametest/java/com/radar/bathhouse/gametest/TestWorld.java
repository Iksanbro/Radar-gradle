package com.radar.bathhouse.gametest;

import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.BathAssessment;
import com.radar.bathhouse.plunge.PlungeBenchBlock;
import com.radar.bathhouse.plunge.PlungeThermometerBlock;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import java.util.function.LongConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/** Building blocks shared by the in-game tests: a standard steam room, stoves, basins, short-cuts. */
final class TestWorld {
    static final String EMPTY = "empty";
    /** Standard test room: interior x, y, z in 2..4 (3x3x3), shell in 1..5. The stove stands in the middle. */
    static final BlockPos FIREBOX = new BlockPos(3, 2, 3);
    static final BlockPos GAUGE = new BlockPos(4, 3, 2);

    private TestWorld() {
    }

    static void expect(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    /**
     * Runs a task every tick from now on. Unlike {@link GameTestHelper#onEachTick} it does not queue one task per tick
     * of the timeout up front, which the test runner would walk through every tick.
     */
    static void everyTick(GameTestHelper helper, LongConsumer task) {
        helper.runAfterDelay(1, () -> {
            task.accept(helper.getTick());
            everyTick(helper, task);
        });
    }

    static void shell(GameTestHelper helper, Block wall) {
        for (int x = 1; x <= 5; x++) {
            for (int y = 1; y <= 5; y++) {
                for (int z = 1; z <= 5; z++) {
                    boolean boundary = x == 1 || x == 5 || y == 1 || y == 5 || z == 1 || z == 5;
                    helper.setBlock(new BlockPos(x, y, z), boundary ? wall.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /** Firebox at {@link #FIREBOX}, optional ash pit in the floor, optional chamber on top, optional chimney through the ceiling. */
    static StoveBlockEntity stove(GameTestHelper helper, Block firebox, boolean ashPit, @Nullable Block chamber, boolean chimney) {
        helper.setBlock(FIREBOX, firebox.defaultBlockState().setValue(FireboxBlock.FACING, Direction.NORTH));
        if (ashPit) {
            helper.setBlock(FIREBOX.below(), ModBlocks.ASH_PIT.get().defaultBlockState());
        }
        int top = FIREBOX.getY();
        if (chamber != null) {
            helper.setBlock(FIREBOX.above(), chamber.defaultBlockState());
            top++;
        }
        if (chimney) {
            for (int y = top + 1; y <= 6; y++) {
                helper.setBlock(new BlockPos(FIREBOX.getX(), y, FIREBOX.getZ()), ModBlocks.CHIMNEY.get());
            }
        }
        return helper.getBlockEntity(FIREBOX);
    }

    static StovePartBlockEntity chamber(GameTestHelper helper) {
        return helper.getBlockEntity(FIREBOX.above());
    }

    static BathGaugeBlockEntity gauge(GameTestHelper helper) {
        helper.setBlock(GAUGE, ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.SOUTH));
        BathGaugeBlockEntity gauge = helper.getBlockEntity(GAUGE);
        gauge.rescan();
        return gauge;
    }

    static BathAssessment assess(BathGaugeBlockEntity gauge, double t, double rh, double smoke) {
        gauge.setClimate(t, rh, smoke);
        gauge.reassess();
        return gauge.assessment();
    }

    static String describe(BathAssessment a) {
        return "type=" + a.type() + " variant=" + a.variant() + " closest=" + a.closest() + " problems="
                + a.problems().stream().map(c -> c.getString()).toList();
    }

    /** A bare creative mock player for tests that call the mechanics directly. */
    static ServerPlayer player(GameTestHelper helper, BlockPos relative, double dy) {
        @SuppressWarnings("removal")
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos abs = helper.absolutePos(relative);
        player.moveTo(abs.getX() + 0.5, abs.getY() + dy, abs.getZ() + 0.5);
        return player;
    }

    static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /**
     * Basin with a 2x2 interior at x0..x0+1, z0..z0+1, y 2..3 (floor at y 1), thermometer at the rim on the west side.
     *
     * @return the thermometer position
     */
    static BlockPos basin(GameTestHelper helper, int x0, int z0, Block wall) {
        for (int x = x0 - 1; x <= x0 + 2; x++) {
            for (int z = z0 - 1; z <= z0 + 2; z++) {
                for (int y = 1; y <= 3; y++) {
                    boolean inside = x >= x0 && x <= x0 + 1 && z >= z0 && z <= z0 + 1 && y >= 2;
                    helper.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : wall);
                }
            }
        }
        BlockPos thermometer = new BlockPos(x0 - 1, 3, z0);
        helper.setBlock(thermometer, ModBlocks.PLUNGE_THERMOMETER.get().defaultBlockState().setValue(PlungeThermometerBlock.FACING, Direction.EAST));
        return thermometer;
    }

    static void fill(GameTestHelper helper, int x0, int z0, boolean bench) {
        for (int x = x0; x <= x0 + 1; x++) {
            for (int z = z0; z <= z0 + 1; z++) {
                for (int y = 2; y <= 3; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
                }
            }
        }
        if (bench) {
            helper.setBlock(new BlockPos(x0, 2, z0), ModBlocks.PLUNGE_BENCH.get().defaultBlockState().setValue(PlungeBenchBlock.WATERLOGGED, true));
        }
    }
}
