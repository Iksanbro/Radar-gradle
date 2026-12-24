package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.FIREBOX;
import static com.radar.bathhouse.gametest.TestWorld.GAUGE;
import static com.radar.bathhouse.gametest.TestWorld.basin;
import static com.radar.bathhouse.gametest.TestWorld.chamber;
import static com.radar.bathhouse.gametest.TestWorld.expect;
import static com.radar.bathhouse.gametest.TestWorld.fill;
import static com.radar.bathhouse.gametest.TestWorld.gauge;
import static com.radar.bathhouse.gametest.TestWorld.shell;
import static com.radar.bathhouse.gametest.TestWorld.stove;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.block.SmokeVentBlock;
import com.radar.bathhouse.clue.BathClues;
import com.radar.bathhouse.clue.Clue;
import com.radar.bathhouse.clue.Clue.Tone;
import com.radar.bathhouse.clue.PlungeClues;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlock;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/** What a tap on the gauge shows in the room: the right remark at the right block. */
@GameTestHolder(Bathhouse.MOD_ID)
@PrefixGameTestTemplate(false)
public class ClueTests {
    private static String key(Clue clue) {
        return clue.text().getContents() instanceof TranslatableContents contents ? contents.getKey().replace("bathhouse.clue.", "") : "";
    }

    @Nullable
    private static Clue find(List<Clue> clues, String key) {
        return clues.stream().filter(clue -> key(clue).equals(key)).findFirst().orElse(null);
    }

    private static String list(List<Clue> clues) {
        return clues.stream().map(clue -> clue.tone() + " " + key(clue) + " " + clue.text().getString()).toList().toString();
    }

    /** This remark is there, in this tone, and marks exactly these blocks (any if none are given). */
    private static void expectClue(GameTestHelper helper, List<Clue> clues, Tone tone, String key, BlockPos... blocks) {
        Clue clue = find(clues, key);
        expect(helper, clue != null && clue.tone() == tone, key + " should be there as " + tone + ": " + list(clues));
        Set<BlockPos> wanted = new HashSet<>(Arrays.stream(blocks).map(helper::absolutePos).toList());
        expect(helper, blocks.length == 0 || wanted.equals(new HashSet<>(clue.blocks())), key + " marks " + clue.blocks() + " instead of " + wanted);
    }

    private static void expectNo(GameTestHelper helper, List<Clue> clues, String key) {
        expect(helper, find(clues, key) == null, key + " should not be there: " + list(clues));
    }

    private static List<Clue> clues(BathGaugeBlockEntity gauge, double t, double rh, double smoke) {
        gauge.setClimate(t, rh, smoke);
        return gauge.clues(null);
    }

    /** A steam lodge that lacks nothing: ash pit, brick firebox, closed heater, good stones, a flue, all of wood. */
    private static BathGaugeBlockEntity lodge(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.SMOOTH_BASALT, 12), 12);
        stove.setFuel(24000);
        stove.setCoreTemperature(500.0);
        return gauge(helper);
    }

    // ------------------------------------------------------------------------------------------------ the room

    @GameTest(template = EMPTY)
    public static void leaksAreShown(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = lodge(helper);
        BlockPos sill = new BlockPos(1, 2, 3);
        helper.setBlock(sill, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST));
        helper.setBlock(sill.above(), Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        List<Clue> clues = clues(gauge, 70, 55, 0);
        expectNo(helper, clues, "door");
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);

        helper.setBlock(sill, helper.getBlockState(sill).setValue(DoorBlock.OPEN, true));
        helper.setBlock(sill.above(), helper.getBlockState(sill.above()).setValue(DoorBlock.OPEN, true));
        expectClue(helper, clues(gauge, 70, 55, 0), Tone.BAD, "door", sill, sill.above());

        // with a hole there is nothing to close: that is where a block belongs
        helper.setBlock(sill.above(), Blocks.AIR);
        helper.setBlock(sill, Blocks.AIR);
        expectClue(helper, clues(gauge, 70, 55, 0), Tone.BAD, "opening", sill, sill.above());
        helper.setBlock(sill, Blocks.SPRUCE_PLANKS);
        helper.setBlock(sill.above(), Blocks.SPRUCE_PLANKS);
        BlockPos hole = new BlockPos(3, 3, 5);
        helper.setBlock(hole, Blocks.AIR);
        clues = clues(gauge, 70, 55, 0);
        expectClue(helper, clues, Tone.BAD, "opening", hole);
        expect(helper, clues.getFirst().tone() == Tone.BAD, "the bath as a whole is not ready: " + list(clues));

        // no ceiling at all
        helper.setBlock(hole, Blocks.SPRUCE_PLANKS);
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                if (x != 3 || z != 3) { // there is the flue
                    helper.setBlock(new BlockPos(x, 5, z), Blocks.AIR);
                }
            }
        }
        Clue open = find(clues(gauge, 70, 55, 0), "opening");
        expect(helper, open != null && open.blocks().size() == 8 && open.blocks().stream().allMatch(pos -> pos.getY() == helper.absolutePos(hole).getY() + 2),
                "all of the missing ceiling is marked: " + open);
        helper.succeed();
    }

    /** A gauge in the open has no room; one in a hall that is too large says how large it is. */
    @GameTest(template = EMPTY)
    public static void roomsThatAreNone(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 3, 1), Blocks.STONE);
        BathGaugeBlockEntity gauge = gauge(helper);
        List<Clue> clues = gauge.clues(null);
        expectClue(helper, clues, Tone.BAD, "no_room", GAUGE);
        expectClue(helper, clues, Tone.BAD, "no_walls", GAUGE);

        for (int x = 0; x <= 10; x++) {
            for (int y = 1; y <= 7; y++) {
                for (int z = 1; z <= 11; z++) {
                    boolean inside = x > 0 && x < 10 && y > 1 && y < 7 && z > 1 && z < 11;
                    if (!inside) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.OAK_PLANKS);
                    }
                }
            }
        }
        clues = gauge.clues(null);
        expectClue(helper, clues, Tone.BAD, "too_large", GAUGE);
        expect(helper, find(clues, "too_large").text().getString().contains("405 blocks"), "9x5x9: " + list(clues));
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void wallsAreShown(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = lodge(helper);
        for (int x = 1; x <= 5; x++) {
            for (int y = 1; y <= 5; y++) {
                for (int z = 1; z <= 5; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (x > 2 && helper.getBlockState(pos).is(Blocks.SPRUCE_PLANKS)) {
                        helper.setBlock(pos, Blocks.STONE_BRICKS);
                    }
                }
            }
        }
        gauge.rescan();
        double wood = gauge.scan().fraction(com.radar.bathhouse.climate.WallMaterial.WOOD);
        expect(helper, wood < 0.5, "less than half of it is wood: " + wood);
        List<Clue> clues = clues(gauge, 70, 55, 0);
        Clue walls = find(clues, "walls.wood");
        expect(helper, walls != null && walls.tone() == Tone.BAD && walls.blocks().stream().allMatch(pos -> helper.getLevel().getBlockState(pos).is(Blocks.STONE_BRICKS)),
                "the wrong blocks are marked: " + walls);
        // Whoever replaces just these blocks has done enough.
        walls.blocks().forEach(pos -> helper.getLevel().setBlockAndUpdate(pos, Blocks.SPRUCE_PLANKS.defaultBlockState()));
        clues = clues(gauge, 70, 55, 0);
        expectNo(helper, clues, "walls.wood");
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);
        expectClue(helper, clues, Tone.TIP, "finish.wood");
        for (int i = 0; i < 4 && find(clues, "finish.wood") != null; i++) { // some more, for the level
            find(clues, "finish.wood").blocks().forEach(pos -> helper.getLevel().setBlockAndUpdate(pos, Blocks.SPRUCE_PLANKS.defaultBlockState()));
            clues = clues(gauge, 70, 55, 0);
        }
        expectNo(helper, clues, "finish.wood");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ the stove

    @GameTest(template = EMPTY)
    public static void missingPartsAreShown(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        List<Clue> clues = clues(gauge, 20, 50, 0);
        expectClue(helper, clues, Tone.BAD, "no_stove", GAUGE);

        // Any stove makes heat; without stones or water there is no steam.
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), false, null, false);
        clues = clues(gauge, 20, 50, 0);
        expectNo(helper, clues, "no_stove");
        expectClue(helper, clues, Tone.BAD, "unlit", FIREBOX);
        expectClue(helper, clues, Tone.BAD, "no_steam", FIREBOX.above());
        for (Block heater : new Block[]{ModBlocks.OPEN_HEATER.get(), ModBlocks.CLOSED_HEATER.get()}) {
            helper.setBlock(FIREBOX.above(), heater);
            clues = clues(gauge, 20, 50, 0);
            expectClue(helper, clues, Tone.BAD, "unlit", FIREBOX);
            expect(helper, find(clues, "unlit").text().getString().contains(heater == ModBlocks.OPEN_HEATER.get() ? "97°: Ember Room" : "72°: Steam Lodge"),
                    "which bath it would make: " + list(clues));
            expectClue(helper, clues, Tone.BAD, "no_stones", FIREBOX.above());
            expectNo(helper, clues, "no_steam");
        }

        chamber(helper).addStones(new ItemStack(Items.BASALT, 12), 12);
        stove.setFuel(24000);
        stove.setCoreTemperature(60.0);
        gauge.simulate(1.0);
        clues = clues(gauge, 65, 20, 0);
        expectNo(helper, clues, "unlit");
        expectNo(helper, clues, "no_stones");
        expectClue(helper, clues, Tone.SOON, "stones_cold", FIREBOX.above());
        stove.setCoreTemperature(500.0);
        clues = clues(gauge, 65, 20, 0);
        expectClue(helper, clues, Tone.BAD, "too_dry", FIREBOX.above());
        // 500 g in 25 blocks at 65 degrees are 12.4%, two of them are enough
        expect(helper, find(clues, "too_dry").text().getString().endsWith("ladles: 2"), "how many ladles: " + list(clues));
        helper.succeed();
    }

    /** One room, two stoves: each says which bath it would make, and what is wrong is told of the bath that is being heated for. */
    @GameTest(template = EMPTY)
    public static void roomsWithTwoStovesAreShown(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = lodge(helper);
        StoveBlockEntity inner = helper.getBlockEntity(FIREBOX);
        inner.setFuel(0);
        inner.setCoreTemperature(20.0);
        BlockPos second = new BlockPos(2, 2, 2);
        helper.setBlock(second, ModBlocks.STEEL_FIREBOX.get());
        helper.setBlock(second.above(), ModBlocks.OPEN_HEATER.get());
        for (int y = 4; y <= 6; y++) {
            helper.setBlock(new BlockPos(2, y, 2), ModBlocks.CHIMNEY.get());
        }
        StoveBlockEntity outer = helper.getBlockEntity(second);
        helper.<StovePartBlockEntity>getBlockEntity(second.above()).addStones(new ItemStack(Items.BASALT, 16), 16);
        gauge.rescan();
        gauge.simulate(1.0);
        List<String> unlit = clues(gauge, 20, 50, 0).stream().filter(clue -> key(clue).equals("unlit")).map(clue -> clue.text().getString()).sorted().toList();
        expect(helper, unlit.size() == 2 && unlit.get(0).contains("72°: Steam Lodge") && unlit.get(1).contains("97°: Ember Room"), "both of them: " + unlit);

        inner.setFuel(24000);
        List<Clue> clues = clues(gauge, 40, 30, 0);
        expect(helper, clues.getFirst().text().getString().contains("Steam Lodge"), "the inner heater leads to a lodge: " + list(clues));
        expectClue(helper, clues, Tone.SOON, "warming", FIREBOX);
        expectNo(helper, clues, "unlit");
        inner.setCoreTemperature(450.0);
        clues = clues(gauge, 70, 55, 0);
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);
        expectNo(helper, clues, "changing");

        outer.setFuel(24000);
        clues = clues(gauge, 70, 55, 0);
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);
        expectClue(helper, clues, Tone.SOON, "changing", GAUGE);
        expect(helper, find(clues, "changing").text().getString().contains("97°") && find(clues, "changing").text().getString().contains("Ember Room"), "what comes next: " + list(clues));
        // on the way there it is no lodge any more, and not yet an ember room: it takes time, and that is all
        clues = clues(gauge, 82, 30, 0);
        expect(helper, clues.getFirst().text().getString().contains("Ember Room"), "it goes on: " + list(clues));
        expectClue(helper, clues, Tone.SOON, "too_humid");
        outer.setCoreTemperature(400.0);
        clues = clues(gauge, 97, 3, 0);
        expectClue(helper, clues, Tone.BAD, "too_dry", FIREBOX.above());
        expect(helper, find(clues, "too_dry").text().getString().endsWith("ladles: 1"), "one ladle is enough for this one: " + list(clues));

        // and back: as it cools down, nobody has to throw water yet
        outer.setFuel(0);
        outer.setCoreTemperature(60.0);
        clues = clues(gauge, 95, 10, 0);
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);
        expectClue(helper, clues, Tone.SOON, "changing", GAUGE);
        clues = clues(gauge, 90, 3, 0);
        expect(helper, clues.getFirst().text().getString().contains("Steam Lodge"), "back to the lodge: " + list(clues));
        expectClue(helper, clues, Tone.SOON, "too_hot");
        expectNo(helper, clues, "too_dry");
        helper.succeed();
    }

    /** Walls of the wrong kind may be just right for another bath: it only takes the heat mark. */
    @GameTest(template = EMPTY)
    public static void wallsThatSuitAnotherBath(GameTestHelper helper) {
        shell(helper, Blocks.STONE_BRICKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.SMOOTH_BASALT, 12), 12);
        stove.setFuel(24000);
        stove.setCoreTemperature(450.0);
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.simulate(1.0);
        List<Clue> clues = clues(gauge, 72, 55, 0);
        expectClue(helper, clues, Tone.BAD, "walls.wood");
        expectClue(helper, clues, Tone.TIP, "walls_suit", GAUGE);
        String text = find(clues, "walls_suit").text().getString();
        expect(helper, text.contains("Mist Hall") && text.contains("45°"), "what to do: " + text);
        // Whoever does it has a mist hall, although it is the stove of a steam lodge.
        gauge.setHeatMark(45);
        clues = clues(gauge, 45, 96, 0);
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);
        expect(helper, clues.getFirst().text().getString().contains("Mist Hall"), "a mist hall: " + list(clues));
        expectNo(helper, clues, "changing");
        helper.succeed();
    }

    /** The stove that tradition wants is no condition any more, but still worth a point. */
    @GameTest(template = EMPTY)
    public static void traditionalStovesAreTips(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.OPEN_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.SMOOTH_BASALT, 16), 16);
        stove.setFuel(24000);
        stove.setCoreTemperature(450.0);
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.setHeatMark(70);
        List<Clue> clues = clues(gauge, 70, 55, 0);
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);
        expectClue(helper, clues, Tone.TIP, "canon.steam", FIREBOX.above());
        gauge.setHeatMark(95);
        clues = clues(gauge, 95, 10, 0);
        expect(helper, clues.size() == 1 && clues.getFirst().text().getString().contains("Ember Room"), "nothing is missing for an ember room: " + list(clues));

        helper.setBlock(FIREBOX.above(), ModBlocks.CLOSED_HEATER.get());
        chamber(helper).addStones(new ItemStack(Items.SMOOTH_BASALT, 12), 12);
        clues = clues(gauge, 95, 10, 0);
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);
        expectClue(helper, clues, Tone.TIP, "canon.ember", FIREBOX.above());
        helper.succeed();
    }

    /** The hotter the air, the more steam it takes: a generator that is enough for a lodge... may be too weak for a large hot one. */
    @GameTest(template = EMPTY)
    public static void steamersAreShown(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        BlockPos generator = new BlockPos(2, 2, 2);
        helper.setBlock(generator, ModBlocks.STEAM_GENERATOR.get());
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.REDSTONE_BLOCK);
        com.radar.bathhouse.block.ApplianceBlockEntity steamer = helper.getBlockEntity(generator);
        steamer.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        gauge.rescan();
        gauge.setHeatMark(70);
        List<Clue> clues = clues(gauge, 70, 20, 0);
        expectClue(helper, clues, Tone.SOON, "steaming_up", generator);
        expect(helper, clues.getFirst().text().getString().contains("Steam Lodge"), "a steam generator can make a lodge: " + list(clues));

        BlockPos vent = new BlockPos(5, 4, 3); // all of the steam goes out of the window
        helper.setBlock(vent, ModBlocks.SMOKE_VENT.get().defaultBlockState().setValue(SmokeVentBlock.FACING, Direction.WEST).setValue(SmokeVentBlock.OPEN, true));
        gauge.rescan();
        gauge.simulate(1.0);
        clues = clues(gauge, 70, 20, 0);
        expectClue(helper, clues, Tone.BAD, "too_little_steam", generator);
        double reaches = gauge.steamsUpTo();
        for (int i = 0; i < 1500; i++) {
            steamer.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            steamer.advanceSecond();
            gauge.simulate(1.0);
            gauge.setClimate(70, gauge.humidity(), 0); // whatever the temperature would do
        }
        expect(helper, Math.abs(gauge.humidity() - reaches) < 2.0 && reaches < 40, "the forecast is right: " + reaches + ", it came to " + gauge.humidity());
        helper.succeed();
    }

    /** Whatever is wrong with a flue is shown at its end, or at the block in its way. */
    @GameTest(template = EMPTY)
    public static void fluesAreShown(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = lodge(helper);
        BlockPos top = new BlockPos(3, 6, 3);
        expectNo(helper, clues(gauge, 70, 55, 0), "flue_blocked");
        helper.setBlock(top.above(), Blocks.STONE);
        expectClue(helper, clues(gauge, 70, 55, 0), Tone.BAD, "flue_blocked", top.above());
        helper.setBlock(top.above(), Blocks.AIR);

        helper.setBlock(new BlockPos(3, 4, 3), ModBlocks.DAMPER.get().defaultBlockState().setValue(StovePartBlock.ACTIVE, false));
        expectClue(helper, clues(gauge, 70, 55, 0), Tone.BAD, "damper", new BlockPos(3, 4, 3));
        helper.setBlock(new BlockPos(3, 4, 3), ModBlocks.DAMPER.get().defaultBlockState().setValue(StovePartBlock.ACTIVE, true));
        expectNo(helper, clues(gauge, 70, 55, 0), "damper");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void heatIsForeseen(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = lodge(helper);
        expectClue(helper, clues(gauge, 30, 30, 0), Tone.SOON, "warming", FIREBOX);
        // hot stones, cold air: its humidity says nothing yet
        expectNo(helper, clues(gauge, 30, 30, 0), "too_dry");
        List<Clue> clues = clues(gauge, 30, 30, 0);
        expect(helper, key(clues.getFirst()).equals("nearly_ready") && clues.getFirst().tone() == Tone.SOON, "all is well, it takes time: " + list(clues));

        BlockPos vent = new BlockPos(5, 4, 3);
        helper.setBlock(vent, ModBlocks.SMOKE_VENT.get().defaultBlockState().setValue(SmokeVentBlock.FACING, Direction.WEST));
        expectClue(helper, clues(gauge, 95, 55, 0), Tone.SOON, "too_hot", vent);
        expectClue(helper, clues(gauge, 65, 90, 0), Tone.SOON, "too_humid", vent);
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ smoke

    @GameTest(template = EMPTY)
    public static void smokeIsShown(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        chamber(helper).addStones(new ItemStack(Items.SMOOTH_BASALT, 12), 12);
        stove.setFuel(24000);
        stove.setCoreTemperature(500.0);
        BlockPos vent = new BlockPos(5, 4, 3);
        helper.setBlock(vent, ModBlocks.SMOKE_VENT.get().defaultBlockState().setValue(SmokeVentBlock.FACING, Direction.WEST));
        BathGaugeBlockEntity gauge = gauge(helper);

        gauge.setMonoxide(70.0);
        List<Clue> clues = clues(gauge, 70, 55, 90);
        expectClue(helper, clues, Tone.SOON, "burns_black", FIREBOX);
        expectClue(helper, clues, Tone.BAD, "let_smoke_out", vent);
        expectClue(helper, clues, Tone.BAD, "fumes");
        expect(helper, key(clues.get(1)).equals("fumes"), "danger comes first: " + list(clues));

        helper.setBlock(vent, helper.getBlockState(vent).setValue(SmokeVentBlock.OPEN, true));
        gauge.setMonoxide(25.0);
        clues = clues(gauge, 70, 55, 40);
        expectClue(helper, clues, Tone.SOON, "smoke_leaves", vent);
        expectClue(helper, clues, Tone.SOON, "some_fumes", GAUGE);
        stove.setFuel(0);
        gauge.setMonoxide(0.0);
        clues = clues(gauge, 70, 55, 5);
        expectNo(helper, clues, "burns_black");
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);

        // gray and without an ash pit
        helper.setBlock(vent, helper.getBlockState(vent).setValue(SmokeVentBlock.OPEN, false));
        helper.setBlock(new BlockPos(2, 5, 4), ModBlocks.CHIMNEY.get());
        helper.setBlock(FIREBOX.below(), Blocks.SPRUCE_PLANKS);
        stove.setFuel(24000);
        clues = clues(gauge, 70, 55, 42);
        expectClue(helper, clues, Tone.BAD, "smokes_without_ash_pit", FIREBOX.below());
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ a better bath

    @GameTest(template = EMPTY)
    public static void betterBathsAreTold(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), false, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.SMOOTH_BASALT, 3), 3);
        stove.setFuel(24000);
        stove.setCoreTemperature(500.0);
        BathGaugeBlockEntity gauge = gauge(helper);
        List<Clue> clues = clues(gauge, 70, 55, 0);
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);
        expectClue(helper, clues, Tone.TIP, "ash_pit", FIREBOX.below());
        expectClue(helper, clues, Tone.TIP, "cladding");
        expectClue(helper, clues, Tone.TIP, "more_stones", FIREBOX.above());

        // What the gauge asks for makes the bath a perfect one.
        helper.setBlock(FIREBOX.below(), ModBlocks.ASH_PIT.get());
        find(clues, "cladding").blocks().forEach(pos -> helper.getLevel().setBlockAndUpdate(pos, ModBlocks.STOVE_CLADDING.get().defaultBlockState()));
        chamber(helper).addStones(new ItemStack(Items.SMOOTH_BASALT, 9), 9);
        clues = clues(gauge, 70, 55, 0);
        expect(helper, clues.size() == 1 && clues.getFirst().tone() == Tone.GOOD && clues.getFirst().text().getString().contains("level 3"),
                "nothing is left to say: " + list(clues));

        // poor stones
        StovePartBlockEntity heater = chamber(helper);
        for (int i = 0; i < 12; i++) {
            heater.removeStone();
        }
        heater.addStones(new ItemStack(Items.COBBLESTONE, 12), 12);
        expectClue(helper, clues(gauge, 70, 55, 0), Tone.TIP, "better_stones", FIREBOX.above());
        helper.succeed();
    }

    /** A mist hall: water, a signal, marble, a lounger. */
    @GameTest(template = EMPTY)
    public static void mistHallsAreShown(GameTestHelper helper) {
        shell(helper, Blocks.STONE_BRICKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        BlockPos generator = new BlockPos(2, 2, 2);
        helper.setBlock(generator, ModBlocks.STEAM_GENERATOR.get());
        List<Clue> clues = clues(gauge, 40, 60, 0);
        expectClue(helper, clues, Tone.BAD, "no_water", generator);
        com.radar.bathhouse.block.ApplianceBlockEntity boiler = helper.getBlockEntity(generator);
        boiler.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        expectClue(helper, clues(gauge, 40, 60, 0), Tone.BAD, "no_signal", generator);
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.REDSTONE_BLOCK);
        expectClue(helper, clues(gauge, 40, 60, 0), Tone.SOON, "steaming_up", generator);
        clues = clues(gauge, 45, 95, 0);
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);
        expectClue(helper, clues, Tone.TIP, "lounger", GAUGE);
        expectClue(helper, clues, Tone.TIP, "marble");
        helper.setBlock(new BlockPos(4, 2, 4), ModBlocks.WARM_LOUNGER.get());
        expectClue(helper, clues(gauge, 45, 95, 0), Tone.TIP, "lounger_cold", new BlockPos(4, 2, 4));
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ plunges

    @GameTest(template = EMPTY)
    public static void plungesAreShown(GameTestHelper helper) {
        Block wood = ModBlocks.PLUNGE_WALL_WOOD.get();
        BlockPos thermometer = basin(helper, 5, 5, wood);
        PlungeControllerBlockEntity plunge = helper.getBlockEntity(thermometer);
        plunge.rescan();
        List<Clue> clues = PlungeClues.of(plunge);
        expect(helper, clues.size() == 2 && clues.stream().allMatch(clue -> clue.tone() == Tone.BAD), "the basin is empty: " + list(clues));

        fill(helper, 5, 5, false);
        plunge.rescan();
        plunge.setTemperature(6.0);
        clues = PlungeClues.of(plunge);
        expectClue(helper, clues, Tone.GOOD, "plunge.ready", thermometer);
        expectClue(helper, clues, Tone.TIP, "plunge.rules.cold", thermometer);
        plunge.setTemperature(30.0);
        clues = PlungeClues.of(plunge);
        expect(helper, key(clues.getFirst()).equals("plunge.temperature") && clues.getFirst().tone() != Tone.GOOD, "too warm: " + list(clues));

        BlockPos gap = new BlockPos(7, 2, 6);
        helper.setBlock(gap, Blocks.STONE);
        plunge.rescan();
        expectClue(helper, PlungeClues.of(plunge), Tone.BAD, "plunge.gap", gap);

        helper.setBlock(gap, ModBlocks.PLUNGE_STOVE.get());
        fill(helper, 5, 5, true);
        plunge.rescan();
        plunge.setTemperature(20.0);
        clues = PlungeClues.of(plunge);
        expectClue(helper, clues, Tone.BAD, "no_fuel", gap);
        expectClue(helper, clues, Tone.TIP, "plunge.herbs", thermometer);
        helper.succeed();
    }

    /** The bath board asks for the same without a tap: that must not cost a new look at the room. */
    @GameTest(template = EMPTY)
    public static void cluesCanBeReadWithoutTapping(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = lodge(helper);
        gauge.setClimate(70, 55, 0);
        gauge.reassess();
        List<Clue> clues = BathClues.of(gauge, null);
        expectClue(helper, clues, Tone.GOOD, "ready", GAUGE);
        expect(helper, clues.equals(BathClues.of(gauge, null)), "twice the same: " + list(clues));
        helper.succeed();
    }
}
