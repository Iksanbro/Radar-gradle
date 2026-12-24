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
import com.radar.bathhouse.climate.GaugeReading;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.RoomScanner;
import com.radar.bathhouse.climate.Thermometer;
import com.radar.bathhouse.climate.WallMaterial;
import com.radar.bathhouse.item.HandThermometerItem;
import com.radar.bathhouse.network.ReadingPayload;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModItems;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.water.WaterVesselBlockEntity;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What is in the air of a room and how one gets to see it: readings for the clients, fumes, the hand thermometer. */
@GameTestHolder(Bathhouse.MOD_ID)
@PrefixGameTestTemplate(false)
public class AirTests {
    // ------------------------------------------------------------------------------------------------ gauge

    @GameTest(template = EMPTY)
    public static void clientsAreToldWhatTheGaugeShows(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        TestWorld.everyTick(helper, tick -> {
            gauge.setClimate(72.4, 55.2, 33.0);
            gauge.setMonoxide(21.0);
        });
        helper.runAfterDelay(45, () -> {
            GaugeReading reading = gauge.reading();
            expect(helper, Math.abs(reading.temperature() - 72) <= 2 && Math.abs(reading.humidity() - 55) <= 2, "temperature and humidity: " + reading);
            expect(helper, reading.smoke() >= 31 && reading.smoke() <= 33 && reading.monoxide() >= 19 && reading.monoxide() <= 21, "smoke and fumes: " + reading);
            CompoundTag tag = gauge.getUpdateTag(helper.getLevel().registryAccess());
            expect(helper, tag.getAllKeys().size() == 1 && GaugeReading.read(tag).equals(reading), "only the reading goes over the wire: " + tag);

            BathGaugeBlockEntity copy = new BathGaugeBlockEntity(gauge.getBlockPos(), gauge.getBlockState());
            copy.loadWithComponents(tag, helper.getLevel().registryAccess());
            expect(helper, copy.reading().equals(reading), "a client reads the same: " + copy.reading());
            expect(helper, copy.needle(0, 1.0F) == reading.temperature() && copy.needle(1, 0.0F) == reading.humidity(), "and its needles stand there at once");

            CompoundTag saved = gauge.saveWithoutMetadata(helper.getLevel().registryAccess());
            expect(helper, !GaugeReading.isIn(saved) && saved.contains("Monoxide") && saved.contains("Temperature"), "the world is saved as before: " + saved);
            helper.succeed();
        });
    }

    /** Clients show the air of a room even while its door stands open. */
    @GameTest(template = EMPTY)
    public static void openDoorsEndTheRoomForClients(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        BlockPos door = new BlockPos(3, 2, 5);
        BlockState lower = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        helper.getLevel().setBlock(helper.absolutePos(door.above()), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.OPEN, true), Block.UPDATE_CLIENTS);
        helper.getLevel().setBlock(helper.absolutePos(door), lower.setValue(DoorBlock.OPEN, true), Block.UPDATE_CLIENTS);
        helper.setBlock(new BlockPos(1, 4, 3), ModBlocks.SMOKE_VENT.get().defaultBlockState().setValue(SmokeVentBlock.OPEN, true));

        BlockPos at = gauge.getBlockPos();
        expect(helper, !RoomScanner.scan(helper.getLevel(), at, 300).enclosed(), "for the server the room is open");
        RoomScan air = RoomScanner.scanAir(helper.getLevel(), at, 300);
        expect(helper, air.enclosed() && air.volume() == 27, "for clients it ends at the door: " + air.volume());
        expect(helper, air.openVents().size() == 3 && air.openVents().contains(helper.absolutePos(door)), "both halves of the door and the window let the air out: " + air.openVents());
        expect(helper, at.equals(air.mainGauge()), "and it knows its gauge");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ fumes

    /** A lantern on the ceiling is neither a wall nor a reason to call a wooden room less wooden; but it does not stop up a hole either. */
    @GameTest(template = EMPTY)
    public static void furnitureIsNoWall(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        expect(helper, gauge.scan().volume() == 27 && gauge.scan().fraction(WallMaterial.WOOD) == 1.0, "an empty wooden room: " + gauge.scan().volume());
        List<Block> things = List.of(Blocks.LANTERN, Blocks.CANDLE, Blocks.POTTED_FERN, Blocks.STONE_BRICK_WALL, Blocks.IRON_BARS, Blocks.CHAIN, Blocks.SKELETON_SKULL);
        for (Block thing : things) {
            helper.setBlock(new BlockPos(3, 3, 3), thing);
            gauge.rescan();
            expect(helper, gauge.scan().volume() == 27 && gauge.scan().fraction(WallMaterial.WOOD) == 1.0,
                    thing + " in the middle: " + gauge.scan().volume() + " blocks of air, wood " + gauge.scan().fraction(WallMaterial.WOOD));
        }
        helper.setBlock(new BlockPos(3, 3, 3), Blocks.STONE);
        gauge.rescan();
        expect(helper, gauge.scan().volume() == 26 && gauge.scan().fraction(WallMaterial.WOOD) < 1.0, "a stone pillar is something else");
        helper.setBlock(new BlockPos(3, 3, 3), Blocks.AIR);

        BlockPos hole = new BlockPos(1, 3, 3);
        helper.setBlock(hole, Blocks.LANTERN);
        gauge.rescan();
        expect(helper, gauge.leaky(), "the air gets out around a lantern in the wall");
        // the thin parts of a bath are noticed all the same
        helper.setBlock(hole, Blocks.OAK_PLANKS);
        for (int y = 5; y <= 6; y++) {
            helper.setBlock(new BlockPos(3, y, 3), ModBlocks.STOVE_PIPE.get());
        }
        gauge.rescan();
        expect(helper, !gauge.leaky() && gauge.scan().volume() == 27 && gauge.scan().draftFlues().size() == 1,
                "a pipe in the ceiling closes the room and draws: " + gauge.scan());
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void fumesMakeOneSick(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        Bot survivor = Bot.join(helper, new BlockPos(2, 2, 2));
        Bot creator = Bot.join(helper, new BlockPos(3, 2, 2));
        Bot ghost = Bot.join(helper, new BlockPos(2, 2, 4));
        creator.player.setGameMode(GameType.CREATIVE);
        ghost.player.setGameMode(GameType.SPECTATOR);
        double[] air = {90.0, 30.0};
        TestWorld.everyTick(helper, tick -> {
            gauge.setClimate(30.0, 40.0, air[0]);
            gauge.setMonoxide(air[1]);
            survivor.tick();
            creator.tick();
        });
        helper.runAfterDelay(45, () -> {
            expect(helper, !survivor.player.hasEffect(MobEffects.CONFUSION), "smoke alone, with little carbon monoxide in it, only blinds");
            expect(helper, survivor.actionBar.contains("fumes"), "but there is a warning: " + survivor.actionBar);
            air[0] = 60.0;
            air[1] = 47.0;
        });
        helper.runAfterDelay(90, () -> {
            expect(helper, survivor.player.hasEffect(MobEffects.CONFUSION) && creator.player.hasEffect(MobEffects.CONFUSION), "carbon monoxide makes everybody sick");
            expect(helper, survivor.player.getEffect(MobEffects.CONFUSION).getDuration() > 180, "for long enough to be seen");
            expect(helper, !ghost.player.hasEffect(MobEffects.CONFUSION), "but for spectators");
            expect(helper, !survivor.player.hasEffect(MobEffects.WEAKNESS) && !survivor.player.hasEffect(MobEffects.POISON), "and nothing worse yet");
            air[1] = 68.0;
        });
        helper.runAfterDelay(135, () -> {
            expect(helper, survivor.player.hasEffect(MobEffects.WEAKNESS) && survivor.player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "more of it makes one weak and slow");
            expect(helper, !creator.player.hasEffect(MobEffects.WEAKNESS) && !survivor.player.hasEffect(MobEffects.POISON), "not in creative mode, and no poison yet");
            air[1] = 95.0;
        });
        helper.runAfterDelay(180, () -> {
            expect(helper, survivor.player.hasEffect(MobEffects.POISON) && !creator.player.hasEffect(MobEffects.POISON), "too much of it poisons");
            survivor.chat.clear();
            survivor.click(helper, GAUGE, Direction.SOUTH);
            expect(helper, survivor.chat.isEmpty(), "the gauge keeps the chat clean: " + survivor.chat);
            List<String> clues = survivor.read(gauge.clues(survivor.player));
            expect(helper, clues.stream().anyMatch(clue -> clue.startsWith("Fumes 95%!")), "but warns in the room: " + clues);
            survivor.leave();
            creator.leave();
            ghost.leave();
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------------ thermometer

    private static double measure(GameTestHelper helper, BlockPos pos, Direction side) {
        return Thermometer.measure(helper.getLevel(), helper.absolutePos(pos), side);
    }

    @GameTest(template = EMPTY)
    public static void thermometerKnowsTheStove(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.SMOOTH_BASALT, 12), 12);
        BathGaugeBlockEntity gauge = gauge(helper);
        stove.setFuel(2400);
        gauge.setClimate(72, 50, 0);
        gauge.simulate(0.01);

        helper.runAfterDelay(2, () -> { // by then the gauge is known in the level
            stove.setCoreTemperature(400.0);
            measureStove(helper, stove, gauge.temperature());
            helper.succeed();
        });
    }

    private static void measureStove(GameTestHelper helper, StoveBlockEntity stove, double air) {
        expect(helper, Math.abs(measure(helper, GAUGE, Direction.SOUTH) - air) < 0.1, "a gauge is as warm as its room");
        double fire = measure(helper, FIREBOX, Direction.NORTH);
        double stones = measure(helper, FIREBOX.above(), Direction.NORTH);
        double flue = measure(helper, FIREBOX.above(2), Direction.NORTH);
        double top = measure(helper, FIREBOX.above(4), Direction.NORTH);
        double ash = measure(helper, FIREBOX.below(), Direction.UP);
        expect(helper, Math.abs(fire - 400.0) < 1.0, "the firebox: " + fire);
        expect(helper, Math.abs(stones - stove.stoneTemperature()) < 1.0 && stones > 300, "the stones: " + stones);
        expect(helper, flue > top && top > air && flue < stones, "the flue gets cooler on its way up: " + flue + ", " + top);
        expect(helper, ash > air && ash < flue + 100, "the ash pit is warm: " + ash);

        double outside = measure(helper, new BlockPos(7, 1, 7), Direction.UP);
        double in = measure(helper, new BlockPos(5, 3, 3), Direction.WEST);
        double out = measure(helper, new BlockPos(5, 3, 3), Direction.EAST);
        expect(helper, in > 60 && in < air && out > outside && out < outside + 12, "a wooden wall: " + in + " inside, " + out + " outside, air " + outside);
        helper.setBlock(new BlockPos(5, 3, 3), Blocks.GLASS);
        expect(helper, measure(helper, new BlockPos(5, 3, 3), Direction.EAST) > out, "glass lets the warmth through");
    }

    @GameTest(template = EMPTY)
    public static void thermometerKnowsWaterFireAndIce(GameTestHelper helper) {
        BlockPos at = new BlockPos(6, 2, 6);
        double air = measure(helper, at.below(), Direction.UP);
        Object[][] expected = {{Blocks.LAVA, 1000.0, 1200.0}, {Blocks.CAMPFIRE, 700.0, 900.0}, {Blocks.MAGMA_BLOCK, 300.0, 400.0}, {Blocks.TORCH, 150.0, 250.0},
                {Blocks.ICE, -30.0, 0.0}, {Blocks.BLUE_ICE, -30.0, -15.0}, {Blocks.SNOW_BLOCK, -30.0, -1.0}, {Blocks.WATER, 1.0, 30.0},
                {Blocks.FURNACE, air - 0.1, air + 0.1}, {Blocks.STONE, air - 0.1, air + 0.1}};
        for (Object[] row : expected) {
            helper.getLevel().setBlock(helper.absolutePos(at), ((Block) row[0]).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            double t = measure(helper, at, Direction.NORTH);
            expect(helper, t >= (double) row[1] && t <= (double) row[2], row[0] + ": " + t);
        }
        helper.setBlock(at, Blocks.AIR);

        helper.setBlock(at, ModBlocks.COPPER_BASIN.get());
        WaterVesselBlockEntity basin = helper.getBlockEntity(at);
        expect(helper, Math.abs(measure(helper, at, Direction.UP) - air) < 0.1, "an empty basin is as warm as the air");
        basin.pourIn(2000, false);
        basin.setTemperature(61.0);
        expect(helper, measure(helper, at, Direction.UP) == 61.0, "the water in it");

        BlockPos thermometer = basin(helper, 2, 2, ModBlocks.PLUNGE_WALL_WOOD.get());
        fill(helper, 2, 2, true);
        PlungeControllerBlockEntity plunge = helper.getBlockEntity(thermometer);
        plunge.rescan();
        plunge.setTemperature(40.0);
        BlockPos wall = new BlockPos(4, 3, 2);
        expect(helper, measure(helper, new BlockPos(3, 3, 3), Direction.UP) == 40.0 && measure(helper, new BlockPos(2, 2, 2), Direction.UP) == 40.0, "water and bench of a plunge");
        double inner = measure(helper, wall, Direction.WEST);
        double outer = measure(helper, wall, Direction.EAST);
        expect(helper, inner > outer && outer > air && inner < 40.0, "its wall: " + inner + " inside, " + outer + " outside");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void thermometerComesBeforeTheBlock(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        gauge(helper);
        BlockPos chest = new BlockPos(3, 2, 4);
        helper.setBlock(chest, Blocks.CHEST);
        Bot bot = Bot.join(helper, new BlockPos(3, 2, 2));
        ItemStack thermometer = new ItemStack(ModItems.HAND_THERMOMETER.get());
        bot.hold(thermometer);
        expect(helper, HandThermometerItem.reading(thermometer) == null && HandThermometerItem.column(thermometer) == 1, "a new one shows nothing yet");

        bot.click(helper, chest, Direction.NORTH);
        expect(helper, bot.player.containerMenu instanceof InventoryMenu, "the chest stays shut");
        expect(helper, bot.actionBar.contains("°C") && bot.actionBar.startsWith("Chest"), "it is only measured: " + bot.actionBar);
        Integer first = HandThermometerItem.reading(bot.held());
        expect(helper, first != null, "the thermometer remembers");
        bot.actionBar = "";
        bot.click(helper, GAUGE, Direction.SOUTH);
        expect(helper, bot.actionBar.isEmpty(), "it needs a moment before the next one");
        helper.runAfterDelay(12, () -> {
            bot.tick();
            for (int i = 0; i < 12; i++) {
                bot.player.getCooldowns().tick();
            }
            bot.click(helper, GAUGE, Direction.SOUTH);
            expect(helper, bot.chat.isEmpty() && bot.actionBar.contains("°C"), "the gauge gives no report: " + bot.chat + " " + bot.actionBar);
            expect(helper, HandThermometerItem.reading(bot.held()).equals(first), "a cold room is as warm as the weather: " + bot.actionBar);

            helper.setBlock(chest, Blocks.LAVA_CAULDRON);
            for (int i = 0; i < 12; i++) {
                bot.player.getCooldowns().tick();
            }
            bot.click(helper, chest, Direction.NORTH);
            expect(helper, bot.actionBar.contains("1100") && HandThermometerItem.column(bot.held()) == 4, "lava: " + bot.actionBar);
            expect(helper, bot.untranslated.isEmpty(), "all texts are there: " + bot.untranslated);
            bot.leave();
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void readingsTravelWell(GameTestHelper helper) {
        ByteBuf buffer = Unpooled.buffer();
        ReadingPayload sent = new ReadingPayload(helper.absolutePos(GAUGE), Direction.WEST, -17);
        ReadingPayload.CODEC.encode(buffer, sent);
        ReadingPayload got = ReadingPayload.CODEC.decode(buffer);
        expect(helper, got.equals(sent) && !buffer.isReadable(), "got " + got + " for " + sent);
        for (double t = -60; t < 1500; t += 0.5) {
            expect(helper, Thermometer.Feel.of(t) != null, "a word for " + t);
        }
        helper.succeed();
    }
}
