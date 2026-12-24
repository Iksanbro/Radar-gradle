package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.expect;

import com.radar.bathhouse.block.ApplianceBlockEntity;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.Climate;
import com.radar.bathhouse.climate.HeatSource;
import com.radar.bathhouse.plunge.PlungeBenchBlock;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.plunge.PlungeKind;
import com.radar.bathhouse.plunge.PlungeStoveBlock;
import com.radar.bathhouse.plunge.PlungeStoveBlockEntity;
import com.radar.bathhouse.plunge.PlungeThermometerBlock;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/** Does every stove, room size, basin and climate really come to the temperature its bath needs, and stay there? */
@GameTestHolder("bathhouse_stress")
@PrefixGameTestTemplate(false)
public class HeatTests {
    /** Inner corner of every room and basin in these tests: the shell takes the row before it. */
    static final BlockPos CORNER = new BlockPos(1, 2, 1);
    private static final int HOUR = 3600;

    record Hall(int width, int height, int length) {
        @Override
        public String toString() {
            return width + "x" + length + "x" + height;
        }
    }

    private record Run(int reached, double lowest, double highest, double last) {
    }

    private static Block heater(BathType type) {
        return switch (type) {
            case MIST -> ModBlocks.BOILER.get();
            case STEAM -> ModBlocks.CLOSED_HEATER.get();
            case EMBER -> ModBlocks.OPEN_HEATER.get();
        };
    }

    private static Block walls(BathType type) {
        return type == BathType.MIST ? Blocks.SMOOTH_QUARTZ : Blocks.SPRUCE_PLANKS;
    }

    /** An empty closed room with a gauge on its west wall. */
    static void hall(GameTestHelper helper, Hall hall, Block wall) {
        for (int x = -1; x <= 10; x++) {
            for (int y = -1; y <= 6; y++) {
                for (int z = -1; z <= 10; z++) {
                    boolean inside = x >= 0 && x < hall.width && y >= 0 && y < hall.height && z >= 0 && z < hall.length;
                    boolean shell = !inside && x <= hall.width && y <= hall.height && z <= hall.length;
                    helper.setBlock(CORNER.offset(x, y, z), shell ? wall : Blocks.AIR);
                }
            }
        }
    }

    /** A complete stove with full stones or water, standing {@code column} blocks from the corner along the north wall. */
    static StoveBlockEntity stove(GameTestHelper helper, Hall hall, int column, Block firebox, Block heater) {
        BlockPos pos = CORNER.offset(column, 0, 0);
        helper.setBlock(pos.below(), ModBlocks.ASH_PIT.get());
        helper.setBlock(pos, firebox.defaultBlockState().setValue(FireboxBlock.FACING, Direction.SOUTH));
        helper.setBlock(pos.above(), heater);
        for (int y = 2; y <= hall.height; y++) {
            helper.setBlock(pos.above(y), ModBlocks.CHIMNEY.get());
        }
        if (firebox == ModBlocks.HEATING_ELEMENT.get()) {
            helper.setBlock(pos.north(), Blocks.REDSTONE_BLOCK);
        }
        StovePartBlockEntity chamber = helper.getBlockEntity(pos.above());
        chamber.addStones(new ItemStack(Items.BASALT, 16), 16);
        water(chamber);
        return helper.getBlockEntity(pos);
    }

    static void water(StovePartBlockEntity chamber) {
        if (chamber.water() != null) {
            chamber.water().fill(new FluidStack(Fluids.WATER, 100_000), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    static BathGaugeBlockEntity gauge(GameTestHelper helper, Hall hall) {
        BlockPos pos = CORNER.offset(0, 1, hall.length - 1);
        helper.setBlock(pos, ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.EAST));
        BathGaugeBlockEntity gauge = helper.getBlockEntity(pos);
        gauge.rescan();
        return gauge;
    }

    /** Keeps the fire full for {@code seconds} and watches the room from the moment it is warm enough for the bath. */
    private static Run fire(BathGaugeBlockEntity gauge, List<? extends HeatSource> sources, double warmEnough, int seconds) {
        int reached = -1;
        double lowest = Double.MAX_VALUE;
        double highest = -Double.MAX_VALUE;
        gauge.simulate(1.0);
        for (int s = 0; s < seconds; s++) {
            for (HeatSource source : sources) {
                if (source instanceof StoveBlockEntity stove) {
                    stove.setFuel(StoveBlockEntity.MAX_FUEL);
                    if (s % 600 == 0 && stove.getLevel().getBlockEntity(stove.getBlockPos().above()) instanceof StovePartBlockEntity chamber) {
                        water(chamber);
                        if (stove.getLevel().getBlockEntity(stove.getBlockPos().below()) instanceof StovePartBlockEntity ashPit) {
                            ashPit.takeAsh();
                        }
                    }
                    stove.advanceSecond();
                } else if (source instanceof ApplianceBlockEntity appliance) {
                    appliance.waterHandler().fill(new FluidStack(Fluids.WATER, 100_000), IFluidHandler.FluidAction.EXECUTE);
                    appliance.advanceSecond();
                }
            }
            gauge.simulate(1.0);
            double t = gauge.temperature();
            highest = Math.max(highest, t);
            if (reached < 0 && t >= warmEnough) {
                reached = s;
            }
            if (reached >= 0) {
                lowest = Math.min(lowest, t);
            }
        }
        return new Run(reached, lowest, highest, gauge.temperature());
    }

    private static List<Block> fireboxes(BathType type) {
        List<Block> list = new ArrayList<>(List.of(ModBlocks.STEEL_FIREBOX.get(), ModBlocks.CAST_IRON_FIREBOX.get(), ModBlocks.BRICK_FIREBOX.get()));
        if (type == BathType.EMBER) {
            list.add(ModBlocks.HEATING_ELEMENT.get());
        }
        return list;
    }

    // ------------------------------------------------------------------------------------------------ rooms

    /**
     * One stove with the heater made for the bath, any firebox, rooms from a closet to 5x5: it warms the room within
     * ten minutes and holds it in range for an hour with the fire never going out. The forecast of the gauge
     * tells the truth.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void everyStoveHoldsItsBath(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Hall hall : List.of(new Hall(2, 2, 3), new Hall(3, 3, 3), new Hall(4, 3, 4), new Hall(5, 3, 5), new Hall(6, 3, 6))) {
            for (BathType type : BathType.values()) {
                for (Block firebox : fireboxes(type)) {
                    if (hall.width == 6 && firebox == ModBlocks.HEATING_ELEMENT.get()) {
                        continue; // the weakest of them: from here on it needs a second one
                    }
                    hall(helper, hall, walls(type));
                    StoveBlockEntity stove = stove(helper, hall, 0, firebox, heater(type));
                    BathGaugeBlockEntity gauge = gauge(helper, hall);
                    String what = type + " " + hall + " " + firebox.getDescriptionId().replace("block.bathhouse.", "");
                    expect(helper, gauge.scan() != null && gauge.scan().volume() == hall.width * hall.height * hall.length - hall.height, what + ": the room is closed");
                    double settles = gauge.settles();
                    Run run = fire(gauge, List.of(stove), type.minTemperature(), HOUR);
                    int limit = hall.width == 6 ? 900 : 600;
                    if (run.reached < 0 || run.reached > limit || run.lowest < type.minTemperature() || run.highest > type.maxTemperature()
                            || Math.abs(run.last - settles) > 1.5) {
                        wrong.add(what + ": warm after " + run.reached + " s, then " + Math.round(run.lowest) + ".." + Math.round(run.highest)
                                + ", ends at " + Math.round(run.last) + ", forecast " + Math.round(settles));
                    }
                }
            }
        }
        expect(helper, wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** A hall of 10x10: the gauge says that one stove is not enough, and with the stoves it asks for the hall gets hot. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void bigHallsNeedMoreStoves(GameTestHelper helper) {
        Hall hall = new Hall(10, 3, 10);
        for (BathType type : BathType.values()) {
            hall(helper, hall, walls(type));
            List<StoveBlockEntity> stoves = new ArrayList<>();
            stoves.add(stove(helper, hall, 0, ModBlocks.CAST_IRON_FIREBOX.get(), heater(type)));
            BathGaugeBlockEntity gauge = gauge(helper, hall);
            double alone = gauge.settles();
            Run cold = fire(gauge, stoves, type.minTemperature(), HOUR);
            expect(helper, alone < type.minTemperature() && cold.reached < 0 && Math.abs(cold.last - alone) < 1.5,
                    type + ": one stove, forecast " + alone + ", came to " + cold.last);

            gauge.setClimate(20.0, 40.0, 0.0);
            List<String> clues = gauge.clues(null).stream().map(clue -> clue.text().getString()).toList();
            expect(helper, clues.stream().anyMatch(clue -> clue.contains("add a stove")), type + ": the gauge asks for another stove: " + clues);

            while (gauge.settles() < type.minTemperature() + 3 && stoves.size() < 6) {
                StoveBlockEntity another = stove(helper, hall, stoves.size() * 2, ModBlocks.CAST_IRON_FIREBOX.get(), heater(type));
                stoves.add(another);
                gauge.rescan();
                gauge.simulate(1.0);
                double before = gauge.settles();
                another.setFuel(StoveBlockEntity.MAX_FUEL);
                expect(helper, gauge.settles() > before + 1, type + ": the forecast counts the stoves that burn: " + before + " -> " + gauge.settles());
            }
            Run warm = fire(gauge, stoves, type.minTemperature(), HOUR);
            expect(helper, stoves.size() <= 4 && warm.reached >= 0 && warm.reached < 1200 && warm.lowest >= type.minTemperature()
                    && warm.highest <= type.maxTemperature(), type + ": " + stoves.size() + " stoves, " + warm);
        }
        helper.succeed();
    }

    /** From frozen peaks to the desert: all three baths, wood-fired or on steam, reach and hold their range. */
    @GameTest(template = EMPTY, batch = "climate", timeoutTicks = 200)
    public static void bathsInEveryClimate(GameTestHelper helper) {
        Hall hall = new Hall(4, 3, 4);
        List<String> wrong = new ArrayList<>();
        for (ResourceKey<Biome> biome : List.of(Biomes.FROZEN_PEAKS, Biomes.SNOWY_PLAINS, Biomes.PLAINS, Biomes.DESERT)) {
            for (BathType type : BathType.values()) {
                climate(helper, biome);
                hall(helper, hall, walls(type));
                StoveBlockEntity stove = stove(helper, hall, 0, ModBlocks.CAST_IRON_FIREBOX.get(), heater(type));
                check(helper, hall, type, List.of(stove), biome, wrong);
            }
            climate(helper, biome);
            hall(helper, hall, Blocks.SMOOTH_QUARTZ);
            List<ApplianceBlockEntity> generators = new ArrayList<>();
            for (int i = 0; i < (biome == Biomes.FROZEN_PEAKS ? 2 : 1); i++) { // at -25 outside the gauge asks for a second one
                BlockPos pos = CORNER.offset(1 + 2 * i, 0, -1);
                helper.setBlock(pos, ModBlocks.STEAM_GENERATOR.get());
                helper.setBlock(pos.below(), Blocks.REDSTONE_BLOCK);
                generators.add(helper.getBlockEntity(pos));
            }
            check(helper, hall, BathType.MIST, generators, biome, wrong);
        }
        climate(helper, Biomes.PLAINS);
        expect(helper, wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    private static void check(GameTestHelper helper, Hall hall, BathType type, List<? extends HeatSource> sources, ResourceKey<Biome> biome, List<String> wrong) {
        BathGaugeBlockEntity gauge = gauge(helper, hall);
        Run run = fire(gauge, sources, type.minTemperature(), HOUR);
        if (run.reached < 0 || run.reached > 600 || run.lowest < type.minTemperature() || run.highest > type.maxTemperature()) {
            wrong.add(type + " with " + sources.getFirst().getClass().getSimpleName() + " in " + biome.location().getPath() + ": " + run);
        }
    }

    /**
     * Changes the biome of this test's plot and, because the game blurs the borders of biomes, of a wide strip around
     * it: tests that do this run in a batch of their own. Block entities placed after this feel it at once.
     */
    private static void climate(GameTestHelper helper, ResourceKey<Biome> biome) {
        ServerLevel level = helper.getLevel();
        FillBiomeCommand.fill(level, helper.absolutePos(new BlockPos(-8, -4, -8)), helper.absolutePos(new BlockPos(19, 12, 19)),
                level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome)).ifRight(e -> helper.fail("biome: " + e.getMessage()));
        double expected = Climate.ambientTemperature(level, helper.absolutePos(CORNER));
        expect(helper, biome != Biomes.DESERT || expected == 40, "the desert is hot: " + expected);
        expect(helper, biome != Biomes.FROZEN_PEAKS || expected == -25, "the peaks are frozen: " + expected);
    }

    // ------------------------------------------------------------------------------------------------ basins

    private static final Direction OUT = Direction.WEST;

    /** A basin with the thermometer on the west side, filled to the brim; a stove in its north wall if {@code stoves > 0}. */
    private static PlungeControllerBlockEntity basin(GameTestHelper helper, Hall size, Block wall, Block medium, int stoves, boolean chiller) {
        for (int x = -1; x <= 10; x++) {
            for (int y = -1; y <= 6; y++) {
                for (int z = -1; z <= 10; z++) {
                    helper.setBlock(CORNER.offset(x, y, z), Blocks.AIR);
                }
            }
        }
        for (int x = -1; x <= size.width; x++) {
            for (int y = -1; y < size.height; y++) {
                for (int z = -1; z <= size.length; z++) {
                    boolean inside = x >= 0 && x < size.width && y >= 0 && z >= 0 && z < size.length;
                    if (!inside) {
                        helper.setBlock(CORNER.offset(x, y, z), wall);
                    }
                }
            }
        }
        for (int i = 0; i < stoves; i++) {
            BlockPos pos = CORNER.offset(i, 0, -1);
            helper.setBlock(pos, ModBlocks.PLUNGE_STOVE.get().defaultBlockState().setValue(PlungeStoveBlock.FACING, Direction.NORTH));
        }
        if (chiller) {
            BlockPos pos = CORNER.offset(1, 0, size.length);
            helper.setBlock(pos, ModBlocks.PLUNGE_CHILLER.get());
            helper.setBlock(pos.south(), Blocks.REDSTONE_BLOCK);
        }
        for (int x = 0; x < size.width; x++) {
            for (int y = 0; y < size.height; y++) {
                for (int z = 0; z < size.length; z++) {
                    helper.setBlock(CORNER.offset(x, y, z), medium);
                }
            }
        }
        if (medium == Blocks.WATER) {
            helper.setBlock(CORNER.offset(1, 0, 1), ModBlocks.PLUNGE_BENCH.get().defaultBlockState().setValue(PlungeBenchBlock.WATERLOGGED, true));
        }
        BlockPos rim = CORNER.offset(-1, size.height - 1, 1);
        helper.setBlock(rim, ModBlocks.PLUNGE_THERMOMETER.get().defaultBlockState().setValue(PlungeThermometerBlock.FACING, OUT.getOpposite()));
        PlungeControllerBlockEntity plunge = helper.getBlockEntity(rim);
        plunge.rescan();
        return plunge;
    }

    private static Run fire(PlungeControllerBlockEntity plunge, @Nullable BlockPos stovePos, int stoves, int seconds) {
        PlungeKind kind = plunge.kind();
        int reached = -1;
        double lowest = Double.MAX_VALUE;
        double highest = -Double.MAX_VALUE;
        for (int s = 0; s < seconds; s++) {
            for (int i = 0; stovePos != null && i < stoves; i++) {
                if (plunge.getLevel().getBlockEntity(stovePos.east(i)) instanceof PlungeStoveBlockEntity stove) {
                    stove.setFuel(PlungeStoveBlockEntity.MAX_FUEL);
                }
            }
            plunge.simulate(1.0);
            double t = plunge.temperature();
            if (reached < 0 && kind.inRange(t)) {
                reached = s;
            }
            if (reached >= 0) {
                lowest = Math.min(lowest, t);
                highest = Math.max(highest, t);
            }
        }
        return new Run(reached, lowest, highest, plunge.temperature());
    }

    private static final List<Block> BASIN_WALLS = List.of(ModBlocks.PLUNGE_WALL_WOOD.get(), ModBlocks.PLUNGE_WALL_COMPOSITE.get(), ModBlocks.PLUNGE_WALL_TILE.get());

    /**
     * Hot and sawdust plunges of every material and size, in every climate. Wherever the forecast promises enough heat
     * the water gets there and stays in the ideal range; up to 3x3 one stove outside is enough, in the frost too.
     */
    @GameTest(template = EMPTY, batch = "climate", timeoutTicks = 200)
    public static void hotPlungesInEveryClimate(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (ResourceKey<Biome> biome : List.of(Biomes.FROZEN_PEAKS, Biomes.PLAINS, Biomes.DESERT)) {
            for (Block wall : BASIN_WALLS) {
                for (Block medium : List.of(Blocks.WATER, ModBlocks.SAWDUST.get())) {
                    for (Hall size : List.of(new Hall(2, 2, 2), new Hall(3, 2, 3), new Hall(4, 3, 4))) {
                        for (int stoves = 1; stoves <= 3; stoves++) {
                            climate(helper, biome);
                            PlungeControllerBlockEntity plunge = basin(helper, size, wall, medium, stoves, false);
                            String what = size + " " + wall.getDescriptionId().replace("block.bathhouse.", "") + " " + (medium == Blocks.WATER ? "water" : "sawdust")
                                    + " x" + stoves + " in " + biome.location().getPath();
                            PlungeKind kind = medium == Blocks.WATER ? PlungeKind.HOT : PlungeKind.SAWDUST;
                            expect(helper, plunge.kind() == kind, what + " is a " + plunge.kind() + ": " + (plunge.problem() == null ? "" : plunge.problem().getString()));
                            double settles = plunge.settles();
                            Run run = fire(plunge, helper.absolutePos(CORNER.offset(0, 0, -1)), stoves, HOUR);
                            boolean enough = settles > kind.minTemperature() + 1;
                            boolean good = run.reached >= 0 && run.reached < 1800 && run.lowest >= kind.minTemperature() && run.highest <= kind.idealMax() + 0.01;
                            if (enough != good && Math.abs(settles - kind.minTemperature()) > 1.5) {
                                wrong.add(what + ": forecast " + Math.round(settles) + ", " + run);
                            }
                            if (Math.abs(run.last - settles) > 1.0) {
                                wrong.add(what + ": the board says it will reach " + Math.round(settles) + ", " + run);
                            }
                            if (!enough && size.width <= 3) {
                                wrong.add(what + ": one stove must do, forecast " + Math.round(settles));
                            }
                            if (!enough && stoves == 3) {
                                wrong.add(what + ": even three stoves are not enough, forecast " + Math.round(settles));
                            }
                        }
                    }
                }
            }
        }
        climate(helper, Biomes.PLAINS);
        expect(helper, wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** Cold plunges: tiles do it by themselves in a mild climate, a chiller does it even in the desert, frost never makes them too cold. */
    @GameTest(template = EMPTY, batch = "climate", timeoutTicks = 200)
    public static void coldPlungesInEveryClimate(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (ResourceKey<Biome> biome : List.of(Biomes.FROZEN_PEAKS, Biomes.PLAINS, Biomes.DESERT)) {
            for (Block wall : BASIN_WALLS) {
                for (Hall size : List.of(new Hall(2, 2, 2), new Hall(3, 2, 3), new Hall(4, 3, 4))) {
                    for (boolean chiller : new boolean[]{false, true}) {
                        climate(helper, biome);
                        PlungeControllerBlockEntity plunge = basin(helper, size, wall, Blocks.WATER, 0, chiller);
                        String what = size + " " + wall.getDescriptionId().replace("block.bathhouse.", "") + (chiller ? " with a chiller" : "") + " in " + biome.location().getPath();
                        expect(helper, plunge.kind() == PlungeKind.COLD, what + " is a " + plunge.kind());
                        double settles = plunge.settles();
                        plunge.setTemperature(20);
                        Run run = fire(plunge, null, 0, 2 * HOUR);
                        boolean mustBeCold = chiller || biome == Biomes.FROZEN_PEAKS || (biome == Biomes.PLAINS && wall == ModBlocks.PLUNGE_WALL_TILE.get());
                        boolean cold = PlungeKind.COLD.inRange(run.last) && run.reached >= 0 && run.lowest >= PlungeKind.COLD.minTemperature() && run.highest <= PlungeKind.COLD.maxTemperature();
                        if (cold != mustBeCold || cold != settles <= PlungeKind.COLD.maxTemperature() || Math.abs(run.last - settles) > 1.0) {
                            wrong.add(what + ": forecast " + Math.round(settles) + ", " + run);
                        }
                    }
                }
            }
        }
        climate(helper, Biomes.PLAINS);
        expect(helper, wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        helper.succeed();
    }

    /**
     * A stove that has enough heat does not blink: an electric one in a closet stays lit with its core at the limit, and
     * the damper of a plunge stove lets through just what the water loses, second after second.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void fireBurnsSteadily(GameTestHelper helper) {
        Hall closet = new Hall(2, 2, 3);
        hall(helper, closet, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity electric = stove(helper, closet, 0, ModBlocks.HEATING_ELEMENT.get(), ModBlocks.OPEN_HEATER.get());
        BathGaugeBlockEntity gauge = gauge(helper, closet);
        for (int s = 0; s < HOUR; s++) {
            electric.advanceSecond();
            gauge.simulate(1.0);
            helper.assertBlockProperty(CORNER, FireboxBlock.LIT, true);
        }

        for (Block wall : BASIN_WALLS) {
            PlungeControllerBlockEntity plunge = basin(helper, new Hall(3, 2, 3), wall, Blocks.WATER, 1, false);
            PlungeStoveBlockEntity stove = helper.getBlockEntity(CORNER.offset(0, 0, -1));
            plunge.setTemperature(PlungeKind.HOT.holds());
            int least = Integer.MAX_VALUE;
            int most = 0;
            for (int minute = 0; minute < 60; minute++) {
                stove.setFuel(PlungeStoveBlockEntity.MAX_FUEL);
                for (int s = 0; s < 60; s++) {
                    plunge.simulate(1.0);
                    stove.burnSecond();
                }
                int burnt = PlungeStoveBlockEntity.MAX_FUEL - stove.fuel();
                least = Math.min(least, burnt);
                most = Math.max(most, burnt);
            }
            expect(helper, least > 0 && most - least <= 1 && most < 60 * 20, wall + ": fuel burnt in a minute " + least + ".." + most);
            expect(helper, Math.abs(plunge.temperature() - PlungeKind.HOT.holds()) < 0.01, wall + ": the water is at " + plunge.temperature());
        }
        helper.succeed();
    }

    /** A burning plunge stove does not go out and light up again when its chunk is loaded. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void plungeStoveStaysLitAfterLoading(GameTestHelper helper) {
        PlungeControllerBlockEntity plunge = basin(helper, new Hall(3, 2, 3), ModBlocks.PLUNGE_WALL_WOOD.get(), Blocks.WATER, 1, false);
        plunge.setTemperature(20);
        BlockPos pos = CORNER.offset(0, 0, -1);
        helper.<PlungeStoveBlockEntity>getBlockEntity(pos).setFuel(PlungeStoveBlockEntity.MAX_FUEL);
        helper.runAfterDelay(50, () -> {
            helper.assertBlockProperty(pos, PlungeStoveBlock.LIT, true);
            ServerLevel level = helper.getLevel();
            BlockPos abs = helper.absolutePos(pos);
            BlockState state = level.getBlockState(abs);
            CompoundTag saved = level.getBlockEntity(abs).saveWithFullMetadata(level.registryAccess());
            level.removeBlockEntity(abs);
            level.setBlockEntity(BlockEntity.loadStatic(abs, state, saved, level.registryAccess()));
        });
        for (int tick = 51; tick <= 110; tick++) {
            helper.runAfterDelay(tick, () -> helper.assertBlockProperty(pos, PlungeStoveBlock.LIT, true));
        }
        helper.runAfterDelay(111, helper::succeed);
    }
}
