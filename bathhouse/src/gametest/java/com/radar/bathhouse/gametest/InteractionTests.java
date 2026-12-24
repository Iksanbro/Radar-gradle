package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.FIREBOX;
import static com.radar.bathhouse.gametest.TestWorld.GAUGE;
import static com.radar.bathhouse.gametest.TestWorld.assess;
import static com.radar.bathhouse.gametest.TestWorld.basin;
import static com.radar.bathhouse.gametest.TestWorld.chamber;
import static com.radar.bathhouse.gametest.TestWorld.expect;
import static com.radar.bathhouse.gametest.TestWorld.fill;
import static com.radar.bathhouse.gametest.TestWorld.gauge;
import static com.radar.bathhouse.gametest.TestWorld.shell;
import static com.radar.bathhouse.gametest.TestWorld.stove;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.block.ApplianceBlockEntity;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.block.SmokeVentBlock;
import com.radar.bathhouse.clue.PlungeClues;
import com.radar.bathhouse.item.BathBroomItem;
import com.radar.bathhouse.item.LadleItem;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.plunge.PlungeStoveBlockEntity;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModComponents;
import com.radar.bathhouse.registry.ModItems;
import com.radar.bathhouse.session.BathSessionTracker;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlock;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Every right click the mod knows, sent by a survival player through the server's real interaction code. */
@GameTestHolder(Bathhouse.MOD_ID)
@PrefixGameTestTemplate(false)
public class InteractionTests {
    private static final BlockPos STAND = new BlockPos(2, 2, 2);

    private static ItemStack waterBottle() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }

    private static Bot atStove(GameTestHelper helper) {
        return Bot.join(helper, STAND);
    }

    // ------------------------------------------------------------------------------------------------ stones

    @GameTest(template = EMPTY)
    public static void clickStonesIntoTheHeater(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        StovePartBlockEntity heater = chamber(helper);
        BlockPos heaterPos = FIREBOX.above();
        Bot bot = atStove(helper);

        bot.hold(new ItemStack(Items.BASALT, 20));
        bot.click(helper, heaterPos, Direction.NORTH);
        expect(helper, heater.stoneCount() == 1 && bot.held().getCount() == 19, "one click puts in one stone: "
                + heater.stoneCount() + " in, " + bot.held().getCount() + " held");
        expect(helper, bot.actionBar.contains("1/12"), "the action bar counts the stones: " + bot.actionBar);

        bot.sneak(true);
        bot.click(helper, heaterPos, Direction.NORTH);
        expect(helper, heater.stoneCount() == 12 && bot.held().getCount() == 8, "sneaking puts in all that fit: "
                + heater.stoneCount() + " in, " + bot.held().getCount() + " held");
        helper.assertBlockPresent(Blocks.AIR, heaterPos.north());

        bot.click(helper, heaterPos, Direction.NORTH);
        expect(helper, heater.stoneCount() == 12 && bot.held().getCount() == 8, "a full heater takes no more");
        helper.assertBlockPresent(Blocks.AIR, heaterPos.north());

        bot.hold(ItemStack.EMPTY);
        bot.player.getInventory().clearContent();
        bot.click(helper, heaterPos, Direction.NORTH);
        expect(helper, heater.stoneCount() == 11 && bot.count(Items.BASALT) == 1, "sneaking with an empty hand takes one out: "
                + heater.stoneCount() + " in, " + bot.count(Items.BASALT) + " taken");

        // A full inventory must not swallow the stone.
        for (int i = 0; i < bot.player.getInventory().items.size(); i++) {
            bot.player.getInventory().items.set(i, i == bot.player.getInventory().selected ? ItemStack.EMPTY : new ItemStack(Items.DIAMOND_SWORD));
        }
        bot.click(helper, heaterPos, Direction.NORTH);
        expect(helper, bot.held().is(Items.BASALT), "the last free slot takes the stone");
        bot.hold(ItemStack.EMPTY);
        bot.player.getInventory().setItem(bot.player.getInventory().selected, ItemStack.EMPTY);
        expect(helper, heater.stoneCount() == 10, "ten left, got " + heater.stoneCount());

        bot.hold(new ItemStack(Items.DIRT, 5));
        bot.sneak(false);
        bot.click(helper, heaterPos, Direction.NORTH);
        expect(helper, heater.stoneCount() == 10 && bot.held().getCount() == 5, "dirt is no heater stone");
        bot.leave();
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ fuel

    @GameTest(template = EMPTY)
    public static void clickFuelIntoTheFirebox(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        Bot bot = atStove(helper);
        int log = 300 * StoveBlockEntity.FUEL_EFFICIENCY;

        bot.hold(new ItemStack(Items.OAK_LOG, 32));
        bot.click(helper, FIREBOX, Direction.NORTH);
        expect(helper, stove.fuel() == log && bot.held().getCount() == 31, "one click, one log: fuel " + stove.fuel() + ", held " + bot.held().getCount());

        bot.sneak(true);
        bot.click(helper, FIREBOX, Direction.NORTH);
        int fits = StoveBlockEntity.MAX_FUEL / log;
        expect(helper, stove.fuel() == fits * log && bot.held().getCount() == 32 - fits, "sneaking loads all that fits: fuel "
                + stove.fuel() + ", held " + bot.held().getCount());
        helper.assertBlockPresent(Blocks.AIR, FIREBOX.north());
        bot.click(helper, FIREBOX, Direction.NORTH);
        expect(helper, bot.held().getCount() == 32 - fits, "a full firebox takes no more");
        helper.assertBlockPresent(Blocks.AIR, FIREBOX.north());
        bot.sneak(false);

        // A lava bucket burns for 20000 ticks: with the stove's efficiency that is more than a full load.
        stove.setFuel(0);
        bot.hold(new ItemStack(Items.LAVA_BUCKET));
        bot.click(helper, FIREBOX, Direction.NORTH);
        boolean burnt = stove.fuel() > 0 && bot.held().is(Items.BUCKET);
        boolean refused = stove.fuel() == 0 && bot.held().is(Items.LAVA_BUCKET);
        expect(helper, burnt || refused, "a lava bucket is burnt and gives the bucket back, or is refused: fuel " + stove.fuel() + ", held " + bot.held());
        helper.assertBlockPresent(Blocks.AIR, FIREBOX.north());
        expect(helper, burnt, "an empty firebox should accept a lava bucket like a furnace does");

        // So does a coal block. Only one goes in, and nothing more until it has burnt down.
        stove.setFuel(0);
        bot.hold(new ItemStack(Items.COAL_BLOCK, 3));
        bot.sneak(true);
        bot.click(helper, FIREBOX, Direction.NORTH);
        expect(helper, stove.fuel() == 16000 * StoveBlockEntity.FUEL_EFFICIENCY && bot.held().getCount() == 2, "one coal block: fuel "
                + stove.fuel() + ", held " + bot.held().getCount());
        bot.click(helper, FIREBOX, Direction.NORTH);
        expect(helper, bot.held().getCount() == 2 && bot.actionBar.contains("full"), "and no second one: " + bot.actionBar);
        helper.assertBlockPresent(Blocks.AIR, FIREBOX.north());
        bot.sneak(false);

        // Things that don't burn go nowhere.
        stove.setFuel(0);
        bot.hold(new ItemStack(Items.IRON_INGOT, 3));
        bot.click(helper, FIREBOX, Direction.NORTH);
        expect(helper, stove.fuel() == 0 && bot.held().getCount() == 3, "iron does not burn");
        expect(helper, !bot.actionBar.isEmpty(), "but the stove says how it is");
        bot.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void clickFuelThroughTheTunnel(GameTestHelper helper) {
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        helper.setBlock(FIREBOX.north(), ModBlocks.FUEL_TUNNEL.get());
        Bot bot = Bot.join(helper, FIREBOX.north(2));
        bot.hold(new ItemStack(Items.COAL, 2));
        bot.click(helper, FIREBOX.north(), Direction.NORTH);
        expect(helper, stove.fuel() == 1600 * StoveBlockEntity.FUEL_EFFICIENCY && bot.held().getCount() == 1, "coal through the tunnel: " + stove.fuel());

        // A tunnel in front of an electric stove has nothing to feed; in front of nothing it says so.
        helper.setBlock(FIREBOX, ModBlocks.HEATING_ELEMENT.get().defaultBlockState());
        bot.click(helper, FIREBOX.north(), Direction.NORTH);
        expect(helper, bot.held().getCount() == 1, "an electric stove takes no coal");
        helper.setBlock(FIREBOX, Blocks.AIR);
        bot.hold(ItemStack.EMPTY);
        bot.click(helper, FIREBOX.north(), Direction.NORTH);
        expect(helper, bot.actionBar.contains("firebox"), "a tunnel to nowhere: " + bot.actionBar);
        bot.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void clickAshOutOfThePit(GameTestHelper helper) {
        stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, null, false);
        StovePartBlockEntity pit = helper.getBlockEntity(FIREBOX.below());
        for (int i = 0; i < 20; i++) {
            pit.addAsh();
        }
        expect(helper, pit.ash() == StovePartBlockEntity.MAX_ASH && pit.ashFull(), "ash stops at the brim");
        expect(helper, helper.getBlockState(FIREBOX.below()).getValue(StovePartBlock.ACTIVE), "a full pit shows it");
        Bot bot = Bot.join(helper, FIREBOX.below().north());
        bot.click(helper, FIREBOX.below(), Direction.NORTH);
        expect(helper, bot.count(Items.BONE_MEAL) == StovePartBlockEntity.MAX_ASH && pit.ash() == 0, "eight bone meal, got " + bot.count(Items.BONE_MEAL));
        expect(helper, !helper.getBlockState(FIREBOX.below()).getValue(StovePartBlock.ACTIVE), "an empty pit shows it too");
        bot.player.getInventory().clearContent();
        bot.click(helper, FIREBOX.below(), Direction.NORTH);
        expect(helper, bot.count(Items.BONE_MEAL) == 0, "nothing to take twice");
        bot.leave();
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ water

    @GameTest(template = EMPTY)
    public static void clickWaterOntoTheStones(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.BASALT, 12), 12);
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.simulate(1.0);
        stove.setCoreTemperature(400);
        Bot bot = atStove(helper);
        BlockPos heater = FIREBOX.above();

        ItemStack ladle = LadleItem.filled(ModItems.LADLE.get());
        bot.hold(ladle);
        bot.click(helper, heater, Direction.NORTH);
        expect(helper, LadleItem.water(bot.held()) == 0, "a ladle holds one portion, left " + LadleItem.water(bot.held()));

        bot.hold(waterBottle());
        bot.click(helper, heater, Direction.NORTH);
        expect(helper, bot.held().is(Items.GLASS_BOTTLE), "the bottle comes back, held " + bot.held());

        bot.hold(new ItemStack(Items.WATER_BUCKET));
        bot.click(helper, heater, Direction.NORTH);
        expect(helper, bot.held().is(Items.BUCKET), "the bucket comes back, held " + bot.held());
        helper.assertBlockPresent(Blocks.AIR, heater.north());

        stove.advanceSecond();
        double before = gauge.humidity();
        gauge.simulate(1.0);
        expect(helper, gauge.humidity() > before + 5, "1750 g of water steam the room up: " + before + " -> " + gauge.humidity());
        double core = stove.coreTemperature();
        expect(helper, core < 390, "and cool the stove: " + core);

        // An empty ladle throws nothing; a heater without a stove says so.
        LadleItem.setWater(ladle, 0);
        bot.hold(ladle);
        bot.click(helper, heater, Direction.NORTH);
        expect(helper, Math.abs(stove.coreTemperature() - core) < 1e-6, "an empty ladle does nothing");
        bot.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void fillTheLadleEverywhere(GameTestHelper helper) {
        // Water source in a pit, a cauldron, and a hot tank in the flue.
        helper.setBlock(new BlockPos(6, 1, 6), Blocks.STONE);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            helper.setBlock(new BlockPos(6, 2, 6).relative(d), Blocks.STONE);
        }
        helper.setBlock(new BlockPos(6, 2, 6), Blocks.WATER);
        Bot bot = Bot.join(helper, new BlockPos(6, 3, 7));
        ItemStack ladle = new ItemStack(ModItems.LADLE.get());
        bot.hold(ladle);
        bot.lookAt(helper.absolutePos(new BlockPos(6, 2, 6)));
        bot.use();
        expect(helper, LadleItem.water(bot.held()) == LadleItem.CAPACITY, "scooped from a source: " + LadleItem.water(bot.held()));
        helper.assertBlockPresent(Blocks.WATER, new BlockPos(6, 2, 6));

        BlockPos cauldron = new BlockPos(2, 2, 7);
        helper.setBlock(cauldron, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        LadleItem.setWater(ladle, 0);
        bot.teleport(helper, cauldron.north(), 0);
        bot.hold(ladle);
        bot.click(helper, cauldron, Direction.NORTH);
        expect(helper, LadleItem.water(bot.held()) == 1, "the cauldron fills the ladle, got " + LadleItem.water(bot.held()));
        expect(helper, helper.getBlockState(cauldron).getValue(LayeredCauldronBlock.LEVEL) == 2, "the cauldron goes down a level");

        stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        BlockPos tankPos = FIREBOX.above(2);
        helper.setBlock(tankPos, ModBlocks.WATER_TANK.get());
        StovePartBlockEntity tank = helper.getBlockEntity(tankPos);
        bot.teleport(helper, FIREBOX.north(), 0);
        LadleItem.setWater(ladle, 0);
        bot.click(helper, tankPos, Direction.NORTH);
        expect(helper, LadleItem.water(bot.held()) == 0 && bot.actionBar.contains("empty"), "an empty tank says so: " + bot.actionBar);
        bot.hold(new ItemStack(Items.WATER_BUCKET));
        bot.click(helper, tankPos, Direction.NORTH);
        expect(helper, tank.waterAmount() == 1000 && bot.held().is(Items.BUCKET), "a bucket fills the tank: " + tank.waterAmount());
        for (int i = 0; i < 200; i++) {
            tank.heatWater(true, 14, 1.0);
        }
        expect(helper, tank.hotWater(), "the flue heats the tank");
        for (int i = 1; i <= 8; i++) {
            LadleItem.setWater(ladle, 0);
            bot.hold(ladle);
            bot.click(helper, tankPos, Direction.NORTH);
            expect(helper, LadleItem.water(ladle) == 1 && LadleItem.isHot(ladle) && tank.waterAmount() == 1000 - 125 * i, "eight hot portions from one bucket: "
                    + i + ". " + LadleItem.water(ladle) + ", hot " + LadleItem.isHot(ladle) + ", left " + tank.waterAmount());
        }
        // A ladle from an old world, when it held eight portions, holds one now.
        ladle.set(ModComponents.LADLE_WATER.get(), 8);
        expect(helper, LadleItem.water(ladle) == 1, "an old ladle: " + LadleItem.water(ladle));
        bot.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void bucketsIntoBoilerAndGenerator(GameTestHelper helper) {
        stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.BOILER.get(), false);
        BlockPos boilerPos = FIREBOX.above();
        StovePartBlockEntity boiler = helper.getBlockEntity(boilerPos);
        Bot bot = Bot.join(helper, FIREBOX.north());
        for (int i = 1; i <= 9; i++) {
            bot.hold(new ItemStack(Items.WATER_BUCKET));
            bot.click(helper, boilerPos, Direction.NORTH);
            boolean fits = i <= 8;
            expect(helper, boiler.waterAmount() == Math.min(8, i) * 1000 && bot.held().is(fits ? Items.BUCKET : Items.WATER_BUCKET),
                    "bucket " + i + ": " + boiler.waterAmount() + " mB, held " + bot.held());
        }
        helper.assertBlockPresent(Blocks.AIR, boilerPos.north());
        bot.hold(new ItemStack(Items.BUCKET));
        bot.click(helper, boilerPos, Direction.NORTH);
        expect(helper, boiler.waterAmount() == 7000 && bot.count(Items.WATER_BUCKET) == 1, "and out again");
        bot.hold(new ItemStack(Items.LAVA_BUCKET));
        bot.click(helper, boilerPos, Direction.NORTH);
        expect(helper, bot.held().is(Items.LAVA_BUCKET) && boiler.waterAmount() == 7000, "no lava in the boiler");
        helper.assertBlockPresent(Blocks.AIR, boilerPos.north());

        BlockPos generatorPos = new BlockPos(7, 2, 3);
        helper.setBlock(generatorPos, ModBlocks.STEAM_GENERATOR.get());
        ApplianceBlockEntity generator = helper.getBlockEntity(generatorPos);
        bot.teleport(helper, generatorPos.north(), 0);
        bot.hold(new ItemStack(Items.WATER_BUCKET));
        bot.click(helper, generatorPos, Direction.NORTH);
        expect(helper, generator.tank().getFluidAmount() == 1000 && bot.held().is(Items.BUCKET), "the generator drinks a bucket");
        bot.hold(new ItemStack(Items.STICK));
        bot.click(helper, generatorPos, Direction.NORTH);
        expect(helper, bot.actionBar.contains("1.0"), "and tells how much it has: " + bot.actionBar);

        // The lounger is no vessel: a bucket in hand must not vanish into it.
        BlockPos loungerPos = new BlockPos(7, 2, 6);
        helper.setBlock(loungerPos, ModBlocks.WARM_LOUNGER.get());
        bot.teleport(helper, loungerPos.north(), 0);
        bot.hold(new ItemStack(Items.STICK));
        bot.click(helper, loungerPos, Direction.NORTH);
        expect(helper, bot.actionBar.contains("ounger"), "the lounger reports: " + bot.actionBar);
        bot.leave();
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ switches and instruments

    @GameTest(template = EMPTY)
    public static void clickDamperAndVent(GameTestHelper helper) {
        stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        BlockPos damper = FIREBOX.above(2);
        helper.setBlock(damper, ModBlocks.DAMPER.get());
        BlockPos vent = new BlockPos(7, 3, 3);
        helper.setBlock(vent, ModBlocks.SMOKE_VENT.get());
        Bot bot = Bot.join(helper, FIREBOX.north());
        // With something in hand too: a player holding a log still wants to turn the damper.
        for (ItemStack held : new ItemStack[]{ItemStack.EMPTY, new ItemStack(Items.OAK_LOG), LadleItem.filled(ModItems.LADLE.get())}) {
            bot.hold(held);
            boolean open = helper.getBlockState(damper).getValue(StovePartBlock.ACTIVE);
            bot.click(helper, damper, Direction.NORTH);
            expect(helper, helper.getBlockState(damper).getValue(StovePartBlock.ACTIVE) != open, "the damper turns, holding " + held);
            boolean ventOpen = helper.getBlockState(vent).getValue(SmokeVentBlock.OPEN);
            bot.click(helper, vent, Direction.NORTH);
            expect(helper, helper.getBlockState(vent).getValue(SmokeVentBlock.OPEN) != ventOpen, "the vent slides, holding " + held);
        }
        bot.leave();
        helper.succeed();
    }

    /** What the gauge has to say in every state of a room, and the status lines: no exceptions, no untranslated keys, nothing in the chat. */
    @GameTest(template = EMPTY)
    public static void cluesAreTranslated(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        Bot bot = atStove(helper);
        tap(helper, bot, gauge, "an empty room");
        for (Block firebox : new Block[]{ModBlocks.STEEL_FIREBOX.get(), ModBlocks.BRICK_FIREBOX.get(), ModBlocks.HEATING_ELEMENT.get()}) {
            for (Block chamber : new Block[]{null, ModBlocks.CLOSED_HEATER.get(), ModBlocks.OPEN_HEATER.get(), ModBlocks.BOILER.get()}) {
                helper.setBlock(FIREBOX.above(), Blocks.AIR);
                StoveBlockEntity stove = stove(helper, firebox, true, chamber, false);
                stove.setFuel(100);
                gauge.rescan();
                for (double[] climate : new double[][]{{20, 40, 0}, {45, 95, 0}, {70, 55, 0}, {95, 10, 0}, {95, 60, 70}, {140, 5, 100}}) {
                    assess(gauge, climate[0], climate[1], climate[2]);
                    tap(helper, bot, gauge, "a room");
                }
                bot.hold(ItemStack.EMPTY);
                bot.click(helper, FIREBOX, Direction.NORTH);
                bot.click(helper, FIREBOX.above(), Direction.NORTH);
                bot.click(helper, FIREBOX.below(), Direction.NORTH);
                checkText(helper, bot);
            }
        }
        helper.setBlock(new BlockPos(1, 3, 3), Blocks.AIR);
        gauge.rescan();
        gauge.reassess();
        tap(helper, bot, gauge, "a room with a hole");
        bot.leave();
        helper.succeed();
    }

    private static void tap(GameTestHelper helper, Bot bot, BathGaugeBlockEntity gauge, String what) {
        bot.hold(ItemStack.EMPTY);
        expect(helper, bot.click(helper, GAUGE, Direction.SOUTH).consumesAction() && bot.chat.isEmpty(), "a tap says nothing in the chat: " + bot.chat);
        List<String> clues = bot.read(gauge.clues(bot.player));
        expect(helper, !clues.isEmpty() && clues.size() <= 10 && clues.stream().noneMatch(String::isBlank), what + ": " + clues);
        bot.chat.addAll(clues);
        checkText(helper, bot);
    }

    private static void checkText(GameTestHelper helper, Bot bot) {
        for (String line : bot.chat) {
            expect(helper, !line.contains("%s") && !line.contains("%1"), "a hole in the text: " + line);
        }
        expect(helper, bot.untranslated.isEmpty(), "untranslated: " + bot.untranslated);
        bot.chat.clear();
    }

    // ------------------------------------------------------------------------------------------------ plunge

    @GameTest(template = EMPTY)
    public static void clickThingsIntoThePlunge(GameTestHelper helper) {
        BlockPos thermometer = basin(helper, 5, 5, ModBlocks.PLUNGE_WALL_WOOD.get());
        fill(helper, 5, 5, true);
        PlungeControllerBlockEntity plunge = helper.getBlockEntity(thermometer);
        plunge.rescan();
        plunge.setTemperature(20);
        Bot bot = Bot.join(helper, thermometer.west());
        for (Item cold : new Item[]{Items.SNOWBALL, Items.SNOW_BLOCK, Items.ICE, Items.PACKED_ICE, Items.POWDER_SNOW_BUCKET}) {
            double before = plunge.temperature();
            bot.hold(new ItemStack(cold));
            bot.click(helper, thermometer, Direction.WEST);
            expect(helper, plunge.temperature() < before, cold + " cools the water: " + before + " -> " + plunge.temperature());
            expect(helper, cold == Items.POWDER_SNOW_BUCKET ? bot.held().is(Items.BUCKET) : bot.held().isEmpty(), cold + " is used up, held " + bot.held());
        }
        for (int i = 0; i < 20; i++) {
            bot.hold(new ItemStack(Items.BLUE_ICE));
            bot.click(helper, thermometer, Direction.WEST);
        }
        expect(helper, plunge.temperature() >= PlungeControllerBlockEntity.MIN_WATER_TEMPERATURE, "water does not go below freezing: " + plunge.temperature());

        bot.hold(new ItemStack(Items.DANDELION, 2));
        bot.click(helper, thermometer, Direction.WEST);
        expect(helper, plunge.hasHerbs() && bot.held().getCount() == 1, "one flower steeps");
        bot.click(helper, thermometer, Direction.WEST);
        expect(helper, bot.held().getCount() == 1, "a second flower is not wasted");
        bot.hold(ItemStack.EMPTY);
        bot.click(helper, thermometer, Direction.WEST);
        expect(helper, bot.chat.isEmpty(), "the thermometer keeps the chat clean: " + bot.chat);
        bot.chat.addAll(bot.read(PlungeClues.of(plunge)));
        expect(helper, !bot.chat.isEmpty(), "but has something to say");
        checkText(helper, bot);

        BlockPos stovePos = new BlockPos(7, 2, 5);
        helper.setBlock(stovePos, ModBlocks.PLUNGE_STOVE.get());
        PlungeStoveBlockEntity stove = helper.getBlockEntity(stovePos);
        bot.teleport(helper, stovePos.east(), 0);
        bot.hold(new ItemStack(Items.OAK_LOG, 16));
        bot.sneak(true);
        bot.click(helper, stovePos, Direction.EAST);
        expect(helper, stove.fuel() == PlungeStoveBlockEntity.MAX_FUEL && bot.held().getCount() == 6, "sneaking loads ten logs: fuel "
                + stove.fuel() + ", held " + bot.held().getCount());
        helper.assertBlockPresent(Blocks.AIR, stovePos.east());
        bot.leave();
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ bath tools

    @GameTest(template = EMPTY)
    public static void broomAndMittKnowTheirBaths(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        BathGaugeBlockEntity gauge = gauge(helper);
        Bot bot = atStove(helper);

        bot.hold(BathBroomItem.soaked(ModItems.BATH_BROOM.get()));
        bot.use();
        expect(helper, bot.held().getDamageValue() == 0, "a broom does nothing in the street");
        checkText(helper, bot);

        assess(gauge, 70, 55, 0);
        BathSessionTracker.visit(bot.player, gauge);
        bot.player.setHealth(10);
        bot.use();
        expect(helper, bot.held().getDamageValue() == 1 && bot.player.getHealth() == 11, "the broom works in a lodge: damage "
                + bot.held().getDamageValue() + ", health " + bot.player.getHealth());
        expect(helper, BathBroomItem.soaked(bot.held()) == BathBroomItem.SOAKED_USES - 1, "and dries a little: " + BathBroomItem.soaked(bot.held()));
        expect(helper, bot.player.getCooldowns().isOnCooldown(ModItems.BATH_BROOM.get()), "and needs a breath");
        bot.use();
        expect(helper, bot.held().getDamageValue() == 1, "no use during the cooldown");
        double withTools = BathSessionTracker.active(bot.player).progress();
        expect(helper, withTools >= 5.0, "one second of steaming plus the broom: " + withTools);

        bot.hold(new ItemStack(ModItems.SCRUB_MITT.get()));
        bot.use();
        expect(helper, bot.held().getDamageValue() == 0, "the mitt is for mist halls");

        // The last use of a broom breaks it without an error.
        ItemStack worn = new ItemStack(ModItems.BATH_BROOM.get());
        worn.setDamageValue(worn.getMaxDamage() - 1);
        bot.player.getCooldowns().removeCooldown(ModItems.BATH_BROOM.get());
        bot.hold(worn);
        bot.use();
        expect(helper, bot.held().isEmpty(), "a worn-out broom breaks, held " + bot.held());

        // In dry heat the broom crumbles and scalds.
        stove(helper, ModBlocks.HEATING_ELEMENT.get(), false, ModBlocks.OPEN_HEATER.get(), true);
        gauge.rescan();
        assess(gauge, 95, 10, 0);
        BathSessionTracker.visit(bot.player, gauge);
        bot.player.getCooldowns().removeCooldown(ModItems.BATH_BROOM.get());
        for (int i = 0; i < 61; i++) {
            bot.tick(); // spawn protection
            helper.getLevel().getServer();
        }
        bot.player.setHealth(10);
        bot.hold(new ItemStack(ModItems.BATH_BROOM.get()));
        bot.use();
        expect(helper, bot.held().getDamageValue() == 8, "a broom dries out in the ember room: " + bot.held().getDamageValue());
        bot.leave();
        helper.succeed();
    }

    /** Creative players keep their items; survival ones pay. */
    @GameTest(template = EMPTY)
    public static void creativeKeepsItems(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        Bot bot = atStove(helper);
        bot.player.setGameMode(GameType.CREATIVE);
        bot.hold(new ItemStack(Items.OAK_LOG, 3));
        bot.click(helper, FIREBOX, Direction.NORTH);
        expect(helper, stove.fuel() > 0 && bot.held().getCount() == 3, "creative logs are free");
        bot.hold(new ItemStack(Items.BASALT, 5));
        bot.sneak(true);
        bot.click(helper, FIREBOX.above(), Direction.NORTH);
        expect(helper, chamber(helper).stoneCount() == 5 && bot.held().getCount() == 5, "creative stones too: "
                + chamber(helper).stoneCount() + " in, " + bot.held().getCount() + " held");
        bot.sneak(false);
        stove.setCoreTemperature(400);
        ItemStack ladle = LadleItem.filled(ModItems.LADLE.get());
        bot.hold(ladle);
        bot.click(helper, FIREBOX.above(), Direction.NORTH);
        expect(helper, LadleItem.water(bot.held()) == 1, "and the ladle never runs dry");
        bot.leave();
        helper.succeed();
    }

    /** With an empty main hand the off hand does the work, as with vanilla blocks. */
    @GameTest(template = EMPTY)
    public static void offhandLadle(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.BASALT, 12), 12);
        stove.setCoreTemperature(400);
        Bot bot = atStove(helper);
        bot.hold(new ItemStack(ModItems.BATH_BROOM.get()));
        bot.player.setItemInHand(InteractionHand.OFF_HAND, LadleItem.filled(ModItems.LADLE.get()));
        bot.click(helper, FIREBOX.above(), Direction.NORTH);
        int left = LadleItem.water(bot.player.getOffhandItem());
        expect(helper, left == 0, "broom in the main hand, ladle in the other: the ladle should throw, left " + left);
        bot.leave();
        helper.succeed();
    }

    /** Sneaking still builds: only stoves and heaters want the click, and only for what goes into them. */
    @GameTest(template = EMPTY)
    public static void sneakingStillBuilds(GameTestHelper helper) {
        stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        BlockPos cladding = FIREBOX.east();
        helper.setBlock(cladding, ModBlocks.STOVE_CLADDING.get());
        Bot bot = Bot.join(helper, FIREBOX.north(2));
        bot.sneak(true);
        for (BlockPos target : new BlockPos[]{cladding, FIREBOX, FIREBOX.above(), FIREBOX.below()}) {
            Item item = target.equals(cladding) ? Items.OAK_PLANKS : Items.GLASS;
            bot.hold(new ItemStack(item, 2));
            bot.click(helper, target, Direction.NORTH);
            expect(helper, bot.held().getCount() == 1, "a block is placed against " + helper.getBlockState(target) + ", held " + bot.held());
            expect(helper, !helper.getBlockState(target.north()).isAir(), "in front of it");
            helper.setBlock(target.north(), Blocks.AIR);
        }
        // A shield in the off hand does not keep the stones in.
        chamber(helper).addStones(new ItemStack(Items.BASALT, 3), 3);
        bot.hold(ItemStack.EMPTY);
        bot.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        bot.click(helper, FIREBOX.above(), Direction.NORTH);
        expect(helper, chamber(helper).stoneCount() == 2, "sneaking with an empty hand and a shield takes a stone out: " + chamber(helper).stoneCount());
        bot.leave();
        helper.succeed();
    }

    /** The gauge hangs on a wall: it needs one to be placed, and falls when the wall goes. */
    @GameTest(template = EMPTY)
    public static void gaugeNeedsAWall(GameTestHelper helper) {
        BlockPos wall = new BlockPos(5, 3, 3);
        helper.setBlock(wall, Blocks.OAK_PLANKS);
        helper.setBlock(wall.below(2), Blocks.STONE);
        Bot bot = Bot.join(helper, new BlockPos(5, 2, 6));
        bot.hold(new ItemStack(ModBlocks.BATH_GAUGE.asItem(), 3));
        bot.click(helper, wall, Direction.SOUTH);
        BlockPos hung = wall.south();
        expect(helper, helper.getBlockState(hung).is(ModBlocks.BATH_GAUGE.get())
                && helper.getBlockState(hung).getValue(BathGaugeBlock.FACING) == Direction.SOUTH, "hung on the wall: " + helper.getBlockState(hung));
        // On the ground, away from any wall, it cannot be placed.
        BlockPos ground = new BlockPos(9, 1, 9);
        helper.setBlock(ground, Blocks.STONE);
        bot.teleport(helper, new BlockPos(9, 2, 7), 0);
        int before = bot.held().getCount();
        bot.click(helper, ground, Direction.UP);
        expect(helper, helper.getBlockState(ground.above()).isAir() && bot.held().getCount() == before, "not in mid-air");

        helper.killAllEntities();
        helper.getLevel().destroyBlock(helper.absolutePos(wall), false);
        expect(helper, helper.getBlockState(hung).isAir(), "without its wall it falls");
        helper.assertItemEntityPresent(ModBlocks.BATH_GAUGE.asItem(), hung, 2.0);
        bot.leave();
        helper.succeed();
    }

    /** A stove taken down in the middle of a fire leaves charcoal, not nothing and not more than went in. */
    @GameTest(template = EMPTY)
    public static void brokenFireboxLeavesCharcoal(GameTestHelper helper) {
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, null, false);
        stove.setFuel(StoveBlockEntity.MAX_FUEL);
        helper.killAllEntities();
        helper.getLevel().destroyBlock(helper.absolutePos(FIREBOX), true);
        int charcoal = 0;
        for (net.minecraft.world.entity.item.ItemEntity item : helper.getEntities(net.minecraft.world.entity.EntityType.ITEM)) {
            charcoal += item.getItem().is(Items.CHARCOAL) ? item.getItem().getCount() : 0;
        }
        expect(helper, charcoal == StoveBlockEntity.MAX_FUEL / (1600 * StoveBlockEntity.FUEL_EFFICIENCY), "charcoal left: " + charcoal);
        helper.succeed();
    }
}
