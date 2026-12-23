package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.assess;
import static com.radar.bathhouse.gametest.TestWorld.expect;
import static com.radar.bathhouse.gametest.TestWorld.gauge;
import static com.radar.bathhouse.gametest.TestWorld.shell;
import static com.radar.bathhouse.gametest.TestWorld.stove;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.Rooms;
import com.radar.bathhouse.item.BathBroomItem;
import com.radar.bathhouse.item.BathToolItem;
import com.radar.bathhouse.item.LadleItem;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModItems;
import com.radar.bathhouse.session.BathSessionTracker;
import com.radar.bathhouse.water.WaterVesselBlock;
import com.radar.bathhouse.water.WaterVesselBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Barrels and basins: water in and out, warming up, soaking brooms. */
@GameTestHolder(Bathhouse.MOD_ID)
@PrefixGameTestTemplate(false)
public class VesselTests {
    private static final BlockPos AT = new BlockPos(3, 2, 3);
    private static final BlockPos STAND = new BlockPos(3, 2, 2);

    private static WaterVesselBlockEntity vessel(GameTestHelper helper, BlockPos pos, WaterVesselBlock block) {
        helper.setBlock(pos, block);
        return helper.getBlockEntity(pos);
    }

    private static int shown(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(WaterVesselBlock.WATER);
    }

    /** One can grab the basin by its long staves, but does not stumble over them. */
    @GameTest(template = EMPTY)
    public static void outlinesFollowTheVessel(GameTestHelper helper) {
        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            BlockState basin = ModBlocks.WOODEN_BASIN.get().defaultBlockState().setValue(WaterVesselBlock.AXIS, axis);
            var outline = basin.getShape(helper.getLevel(), helper.absolutePos(AT));
            expect(helper, outline.bounds().maxY == 11.5 / 16, "up to the grips: " + outline.bounds());
            expect(helper, basin.getCollisionShape(helper.getLevel(), helper.absolutePos(AT)).bounds().maxY == 7.0 / 16, "low enough to step over");
            boolean grip = !Shapes.joinIsNotEmpty(outline, axis == Direction.Axis.X ? Block.box(1, 7, 5, 2.5, 11.5, 11) : Block.box(5, 7, 1, 11, 11.5, 2.5), BooleanOp.ONLY_SECOND);
            expect(helper, grip, "the grips are at the ends of its axis " + axis);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void bucketsBottlesAndLadles(GameTestHelper helper) {
        helper.setBlock(AT.below(), Blocks.STONE);
        Bot bot = Bot.join(helper, STAND);
        for (WaterVesselBlock block : List.of(ModBlocks.WATER_BARREL.get(), ModBlocks.WOODEN_BASIN.get(), ModBlocks.COPPER_BASIN.get())) {
            String name = block.type().getSerializedName();
            helper.setBlock(AT, Blocks.AIR);
            WaterVesselBlockEntity vessel = vessel(helper, AT, block);
            int buckets = block.type().capacity() / 1000;
            for (int i = 1; i <= buckets; i++) {
                bot.hold(new ItemStack(Items.WATER_BUCKET));
                bot.click(helper, AT, Direction.NORTH);
                expect(helper, vessel.waterAmount() == 1000 * i && bot.held().is(Items.BUCKET), name + ": bucket " + i + " in, " + vessel.waterAmount());
            }
            expect(helper, shown(helper, AT) == WaterVesselBlock.FULL && vessel.comparatorSignal() == 15, name + " is full: level " + shown(helper, AT));
            bot.hold(new ItemStack(Items.WATER_BUCKET));
            bot.click(helper, AT, Direction.NORTH);
            expect(helper, bot.held().is(Items.WATER_BUCKET) && helper.getBlockState(AT.north()).isAir(), name + " takes no more, and no water is spilt");
            expect(helper, bot.actionBar.contains(buckets + ".0/" + buckets), name + " says how full it is: " + bot.actionBar);

            // The ladle draws a portion and pours it back.
            bot.hold(new ItemStack(ModItems.LADLE.get()));
            bot.click(helper, AT, Direction.NORTH);
            expect(helper, LadleItem.water(bot.held()) == 1 && !LadleItem.isHot(bot.held()) && vessel.waterAmount() == 1000 * buckets - 125,
                    name + ": one cold portion drawn, left " + vessel.waterAmount());
            bot.click(helper, AT, Direction.NORTH);
            expect(helper, LadleItem.water(bot.held()) == 0 && vessel.waterAmount() == 1000 * buckets, name + ": and poured back");

            // Bottles.
            bot.hold(new ItemStack(Items.GLASS_BOTTLE));
            bot.click(helper, AT, Direction.NORTH);
            expect(helper, bot.held().is(Items.POTION) && vessel.waterAmount() == 1000 * buckets - 250, name + ": a bottle of water, held " + bot.held());
            bot.click(helper, AT, Direction.NORTH);
            expect(helper, bot.held().is(Items.GLASS_BOTTLE) && vessel.waterAmount() == 1000 * buckets, name + ": and back, held " + bot.held());

            // Empty it with a bucket.
            for (int i = buckets - 1; i >= 0; i--) {
                bot.hold(new ItemStack(Items.BUCKET));
                bot.click(helper, AT, Direction.NORTH);
                expect(helper, vessel.waterAmount() == 1000 * i && bot.held().is(Items.WATER_BUCKET), name + ": bucket out, left " + vessel.waterAmount());
            }
            expect(helper, shown(helper, AT) == 0 && vessel.comparatorSignal() == 0, name + " is empty");
            bot.hold(new ItemStack(ModItems.LADLE.get()));
            bot.click(helper, AT, Direction.NORTH);
            expect(helper, LadleItem.water(bot.held()) == 0 && bot.actionBar.contains("empty"), name + " says it is empty: " + bot.actionBar);

            // Pipes of other mods, and only water.
            IFluidHandler pipe = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(AT), Direction.DOWN);
            expect(helper, pipe != null && pipe.fill(new FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 500), IFluidHandler.FluidAction.EXECUTE) == 0
                    && pipe.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE) == 500, name + ": pipes bring water only");
            expect(helper, shown(helper, AT) > 0, name + ": and one sees it");
        }
        expect(helper, bot.untranslated.isEmpty(), "texts are missing: " + bot.untranslated);
        bot.leave();
        helper.succeed();
    }

    /** Lava does not end up in the room by a slip of the hand. */
    @GameTest(template = EMPTY)
    public static void noLavaNextToTheBasin(GameTestHelper helper) {
        helper.setBlock(AT.below(), Blocks.STONE);
        WaterVesselBlockEntity vessel = vessel(helper, AT, ModBlocks.WOODEN_BASIN.get());
        Bot bot = Bot.join(helper, STAND);
        bot.hold(new ItemStack(Items.LAVA_BUCKET));
        bot.click(helper, AT, Direction.NORTH);
        expect(helper, bot.held().is(Items.LAVA_BUCKET) && vessel.waterAmount() == 0 && helper.getBlockState(AT.north()).isAir(), "lava stays in its bucket");
        bot.leave();
        helper.succeed();
    }

    /** In a steam room the water warms up: copper first, the big barrel last; a ladle of it is hot then. */
    @GameTest(template = EMPTY)
    public static void waterWarmsUpInTheRoom(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        BlockPos[] at = {new BlockPos(2, 2, 2), new BlockPos(3, 2, 2), new BlockPos(2, 2, 3)};
        WaterVesselBlockEntity copper = vessel(helper, at[0], ModBlocks.COPPER_BASIN.get());
        WaterVesselBlockEntity wood = vessel(helper, at[1], ModBlocks.WOODEN_BASIN.get());
        WaterVesselBlockEntity barrel = vessel(helper, at[2], ModBlocks.WATER_BARREL.get());
        BathGaugeBlockEntity gauge = gauge(helper);
        helper.runAfterDelay(2, () -> { // a new gauge joins the list of rooms with its first tick
            expect(helper, gauge.scan() != null && gauge.scan().enclosed(), "basins and barrels do not open the room");
            // 27 blocks, less the stove (2), the barrel and the chimney; the basins take no room.
            expect(helper, gauge.scan().volume() == 23, "basins take no room and the barrel does: " + gauge.scan().volume());
            for (BlockPos pos : at) {
                expect(helper, Rooms.at(helper.getLevel(), helper.absolutePos(pos)) == gauge, "the vessel at " + pos + " is in the room");
            }
            expect(helper, Rooms.at(helper.getLevel(), helper.absolutePos(new BlockPos(7, 2, 7))) == null, "outside there is no room");

            for (WaterVesselBlockEntity vessel : List.of(copper, wood, barrel)) {
                vessel.pourIn(1000, false);
                expect(helper, vessel.temperature() >= 4 && vessel.temperature() <= 15 && !vessel.isHot(), "fresh water is cold: " + vessel.temperature());
            }
            int[] hotAfter = new int[3];
            WaterVesselBlockEntity[] vessels = {copper, wood, barrel};
            for (int second = 1; second <= 900; second++) {
                gauge.setClimate(72, 50, 0);
                for (int i = 0; i < 3; i++) {
                    vessels[i].advanceSecond();
                    if (hotAfter[i] == 0 && vessels[i].isHot()) {
                        hotAfter[i] = second;
                    }
                }
            }
            expect(helper, hotAfter[0] > 10 && hotAfter[0] < 60 && hotAfter[1] > hotAfter[0] && hotAfter[1] < 120 && hotAfter[2] > hotAfter[1] && hotAfter[2] < 300,
                    "seconds until hot, copper, wood, barrel: " + java.util.Arrays.toString(hotAfter));
            expect(helper, Math.abs(copper.temperature() - 72) < 2, "in the end it is as warm as the air: " + copper.temperature());
            expect(helper, helper.getBlockState(at[0]).getValue(WaterVesselBlock.HOT), "one sees that it is hot");

            Bot bot = Bot.join(helper, new BlockPos(2, 3, 4));
            bot.hold(new ItemStack(ModItems.LADLE.get()));
            bot.click(helper, at[0], Direction.UP);
            expect(helper, LadleItem.water(bot.held()) == 1 && LadleItem.isHot(bot.held()), "a ladle of hot water");

            // Cold water cools it down.
            double before = copper.temperature();
            copper.pourIn(1000, false);
            expect(helper, copper.temperature() < before - 20, "cold water mixes with hot: " + before + " -> " + copper.temperature());
            bot.leave();
            helper.succeed();
        });
    }

    /** Sixty seconds in cold water, twenty in hot; half the time makes it half as wet. */
    @GameTest(template = EMPTY)
    public static void soakABroom(GameTestHelper helper) {
        helper.setBlock(AT.below(), Blocks.STONE);
        Bot bot = Bot.join(helper, STAND);
        for (WaterVesselBlock block : List.of(ModBlocks.WATER_BARREL.get(), ModBlocks.WOODEN_BASIN.get(), ModBlocks.COPPER_BASIN.get())) {
            String name = block.type().getSerializedName();
            helper.setBlock(AT, Blocks.AIR);
            WaterVesselBlockEntity vessel = vessel(helper, AT, block);
            ItemStack broom = new ItemStack(ModItems.BATH_BROOM.get());
            broom.setDamageValue(7);
            bot.hold(broom);
            bot.click(helper, AT, Direction.NORTH);
            expect(helper, bot.held().isEmpty() && helper.getBlockState(AT).getValue(WaterVesselBlock.BROOM), name + ": the broom is in");
            for (int i = 0; i < 100; i++) {
                vessel.advanceSecond();
            }
            expect(helper, vessel.soaked() == 0.0, name + ": without water nothing soaks");

            vessel.pourIn(1000, false);
            int seconds = 0;
            while (vessel.soaked() < 1.0 && seconds < 200) {
                vessel.setTemperature(10);
                vessel.advanceSecond();
                seconds++;
            }
            expect(helper, Math.abs(seconds - WaterVesselBlockEntity.SOAK_SECONDS) <= 1, name + ": a minute in cold water, took " + seconds);

            // Another broom does not fit; an empty hand takes the first one out, even with a ladle in the other hand.
            bot.hold(new ItemStack(ModItems.BATH_BROOM.get()));
            bot.click(helper, AT, Direction.NORTH);
            expect(helper, bot.held().getCount() == 1 && bot.actionBar.contains("soaked"), name + ": one broom at a time: " + bot.actionBar);
            bot.hold(ItemStack.EMPTY);
            bot.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.LADLE.get()));
            bot.click(helper, AT, Direction.NORTH);
            expect(helper, bot.held().is(ModItems.BATH_BROOM.get()) && BathBroomItem.soaked(bot.held()) == BathBroomItem.SOAKED_USES
                    && bot.held().getDamageValue() == 7, name + ": out comes the same broom, soaked: " + bot.held() + " " + BathBroomItem.soaked(bot.held()));
            expect(helper, LadleItem.water(bot.player.getOffhandItem()) == 0 && !helper.getBlockState(AT).getValue(WaterVesselBlock.BROOM), name + ": the ladle did nothing");
            bot.player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

            // Hot water: a third of the time. Taken out halfway, it is good for half of the strokes.
            bot.hold(new ItemStack(ModItems.BATH_BROOM.get()));
            bot.click(helper, AT, Direction.NORTH);
            for (int i = 0; i < WaterVesselBlockEntity.SOAK_SECONDS_HOT / 2; i++) {
                vessel.setTemperature(60);
                vessel.advanceSecond();
            }
            bot.hold(ItemStack.EMPTY);
            bot.click(helper, AT, Direction.NORTH);
            expect(helper, BathBroomItem.soaked(bot.held()) == BathBroomItem.SOAKED_USES / 2, name + ": half soaked: " + BathBroomItem.soaked(bot.held()));

            // Back in: it goes on from there. Broken with the broom in it, the vessel gives it back.
            bot.click(helper, AT, Direction.NORTH);
            for (int i = 0; i < WaterVesselBlockEntity.SOAK_SECONDS_HOT / 2; i++) {
                vessel.setTemperature(60);
                vessel.advanceSecond();
            }
            expect(helper, vessel.soaked() >= 0.999, name + ": the second half: " + vessel.soaked());
            bot.player.gameMode.destroyBlock(helper.absolutePos(AT));
            List<ItemEntity> drops = helper.getEntities(EntityType.ITEM, AT, 3.0);
            expect(helper, drops.stream().anyMatch(d -> d.getItem().is(ModItems.BATH_BROOM.get()) && BathBroomItem.soaked(d.getItem()) == BathBroomItem.SOAKED_USES),
                    name + " drops the broom");
            expect(helper, drops.stream().anyMatch(d -> d.getItem().is(block.asItem())), name + " drops itself");
            drops.forEach(ItemEntity::discard);
        }
        expect(helper, bot.untranslated.isEmpty(), "texts are missing: " + bot.untranslated);
        bot.leave();
        helper.succeed();
    }

    /** A dry broom hardly helps, wears out faster and says what is wrong; a soaked one dries with every stroke. */
    @GameTest(template = EMPTY)
    public static void dryBroomsAreNoGood(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        BathGaugeBlockEntity gauge = gauge(helper);
        Bot bot = Bot.join(helper, new BlockPos(2, 2, 2));
        assess(gauge, 70, 55, 0);
        BathSessionTracker.visit(bot.player, gauge);
        bot.player.setHealth(10);

        double before = BathSessionTracker.active(bot.player).progress();
        bot.hold(new ItemStack(ModItems.BATH_BROOM.get()));
        bot.use();
        double gained = BathSessionTracker.active(bot.player).progress() - before;
        expect(helper, Math.abs(gained - BathToolItem.POOR_PROGRESS) < 1e-6 && bot.player.getHealth() == 10, "a dry broom does little: " + gained);
        expect(helper, bot.held().getDamageValue() == 2 && bot.actionBar.contains("dry"), "wears out faster and says so: " + bot.held().getDamageValue()
                + ", " + bot.actionBar);
        expect(helper, BathSessionTracker.active(bot.player).toolUses() == 0, "and is no ritual");

        ItemStack broom = BathBroomItem.soaked(ModItems.BATH_BROOM.get());
        bot.hold(broom);
        for (int stroke = 1; stroke <= BathBroomItem.SOAKED_USES + 1; stroke++) {
            bot.player.getCooldowns().removeCooldown(ModItems.BATH_BROOM.get());
            bot.use();
            expect(helper, BathBroomItem.soaked(bot.held()) == Math.max(0, BathBroomItem.SOAKED_USES - stroke), "stroke " + stroke + " leaves "
                    + BathBroomItem.soaked(bot.held()));
        }
        expect(helper, bot.actionBar.contains("dry"), "the thirteenth stroke is dry: " + bot.actionBar);
        expect(helper, BathSessionTracker.active(bot.player).toolUses() == BathBroomItem.SOAKED_USES, "twelve count for the ritual");
        expect(helper, bot.untranslated.isEmpty(), "texts are missing: " + bot.untranslated);
        bot.leave();
        helper.succeed();
    }

    /** Rain fills an open barrel, snow does not; water, temperature and the broom survive saving. */
    @GameTest(template = EMPTY)
    public static void rainAndSaving(GameTestHelper helper) {
        WaterVesselBlockEntity barrel = vessel(helper, AT, ModBlocks.WATER_BARREL.get());
        BlockPos abs = helper.absolutePos(AT);
        BlockState state = helper.getBlockState(AT);
        for (int i = 0; i < 200; i++) {
            state.getBlock().handlePrecipitation(state, helper.getLevel(), abs, Biome.Precipitation.SNOW);
        }
        expect(helper, barrel.waterAmount() == 0, "snow brings no water");
        for (int i = 0; i < 2000; i++) {
            state.getBlock().handlePrecipitation(state, helper.getLevel(), abs, Biome.Precipitation.RAIN);
        }
        expect(helper, barrel.waterAmount() == 8000 && shown(helper, AT) == WaterVesselBlock.FULL, "rain fills it to the rim: " + barrel.waterAmount());

        barrel.setTemperature(55);
        barrel.putBroom(new ItemStack(ModItems.BATH_BROOM.get()));
        for (int i = 0; i < 10; i++) {
            barrel.advanceSecond();
        }
        CompoundTag saved = barrel.saveWithFullMetadata(helper.getLevel().registryAccess());
        BlockPos copyPos = AT.east(2);
        WaterVesselBlockEntity copy = vessel(helper, copyPos, ModBlocks.WATER_BARREL.get());
        copy.loadWithComponents(saved, helper.getLevel().registryAccess());
        expect(helper, copy.waterAmount() == 8000 && Math.abs(copy.temperature() - barrel.temperature()) < 1e-9
                && Math.abs(copy.soaked() - barrel.soaked()) < 1e-9 && copy.soaked() > 0.4 && copy.broom().is(ModItems.BATH_BROOM.get()),
                "saved and loaded: " + copy.waterAmount() + " mB, " + copy.temperature() + " C, soaked " + copy.soaked());
        helper.succeed();
    }
}
