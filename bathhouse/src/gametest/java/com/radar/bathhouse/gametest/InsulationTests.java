package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.expect;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.Insulation;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.Thermometer;
import com.radar.bathhouse.climate.WallCut;
import com.radar.bathhouse.climate.WallMaterial;
import com.radar.bathhouse.clue.Clue;
import com.radar.bathhouse.gametest.HeatTests.Hall;
import com.radar.bathhouse.gametest.HeatTests.Run;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModTags;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Wool, hay and the like against the outside of a steam room: the better they are and the more of the walls they cover, the
 * less heat gets lost, and the hotter the same stoves make the room.
 */
@GameTestHolder(Bathhouse.MOD_ID)
@PrefixGameTestTemplate(false)
public class InsulationTests {
    private static final String WIDE = "wide";
    /** Inner corner of all rooms here: the plot leaves room for four blocks around the largest of them. */
    private static final BlockPos CORNER = new BlockPos(5, 5, 5);
    private static final int HOUR = 3600;
    private static final List<Direction> WALLS = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
    private static final List<Direction> WALLS_AND_ROOF = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP);
    private static final List<Direction> ALL_ROUND = List.of(Direction.values());

    private static boolean isInside(Hall hall, int x, int y, int z) {
        return x >= 0 && x < hall.width() && y >= 0 && y < hall.height() && z >= 0 && z < hall.length();
    }

    private static void set(GameTestHelper helper, BlockPos pos, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(pos), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** A closed empty room with a gauge on its west wall and nothing around it. */
    private static BathGaugeBlockEntity room(GameTestHelper helper, Hall hall, Block wall) {
        for (int x = -4; x <= 14; x++) {
            for (int y = -4; y <= 8; y++) {
                for (int z = -4; z <= 14; z++) {
                    boolean shell = !isInside(hall, x, y, z) && x >= -1 && x <= hall.width() && y >= -1 && y <= hall.height() && z >= -1 && z <= hall.length();
                    set(helper, CORNER.offset(x, y, z), (shell ? wall : Blocks.AIR).defaultBlockState());
                }
            }
        }
        BlockPos pos = CORNER.offset(0, 1, hall.length() - 1);
        helper.setBlock(pos, ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.EAST));
        BathGaugeBlockEntity gauge = helper.getBlockEntity(pos);
        gauge.rescan();
        return gauge;
    }

    /** What lies so many blocks behind the inner side of the walls; 0 is the wall itself. */
    private static List<BlockPos> behind(Hall hall, List<Direction> sides, int depth) {
        List<BlockPos> blocks = new ArrayList<>();
        for (Direction side : sides) {
            for (int x = 0; x < hall.width(); x++) {
                for (int y = 0; y < hall.height(); y++) {
                    for (int z = 0; z < hall.length(); z++) {
                        BlockPos inner = new BlockPos(x, y, z).relative(side);
                        if (!isInside(hall, inner.getX(), inner.getY(), inner.getZ())) {
                            blocks.add(CORNER.offset(inner).relative(side, depth));
                        }
                    }
                }
            }
        }
        return blocks;
    }

    /** A layer of something behind the walls. It leaves the flue alone. */
    private static void cover(GameTestHelper helper, Hall hall, List<Direction> sides, int depth, Block block) {
        for (BlockPos pos : behind(hall, sides, depth)) {
            if (!helper.getBlockState(pos).is(ModBlocks.CHIMNEY.get())) {
                set(helper, pos, block.defaultBlockState());
            }
        }
    }

    private static StoveBlockEntity stove(GameTestHelper helper, Hall hall, Block firebox, Block heater) {
        helper.setBlock(CORNER.below(), ModBlocks.ASH_PIT.get());
        helper.setBlock(CORNER, firebox.defaultBlockState().setValue(FireboxBlock.FACING, Direction.SOUTH));
        helper.setBlock(CORNER.above(), heater);
        for (int y = 2; y <= hall.height() + 3; y++) {
            helper.setBlock(CORNER.above(y), ModBlocks.CHIMNEY.get());
        }
        StovePartBlockEntity chamber = helper.getBlockEntity(CORNER.above());
        chamber.addStones(new ItemStack(Items.BASALT, 16), 16);
        HeatTests.water(chamber);
        return helper.getBlockEntity(CORNER);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    /** What one wooden wall face lets through with insulation that is worth so many wooden walls. */
    private static double wood(double walls) {
        return WallMaterial.WOOD.conductance() / (1.0 + walls);
    }

    private static RoomScan scan(BathGaugeBlockEntity gauge) {
        gauge.rescan();
        RoomScan scan = gauge.scan();
        if (scan == null || !scan.enclosed()) {
            throw new IllegalStateException("the room is not closed");
        }
        return scan;
    }

    private static String key(Clue clue) {
        return clue.text().getContents() instanceof TranslatableContents contents ? contents.getKey().replace("bathhouse.clue.", "") : "";
    }

    private static List<String> keys(BathGaugeBlockEntity gauge) {
        return gauge.clues(null).stream().map(InsulationTests::key).toList();
    }

    // ------------------------------------------------------------------------------------------------ the heat loss

    /** Wool cuts the loss of a wooden wall to a third, hay and the like to a half, leaves and the like to two thirds. */
    @GameTest(template = WIDE)
    public static void insulationKeepsHeatIn(GameTestHelper helper) {
        Hall hall = new Hall(3, 3, 3);
        BathGaugeBlockEntity gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
        RoomScan bare = scan(gauge);
        int faces = 54;
        expect(helper, bare.wallFaces() == faces && near(bare.conductance(), faces * 0.003) && bare.insulatedFraction() == 0.0, "bare: " + bare.wallFaces() + " " + bare.conductance());
        Object[][] expected = {
                {Insulation.EXCELLENT, 2.0, List.of(Blocks.WHITE_WOOL, Blocks.BLACK_WOOL)},
                {Insulation.GOOD, 1.0, List.of(Blocks.HAY_BLOCK, Blocks.MOSS_BLOCK, Blocks.DRIED_KELP_BLOCK, ModBlocks.SAWDUST.get())},
                {Insulation.FAIR, 0.5, List.of(Blocks.OAK_LEAVES, Blocks.CHERRY_LEAVES, Blocks.SNOW_BLOCK, Blocks.PACKED_MUD)},
                {Insulation.NONE, 0.0, List.of(Blocks.SPRUCE_PLANKS, Blocks.STONE, Blocks.DIRT, Blocks.GLASS, Blocks.WATER, Blocks.OAK_SLAB)}};
        for (Object[] row : expected) {
            Insulation quality = (Insulation) row[0];
            for (Object block : (List<?>) row[2]) {
                cover(helper, hall, ALL_ROUND, 1, (Block) block);
                RoomScan scan = scan(gauge);
                double loss = faces * wood((double) row[1]);
                expect(helper, near(scan.conductance(), loss), block + ": " + scan.conductance() + ", expected " + loss);
                expect(helper, scan.insulated(quality) == 1.0 && near(scan.insulatedFraction(), quality == Insulation.NONE ? 0.0 : 1.0), block + " is " + quality);
                expect(helper, near(scan.bareConductance(), bare.conductance()), block + ": without it the loss would be the old one");
                expect(helper, near(scan.woolConductance(), quality == Insulation.NONE ? faces * wood(2.0) : loss), block + ": and with wool " + scan.woolConductance());
                expect(helper, scan.faces(WallMaterial.WOOD) == faces && near(scan.heatCapacity(), bare.heatCapacity()) && scan.volume() == 27,
                        block + ": it is still the same wooden room");
            }
        }
        helper.succeed();
    }

    /** Every wall gains: the more it leaks, the more. Behind marble wool saves more than behind wood. */
    @GameTest(template = WIDE)
    public static void everyWallGains(GameTestHelper helper) {
        Hall hall = new Hall(3, 3, 3);
        double saved = 0.0;
        for (Object[] row : new Object[][]{{Blocks.SPRUCE_LOG, WallMaterial.WOOD}, {Blocks.SMOOTH_QUARTZ, WallMaterial.STONE}, {Blocks.DIRT, WallMaterial.OTHER}, {Blocks.GLASS, WallMaterial.GLASS}}) {
            WallMaterial material = (WallMaterial) row[1];
            BathGaugeBlockEntity gauge = room(helper, hall, (Block) row[0]);
            double bare = scan(gauge).conductance();
            expect(helper, near(bare, 54 * material.conductance()), material + " without insulation: " + bare);
            cover(helper, hall, ALL_ROUND, 1, Blocks.WHITE_WOOL);
            RoomScan scan = scan(gauge);
            double wool = 54.0 / (1.0 / material.conductance() + 2.0 / WallMaterial.WOOD.conductance());
            expect(helper, near(scan.conductance(), wool) && scan.faces(material) == 54, material + " with wool: " + scan.conductance() + ", expected " + wool);
            expect(helper, bare - wool > saved, material + " gains more than the wall before: " + (bare - wool));
            saved = bare - wool;
        }
        helper.succeed();
    }

    /** Block by block: every covered one saves the same, wherever it is. */
    @GameTest(template = WIDE)
    public static void everyBlockCounts(GameTestHelper helper) {
        Hall hall = new Hall(5, 3, 4);
        BathGaugeBlockEntity gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
        int faces = scan(gauge).wallFaces();
        List<BlockPos> places = behind(hall, ALL_ROUND, 1);
        expect(helper, places.size() == faces && faces == 94, "faces: " + faces);
        for (int i = 0; i < places.size(); i++) {
            set(helper, places.get(i), (i % 2 == 0 ? Blocks.WHITE_WOOL : Blocks.HAY_BLOCK).defaultBlockState());
            RoomScan scan = scan(gauge);
            int wool = i / 2 + 1;
            int hay = (i + 1) / 2;
            double expected = (faces - wool - hay) * wood(0.0) + wool * wood(2.0) + hay * wood(1.0);
            expect(helper, near(scan.conductance(), expected), (i + 1) + " blocks: " + scan.conductance() + ", expected " + expected);
            expect(helper, near(scan.insulated(Insulation.EXCELLENT), (double) wool / faces) && near(scan.insulated(Insulation.GOOD), (double) hay / faces)
                    && near(scan.insulatedFraction(), (i + 1.0) / faces), (i + 1) + " blocks: " + scan.insulatedFraction());
        }
        // Corners of the outer layer touch no wall of the room: they change nothing.
        double before = scan(gauge).conductance();
        set(helper, CORNER.offset(-2, 0, -2), Blocks.WHITE_WOOL.defaultBlockState());
        set(helper, CORNER.offset(-1, 0, -2), Blocks.WHITE_WOOL.defaultBlockState());
        expect(helper, near(scan(gauge).conductance(), before), "corners do not matter");
        helper.succeed();
    }

    /** Layers add up, also inside a double wall and behind a thick one, but not beyond three blocks and not across a gap. */
    @GameTest(template = WIDE)
    public static void layersAddUp(GameTestHelper helper) {
        Hall hall = new Hall(3, 3, 3);
        Block planks = Blocks.SPRUCE_PLANKS;
        Block wool = Blocks.WHITE_WOOL;
        Block hay = Blocks.HAY_BLOCK;
        Block air = Blocks.AIR;
        Object[][] walls = { // from the inner wall outwards, and how many wooden walls the insulation in it is worth
                {planks, planks, planks, planks, 0.0}, {planks, wool, air, air, 2.0}, {planks, wool, wool, air, 4.0}, {planks, wool, wool, wool, 6.0},
                {planks, hay, wool, air, 3.0}, {planks, wool, hay, Blocks.OAK_LEAVES, 3.5}, {planks, planks, wool, air, 2.0}, {planks, planks, planks, wool, 2.0},
                {planks, wool, planks, air, 2.0}, {planks, ModBlocks.SAWDUST.get(), planks, air, 1.0}, {planks, hay, planks, wool, 3.0},
                {planks, air, wool, wool, 0.0}, {planks, wool, air, wool, 2.0}, {planks, Blocks.TORCH, wool, air, 0.0}, {planks, Blocks.WATER, wool, air, 0.0}};
        for (Object[] row : walls) {
            BathGaugeBlockEntity gauge = room(helper, hall, planks);
            for (int depth = 0; depth < 4; depth++) {
                cover(helper, hall, ALL_ROUND, depth, (Block) row[depth]);
            }
            RoomScan scan = scan(gauge);
            double expected = 54 * wood((double) row[4]);
            expect(helper, near(scan.conductance(), expected), Arrays.toString(row) + ": " + scan.conductance() + ", expected " + expected);
        }
        BathGaugeBlockEntity gauge = room(helper, hall, planks);
        for (int depth = 0; depth < 5; depth++) {
            cover(helper, hall, ALL_ROUND, depth, depth == 4 ? wool : planks);
        }
        expect(helper, near(scan(gauge).conductance(), 54 * wood(0.0)), "too far away");
        helper.succeed();
    }

    /** On the inner side it works as well: wool walls and a carpet lose as much as they always did, hay is a poor man's wool. */
    @GameTest(template = WIDE)
    public static void insulationWorksInsideToo(GameTestHelper helper) {
        Hall hall = new Hall(3, 3, 3);
        BathGaugeBlockEntity gauge = room(helper, hall, Blocks.WHITE_WOOL);
        RoomScan scan = scan(gauge);
        expect(helper, near(scan.conductance(), 54 * 0.0015) && scan.faces(WallMaterial.INSULATION) == 54, "a tent of wool: " + scan.conductance());
        cover(helper, hall, ALL_ROUND, 1, Blocks.SPRUCE_PLANKS);
        expect(helper, near(scan(gauge).conductance(), 54 * wood(2.0)), "wool on planks is as good inside as outside: " + scan(gauge).conductance());

        gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                set(helper, CORNER.offset(x, 0, z), Blocks.RED_CARPET.defaultBlockState());
            }
        }
        scan = scan(gauge);
        expect(helper, scan.volume() == 18 && scan.faces(WallMaterial.INSULATION) == 9 && near(scan.conductance(), 33 * 0.003 + 9 * 0.0015), "a carpet on the floor: " + scan.conductance());

        gauge = room(helper, hall, Blocks.HAY_BLOCK);
        expect(helper, near(scan(gauge).conductance(), 54 * 0.003), "a hut of hay: " + scan(gauge).conductance());
        gauge = room(helper, hall, Blocks.OAK_LEAVES);
        expect(helper, near(scan(gauge).conductance(), 54 * 0.005), "a hut of leaves is hardly a wall: " + scan(gauge).conductance());
        gauge = room(helper, hall, Blocks.PACKED_MUD);
        expect(helper, near(scan(gauge).conductance(), 54.0 / (250.0 + 0.5 / 0.003)) && scan(gauge).faces(WallMaterial.STONE) == 54, "clay with straw is stone that insulates");

        // A door is a hole in the insulation; a carpet on the roof is a layer like any other.
        gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
        cover(helper, hall, List.of(Direction.EAST), 1, Blocks.WHITE_WOOL);
        cover(helper, hall, List.of(Direction.UP), 1, Blocks.RED_CARPET);
        for (DoubleBlockHalf half : DoubleBlockHalf.values()) {
            BlockPos pos = CORNER.offset(3, half == DoubleBlockHalf.LOWER ? 0 : 1, 1);
            set(helper, pos, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.WEST).setValue(DoorBlock.HALF, half));
            set(helper, pos.east(), Blocks.AIR.defaultBlockState());
        }
        scan = scan(gauge);
        expect(helper, near(scan.insulated(Insulation.EXCELLENT), 7.0 / 54) && near(scan.insulated(Insulation.GOOD), 9.0 / 54)
                && near(scan.conductance(), 38 * wood(0.0) + 7 * wood(2.0) + 9 * wood(1.0)), "door and roof: " + scan.insulatedFraction() + " " + scan.conductance());
        helper.succeed();
    }

    /** Whatever the game and the mods call wool, leaves, a bale of hay is insulation; everything in the tags is there. */
    @GameTest(template = TestWorld.EMPTY)
    public static void insulationIsInTheTags(GameTestHelper helper) {
        int[] found = new int[Insulation.values().length];
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState state = block.defaultBlockState();
            Insulation quality = Insulation.of(state);
            found[quality.ordinal()]++;
            expect(helper, state.is(ModTags.BATH_INSULATION) == (quality != Insulation.NONE), block + " is " + quality + " but its tag says something else");
            if (state.is(BlockTags.WOOL)) {
                expect(helper, quality == Insulation.EXCELLENT, block + " is " + quality);
            } else if (state.is(BlockTags.WOOL_CARPETS)) {
                expect(helper, quality == Insulation.GOOD, block + " is " + quality);
            } else if (state.is(BlockTags.LEAVES)) {
                expect(helper, quality == Insulation.FAIR, block + " is " + quality);
            }
        }
        expect(helper, found[Insulation.EXCELLENT.ordinal()] >= 16 && found[Insulation.GOOD.ordinal()] >= 20 && found[Insulation.FAIR.ordinal()] >= 13, Arrays.toString(found));
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ the same stove

    /**
     * One steel stove in halls that are too big for it: with every step of insulation the same stove makes them hotter, as
     * hot as the gauge foretold, until the stove has all the heat its heater keeps up. What it could do beyond that grows on.
     */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void sameStoveGetsHotter(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Hall hall : List.of(new Hall(7, 3, 7), new Hall(9, 3, 8))) {
            double lastSettles = 0.0;
            double lastLimit = 0.0;
            List<Consumer<Hall>> steps = List.of(
                    h -> { },
                    h -> cover(helper, h, List.of(Direction.NORTH), 1, Blocks.OAK_LEAVES),
                    h -> cover(helper, h, WALLS, 1, Blocks.OAK_LEAVES),
                    h -> cover(helper, h, WALLS_AND_ROOF, 1, Blocks.OAK_LEAVES),
                    h -> cover(helper, h, WALLS_AND_ROOF, 1, Blocks.HAY_BLOCK),
                    h -> cover(helper, h, WALLS_AND_ROOF, 1, Blocks.WHITE_WOOL),
                    h -> cover(helper, h, ALL_ROUND, 1, Blocks.WHITE_WOOL),
                    h -> cover(helper, h, ALL_ROUND, 2, Blocks.WHITE_WOOL));
            for (int step = 0; step < steps.size(); step++) {
                BathGaugeBlockEntity gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
                StoveBlockEntity stove = stove(helper, hall, ModBlocks.STEEL_FIREBOX.get(), ModBlocks.OPEN_HEATER.get());
                for (int i = 0; i <= step; i++) {
                    steps.get(i).accept(hall);
                }
                gauge.rescan();
                double settles = gauge.settles();
                double limit = gauge.limit();
                String what = hall + " step " + step + ": settles at " + Math.round(settles) + ", limit " + Math.round(limit);
                Run run = HeatTests.fire(gauge, List.of(stove), BathType.EMBER.minTemperature(), HOUR);
                if (Math.abs(run.last() - settles) > 0.5 || run.highest() > settles + 0.5) {
                    wrong.add(what + ", but comes to " + run);
                }
                if (limit < lastLimit + 1.0 || settles < Math.min(lastSettles + 1.0, 96.9) || settles > 97.1 || Math.abs(settles - Math.min(limit, 97.0)) > 0.2) {
                    wrong.add(what + " after " + Math.round(lastSettles) + " and " + Math.round(lastLimit));
                }
                double balance = gauge.power(settles) - gauge.scan().conductance() * (settles - gauge.outside());
                if (limit < 97.0 ? Math.abs(balance) > 0.1 : balance < 0.0) {
                    wrong.add(what + ": the stove gives " + gauge.power(settles) + " kW, too much by " + balance);
                }
                lastSettles = settles;
                lastLimit = limit;
            }
            expect(helper, lastSettles > 96.5, hall + ": in wool all round it is hot enough: " + lastSettles);
        }
        expect(helper, wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** The table in the README: how hot one steel stove makes a wooden room, with the walls and the roof bare, in leaves, hay, wool. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void readmeTellsTheTruth(GameTestHelper helper) {
        int[][] table = {{6, 88, 97, 97, 97}, {7, 72, 90, 97, 97}, {8, 61, 75, 86, 97}, {10, 46, 56, 63, 73}};
        List<Block> covers = List.of(Blocks.AIR, Blocks.OAK_LEAVES, Blocks.HAY_BLOCK, Blocks.WHITE_WOOL);
        for (int[] row : table) {
            Hall hall = new Hall(row[0], 3, row[0]);
            BathGaugeBlockEntity gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
            stove(helper, hall, ModBlocks.STEEL_FIREBOX.get(), ModBlocks.OPEN_HEATER.get());
            expect(helper, Math.abs(gauge.outside() - 14.0) < 0.5, "a temperate climate: " + gauge.outside());
            for (int i = 0; i < covers.size(); i++) {
                cover(helper, hall, WALLS_AND_ROOF, 1, covers.get(i));
                gauge.rescan();
                expect(helper, Math.abs(gauge.settles() - row[i + 1]) < 0.6, hall + " in " + covers.get(i) + ": " + gauge.settles() + ", the README says " + row[i + 1]);
            }
            cover(helper, hall, ALL_ROUND, 1, Blocks.WHITE_WOOL);
            gauge.rescan();
            expect(helper, Math.abs(gauge.settles() - 97) < 0.6, hall + " in wool all round: " + gauge.settles());
        }
        helper.succeed();
    }

    /** The bath the same stove cannot heat without insulation works with it: an ember room of 8x8. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void insulationReplacesTheSecondStove(GameTestHelper helper) {
        Hall hall = new Hall(8, 3, 8);
        BathGaugeBlockEntity gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, hall, ModBlocks.STEEL_FIREBOX.get(), ModBlocks.OPEN_HEATER.get());
        gauge.rescan();
        Run bare = HeatTests.fire(gauge, List.of(stove), 80, HOUR);
        double inWool = gauge.settlesInWool();
        cover(helper, hall, ALL_ROUND, 1, Blocks.WHITE_WOOL);
        gauge.rescan();
        expect(helper, bare.reached() < 0 && bare.last() < 65, "one stove is not enough: " + bare);
        expect(helper, inWool > 96 && Math.abs(gauge.settles() - inWool) < 0.2, "the forecast for wool: " + inWool + ", then " + gauge.settles());
        Run run = HeatTests.fire(gauge, List.of(stove), 80, HOUR);
        expect(helper, run.reached() >= 0 && run.reached() < 600 && run.highest() <= BathType.EMBER.maxTemperature() && run.lowest() >= 80, "with wool it is: " + run);
        gauge.setClimate(97, 10, 0);
        gauge.reassess();
        expect(helper, gauge.assessment().type() == BathType.EMBER, "an ember room: " + TestWorld.describe(gauge.assessment()));
        helper.succeed();
    }

    /** A warm room in wool takes less wood, warms up sooner and stays warm longer, and the stove knows how long its wood lasts. */
    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void insulationSavesWood(GameTestHelper helper) {
        Hall hall = new Hall(5, 3, 5);
        double[][] runs = new double[3][];
        List<Consumer<Hall>> covers = List.of(h -> { }, h -> cover(helper, h, WALLS_AND_ROOF, 1, Blocks.HAY_BLOCK), h -> cover(helper, h, WALLS_AND_ROOF, 1, Blocks.WHITE_WOOL));
        for (int i = 0; i < runs.length; i++) {
            BathGaugeBlockEntity gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
            StoveBlockEntity stove = stove(helper, hall, ModBlocks.STEEL_FIREBOX.get(), ModBlocks.OPEN_HEATER.get());
            covers.get(i).accept(hall);
            gauge.rescan();
            Run run = HeatTests.fire(gauge, List.of(stove), 80, 1200);
            stove.setFuel(StoveBlockEntity.MAX_FUEL);
            int lasts = stove.fuelLasts();
            int burning = 0;
            while (stove.fuel() > 0 && burning < 4 * HOUR) {
                if (burning % 600 == 0) {
                    helper.<StovePartBlockEntity>getBlockEntity(CORNER.below()).takeAsh();
                }
                stove.advanceSecond();
                gauge.simulate(1.0);
                burning++;
            }
            expect(helper, Math.abs(gauge.temperature() - 97) < 0.5, "it is as hot as before: " + gauge.temperature());
            expect(helper, Math.abs(lasts / 20.0 - burning) < burning * 0.03, "the stove says its wood lasts " + lasts / 20 + " s, it does " + burning);
            int warm = 0;
            while (gauge.temperature() >= 80 && warm < HOUR) {
                stove.advanceSecond();
                gauge.simulate(1.0);
                warm++;
            }
            runs[i] = new double[]{run.reached(), burning, warm};
        }
        String all = Arrays.deepToString(runs);
        expect(helper, runs[0][0] > runs[1][0] && runs[1][0] > runs[2][0], "seconds to warm up: " + all);
        expect(helper, runs[1][1] > 1.3 * runs[0][1] && runs[2][1] > 1.5 * runs[0][1], "seconds a load of wood lasts: " + all);
        expect(helper, runs[1][2] > 1.5 * runs[0][2] && runs[2][2] > 1.9 * runs[0][2], "seconds it stays warm: " + all);

        StoveBlockEntity cold = stove(helper, hall, ModBlocks.STEEL_FIREBOX.get(), ModBlocks.OPEN_HEATER.get());
        cold.setCoreTemperature(200);
        cold.setFuel(6000);
        expect(helper, cold.fuelLasts() == 6000, "while it is getting hot it burns at full blast: " + cold.fuelLasts());
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ what one sees of it

    /** Where the stove is too weak the gauge asks for insulation, marks bare walls, and says how much hotter it would get. */
    @GameTest(template = WIDE)
    public static void gaugeAsksForInsulation(GameTestHelper helper) {
        Hall hall = new Hall(7, 3, 7);
        BathGaugeBlockEntity gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, hall, ModBlocks.STEEL_FIREBOX.get(), ModBlocks.OPEN_HEATER.get());
        stove.setFuel(StoveBlockEntity.MAX_FUEL);
        cover(helper, hall, List.of(Direction.NORTH), 1, Blocks.WHITE_WOOL);
        gauge.rescan();
        gauge.setClimate(70, 20, 0);
        gauge.reassess();
        List<Clue> clues = gauge.clues(null);
        String all = clues.stream().map(clue -> clue.tone() + " " + clue.text().getString()).toList().toString();
        Clue weak = clues.stream().filter(clue -> key(clue).equals("needs_insulation")).findFirst().orElse(null);
        Clue bare = clues.stream().filter(clue -> key(clue).equals("bare_walls")).findFirst().orElse(null);
        expect(helper, weak != null && weak.tone() == Clue.Tone.BAD && weak.text().getString().contains(Math.round(gauge.settles()) + "° of 80°"), all);
        expect(helper, bare != null && bare.tone() == Clue.Tone.TIP && bare.text().getString().contains("10% covered") && bare.text().getString().contains("97°"), all);
        List<BlockPos> covered = behind(hall, List.of(Direction.NORTH), 0).stream().map(helper::absolutePos).toList();
        List<BlockPos> walls = behind(hall, WALLS_AND_ROOF, 0).stream().map(helper::absolutePos).toList();
        expect(helper, bare != null && bare.blocks().size() == Clue.MOST_BLOCKS && walls.containsAll(bare.blocks()) && bare.blocks().stream().noneMatch(covered::contains),
                "it marks walls without insulation: " + bare);

        // All that can be covered is covered, and it is still too cold: no more talk of insulation, but of another stove.
        Hall huge = new Hall(10, 3, 10);
        gauge = room(helper, huge, Blocks.SPRUCE_PLANKS);
        stove = stove(helper, huge, ModBlocks.STEEL_FIREBOX.get(), ModBlocks.OPEN_HEATER.get());
        stove.setFuel(StoveBlockEntity.MAX_FUEL);
        cover(helper, huge, ALL_ROUND, 1, Blocks.OAK_LEAVES);
        gauge.rescan();
        gauge.setClimate(57, 20, 0);
        gauge.setHeatMark(95);
        gauge.reassess();
        List<String> keys = keys(gauge);
        expect(helper, keys.contains("too_weak") && !keys.contains("needs_insulation") && !keys.contains("bare_walls"), "in leaves all round: " + keys + " " + gauge.settles());

        // With a hole in the wall there is something better to do first.
        gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
        stove = stove(helper, hall, ModBlocks.STEEL_FIREBOX.get(), ModBlocks.OPEN_HEATER.get());
        helper.setBlock(CORNER.below(), Blocks.SPRUCE_PLANKS); // no ash pit: the fire cannot breathe
        stove.setFuel(StoveBlockEntity.MAX_FUEL);
        gauge.rescan();
        gauge.setClimate(50, 20, 0);
        gauge.setHeatMark(95);
        gauge.reassess();
        keys = keys(gauge);
        expect(helper, keys.contains("reaches_only") && !keys.contains("bare_walls"), "without an ash pit: " + keys);
        helper.succeed();
    }

    private static double measure(GameTestHelper helper, BlockPos pos, Direction side) {
        return Thermometer.measure(helper.getLevel(), helper.absolutePos(pos), side);
    }

    /** With the hand thermometer one feels where the heat goes: an insulated wall is warmer inside and cooler outside. */
    @GameTest(template = WIDE)
    public static void thermometerFindsTheLeaks(GameTestHelper helper) {
        Hall hall = new Hall(5, 3, 5);
        BathGaugeBlockEntity gauge = room(helper, hall, Blocks.SPRUCE_PLANKS);
        BlockPos wall = CORNER.offset(5, 1, 2);
        BlockPos bare = CORNER.offset(5, 1, 3);
        for (int depth = 1; depth <= 2; depth++) {
            set(helper, wall.east(depth), Blocks.WHITE_WOOL.defaultBlockState());
        }
        set(helper, bare.east(2), Blocks.WHITE_WOOL.defaultBlockState()); // it does not touch the wall
        gauge.rescan();
        gauge.setClimate(97, 10, 0);
        helper.runAfterDelay(2, () -> {
            gauge.setClimate(97, 10, 0);
            double outside = gauge.outside();
            double bareIn = measure(helper, bare, Direction.WEST);
            double bareOut = measure(helper, bare, Direction.EAST);
            double in = measure(helper, wall, Direction.WEST);
            double planks = measure(helper, wall, Direction.EAST);
            double wool = measure(helper, wall.east(), Direction.EAST);
            double out = measure(helper, wall.east(2), Direction.EAST);
            String all = String.format("bare %.1f | %.1f, insulated %.1f | %.1f | %.1f | %.1f, outside %.1f", bareIn, bareOut, in, planks, wool, out, outside);
            expect(helper, in > bareIn && in < 97 && out < bareOut && out > outside && bareOut > outside + 5, all);
            expect(helper, in > planks && planks > wool && wool > out && planks > 75, "it gets cooler layer by layer: " + all);
            expect(helper, Math.abs(measure(helper, bare.east(2), Direction.EAST) - outside) < 0.01, "wool that hangs in the air is as warm as the air");
            expect(helper, Math.abs(measure(helper, CORNER.offset(8, 1, 0), Direction.EAST) - outside) < 0.01, "so is what stands farther away");
            double top = measure(helper, CORNER.offset(2, 3, 2), Direction.UP);
            set(helper, CORNER.offset(2, 4, 2), Blocks.HAY_BLOCK.defaultBlockState());
            double hay = measure(helper, CORNER.offset(2, 4, 2), Direction.UP);
            expect(helper, hay < top && hay > outside, "a bale on the roof: " + top + " -> " + hay);
            helper.succeed();
        });
    }

    /** A wall between two rooms belongs to both: one feels the room one stands in. */
    @GameTest(template = WIDE)
    public static void thermometerKnowsBothRooms(GameTestHelper helper) {
        Hall hall = new Hall(3, 3, 3);
        BathGaugeBlockEntity hot = room(helper, hall, Blocks.SPRUCE_PLANKS);
        for (int x = 4; x <= 7; x++) {
            for (int y = -1; y <= 3; y++) {
                for (int z = -1; z <= 3; z++) {
                    set(helper, CORNER.offset(x, y, z), (x < 7 && y >= 0 && y < 3 && z >= 0 && z < 3 ? Blocks.AIR : Blocks.SPRUCE_PLANKS).defaultBlockState());
                }
            }
        }
        BlockPos pos = CORNER.offset(6, 1, 1);
        helper.setBlock(pos, ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.WEST));
        BathGaugeBlockEntity cool = helper.getBlockEntity(pos);
        cool.rescan();
        hot.rescan();
        helper.runAfterDelay(2, () -> {
            hot.setClimate(95, 10, 0);
            cool.setClimate(40, 10, 0);
            BlockPos wall = CORNER.offset(3, 1, 1);
            double hotSide = measure(helper, wall, Direction.WEST);
            double coolSide = measure(helper, wall, Direction.EAST);
            expect(helper, hotSide > 80 && coolSide < 45 && coolSide > 30, "the hot side " + hotSide + ", the other one " + coolSide);
            helper.succeed();
        });
    }

    /** A cut knows how thick the wall is. */
    @GameTest(template = WIDE)
    public static void cutsEndAtTheAir(GameTestHelper helper) {
        Hall hall = new Hall(3, 3, 3);
        room(helper, hall, Blocks.SPRUCE_PLANKS);
        BlockPos wall = helper.absolutePos(CORNER.offset(3, 1, 1));
        expect(helper, WallCut.through(helper.getLevel(), wall, Direction.EAST).depth() == 1, "one block");
        for (int depth = 1; depth <= 5; depth++) {
            set(helper, CORNER.offset(3 + depth, 1, 1), Blocks.HAY_BLOCK.defaultBlockState());
            WallCut cut = WallCut.through(helper.getLevel(), wall, Direction.EAST);
            expect(helper, cut.depth() == 1 + Math.min(depth, WallCut.REACH) && cut.best() == Insulation.GOOD, depth + " bales: " + cut.depth() + " " + cut.best());
            expect(helper, near(cut.conductance(), wood(Math.min(depth, WallCut.REACH))), depth + " bales: " + cut.conductance());
        }
        // Nothing is there where the world ends or is not loaded, and nobody loads it.
        BlockPos far = wall.offset(100_000, 0, 0);
        expect(helper, WallCut.through(helper.getLevel(), far, Direction.EAST).depth() == 0 && !helper.getLevel().isLoaded(far), "far away");
        BlockPos sky = wall.atY(helper.getLevel().getMaxBuildHeight() - 1);
        helper.getLevel().setBlock(sky, Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        WallCut top = WallCut.through(helper.getLevel(), sky, Direction.UP);
        helper.getLevel().removeBlock(sky, false);
        expect(helper, top.depth() == 1 && near(top.conductance(), 0.003), "under the sky: " + top.depth());
        helper.succeed();
    }
}
