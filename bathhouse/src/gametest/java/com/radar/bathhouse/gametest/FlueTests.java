package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.FIREBOX;
import static com.radar.bathhouse.gametest.TestWorld.assess;
import static com.radar.bathhouse.gametest.TestWorld.chamber;
import static com.radar.bathhouse.gametest.TestWorld.describe;
import static com.radar.bathhouse.gametest.TestWorld.expect;
import static com.radar.bathhouse.gametest.TestWorld.gauge;
import static com.radar.bathhouse.gametest.TestWorld.shell;
import static com.radar.bathhouse.gametest.TestWorld.stove;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.block.ChimneyBlock;
import com.radar.bathhouse.climate.BathAssessment;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.item.LadleItem;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModItems;
import com.radar.bathhouse.stove.ChamberType;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.Flue;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlock;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import com.radar.bathhouse.stove.StoveStructure;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Flues with bends in them, stove pipes, and outer heaters that stand away from their firebox. */
@GameTestHolder(Bathhouse.MOD_ID)
@PrefixGameTestTemplate(false)
public class FlueTests {
    private static StoveStructure.Assembly assemble(GameTestHelper helper, BlockPos core) {
        return StoveStructure.assemble(helper.getLevel(), helper.absolutePos(core));
    }

    /** A flue block turned towards the given sides. */
    private static BlockState flue(Block block, Direction... sides) {
        BlockState state = block.defaultBlockState();
        for (Direction side : sides) {
            state = state.setValue(ChimneyBlock.joint(side), true);
        }
        return state;
    }

    /** Places a block the way it comes to look after its neighbours. */
    private static void put(GameTestHelper helper, BlockPos pos, BlockState state) {
        helper.setBlock(pos, state); // its neighbours turn towards it
        helper.setBlock(pos, Block.updateFromNeighbourShapes(state, helper.getLevel(), helper.absolutePos(pos)));
    }

    private static void joined(GameTestHelper helper, BlockPos pos, String sides) {
        BlockState state = helper.getBlockState(pos);
        StringBuilder found = new StringBuilder();
        found.append(state.getValue(ChimneyBlock.TOP) || state.getValue(ChimneyBlock.BUILT_IN) ? "" : "U").append(state.getValue(ChimneyBlock.DOWN) ? "D" : "");
        for (Direction side : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            found.append(state.getValue(ChimneyBlock.joint(side)) ? side.getName().substring(0, 1).toUpperCase(java.util.Locale.ROOT) : "");
        }
        expect(helper, found.toString().equals(sides), "the flue at " + pos + " should be joined at '" + sides + "' but is at '" + found + "': " + state);
    }

    // ------------------------------------------------------------------------------------------------ building

    /** The way a player builds it: up from the stove, sideways by clicking on the side of the last block, and up again. */
    @GameTest(template = EMPTY)
    public static void flueTurnsWhereItIsPutAgainstAnother(GameTestHelper helper) {
        for (Block pipe : new Block[]{ModBlocks.CHIMNEY.get(), ModBlocks.STOVE_PIPE.get()}) {
            BlockPos core = new BlockPos(1, 1, 3);
            helper.setBlock(core, ModBlocks.STEEL_FIREBOX.get().defaultBlockState().setValue(FireboxBlock.FACING, Direction.NORTH));
            Bot bot = Bot.join(helper, new BlockPos(2, 1, 1));
            bot.hold(new ItemStack(pipe, 16));
            bot.click(helper, core, Direction.UP);
            joined(helper, core.above(), "D");
            bot.click(helper, core.above(), Direction.EAST);
            joined(helper, core.above(), "DE");
            joined(helper, core.above().east(), "W");
            expect(helper, StoveStructure.findCore(helper.getLevel(), helper.absolutePos(core.above().east())) != null, "it belongs to the stove");
            expect(helper, assemble(helper, core).flue().openings().getFirst().side() == Direction.EAST, "smoke comes out at the end of the run");
            bot.click(helper, core.above().east(), Direction.EAST);
            joined(helper, core.above().east(), "EW");
            joined(helper, core.above().east(2), "W");
            bot.click(helper, core.above().east(2), Direction.UP);
            joined(helper, core.above().east(2), "UW");
            joined(helper, core.above(2).east(2), "D");
            Flue flue = assemble(helper, core).flue();
            expect(helper, flue.blocks().size() == 4 && flue.openings().size() == 1, "four blocks, one end: " + flue.blocks() + " " + flue.openings());
            Flue.Opening opening = flue.openings().getFirst();
            expect(helper, opening.side() == Direction.UP && opening.run() == 2 && opening.rise() == 3 && opening.pull() == 1.0,
                    "two sideways, three up: draws well: " + opening);
            // Take out the middle: both halves close up, the far one no longer has a stove.
            helper.setBlock(core.above().east(), Blocks.AIR);
            joined(helper, core.above(), "D");
            joined(helper, core.above().east(2), "U");
            expect(helper, StoveStructure.findCore(helper.getLevel(), helper.absolutePos(core.above(2).east(2))) == null, "cut off from the stove");
            // An open end that points at a gap takes the new block in, whatever it is put against.
            helper.setBlock(core.above(2).east(2), Blocks.AIR);
            helper.setBlock(core.above().east(2), Blocks.AIR);
            bot.click(helper, core.above(), Direction.EAST);
            helper.setBlock(core.east(2), Blocks.STONE);
            bot.click(helper, core.east(2), Direction.UP);
            joined(helper, core.above().east(2), "W");
            bot.leave();
            for (BlockPos pos : BlockPos.betweenClosed(core, core.offset(3, 3, 0))) {
                helper.setBlock(pos, Blocks.AIR);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void sneakingKeepsFluesApart(GameTestHelper helper) {
        BlockPos left = new BlockPos(2, 1, 3);
        BlockPos right = left.east();
        for (BlockPos core : new BlockPos[]{left, right}) {
            helper.setBlock(core, ModBlocks.STEEL_FIREBOX.get().defaultBlockState().setValue(FireboxBlock.FACING, Direction.NORTH));
        }
        Bot bot = Bot.join(helper, new BlockPos(3, 1, 1));
        bot.hold(new ItemStack(ModBlocks.CHIMNEY.get(), 16));
        bot.click(helper, left, Direction.UP);
        bot.click(helper, right, Direction.UP);
        joined(helper, left.above(), "D");
        joined(helper, right.above(), "D");
        bot.sneak(true);
        bot.click(helper, left.above(), Direction.UP);
        bot.click(helper, left.above(2), Direction.EAST); // stands on the right chimney, beside the left one
        joined(helper, right.above(2), "D");
        joined(helper, left.above(2), "D");
        expect(helper, Flue.through(helper.getLevel(), helper.absolutePos(left.above())).cores().equals(List.of(helper.absolutePos(left)))
                && Flue.through(helper.getLevel(), helper.absolutePos(right.above(2))).cores().equals(List.of(helper.absolutePos(right))), "each flue has its own stove");
        // Without sneaking they grow together, and both stoves smoke into one flue.
        bot.sneak(false);
        bot.click(helper, left.above(2), Direction.UP);
        bot.click(helper, left.above(3), Direction.EAST);
        joined(helper, right.above(3), "DW");
        expect(helper, Flue.through(helper.getLevel(), helper.absolutePos(left.above())).cores().size() == 2, "a shared flue");
        expect(helper, assemble(helper, left).flue().way(null) == Flue.Way.BLOCKED, "a bridge from one stove to the other leads nowhere");
        bot.click(helper, right.above(3), Direction.UP);
        expect(helper, assemble(helper, left).chimney(null) && assemble(helper, right).chimney(null), "it serves both");
        bot.leave();
        helper.succeed();
    }

    /** Out of the back or the side of a firebox and of the heater on it, but never out of the door. */
    @GameTest(template = EMPTY)
    public static void flueLeavesTheStoveSideways(GameTestHelper helper) {
        BlockPos core = new BlockPos(3, 1, 3);
        helper.setBlock(core, ModBlocks.STEEL_FIREBOX.get().defaultBlockState().setValue(FireboxBlock.FACING, Direction.NORTH));
        helper.setBlock(core.above(), ModBlocks.CLOSED_HEATER.get());
        Bot bot = Bot.join(helper, new BlockPos(1, 1, 1));
        for (BlockPos body : new BlockPos[]{core, core.above()}) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                bot.hold(new ItemStack(ModBlocks.STOVE_PIPE.get()));
                bot.click(helper, body, side);
                boolean door = body.equals(core) && side == Direction.NORTH;
                joined(helper, body.relative(side), door ? "" : side.getOpposite().getName().substring(0, 1).toUpperCase(java.util.Locale.ROOT));
                expect(helper, assemble(helper, core).chimney(null) != door, "a pipe on the " + side + " side of " + body + (door ? " covers the door" : " is its flue"));
                helper.setBlock(body.relative(side), Blocks.AIR);
            }
        }
        // It lets go when the stove is taken away.
        put(helper, core.south(), flue(ModBlocks.STOVE_PIPE.get(), Direction.NORTH));
        joined(helper, core.south(), "N");
        helper.setBlock(core, Blocks.AIR);
        joined(helper, core.south(), "");
        bot.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void flueShapesFollowTheirJoints(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        for (Block pipe : new Block[]{ModBlocks.CHIMNEY.get(), ModBlocks.STOVE_PIPE.get()}) {
            double r = pipe == ModBlocks.CHIMNEY.get() ? 0.25 : 0.1875;
            var upright = flue(pipe).setValue(ChimneyBlock.TOP, false).setValue(ChimneyBlock.DOWN, true).getShape(helper.getLevel(), helper.absolutePos(pos)).bounds();
            expect(helper, upright.minY == 0 && upright.maxY == 1 && upright.minX == 0.5 - r && upright.maxZ == 0.5 + r, "a pillar: " + upright);
            var end = flue(pipe).getShape(helper.getLevel(), helper.absolutePos(pos)).bounds();
            expect(helper, end.minY == 0 && end.minX == 0.1875 && end.maxZ == 0.8125, "a crown or a cap at its end: " + end);
            var lying = flue(pipe, Direction.EAST).getShape(helper.getLevel(), helper.absolutePos(pos)).bounds();
            expect(helper, lying.minX == 0 && lying.maxX == 1 && lying.minY == 0.5 - r && lying.maxY == 0.5 + r, "open at the other end, so it goes all the way: " + lying);
            var knee = flue(pipe, Direction.EAST).setValue(ChimneyBlock.TOP, false).getShape(helper.getLevel(), helper.absolutePos(pos)).bounds();
            expect(helper, knee.minX == 0.5 - r && knee.maxX == 1 && knee.minY == 0.5 - r && knee.maxY == 1, "a knee: " + knee);
            expect(helper, flue(pipe).setValue(ChimneyBlock.BUILT_IN, true).getShape(helper.getLevel(), helper.absolutePos(pos)) == Shapes.block(), "a plate fills its block");
            BlockState turned = flue(pipe, Direction.NORTH).rotate(helper.getLevel(), helper.absolutePos(pos), Rotation.CLOCKWISE_90);
            expect(helper, turned == flue(pipe, Direction.EAST), "turned with its structure: " + turned);
        }
        // The way older versions of the mod wrote it: it must still be the same plain chimney.
        CompoundTag old = new CompoundTag();
        old.putString("Name", "bathhouse:chimney");
        CompoundTag properties = new CompoundTag();
        properties.putString("built_in", "false");
        properties.putString("top", "false");
        old.put("Properties", properties);
        BlockState loaded = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), old);
        expect(helper, loaded == ModBlocks.CHIMNEY.get().defaultBlockState().setValue(ChimneyBlock.TOP, false), "an old chimney: " + loaded);
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ where the smoke goes

    /** Sideways out through the wall: the plate in the wall, and a white bath. */
    @GameTest(template = EMPTY)
    public static void flueThroughTheWall(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        chamber(helper).addStones(new ItemStack(Items.BASALT, 12), 12);
        BlockPos out = FIREBOX.above(2);
        put(helper, out, flue(ModBlocks.CHIMNEY.get(), Direction.EAST));
        put(helper, out.east(), flue(ModBlocks.CHIMNEY.get(), Direction.WEST, Direction.EAST));
        put(helper, out.east(2), flue(ModBlocks.CHIMNEY.get(), Direction.WEST, Direction.EAST));
        expect(helper, helper.getBlockState(out.east(2)).getValue(ChimneyBlock.BUILT_IN), "a plate in the wall: " + helper.getBlockState(out.east(2)));
        BathGaugeBlockEntity gauge = gauge(helper);
        expect(helper, gauge.scan().sources().size() == 1 && gauge.variant() == SmokeVariant.WHITE, "a white bath: " + gauge.variant());
        Flue flue = stove.assembly().flue();
        Flue.Opening exit = flue.exit(gauge.scan());
        expect(helper, exit != null && exit.side() == Direction.EAST && exit.cell().equals(helper.absolutePos(out.east(3))), "it opens outside: " + exit);
        expect(helper, exit.run() == 3 && exit.rise() == 2 && Math.abs(exit.pull() - 0.9) < 1e-9, "one block more sideways than up: " + exit);
        expect(helper, Math.abs(stove.draft() - 0.9) < 1e-9, "a little less draft: " + stove.draft());
        // One more up outside makes up for it.
        put(helper, out.east(3), flue(ModBlocks.CHIMNEY.get(), Direction.WEST));
        put(helper, out.east(3).above(), ModBlocks.CHIMNEY.get().defaultBlockState());
        joined(helper, out.east(3), "UW");
        stove.refresh();
        exit = stove.assembly().flue().exit(gauge.scan());
        expect(helper, exit != null && exit.side() == Direction.UP && exit.run() == 3 && exit.rise() == 4 && stove.draft() == 1.0, "full draft: " + exit);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void flueEndingInTheRoomSmokes(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, null, false);
        put(helper, FIREBOX.above(), ModBlocks.CHIMNEY.get().defaultBlockState());
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.simulate(1.0);
        stove.setFuel(2000);
        expect(helper, stove.assembly().flue().way(gauge.scan()) == Flue.Way.INSIDE, "it ends in the room: " + stove.assembly().flue().way(gauge.scan()));
        gauge.reassess();
        expect(helper, gauge.variant() == SmokeVariant.BLACK && stove.info(gauge.scan()).smoky(), "a black bath: " + gauge.variant());
        for (int i = 0; i < 10; i++) {
            stove.advanceSecond();
            gauge.simulate(1.0);
        }
        expect(helper, gauge.smoke() > 15.0 && gauge.monoxide() > 8.0 && gauge.monoxide() < gauge.smoke(), "smoke " + gauge.smoke() + ", carbon monoxide " + gauge.monoxide());
        expect(helper, stove.statusLine().getString().contains("ends in the room"), "the stove says so: " + stove.statusLine().getString());

        // Led through the ceiling it takes the smoke along.
        for (int y = 4; y <= 6; y++) {
            put(helper, new BlockPos(3, y, 3), ModBlocks.CHIMNEY.get().defaultBlockState());
        }
        gauge.rescan();
        gauge.reassess();
        expect(helper, gauge.variant() == SmokeVariant.WHITE, "white again: " + gauge.variant());
        double before = gauge.smoke();
        stove.advanceSecond();
        gauge.simulate(1.0);
        expect(helper, gauge.smoke() < before, "no more smoke");

        // A stone on top of it, and the smoke is back.
        helper.setBlock(new BlockPos(3, 7, 3), Blocks.STONE);
        gauge.rescan();
        gauge.reassess();
        expect(helper, stove.assembly().flue().way(gauge.scan()) == Flue.Way.BLOCKED && stove.info(gauge.scan()).smoky(), "blocked: " + stove.assembly().flue().way(gauge.scan()));
        expect(helper, stove.statusLine().getString().contains("blocked"), "the stove says so: " + stove.statusLine().getString());
        helper.succeed();
    }

    /** A flue that only passes through on its way from a stove elsewhere neither heats the room nor draws its smoke. */
    @GameTest(template = EMPTY)
    public static void passingFlueIsNobodysBusiness(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        helper.setBlock(new BlockPos(3, 0, 3), ModBlocks.STEEL_FIREBOX.get().defaultBlockState());
        for (int y = 1; y <= 6; y++) {
            put(helper, new BlockPos(3, y, 3), ModBlocks.CHIMNEY.get().defaultBlockState());
        }
        BathGaugeBlockEntity gauge = gauge(helper);
        expect(helper, gauge.scan() != null && !gauge.leaky() && gauge.scan().sources().isEmpty() && gauge.scan().draftFlues().isEmpty(),
                "no source, no draft: " + (gauge.scan() == null ? "no room" : gauge.scan().sources() + " " + gauge.scan().draftFlues()));
        helper.succeed();
    }

    /** Gray: the flue may as well lead out sideways, through the wall. */
    @GameTest(template = EMPTY)
    public static void draftFlueInTheWall(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        BlockPos hole = new BlockPos(5, 3, 4);
        put(helper, hole, ModBlocks.STOVE_PIPE.get().defaultBlockState());
        expect(helper, helper.getBlockState(hole).getValue(ChimneyBlock.BUILT_IN), "set into the wall");
        BathGaugeBlockEntity gauge = gauge(helper);
        expect(helper, gauge.variant() == SmokeVariant.GRAY && gauge.scan().draftFlues().size() == 1, "gray: " + gauge.variant() + " " + gauge.scan().draftFlues());
        // Two pieces of one flue are one flue.
        put(helper, hole.west(), flue(ModBlocks.STOVE_PIPE.get(), Direction.EAST));
        put(helper, hole, flue(ModBlocks.STOVE_PIPE.get(), Direction.WEST));
        gauge.rescan();
        gauge.reassess();
        expect(helper, gauge.variant() == SmokeVariant.GRAY && gauge.scan().draftFlues().size() == 1, "still one: " + gauge.scan().draftFlues());
        // Closed off outside it draws nothing.
        helper.setBlock(hole.east(), Blocks.STONE);
        gauge.rescan();
        gauge.reassess();
        expect(helper, gauge.variant() == SmokeVariant.BLACK && gauge.scan().draftFlues().isEmpty(), "blocked: " + gauge.variant());
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ the heater on the pipe

    /** The firebox stands outside; a pipe through the wall heats the outer heater in the steam room. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void outerHeaterOnAPipe(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        BlockPos core = new BlockPos(7, 1, 3);
        helper.setBlock(core.below(), ModBlocks.ASH_PIT.get());
        helper.setBlock(core, ModBlocks.CAST_IRON_FIREBOX.get().defaultBlockState().setValue(FireboxBlock.FACING, Direction.EAST));
        StoveBlockEntity stove = helper.getBlockEntity(core);
        BlockPos heater = new BlockPos(3, 3, 3);
        Bot bot = Bot.join(helper, new BlockPos(2, 2, 2));
        // firebox -> up -> through the wall -> under the heater -> up through it and the ceiling
        put(helper, core.above(), flue(ModBlocks.STOVE_PIPE.get(), Direction.WEST));
        put(helper, new BlockPos(6, 2, 3), flue(ModBlocks.STOVE_PIPE.get(), Direction.WEST, Direction.EAST));
        put(helper, new BlockPos(5, 2, 3), flue(ModBlocks.STOVE_PIPE.get(), Direction.WEST, Direction.EAST));
        put(helper, new BlockPos(4, 2, 3), flue(ModBlocks.STOVE_PIPE.get(), Direction.WEST, Direction.EAST));
        put(helper, new BlockPos(3, 2, 3), flue(ModBlocks.STOVE_PIPE.get(), Direction.EAST));
        bot.hold(new ItemStack(ModBlocks.OPEN_HEATER.get()));
        bot.click(helper, new BlockPos(3, 2, 3), Direction.UP);
        helper.assertBlockPresent(ModBlocks.OPEN_HEATER.get(), heater);
        expect(helper, helper.getBlockState(heater).getValue(StovePartBlock.PIPED), "the pipe goes through the stones: " + helper.getBlockState(heater));
        for (int y = 4; y <= 6; y++) {
            put(helper, new BlockPos(3, y, 3), ModBlocks.STOVE_PIPE.get().defaultBlockState());
        }
        joined(helper, new BlockPos(3, 2, 3), "UE");
        joined(helper, new BlockPos(3, 6, 3), "D");

        StoveStructure.Assembly asm = assemble(helper, core);
        expect(helper, asm.chamber() == ChamberType.OPEN && helper.absolutePos(heater).equals(asm.chamberPos()) && asm.pipe() == 5,
                "the heater belongs to the firebox, five blocks of pipe away: " + asm.chamber() + " " + asm.chamberPos() + " " + asm.pipe());
        expect(helper, helper.absolutePos(core).equals(StoveStructure.findCore(helper.getLevel(), helper.absolutePos(heater))), "and leads back to it");

        BathGaugeBlockEntity gauge = gauge(helper);
        expect(helper, gauge.scan().sources().equals(List.of(helper.absolutePos(core))), "the room has its source: " + gauge.scan().sources());
        expect(helper, gauge.variant() == SmokeVariant.WHITE, "and no smoke: " + gauge.variant());
        StovePartBlockEntity stones = helper.getBlockEntity(heater);
        stones.addStones(new ItemStack(Items.BASALT, 12), 12);
        BathAssessment a = assess(gauge, 95, 10, 0);
        expect(helper, a.type() == BathType.EMBER, "an ember room: " + describe(a));

        stove.setFuel(24000);
        for (int i = 0; i < 400; i++) {
            stove.advanceSecond();
            gauge.simulate(1.0);
        }
        expect(helper, gauge.temperature() > 80.0 && gauge.temperature() < 100.0, "the heat comes through the pipe: " + gauge.temperature());
        expect(helper, gauge.smoke() < 0.5, "the smoke does not: " + gauge.smoke());

        // The stones take water like those of any heater.
        ItemStack ladle = new ItemStack(ModItems.LADLE.get());
        LadleItem.setWater(ladle, 1);
        bot.hold(ladle);
        double before = gauge.humidity();
        bot.click(helper, heater, Direction.NORTH);
        gauge.simulate(1.0);
        expect(helper, gauge.humidity() > before + 3.0, "steam from the stones: " + before + " -> " + gauge.humidity());
        expect(helper, stove.statusLine().getString().contains("5 blocks away"), "the stove knows: " + stove.statusLine().getString());

        // Around the firebox nothing gets warm: its heat goes to the heater.
        helper.setBlock(core.above(), Blocks.AIR);
        gauge.rescan();
        expect(helper, gauge.scan().sources().isEmpty(), "without the pipe the heater is cold: " + gauge.scan().sources());
        bot.leave();
        helper.succeed();
    }

    /** A gauge next to the firebox sees that the stove heats another room. */
    @GameTest(template = EMPTY)
    public static void fireboxOfAFarHeaterDoesNotHeatItsOwnRoom(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, null, false);
        BathGaugeBlockEntity gauge = gauge(helper);
        expect(helper, gauge.scan().sources().size() == 1, "a bare firebox heats the room it stands in");
        put(helper, FIREBOX.above(), ModBlocks.STOVE_PIPE.get().defaultBlockState());
        put(helper, FIREBOX.above(2), ModBlocks.STOVE_PIPE.get().defaultBlockState());
        put(helper, FIREBOX.above(3), ModBlocks.STOVE_PIPE.get().defaultBlockState());
        helper.setBlock(FIREBOX.above(4), ModBlocks.OPEN_HEATER.get());
        gauge.rescan();
        expect(helper, gauge.scan().sources().isEmpty(), "with its heater upstairs it does not: " + gauge.scan().sources());
        expect(helper, assemble(helper, FIREBOX).pipe() == 3, "three blocks of pipe: " + assemble(helper, FIREBOX).pipe());
        // With a heater of its own on top it heats this room again.
        helper.setBlock(FIREBOX.above(), ModBlocks.OPEN_HEATER.get());
        gauge.rescan();
        expect(helper, gauge.scan().sources().size() == 1 && assemble(helper, FIREBOX).pipe() == 0, "the nearest heater counts");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ looks

    @GameTest(template = EMPTY)
    public static void partsInASteelPipeLookLikeIt(GameTestHelper helper) {
        helper.setBlock(FIREBOX, ModBlocks.STEEL_FIREBOX.get());
        helper.setBlock(FIREBOX.above(), ModBlocks.OPEN_HEATER.get());
        expect(helper, !helper.getBlockState(FIREBOX.above()).getValue(StovePartBlock.PIPED), "no pipe yet");
        put(helper, FIREBOX.above(2), ModBlocks.DAMPER.get().defaultBlockState());
        expect(helper, helper.getBlockState(FIREBOX.above()).getValue(StovePartBlock.PIPED), "the flue starts in the heater");
        expect(helper, !helper.getBlockState(FIREBOX.above(2)).getValue(StovePartBlock.PIPED), "a brick damper");
        put(helper, FIREBOX.above(3), ModBlocks.STOVE_PIPE.get().defaultBlockState());
        expect(helper, helper.getBlockState(FIREBOX.above(2)).getValue(StovePartBlock.PIPED), "now it sits in a steel pipe");
        put(helper, FIREBOX.above(3), ModBlocks.CHIMNEY.get().defaultBlockState());
        expect(helper, !helper.getBlockState(FIREBOX.above(2)).getValue(StovePartBlock.PIPED), "and now in bricks");
        // Built by an older version: the states are wrong until the stove looks at them.
        helper.getLevel().setBlock(helper.absolutePos(FIREBOX.above()), ModBlocks.OPEN_HEATER.get().defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        StoveBlockEntity stove = helper.getBlockEntity(FIREBOX);
        stove.refresh();
        expect(helper, helper.getBlockState(FIREBOX.above()).getValue(StovePartBlock.PIPED), "put right by the stove");
        helper.succeed();
    }

    /** A flue has a limit, and one that is longer leads nowhere. */
    @GameTest(template = EMPTY)
    public static void longestFlue(GameTestHelper helper) {
        BlockPos core = new BlockPos(0, 0, 0);
        helper.setBlock(core, ModBlocks.STEEL_FIREBOX.get().defaultBlockState().setValue(FireboxBlock.FACING, Direction.NORTH));
        // A snake of 40 blocks: more than a flue may have. It ends, and nothing hangs or breaks.
        BlockPos pos = core.above();
        int count = 0;
        Direction along = Direction.EAST;
        Direction from = null;
        while (count < 40) {
            boolean turn = pos.getX() == (along == Direction.EAST ? 7 : 0) && from != null && from.getAxis() == Direction.Axis.X;
            Direction to = turn ? Direction.SOUTH : from == Direction.NORTH ? along : from == null ? along : from.getOpposite();
            if (from == Direction.NORTH) {
                along = along.getOpposite();
                to = along;
            }
            helper.setBlock(pos, from == null ? flue(ModBlocks.STOVE_PIPE.get(), to) : flue(ModBlocks.STOVE_PIPE.get(), from, to));
            pos = pos.relative(to);
            from = to.getOpposite();
            count++;
        }
        Flue flue = assemble(helper, core).flue();
        expect(helper, flue.blocks().size() == Flue.MAX_LENGTH, "cut at the limit: " + flue.blocks().size());
        expect(helper, flue.way(null) == Flue.Way.BLOCKED, "and it leads nowhere: " + flue.way(null) + " " + flue.openings());
        helper.succeed();
    }
}
