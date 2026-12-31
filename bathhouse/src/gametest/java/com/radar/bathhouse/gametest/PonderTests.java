package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.assess;
import static com.radar.bathhouse.gametest.TestWorld.describe;
import static com.radar.bathhouse.gametest.TestWorld.expect;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.block.ChimneyBlock;
import com.radar.bathhouse.block.SmokeVentBlock;
import com.radar.bathhouse.board.BathBoardBlockEntity;
import com.radar.bathhouse.board.BoardPage;
import com.radar.bathhouse.climate.BathAssessment;
import com.radar.bathhouse.climate.BathQuality;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.Climate;
import com.radar.bathhouse.climate.HeatMark;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.climate.SourceInfo;
import com.radar.bathhouse.climate.WallCut;
import com.radar.bathhouse.climate.WallMaterial;
import com.radar.bathhouse.item.WaterPortions;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.plunge.PlungeKind;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.stove.ChamberType;
import com.radar.bathhouse.stove.FireboxType;
import com.radar.bathhouse.stove.Flue;
import com.radar.bathhouse.stove.StoveLook;
import com.radar.bathhouse.stove.StovePartBlock;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import com.radar.bathhouse.stove.StoveStructure;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The stages of the teaching scenes, built in the real world: they must look as the game itself would make them look, and
 * be what the scenes say they are. (The scenes themselves only run on a client.)
 */
@GameTestHolder(Bathhouse.MOD_ID)
@PrefixGameTestTemplate(false)
public class PonderTests {
    private static final List<String> STAGES = List.of("stove", "stove_parts", "electric", "flue", "outer_heater", "room", "two_baths", "insulation", "board", "smoke",
            "gray", "black", "steam", "broom", "mist", "plunge_cold", "plunge_hot");
    private static final BlockPos CORNER = new BlockPos(2, 1, 2);
    private static final int AS_IT_IS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static CompoundTag read(String stage) {
        try (InputStream in = PonderTests.class.getResourceAsStream("/assets/bathhouse/ponder/" + stage + ".nbt")) {
            return NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Puts a stage into the world, as it is: the game does not get to put anything right. */
    private static CompoundTag build(GameTestHelper helper, String stage) {
        ServerLevel level = helper.getLevel();
        helper.forEveryBlockInStructure(pos -> level.setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), AS_IT_IS));
        CompoundTag file = read(stage);
        StructureTemplate template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), file);
        BlockPos corner = helper.absolutePos(CORNER);
        template.placeInWorld(level, corner, corner, new StructurePlaceSettings().setKnownShape(true), level.random, AS_IT_IS);
        return file;
    }

    private static BlockPos at(int x, int y, int z) {
        return CORNER.offset(x, y, z);
    }

    private static void put(GameTestHelper helper, BlockPos pos, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(pos), state, AS_IT_IS);
    }

    private static StoveStructure.Assembly stove(GameTestHelper helper, BlockPos core) {
        return StoveStructure.assemble(helper.getLevel(), helper.absolutePos(core));
    }

    /** A piece of flue as the scenes make them. */
    private static BlockState flue(ChimneyBlock block, boolean above, boolean below, Direction... sides) {
        BlockState state = block.defaultBlockState().setValue(ChimneyBlock.TOP, !above).setValue(ChimneyBlock.DOWN, below);
        for (Direction side : sides) {
            state = state.setValue(ChimneyBlock.joint(side), true);
        }
        return state;
    }

    /** A block looks and stands the way the game would leave it. */
    private static void natural(GameTestHelper helper, String what, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(pos);
        BlockState state = level.getBlockState(abs);
        expect(helper, state.canSurvive(level, abs), what + ": " + state + " cannot stay at " + pos.subtract(CORNER));
        BlockState right = Block.updateFromNeighbourShapes(state, level, abs);
        expect(helper, right == state, what + " at " + pos.subtract(CORNER) + ": it is " + state + ", the game makes it " + right);
    }

    // ------------------------------------------------------------------------------------------------ all of them

    @GameTest(template = EMPTY)
    public static void stagesLookTheWayTheGameBuildsThem(GameTestHelper helper) {
        for (String stage : STAGES) {
            CompoundTag file = build(helper, stage);
            ListTag palette = file.getList("palette", Tag.TAG_COMPOUND);
            ListTag cells = file.getList("blocks", Tag.TAG_COMPOUND);
            expect(helper, cells.size() > 10, stage + " is empty");
            for (int i = 0; i < cells.size(); i++) {
                CompoundTag cell = cells.getCompound(i);
                ListTag place = cell.getList("pos", Tag.TAG_INT);
                BlockPos pos = at(place.getInt(0), place.getInt(1), place.getInt(2));
                BlockState state = helper.getBlockState(pos);
                CompoundTag wanted = palette.getCompound(cell.getInt("state"));
                // A block or a property the game does not know would silently become something else.
                expect(helper, BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(wanted.getString("Name")),
                        stage + ": " + wanted + " became " + state);
                CompoundTag properties = wanted.getCompound("Properties");
                for (String name : properties.getAllKeys()) {
                    Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
                    expect(helper, property != null && value(state, property).equals(properties.getString(name)),
                            stage + ": " + wanted + " became " + state);
                }
                natural(helper, stage, pos);
            }
        }
        helper.succeed();
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    // ------------------------------------------------------------------------------------------------ stoves

    @GameTest(template = EMPTY)
    public static void stagesOfStovesAreStoves(GameTestHelper helper) {
        build(helper, "stove");
        BlockPos firebox = at(2, 2, 2);
        StoveStructure.Assembly stove = stove(helper, firebox);
        expect(helper, stove.ashPit() != null && stove.chamber() == ChamberType.CLOSED && stove.chimney(null) && stove.dressed(), "the stove: " + stove);
        // The scene shows the same stove with every firebox and every chamber, before the chimney comes.
        put(helper, firebox.above(2), Blocks.AIR.defaultBlockState());
        for (Block box : new Block[]{ModBlocks.STEEL_FIREBOX.get(), ModBlocks.CAST_IRON_FIREBOX.get(), ModBlocks.BRICK_FIREBOX.get()}) {
            put(helper, firebox, box.defaultBlockState());
            StoveLook look = StoveStructure.look(box.defaultBlockState());
            put(helper, firebox.below(), helper.getBlockState(firebox.below()).setValue(StovePartBlock.LOOK, look));
            for (Block part : new Block[]{ModBlocks.CLOSED_HEATER.get(), ModBlocks.OPEN_HEATER.get(), ModBlocks.BOILER.get()}) {
                put(helper, firebox.above(), part.defaultBlockState().setValue(StovePartBlock.LOOK, look));
                expect(helper, stove(helper, firebox).dressed(), part + " on " + box + " looks wrong");
                natural(helper, "stove", firebox.above());
            }
        }
        // "Up to 8 blocks count."
        for (Direction side : Direction.Plane.HORIZONTAL) {
            put(helper, firebox.relative(side), ModBlocks.STOVE_CLADDING.get().defaultBlockState());
            put(helper, firebox.above().relative(side), ModBlocks.STOVE_CLADDING.get().defaultBlockState());
        }
        expect(helper, stove(helper, firebox).cladding() == 8, "cladding all around: " + stove(helper, firebox).cladding());

        build(helper, "stove_parts");
        stove = stove(helper, firebox);
        expect(helper, stove.ashPit() != null && stove.chamber() == ChamberType.CLOSED && stove.chimney(null) && stove.dressed(), "the full stove: " + stove);
        expect(helper, stove.cladding() == 6 && stove.tunnel() != null, "its cladding and its tunnel: " + stove);
        expect(helper, stove.flue().damper() != null && stove.flue().damperOpen() && stove.flue().tanks().size() == 1, "its damper and its tank");

        build(helper, "electric");
        stove = stove(helper, at(2, 1, 2));
        expect(helper, stove.firebox() == FireboxType.ELECTRIC && stove.chamber() == ChamberType.OPEN && stove.dressed(), "the electric stove: " + stove);

        for (String stage : new String[]{"steam", "smoke", "room", "board"}) {
            build(helper, stage);
            stove = stove(helper, stage.equals("steam") ? at(1, 2, 3) : at(4, 2, 4));
            expect(helper, stove.ashPit() != null && stove.chamber() == ChamberType.CLOSED && stove.chimney(null) && stove.dressed(), stage + ": " + stove);
        }
        for (String stage : new String[]{"gray", "black"}) {
            build(helper, stage);
            stove = stove(helper, at(4, 2, 4));
            expect(helper, stove.ashPit() != null && stove.chamber() == ChamberType.CLOSED && !stove.chimney(null) && stove.dressed(), stage + " has no flue of its own: " + stove);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void stagesOfFluesDraw(GameTestHelper helper) {
        build(helper, "flue");
        BlockPos firebox = at(3, 2, 2);
        Flue.Opening exit = stove(helper, firebox).flue().exit(null);
        expect(helper, exit != null && exit.run() == 2 && exit.rise() >= 2 && exit.pull() == 1.0, "two sideways, and high enough: " + exit);
        // "For every block sideways the flue has to rise by one, or the stove draws poorly."
        put(helper, at(1, 6, 2), Blocks.AIR.defaultBlockState());
        put(helper, at(1, 5, 2), Blocks.AIR.defaultBlockState());
        exit = stove(helper, firebox).flue().exit(null);
        expect(helper, exit != null && exit.rise() < exit.run() && exit.pull() < 1.0, "the same without the rise: " + exit);

        // The forms the flue has while it grows.
        ChimneyBlock chimney = ModBlocks.CHIMNEY.get();
        BlockPos bend = at(3, 4, 2);
        BlockPos middle = at(2, 4, 2);
        put(helper, at(1, 4, 2), Blocks.AIR.defaultBlockState());
        put(helper, middle, Blocks.AIR.defaultBlockState());
        put(helper, bend, flue(chimney, false, true));
        natural(helper, "the first block", bend);
        put(helper, bend, flue(chimney, false, true, Direction.WEST));
        put(helper, middle, flue(chimney, false, false, Direction.EAST));
        natural(helper, "the bend", bend);
        natural(helper, "the end of the run", middle);

        // A pipe that leaves the firebox at its side.
        ChimneyBlock pipe = ModBlocks.STOVE_PIPE.get();
        put(helper, bend, Blocks.AIR.defaultBlockState());
        put(helper, at(2, 2, 2), flue(pipe, true, false, Direction.EAST));
        for (int y = 3; y <= 6; y++) {
            put(helper, at(2, y, 2), flue(pipe, y < 6, true));
        }
        for (int y = 2; y <= 6; y++) {
            natural(helper, "the pipe at the side", at(2, y, 2));
        }
        StoveStructure.Assembly stove = stove(helper, firebox);
        expect(helper, stove.chimney(null) && !stove.apart() && stove.chamber() == ChamberType.CLOSED, "the pipe at the side: " + stove);

        build(helper, "outer_heater");
        stove = stove(helper, at(5, 2, 3));
        expect(helper, stove.apart() && stove.pipe() == 3 && stove.chamber() == ChamberType.OPEN && stove.chimney(null) && stove.dressed(),
                "the heater behind the wall: " + stove);
        expect(helper, helper.absolutePos(at(1, 2, 3)).equals(stove.chamberPos()), "it stands at " + stove.chamberPos());
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ rooms

    private static BathGaugeBlockEntity gauge(GameTestHelper helper, BlockPos pos) {
        BathGaugeBlockEntity gauge = helper.getBlockEntity(pos);
        gauge.rescan();
        return gauge;
    }

    @GameTest(template = EMPTY)
    public static void stagesOfRoomsAreBaths(GameTestHelper helper) {
        build(helper, "room");
        StovePartBlockEntity heater = helper.getBlockEntity(at(4, 3, 4));
        heater.addStones(new ItemStack(Items.SMOOTH_BASALT, 12), 12);
        BathGaugeBlockEntity gauge = gauge(helper, at(2, 2, 4));
        BathAssessment bath = assess(gauge, 71, 55, 0);
        expect(helper, bath.type() == BathType.STEAM && bath.variant() == SmokeVariant.WHITE, "the steam room: " + describe(bath));
        expect(helper, gauge.scan().fraction(WallMaterial.WOOD) >= 0.8, "it is of wood: " + gauge.scan().fraction(WallMaterial.WOOD));
        // "The bath itself gives up to 3 points": this one gives them all.
        List<BathQuality.Criterion> criteria = gauge.bathCriteria(BathType.STEAM);
        expect(helper, criteria.size() == 3 && criteria.stream().allMatch(BathQuality.Criterion::met), "a model bath: " + criteria);
        // "30 seconds in a hot bath that is not right."
        expect(helper, assess(gauge, 74, 18, 0).type() == null, "too dry a bath is not right");

        build(helper, "mist");
        gauge = gauge(helper, at(3, 2, 4));
        bath = assess(gauge, 44, 96, 0);
        expect(helper, bath.type() == BathType.MIST, "the mist hall: " + describe(bath));
        expect(helper, gauge.sources().stream().filter(info -> info.kind() == SourceInfo.Kind.STEAM_GENERATOR || info.chamber() == ChamberType.BOILER).count() == 2,
                "two sources of steam: " + gauge.sources());
        expect(helper, gauge.scan().marbleFraction() >= 0.3 && gauge.scan().fraction(WallMaterial.STONE) >= 0.8, "it is of stone and marble");
        helper.succeed();
    }

    /** What the scene shows in one and the same room is what the game makes of it. */
    @GameTest(template = EMPTY)
    public static void stageOfTwoBathsIsTwoBaths(GameTestHelper helper) {
        build(helper, "two_baths");
        // "Here one fire heats an inner and an outer heater."
        StoveStructure.Assembly stove = stove(helper, at(4, 2, 4));
        expect(helper, stove.ashPit() != null && stove.chamber() == ChamberType.CLOSED && helper.absolutePos(at(4, 4, 4)).equals(stove.second())
                && stove.chimney(null) && stove.dressed(), "the stove: " + stove);
        for (int y = 3; y <= 4; y++) {
            helper.<StovePartBlockEntity>getBlockEntity(at(4, y, 4)).addStones(new ItemStack(Items.SMOOTH_BASALT, 16), 16);
        }
        BathGaugeBlockEntity gauge = gauge(helper, at(2, 2, 4));
        expect(helper, gauge.scan().sources().size() == 1 && gauge.scan().closedVents().size() == 1, "a stove and a window: " + gauge.scan().sources());
        // The gauge of the scene goes this way, and its lamp is lit in both of the baths.
        for (int[] climate : new int[][]{{95, 3, 0}, {95, 6, 'E'}, {79, 8, 0}, {71, 9, 0}, {70, 33, 0}, {70, 41, 'S'}}) {
            BathType type = assess(gauge, climate[0], climate[1], 0).type();
            expect(helper, type == (climate[2] == 'E' ? BathType.EMBER : climate[2] == 'S' ? BathType.STEAM : null), climate[0] + " C, " + climate[1] + " %: " + type);
        }
        // "In this room a ladle adds 24% at 45 degrees, 8% at 70 and only 3% at 97."
        int volume = gauge.scan().volume();
        for (int[] says : new int[][]{{45, 24}, {70, 8}, {97, 3}}) {
            double adds = Climate.humidityFrom(WaterPortions.LADLE_PORTION, volume, says[0]);
            expect(helper, Math.round(adds) == says[1], "a ladle in " + volume + " blocks at " + says[0] + " C: " + adds);
        }
        // "72 degrees with an inner heater, 97 with an outer one."
        expect(helper, ChamberType.CLOSED.holds() == 72 && ChamberType.OPEN.holds() == 97 && ChamberType.BOILER.holds() == 45, "what the stoves keep up");
        expect(helper, HeatMark.valid(95) == 95 && HeatMark.valid(70) == 70, "there are marks at 95 and at 70");
        helper.succeed();
    }

    /** The same stove makes the house hotter and hotter, just as the gauge of the scene shows it. */
    @GameTest(template = EMPTY)
    public static void stageOfInsulationGetsHotter(GameTestHelper helper) {
        build(helper, "insulation");
        StoveStructure.Assembly stove = stove(helper, at(9, 2, 9));
        expect(helper, stove.ashPit() != null && stove.chamber() == ChamberType.OPEN && stove.chimney(null) && stove.dressed(), "the stove: " + stove);
        BathGaugeBlockEntity gauge = gauge(helper, at(6, 2, 9));
        expect(helper, gauge.scan().volume() == 7 * 7 * 3 - 3, "a room of 7 by 7 blocks: " + gauge.scan().volume());
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState wool = Blocks.WHITE_WOOL.defaultBlockState();
        BlockPos[] west = {at(1, 1, 2), at(1, 4, 10)};
        BlockPos[] north = {at(2, 1, 1), at(10, 4, 1)};
        BlockPos[] east = {at(11, 1, 2), at(11, 4, 10)};
        BlockPos[] south = {at(2, 1, 11), at(10, 4, 11)};
        BlockPos[] roof = {at(2, 5, 2), at(10, 5, 10)};
        double insulated = settles(gauge);
        List<Double> steps = new ArrayList<>();
        for (BlockPos[] layer : List.of(west, north, east, south, roof)) {
            layer(helper, layer, air);
        }
        steps.add(settles(gauge));
        layer(helper, west, wool);
        steps.add(settles(gauge));
        for (BlockPos[] layer : List.of(north, east, south)) {
            layer(helper, layer, wool);
        }
        for (int y = 1; y <= 2; y++) {
            put(helper, at(4, y, 1), air); // in front of the door
        }
        steps.add(settles(gauge));
        layer(helper, roof, wool);
        steps.add(settles(gauge));
        // The gauge of the scene: "At 72 degrees the walls let out all the heat it gives", and so on up to "97 degrees".
        List<Long> shown = steps.stream().map(Math::round).toList();
        expect(helper, shown.equals(List.of(72L, 77L, 95L, 97L)) && Math.abs(insulated - steps.getLast()) < 0.2, "from step to step: " + steps + ", in the stage " + insulated);
        for (int[] climate : new int[][]{{72, 9, 0}, {77, 8, 0}, {95, 6, 1}, {97, 6, 1}}) {
            expect(helper, (assess(gauge, climate[0], climate[1], 0).type() == BathType.EMBER) == (climate[2] == 1), climate[0] + " C, " + climate[1] + " %");
        }

        // "A wooden wall with wool lets out only a third of the heat. Hay, moss, dried kelp and sawdust halve the loss", and what else is said.
        double bare = 0.003;
        BlockPos inner = helper.absolutePos(at(2, 2, 6));
        for (Object[] row : new Object[][]{{Blocks.WHITE_WOOL, bare / 3}, {Blocks.HAY_BLOCK, bare / 2}, {Blocks.MOSS_BLOCK, bare / 2}, {Blocks.DRIED_KELP_BLOCK, bare / 2},
                {ModBlocks.SAWDUST.get(), bare / 2}, {Blocks.SPRUCE_LEAVES, bare * 2 / 3}, {Blocks.SNOW_BLOCK, bare * 2 / 3}, {Blocks.PACKED_MUD, bare * 2 / 3}}) {
            layer(helper, west, ((Block) row[0]).defaultBlockState());
            double loss = WallCut.through(helper.getLevel(), inner, Direction.WEST).conductance();
            expect(helper, Math.abs(loss - (double) row[1]) < 1e-9, row[0] + " lets out " + loss);
        }
        BlockPos[] second = {at(0, 1, 2), at(0, 4, 10)};
        layer(helper, west, ModBlocks.SAWDUST.get().defaultBlockState());
        layer(helper, second, Blocks.SPRUCE_PLANKS.defaultBlockState());
        expect(helper, Math.abs(WallCut.through(helper.getLevel(), inner, Direction.WEST).conductance() - bare / 2) < 1e-9, "a double wall filled with sawdust");
        layer(helper, second, wool);
        expect(helper, WallCut.through(helper.getLevel(), inner, Direction.WEST).conductance() < bare / 3, "layers add up");
        layer(helper, west, air);
        expect(helper, WallCut.through(helper.getLevel(), inner, Direction.WEST).conductance() == bare, "behind a gap wool is of no use");
        helper.succeed();
    }

    private static double settles(BathGaugeBlockEntity gauge) {
        gauge.rescan();
        return gauge.settles();
    }

    /** Fills a layer with something, but for the flue. */
    private static void layer(GameTestHelper helper, BlockPos[] corners, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(corners[0], corners[1])) {
            if (!helper.getBlockState(pos).is(ModBlocks.CHIMNEY.get())) {
                put(helper, pos, state);
            }
        }
    }

    @GameTest(template = EMPTY)
    public static void stageOfSmokeIsWhiteGrayAndBlack(GameTestHelper helper) {
        build(helper, "smoke");
        BathGaugeBlockEntity gauge = gauge(helper, at(2, 2, 4));
        BathAssessment bath = assess(gauge, 71, 50, 0);
        expect(helper, bath.type() == BathType.STEAM && bath.variant() == SmokeVariant.WHITE, "with its flue: " + describe(bath));

        ChimneyBlock chimney = ModBlocks.CHIMNEY.get();
        put(helper, at(4, 4, 4), Blocks.AIR.defaultBlockState());
        put(helper, at(4, 5, 4), flue(chimney, true, false).setValue(ChimneyBlock.BUILT_IN, true));
        natural(helper, "the flue in the ceiling", at(4, 5, 4));
        gauge.rescan();
        bath = assess(gauge, 71, 50, 0);
        expect(helper, bath.type() == BathType.STEAM && bath.variant() == SmokeVariant.GRAY, "with half a flue: " + describe(bath));

        put(helper, at(4, 6, 4), Blocks.AIR.defaultBlockState());
        put(helper, at(4, 5, 4), Blocks.SPRUCE_PLANKS.defaultBlockState());
        gauge.rescan();
        bath = assess(gauge, 72, 50, 85);
        expect(helper, bath.type() == null && bath.variant() == SmokeVariant.BLACK, "without a flue, full of smoke: " + describe(bath));
        // "Up to 20% heated white, 35% gray and 10% black."
        expect(helper, SmokeVariant.WHITE.maxSmoke() == 20 && SmokeVariant.GRAY.maxSmoke() == 35 && SmokeVariant.BLACK.maxSmoke() == 10, "how much smoke is little");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void stageOfGrayIsGray(GameTestHelper helper) {
        build(helper, "gray");
        BathGaugeBlockEntity gauge = gauge(helper, at(2, 2, 4));
        BathAssessment bath = assess(gauge, 71, 50, 26);
        expect(helper, bath.type() == BathType.STEAM && bath.variant() == SmokeVariant.GRAY, "smoke of 26% does it no harm: " + describe(bath));
        expect(helper, assess(gauge, 71, 50, 36).type() == null, "more than 35% does: " + describe(bath));

        // "A chimney that stands on the stove makes it a bath heated white."
        ChimneyBlock chimney = ModBlocks.CHIMNEY.get();
        put(helper, at(4, 4, 4), flue(chimney, true, true));
        put(helper, at(4, 5, 4), flue(chimney, true, true).setValue(ChimneyBlock.BUILT_IN, true));
        natural(helper, "the chimney in the gap", at(4, 4, 4));
        natural(helper, "the chimney above it", at(4, 5, 4));
        gauge.rescan();
        bath = assess(gauge, 71, 50, 0);
        expect(helper, bath.variant() == SmokeVariant.WHITE, "without the gap: " + describe(bath));

        build(helper, "gray");
        gauge = gauge(helper, at(2, 2, 4));
        BlockPos vent = at(2, 4, 5);
        put(helper, vent, helper.getBlockState(vent).setValue(SmokeVentBlock.OPEN, true));
        gauge.rescan();
        expect(helper, gauge.scan().openVents().size() == 1 && !gauge.leaky(), "the smoke window belongs to the room");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void stageOfBlackIsBlack(GameTestHelper helper) {
        build(helper, "black");
        BathGaugeBlockEntity gauge = gauge(helper, at(2, 2, 4));
        BathAssessment bath = assess(gauge, 72, 40, 14);
        expect(helper, bath.type() == null && bath.variant() == SmokeVariant.BLACK, "14% of smoke is too much: " + describe(bath));
        bath = assess(gauge, 71, 55, 3);
        expect(helper, bath.type() == BathType.STEAM && bath.variant() == SmokeVariant.BLACK, "aired: " + describe(bath));

        BlockPos vent = at(2, 4, 5);
        put(helper, vent, helper.getBlockState(vent).setValue(SmokeVentBlock.OPEN, true));
        natural(helper, "the open window", vent);
        gauge.rescan();
        expect(helper, gauge.scan().openVents().size() == 1 && !gauge.leaky(), "the smoke window belongs to the room");
        BlockPos sill = at(5, 1, 2);
        for (BlockPos half : new BlockPos[]{sill, sill.above()}) {
            put(helper, half, helper.getBlockState(half).setValue(DoorBlock.OPEN, true));
        }
        natural(helper, "the open door", sill);
        gauge.rescan();
        expect(helper, gauge.leaky(), "the door leads outside");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void stageOfTheBoardHasABoard(GameTestHelper helper) {
        build(helper, "board");
        helper.runAfterDelay(2, () -> {
            BathGaugeBlockEntity gauge = gauge(helper, at(4, 2, 2));
            BathAssessment bath = assess(gauge, 71, 34, 0);
            expect(helper, bath.type() == null && bath.closest() == BathType.STEAM && bath.variant() == SmokeVariant.WHITE, "a lodge that is too dry: " + describe(bath));
            BathBoardBlockEntity board = helper.getBlockEntity(at(3, 2, 4));
            expect(helper, board.gauge() == gauge, "it finds the gauge");
            board.write();
            List<BoardPage> samples = BoardPage.samples();
            expect(helper, samples.size() == 4 && samples.getFirst().title().equals(board.page().title()), "the scene shows what the game would write: " + board.page());
            for (int i = 0; i < samples.size(); i++) {
                expect(helper, samples.get(i).number() == i && samples.get(i).count() == samples.size() && !samples.get(i).lines().isEmpty(), "sample " + i + ": " + samples.get(i));
            }
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------------ plunges

    private static PlungeControllerBlockEntity plunge(GameTestHelper helper) {
        PlungeControllerBlockEntity plunge = helper.getBlockEntity(at(1, 3, 2));
        plunge.rescan();
        return plunge;
    }

    private static void fill(GameTestHelper helper, int blocks, BlockState state) {
        for (int i = 0; i < 8; i++) {
            put(helper, at(2 + (i & 1), 2 + (i >> 2), 2 + (i >> 1 & 1)), i < blocks ? state : Blocks.AIR.defaultBlockState());
        }
    }

    @GameTest(template = EMPTY)
    public static void stagesOfPlungesArePlunges(GameTestHelper helper) {
        build(helper, "plunge_cold");
        PlungeControllerBlockEntity plunge = plunge(helper);
        expect(helper, plunge.kind() == PlungeKind.COLD && plunge.scan().volume() == 8 && plunge.scan().chillers().size() == 1,
                "the cold plunge: " + plunge.kind() + " " + plunge.problem());
        // "Fill at least half of it with water."
        fill(helper, 4, Blocks.WATER.defaultBlockState());
        expect(helper, plunge(helper).kind() == PlungeKind.COLD, "half full: " + plunge.problem());
        fill(helper, 3, Blocks.WATER.defaultBlockState());
        expect(helper, plunge(helper).kind() == null, "less than half full is not enough");

        build(helper, "plunge_hot");
        plunge = plunge(helper);
        expect(helper, plunge.kind() == PlungeKind.HOT && plunge.scan().benches() == 2 && plunge.scan().stoves().size() == 1,
                "the hot plunge: " + plunge.kind() + " " + plunge.problem());
        fill(helper, 8, Blocks.WATER.defaultBlockState());
        expect(helper, plunge(helper).kind() == null, "hot water needs a bench");
        // "One layer is enough, and it needs no bench."
        fill(helper, 4, ModBlocks.SAWDUST.get().defaultBlockState());
        expect(helper, plunge(helper).kind() == PlungeKind.SAWDUST, "one layer of sawdust: " + plunge.problem());
        natural(helper, "sawdust", at(2, 2, 2));
        helper.succeed();
    }
}
