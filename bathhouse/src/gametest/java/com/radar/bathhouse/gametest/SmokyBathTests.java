package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.expect;

import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.block.SmokeVentBlock;
import com.radar.bathhouse.climate.GaugeReading;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Baths heated gray and black, from the first log to the first steam: what the Ponder scenes and the README teach about
 * them has to be so in the game. Rooms of 3x3 blocks, a brick firebox with a closed heater, stones and an ash pit.
 */
@GameTestHolder("bathhouse_stress")
@PrefixGameTestTemplate(false)
public class SmokyBathTests {
    private static final BlockPos CORNER = new BlockPos(1, 2, 1);
    private static final BlockPos GAUGE = CORNER.offset(0, 1, 2);
    private static final BlockPos VENT = CORNER.offset(-1, 2, 1);
    private static final int FIRE = 300;

    /** The room, cold, with the fire just lit. */
    private static BathGaugeBlockEntity room(GameTestHelper helper, int height, boolean ashPit, int ceilingFlues) {
        for (int x = -1; x <= 3; x++) {
            for (int y = -1; y <= 6; y++) {
                for (int z = -1; z <= 3; z++) {
                    boolean inside = x >= 0 && x < 3 && y >= 0 && y < height && z >= 0 && z < 3;
                    helper.setBlock(CORNER.offset(x, y, z), !inside && y <= height ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
                }
            }
        }
        if (ashPit) {
            helper.setBlock(CORNER.below(), ModBlocks.ASH_PIT.get());
        }
        helper.setBlock(CORNER, ModBlocks.BRICK_FIREBOX.get().defaultBlockState().setValue(FireboxBlock.FACING, Direction.SOUTH));
        helper.setBlock(CORNER.above(), ModBlocks.CLOSED_HEATER.get());
        StovePartBlockEntity heater = helper.getBlockEntity(CORNER.above());
        heater.addStones(new ItemStack(Items.BASALT, 16), 16);
        for (int i = 0; i < ceilingFlues; i++) {
            helper.setBlock(CORNER.offset(2 - i, height, 2), ModBlocks.CHIMNEY.get());
        }
        helper.setBlock(VENT, ModBlocks.SMOKE_VENT.get().defaultBlockState().setValue(SmokeVentBlock.FACING, Direction.EAST));
        helper.setBlock(GAUGE, ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.EAST));
        BathGaugeBlockEntity gauge = helper.getBlockEntity(GAUGE);
        gauge.rescan();
        gauge.setClimate(14.0, 50.0, 0.0);
        gauge.setMonoxide(0.0);
        gauge.simulate(1.0);
        stove(helper).setFuel(FIRE * 20);
        return gauge;
    }

    private static StoveBlockEntity stove(GameTestHelper helper) {
        return helper.getBlockEntity(CORNER);
    }

    private static void pass(GameTestHelper helper, BathGaugeBlockEntity gauge, int seconds) {
        for (int i = 0; i < seconds; i++) {
            stove(helper).advanceSecond();
            gauge.simulate(1.0);
        }
        gauge.reassess();
    }

    private static void window(GameTestHelper helper, BathGaugeBlockEntity gauge, boolean open) {
        helper.setBlock(VENT, helper.getBlockState(VENT).setValue(SmokeVentBlock.OPEN, open));
        gauge.rescan();
    }

    private static boolean clear(BathGaugeBlockEntity gauge) {
        return gauge.smoke() <= gauge.variant().maxSmoke();
    }

    private static boolean sickening(BathGaugeBlockEntity gauge) {
        return gauge.monoxide() >= GaugeReading.FUMES;
    }

    private static String air(BathGaugeBlockEntity gauge) {
        return String.format(Locale.ROOT, "%s, %.0f °C, smoke %.0f %%, carbon monoxide %.0f %%", gauge.variant(), gauge.temperature(), gauge.smoke(), gauge.monoxide());
    }

    /** Heated gray, one steams while the wood still burns, if there is an ash pit. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void grayIsReadyWhileItBurns(GameTestHelper helper) {
        for (int height : new int[]{3, 4}) {
            BathGaugeBlockEntity gauge = room(helper, height, true, 1);
            pass(helper, gauge, 200);
            expect(helper, gauge.variant() == SmokeVariant.GRAY && stove(helper).fuel() > 0, "the fire burns, the smoke leaves through the ceiling: " + air(gauge));
            expect(helper, gauge.smoke() > 10 && clear(gauge) && gauge.temperature() >= 60 && gauge.monoxide() < GaugeReading.FUMES,
                    "height " + height + ": some smoke, but one can steam: " + air(gauge));
        }
        helper.succeed();
    }

    /** Without an ash pit the same stove smokes too much; a second flue in the ceiling makes up for it. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void grayNeedsAnAshPitOrTwoFlues(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = room(helper, 3, false, 1);
        pass(helper, gauge, 200);
        expect(helper, gauge.variant() == SmokeVariant.GRAY && !clear(gauge), "no ash pit: too much smoke: " + air(gauge));
        gauge = room(helper, 3, false, 2);
        pass(helper, gauge, 200);
        expect(helper, gauge.variant() == SmokeVariant.GRAY && clear(gauge), "two flues in the ceiling: " + air(gauge));
        helper.succeed();
    }

    /** Heated black with everything shut, the room is deadly within a minute; aired after the fire is out, it is a hot clean bath. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void blackIsReadyOnceBurntOutAndAired(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = room(helper, 4, true, 0);
        pass(helper, gauge, 30);
        expect(helper, gauge.variant() == SmokeVariant.BLACK && sickening(gauge), "half a minute, and the fumes make one sick: " + air(gauge));
        pass(helper, gauge, 40);
        expect(helper, gauge.monoxide() >= 85, "a minute, and they are poison: " + air(gauge));
        pass(helper, gauge, FIRE - 70 + 60);
        expect(helper, stove(helper).fuel() == 0 && !clear(gauge), "the fire is out, but nobody has let the smoke out: " + air(gauge));
        window(helper, gauge, true);
        pass(helper, gauge, 30);
        expect(helper, clear(gauge) && !sickening(gauge), "half a minute with the window open: " + air(gauge));
        expect(helper, gauge.temperature() >= 60 && stove(helper).stoneTemperature() >= 250, "the room and the stones are still hot: " + air(gauge)
                + ", stones " + stove(helper).stoneTemperature());
        window(helper, gauge, false);
        pass(helper, gauge, 180);
        expect(helper, clear(gauge) && gauge.temperature() >= 60, "and stay so for minutes with the window shut: " + air(gauge));
        helper.succeed();
    }

    /** "With an open window it takes 20 seconds, with the door open even less." */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void blackIsAiredFastestThroughTheDoor(GameTestHelper helper) {
        int window = airing(helper, false);
        int door = airing(helper, true);
        expect(helper, window <= 20 && door < window, "the window takes " + window + " s, the door " + door + " s");
        helper.succeed();
    }

    /** Seconds until a room is clear that has been shut for as long as the wood burnt. */
    private static int airing(GameTestHelper helper, boolean door) {
        BathGaugeBlockEntity gauge = room(helper, 4, true, 0);
        BlockPos sill = CORNER.offset(1, 0, 3);
        BlockState state = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        helper.setBlock(sill, state);
        helper.setBlock(sill.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        gauge.rescan();
        pass(helper, gauge, FIRE + 10);
        expect(helper, !gauge.leaky() && gauge.smoke() > 90, "full of smoke: " + air(gauge));
        if (door) {
            helper.setBlock(sill, state.setValue(DoorBlock.OPEN, true));
            helper.setBlock(sill.above(), state.setValue(DoorBlock.OPEN, true).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            gauge.rescan();
            expect(helper, gauge.leaky(), "the door is open");
        } else {
            window(helper, gauge, true);
        }
        int seconds = 0;
        while (!clear(gauge) && seconds < 300) {
            pass(helper, gauge, 1);
            seconds++;
        }
        return seconds;
    }

    /** With the window open from the start one survives, but the bath is not ready while the wood burns. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void blackIsNeverReadyWhileItBurns(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = room(helper, 4, true, 0);
        window(helper, gauge, true);
        pass(helper, gauge, 280);
        expect(helper, gauge.variant() == SmokeVariant.BLACK && stove(helper).fuel() > 0 && !clear(gauge) && !sickening(gauge),
                "less smoke, no danger, but not ready: " + air(gauge));
        pass(helper, gauge, 40);
        expect(helper, stove(helper).fuel() == 0 && clear(gauge) && gauge.temperature() >= 60, "ready soon after the fire is out: " + air(gauge));
        helper.succeed();
    }
}
