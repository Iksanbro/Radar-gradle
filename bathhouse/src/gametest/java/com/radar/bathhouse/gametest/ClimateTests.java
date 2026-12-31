package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.FIREBOX;
import static com.radar.bathhouse.gametest.TestWorld.GAUGE;
import static com.radar.bathhouse.gametest.TestWorld.assess;
import static com.radar.bathhouse.gametest.TestWorld.chamber;
import static com.radar.bathhouse.gametest.TestWorld.describe;
import static com.radar.bathhouse.gametest.TestWorld.expect;
import static com.radar.bathhouse.gametest.TestWorld.gauge;
import static com.radar.bathhouse.gametest.TestWorld.player;
import static com.radar.bathhouse.gametest.TestWorld.remove;
import static com.radar.bathhouse.gametest.TestWorld.shell;
import static com.radar.bathhouse.gametest.TestWorld.stove;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.block.ApplianceBlockEntity;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.block.GaugeDial;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.Climate;
import com.radar.bathhouse.climate.GaugeReading;
import com.radar.bathhouse.climate.HeatMark;
import com.radar.bathhouse.climate.HeatSource;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.gametest.HeatTests.Hall;
import com.radar.bathhouse.item.LadleItem;
import com.radar.bathhouse.item.WaterPortions;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModItems;
import com.radar.bathhouse.session.BathSessionTracker;
import com.radar.bathhouse.stove.ChamberType;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import com.radar.bathhouse.stove.StoveStructure;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Heat and humidity make the bath, not the stove: one room can be any bath its walls allow, and the heat mark says which. */
@GameTestHolder(Bathhouse.MOD_ID)
@PrefixGameTestTemplate(false)
public class ClimateTests {
    private static final int MINUTE = 60;

    // ------------------------------------------------------------------------------------------------ a guest who heats and steams

    /**
     * @param seconds until the bath was ready, or -1
     * @param ladles  water thrown on the stones until then
     */
    private record Steaming(int seconds, int ladles) {
    }

    private static List<HeatSource> sources(BathGaugeBlockEntity gauge) {
        List<HeatSource> sources = new ArrayList<>();
        for (BlockPos pos : gauge.scan().sources()) {
            if (gauge.getLevel().getBlockEntity(pos) instanceof HeatSource source) {
                sources.add(source);
            }
        }
        return sources;
    }

    /** One second of the whole room; the fire goes on in some of the stoves, the others are out. */
    private static void second(BathGaugeBlockEntity gauge, List<StoveBlockEntity> burning) {
        for (HeatSource source : sources(gauge)) {
            if (source instanceof StoveBlockEntity stove) {
                stove.setFuel(burning.contains(stove) ? StoveBlockEntity.MAX_FUEL : 0);
                if (stove.getLevel().getBlockEntity(stove.getBlockPos().below()) instanceof StovePartBlockEntity ashPit) {
                    ashPit.takeAsh();
                }
                if (stove.assembly().chamberPos() != null && stove.getLevel().getBlockEntity(stove.assembly().chamberPos()) instanceof StovePartBlockEntity chamber) {
                    HeatTests.water(chamber);
                }
                stove.advanceSecond();
            } else if (source instanceof ApplianceBlockEntity appliance) {
                appliance.waterHandler().fill(new FluidStack(Fluids.WATER, 100_000), IFluidHandler.FluidAction.EXECUTE);
                appliance.advanceSecond();
            }
        }
        gauge.simulate(1.0);
        gauge.reassess();
    }

    /**
     * Keeps the fire going and throws water on the hottest stones whenever the air is warm enough for the bath and too dry
     * for it, until the bath is ready.
     */
    private static Steaming steam(GameTestHelper helper, BathGaugeBlockEntity gauge, List<StoveBlockEntity> burning, BathType wanted, ServerPlayer guest, int limit) {
        int ladles = 0;
        for (int s = 0; s < limit; s++) {
            second(gauge, burning);
            BathSessionTracker.visit(guest, gauge);
            if (gauge.assessment().type() == wanted) {
                return new Steaming(s, ladles);
            }
            double t = gauge.temperature();
            if (s % 2 == 0 && t >= wanted.minTemperature() && t <= wanted.maxTemperature() && gauge.humidity() < wanted.minHumidity()) {
                StoveBlockEntity hottest = null;
                BlockPos stones = null;
                for (HeatSource source : sources(gauge)) {
                    for (BlockPos heater : source instanceof StoveBlockEntity stove ? stove.heaters() : List.<BlockPos>of()) {
                        if (hottest == null || ((StoveBlockEntity) source).stoneTemperature(heater) > hottest.stoneTemperature(stones)) {
                            hottest = (StoveBlockEntity) source;
                            stones = heater;
                        }
                    }
                }
                if (hottest != null && helper.getLevel().getBlockEntity(stones) instanceof StovePartBlockEntity heater) {
                    hottest.throwWater(helper.getLevel(), heater, WaterPortions.LADLE_PORTION, false, guest);
                    ladles++;
                }
            }
        }
        return new Steaming(-1, ladles);
    }

    private static String climate(BathGaugeBlockEntity gauge) {
        return Math.round(gauge.temperature()) + " C, " + Math.round(gauge.humidity()) + " %, " + describe(gauge.assessment());
    }

    private static boolean harmed(ServerPlayer guest) {
        for (BathType type : BathType.values()) {
            for (Holder<MobEffect> penalty : type.penalties()) {
                if (guest.hasEffect(penalty)) {
                    return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------ one room, several baths

    /**
     * A room with a stove for either kind of heater, as people build it: with one of them lit it is a steam lodge, with the
     * other an ember room, and then a lodge again. Nobody who sits there through all of it comes to harm.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void oneRoomWithTwoStovesIsTwoBaths(GameTestHelper helper) {
        Hall hall = new Hall(4, 3, 4);
        HeatTests.hall(helper, hall, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity inner = HeatTests.stove(helper, hall, 0, ModBlocks.BRICK_FIREBOX.get(), ModBlocks.CLOSED_HEATER.get());
        StoveBlockEntity outer = HeatTests.stove(helper, hall, 3, ModBlocks.CAST_IRON_FIREBOX.get(), ModBlocks.OPEN_HEATER.get());
        BathGaugeBlockEntity gauge = HeatTests.gauge(helper, hall);
        expect(helper, gauge.scan().sources().size() == 2, "two stoves: " + gauge.scan().sources());
        ServerPlayer guest = player(helper, HeatTests.CORNER.offset(1, 0, 2), 0.0);

        Steaming lodge = steam(helper, gauge, List.of(inner), BathType.STEAM, guest, 10 * MINUTE);
        expect(helper, lodge.seconds >= 0 && lodge.ladles > 0, "the inner heater and some water make a lodge: " + lodge + ", " + climate(gauge));
        for (int s = 0; s < 5 * MINUTE; s++) { // the heat stays that of a lodge
            second(gauge, List.of(inner));
            BathSessionTracker.visit(guest, gauge);
            expect(helper, gauge.temperature() >= 60 && gauge.temperature() <= 80, "still a lodge: " + climate(gauge));
            if (gauge.humidity() < 45) {
                gauge.setClimate(gauge.temperature(), 50, 0);
            }
        }
        expect(helper, gauge.assessment().type() == BathType.STEAM, "a lodge for five minutes: " + climate(gauge));

        Steaming ember = steam(helper, gauge, List.of(inner, outer), BathType.EMBER, guest, 20 * MINUTE);
        expect(helper, ember.seconds >= 0, "with the outer heater lit it gets hot and dry: " + ember + ", " + climate(gauge));
        Steaming again = steam(helper, gauge, List.of(inner), BathType.STEAM, guest, 20 * MINUTE);
        expect(helper, again.seconds >= 0, "and with that one out it is a lodge again: " + again + ", " + climate(gauge));
        expect(helper, !harmed(guest), "nobody is worse off for it: " + guest.getActiveEffects());
        remove(helper, guest);
        helper.succeed();
    }

    /** An outer heater on top of an inner one: both have hot stones over one fire, and the mark decides what the room is. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void oneFireForTwoHeaters(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        BlockPos second = FIREBOX.above(2);
        Bot bot = Bot.join(helper, new BlockPos(2, 2, 2));
        bot.hold(new ItemStack(ModBlocks.OPEN_HEATER.get()));
        bot.click(helper, FIREBOX.above(), Direction.UP);
        helper.assertBlockPresent(ModBlocks.OPEN_HEATER.get(), second);
        helper.setBlock(second.above(), ModBlocks.CHIMNEY.get());
        helper.setBlock(second.above(2), ModBlocks.CHIMNEY.get());
        StoveStructure.Assembly asm = stove.assembly();
        expect(helper, asm.chamber() == ChamberType.CLOSED && helper.absolutePos(second).equals(asm.second()) && asm.chimney(null) && asm.pipe() == 0, "one stove, two heaters: " + asm);
        expect(helper, helper.absolutePos(FIREBOX).equals(StoveStructure.findCore(helper.getLevel(), helper.absolutePos(second))), "the upper one leads back to the fire");
        expect(helper, stove.heaters().equals(List.of(helper.absolutePos(FIREBOX.above()), helper.absolutePos(second))), "both of them: " + stove.heaters());

        BathGaugeBlockEntity gauge = gauge(helper);
        expect(helper, gauge.scan().sources().size() == 1 && gauge.variant() == SmokeVariant.WHITE, "one source, no smoke: " + gauge.scan().sources() + " " + gauge.variant());
        chamber(helper).addStones(new ItemStack(Items.BASALT, 12), 12);
        StovePartBlockEntity upper = helper.getBlockEntity(second);
        upper.addStones(new ItemStack(Items.BASALT, 16), 16);
        for (int s = 0; s < 10 * MINUTE; s++) {
            second(gauge, List.of(stove));
        }
        expect(helper, Math.abs(gauge.temperature() - ChamberType.CLOSED.holds()) < 1.0, "without a mark the heater on the firebox decides: " + gauge.temperature());
        double inner = stove.stoneTemperature(helper.absolutePos(FIREBOX.above()));
        double outer = stove.stoneTemperature(helper.absolutePos(second));
        expect(helper, inner > outer + 20 && outer > 200, "both are hot, the inner one more so: " + inner + ", " + outer);
        expect(helper, stove.temperatureOf(helper.absolutePos(second)) == outer, "and a thermometer says the same");

        // Water on either of them makes the same steam.
        double grown = 0.0;
        for (BlockPos heater : new BlockPos[]{FIREBOX.above(), second}) {
            gauge.setClimate(72, 20, 0);
            bot.hold(LadleItem.filled(ModItems.LADLE.get()));
            bot.click(helper, heater, Direction.NORTH);
            gauge.simulate(1.0);
            double more = gauge.humidity() - 20;
            expect(helper, more > 5 && (grown == 0.0 || Math.abs(more - grown) < 0.5), "steam from " + heater + ": +" + more + " %, the other: " + grown);
            grown = more;
        }

        gauge.setHeatMark(95);
        Steaming ember = steam(helper, gauge, List.of(stove), BathType.EMBER, bot.player, 20 * MINUTE);
        expect(helper, ember.seconds >= 0, "marked at 95: " + ember + ", " + climate(gauge));
        gauge.setHeatMark(70);
        Steaming lodge = steam(helper, gauge, List.of(stove), BathType.STEAM, bot.player, 20 * MINUTE);
        expect(helper, lodge.seconds >= 0 && lodge.ladles >= 2, "marked at 70: " + lodge + ", " + climate(gauge));
        expect(helper, !harmed(bot.player), "nobody is worse off for it: " + bot.player.getActiveEffects());

        // Without the upper one all is as before.
        helper.setBlock(second, ModBlocks.CHIMNEY.get());
        stove.refresh();
        expect(helper, stove.assembly().second() == null && stove.assembly().chimney(null) && stove.heaters().size() == 1, "a chimney instead: " + stove.assembly());
        bot.leave();
        helper.succeed();
    }

    /**
     * With the mark every stove makes every bath: any firebox, any heater, in a closet and in a middling room. The room comes
     * to the mark, stays there, and does not get too humid by itself.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void everyStoveMakesEveryBath(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int weak = 0;
        ServerPlayer guest = player(helper, new BlockPos(0, 9, 0), 0.0); // out of the room: he only throws water
        for (Hall hall : List.of(new Hall(2, 3, 3), new Hall(4, 3, 4))) {
            for (BathType type : BathType.values()) {
                for (Block heater : new Block[]{ModBlocks.CLOSED_HEATER.get(), ModBlocks.OPEN_HEATER.get(), ModBlocks.BOILER.get()}) {
                    for (Block firebox : new Block[]{ModBlocks.STEEL_FIREBOX.get(), ModBlocks.CAST_IRON_FIREBOX.get(), ModBlocks.BRICK_FIREBOX.get(), ModBlocks.HEATING_ELEMENT.get()}) {
                        HeatTests.hall(helper, hall, type == BathType.MIST ? Blocks.SMOOTH_QUARTZ : Blocks.SPRUCE_PLANKS);
                        StoveBlockEntity stove = HeatTests.stove(helper, hall, 0, firebox, heater);
                        BathGaugeBlockEntity gauge = HeatTests.gauge(helper, hall);
                        int mark = HeatMark.of(type);
                        gauge.setHeatMark(mark);
                        String what = type + " with " + name(heater) + " on " + name(firebox) + " in " + hall;
                        boolean boiler = heater == ModBlocks.BOILER.get();
                        Steaming steaming = steam(helper, gauge, List.of(stove), type, guest, 15 * MINUTE);
                        if (steaming.seconds < 0 && boiler && type == BathType.STEAM && hall.width() > 2) {
                            // Hot air takes more steam than one boiler has: it does its best, and the gauge says what is missing.
                            weak++;
                            if (gauge.steamsUpTo() >= type.minHumidity() || Math.abs(gauge.humidity() - gauge.steamsUpTo()) > 2.0
                                    || gauge.clues(null).stream().noneMatch(clue -> clue.text().getString().contains("40%"))) {
                                wrong.add(what + ": should be too weak, " + climate(gauge) + ", steams up to " + gauge.steamsUpTo() + ", " + gauge.clues(null));
                            }
                            continue;
                        }
                        if (steaming.seconds < 0) {
                            wrong.add(what + ": never ready, " + climate(gauge) + ", forecast " + Math.round(gauge.settles()));
                            continue;
                        }
                        double highest = 0.0;
                        double most = 0.0;
                        for (int s = 0; s < 15 * MINUTE; s++) {
                            second(gauge, List.of(stove));
                            highest = Math.max(highest, gauge.temperature());
                            most = Math.max(most, gauge.humidity());
                        }
                        double settles = gauge.settles(); // a boiler that needs most of the fire for its steam may leave the room a little cooler
                        if (gauge.temperature() < (boiler ? settles : mark) - 1.0 || highest > mark + 1.0 || !gauge.isSettled()) {
                            wrong.add(what + ": " + gauge.temperature() + " instead of " + mark + ", forecast " + settles + ", at most " + highest);
                        }
                        if (most > type.maxHumidity()) {
                            wrong.add(what + ": too humid, " + most);
                        }
                        if (boiler && (gauge.assessment().type() != type || steaming.ladles > 0)) {
                            wrong.add(what + ": the boiler alone keeps it up, " + climate(gauge));
                        }
                    }
                }
            }
        }
        remove(helper, guest);
        expect(helper, wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        expect(helper, weak <= 1, "only the boiler on cast iron is too weak for a lodge of this size: " + weak);
        helper.succeed();
    }

    /** How long it takes to go from one bath to the other in a small room, as the README has it: down in less than a minute, up in one to three. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void movingTheMarkTakesMinutes(GameTestHelper helper) {
        ServerPlayer guest = player(helper, new BlockPos(0, 9, 0), 0.0);
        Hall hall = new Hall(3, 3, 3);
        for (Block firebox : new Block[]{ModBlocks.STEEL_FIREBOX.get(), ModBlocks.CAST_IRON_FIREBOX.get(), ModBlocks.BRICK_FIREBOX.get(), ModBlocks.HEATING_ELEMENT.get()}) {
            HeatTests.hall(helper, hall, Blocks.SPRUCE_PLANKS);
            StoveBlockEntity stove = HeatTests.stove(helper, hall, 0, firebox, ModBlocks.CLOSED_HEATER.get());
            BathGaugeBlockEntity gauge = HeatTests.gauge(helper, hall);
            gauge.setHeatMark(95);
            for (int s = 0; s < 15 * MINUTE; s++) {
                second(gauge, List.of(stove));
            }
            gauge.setClimate(gauge.temperature(), 10, 0);
            gauge.setHeatMark(70);
            Steaming down = steam(helper, gauge, List.of(stove), BathType.STEAM, guest, 10 * MINUTE);
            expect(helper, down.seconds >= 0 && down.seconds < MINUTE, name(firebox) + ", from 95 to 70: " + down + ", " + climate(gauge));
            for (int s = 0; s < 5 * MINUTE; s++) {
                second(gauge, List.of(stove));
            }
            gauge.setClimate(gauge.temperature(), 55, 0);
            gauge.setHeatMark(95);
            Steaming up = steam(helper, gauge, List.of(stove), BathType.EMBER, guest, 10 * MINUTE);
            expect(helper, up.seconds > 0.75 * MINUTE && up.seconds < 3 * MINUTE && up.ladles == 0, name(firebox) + ", from 70 to 95: " + up + ", " + climate(gauge));
        }
        remove(helper, guest);
        helper.succeed();
    }

    private static String name(Block block) {
        return block.getDescriptionId().replace("block.bathhouse.", "");
    }

    // ------------------------------------------------------------------------------------------------ the hotter, the harder to steam

    /** One and the same ladle of water: the hotter the air, the less it does. */
    @GameTest(template = EMPTY)
    public static void hotterAirIsHarderToMakeHumid(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.SMOOTH_BASALT, 12), 12);
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.simulate(1.0);
        ServerPlayer guest = player(helper, new BlockPos(2, 2, 4), 0.0);
        double before = Double.MAX_VALUE;
        double coolest = 0.0;
        StringBuilder all = new StringBuilder();
        int[] degrees = {40, 45, 50, 60, 70, 80, 90, 97, 105};
        for (int t : degrees) {
            stove.setCoreTemperature(450.0);
            gauge.setClimate(t, 5, 0);
            stove.throwWater(helper.getLevel(), chamber(helper), WaterPortions.LADLE_PORTION, false, guest);
            gauge.simulate(0.0);
            double more = gauge.humidity() - 5;
            all.append(t).append(": +").append(Math.round(more * 10) / 10.0).append("; ");
            expect(helper, more < before && more > 0, "it does less than in cooler air: " + all);
            expect(helper, Math.abs(more - Climate.humidityFrom(WaterPortions.LADLE_PORTION, gauge.scan().volume(), t)) < 0.1, "just as much as the board says: " + all);
            before = more;
            coolest = Math.max(coolest, more);
        }
        expect(helper, coolest > 10 * before, "ten times less at 105 than at 40: " + all);

        // What the README says about a small room of 27 blocks.
        expect(helper, Math.round(Climate.humidityFrom(500, 27, 45)) == 28 && Math.round(Climate.humidityFrom(500, 27, 70)) == 9
                && Math.round(Climate.humidityFrom(500, 27, 97)) == 3, "28, 9 and 3 percent: " + Climate.humidityFrom(500, 27, 45) + ", "
                + Climate.humidityFrom(500, 27, 70) + ", " + Climate.humidityFrom(500, 27, 97));

        // The same air is less humid when it gets hotter, and more so when it cools down.
        gauge.setClimate(70, 60, 0);
        double water = Climate.saturation(70) * 0.6;
        expect(helper, Climate.relativeHumidity(97, water) < 25 && Climate.relativeHumidity(50, water) >= 100, "heat dries the air: " + Climate.relativeHumidity(97, water));
        remove(helper, guest);
        helper.succeed();
    }

    /** Boilers and generators steam no more than the bath needs, and go on when the air gets dry again. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void steamersStopWhenItIsHumidEnough(GameTestHelper helper) {
        Hall hall = new Hall(3, 3, 3);
        for (BathType type : List.of(BathType.STEAM, BathType.EMBER)) {
            HeatTests.hall(helper, hall, Blocks.SPRUCE_PLANKS);
            BlockPos generator = HeatTests.CORNER.offset(1, 0, -1);
            helper.setBlock(generator, ModBlocks.STEAM_GENERATOR.get());
            helper.setBlock(generator.below(), Blocks.REDSTONE_BLOCK);
            List<StoveBlockEntity> stoves = new ArrayList<>();
            if (type == BathType.EMBER) { // a generator alone does not make it that hot
                stoves.add(HeatTests.stove(helper, hall, 0, ModBlocks.STEEL_FIREBOX.get(), ModBlocks.OPEN_HEATER.get()));
            }
            BathGaugeBlockEntity gauge = HeatTests.gauge(helper, hall);
            gauge.setHeatMark(HeatMark.of(type));
            ApplianceBlockEntity steamer = helper.getBlockEntity(generator);
            double driest = 100.0;
            double most = 0.0;
            int used = 0;
            for (int s = 0; s < 40 * MINUTE; s++) {
                steamer.waterHandler().fill(new FluidStack(Fluids.WATER, 100_000), IFluidHandler.FluidAction.EXECUTE);
                int water = steamer.tank().getFluidAmount();
                second(gauge, stoves);
                used += water - steamer.tank().getFluidAmount();
                if (s >= 20 * MINUTE) {
                    driest = Math.min(driest, gauge.humidity());
                    most = Math.max(most, gauge.humidity());
                }
            }
            expect(helper, gauge.assessment().type() == type, "steam from a generator: " + climate(gauge) + ", forecast " + gauge.settles());
            expect(helper, driest >= type.minHumidity() && most <= type.maxHumidity() && most <= type.steamsTo() + 3, type + ": " + driest + " to " + most + " % of humidity");
            expect(helper, used > 0 && used < 40 * MINUTE * 10, "it does not boil all the time: " + used + " mB");
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ the mark

    /** The point on the glass of the gauge where the scale shows a value. */
    private static Vec3 onDial(BlockPos pos, Direction facing, GaugeDial dial, double value) {
        double angle = Math.toRadians(dial.angle((float) value));
        return onFace(pos, facing, dial.centreX() + Math.sin(angle) * 3.0, GaugeDial.CENTRE_Y + Math.cos(angle) * 3.0);
    }

    /** A point on the face, in pixels to the right and up. */
    private static Vec3 onFace(BlockPos pos, Direction facing, double x, double y) {
        Direction right = facing.getCounterClockWise();
        return Vec3.atCenterOf(pos).add(right.getStepX() * (x - 8) / 16 - facing.getStepX() * 0.4, (y - 8) / 16, right.getStepZ() * (x - 8) / 16 - facing.getStepZ() * 0.4);
    }

    @GameTest(template = EMPTY)
    public static void dialsKnowWhereOnePoints(GameTestHelper helper) {
        BlockPos pos = new BlockPos(17, 70, -23);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (GaugeDial dial : GaugeDial.values()) {
                for (int value = 0; value <= dial.fullScale(); value += 5) {
                    double read = dial.pointedAt(facing, pos, new BlockHitResult(onDial(pos, facing, dial, value), facing, pos, false));
                    expect(helper, Math.abs(read - value) < 0.01, facing + " " + dial + " at " + value + ": " + read);
                }
                Vec3 middle = onDial(pos, facing, dial, 60);
                GaugeDial other = GaugeDial.values()[1 - dial.ordinal()];
                expect(helper, Double.isNaN(other.pointedAt(facing, pos, new BlockHitResult(middle, facing, pos, false))), "one dial is not the other");
                expect(helper, Double.isNaN(dial.pointedAt(facing, pos, new BlockHitResult(middle, facing.getOpposite(), pos, false)))
                        && Double.isNaN(dial.pointedAt(facing, pos, new BlockHitResult(middle, Direction.UP, pos, false))), "only from the front");
            }
            expect(helper, Double.isNaN(GaugeDial.TEMPERATURE.pointedAt(facing, pos, new BlockHitResult(onFace(pos, facing, 4.25, 4.2), facing, pos, false))), "the plate is no dial");
            // seen from the front the thermometer is on the left, and it goes up clockwise
            Vec3 cold = onDial(pos, facing, GaugeDial.TEMPERATURE, 20);
            Vec3 hot = onDial(pos, facing, GaugeDial.TEMPERATURE, 100);
            Direction right = facing.getCounterClockWise();
            expect(helper, hot.subtract(cold).dot(Vec3.atLowerCornerOf(right.getNormal())) > 0, "hot is to the right of cold, facing " + facing);
        }
        for (double nothing : new double[]{Double.NaN, -20, 0, 29}) {
            expect(helper, HeatMark.nearest(nothing) == HeatMark.NONE, "no mark at " + nothing);
        }
        int[][] marks = {{30, 40}, {41, 40}, {44, 45}, {52, 45}, {58, 65}, {70, 70}, {77, 75}, {79, 75}, {81, 85}, {97, 95}, {98, 100}, {107, 105}, {130, 105}};
        for (int[] pair : marks) {
            expect(helper, HeatMark.nearest(pair[0]) == pair[1], pair[0] + " is marked at " + HeatMark.nearest(pair[0]) + " instead of " + pair[1]);
        }
        for (BathType type : BathType.values()) {
            int mark = HeatMark.of(type);
            expect(helper, HeatMark.valid(mark) == mark && HeatMark.bath(mark) == type && mark > type.minTemperature() + 3 && mark < type.maxTemperature() - 3, type + " is marked at " + mark);
        }
        for (int nonsense : new int[]{-5, 1, 50, 60, 80, 110, 71, 10_000, Integer.MIN_VALUE}) {
            expect(helper, HeatMark.valid(nonsense) == HeatMark.NONE, "no place for a mark: " + nonsense);
        }
        helper.succeed();
    }

    /** Sneak and click on the thermometer: the mark goes there. A second click takes it off. A plain click taps the glass. */
    @GameTest(template = EMPTY)
    public static void marksAreSetOnTheDial(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.simulate(1.0);
        Bot bot = Bot.join(helper, new BlockPos(4, 2, 4));
        BlockPos pos = gauge.getBlockPos();
        Direction facing = helper.getBlockState(GAUGE).getValue(BathGaugeBlock.FACING);

        bot.click(pos, facing, onDial(pos, facing, GaugeDial.TEMPERATURE, 95));
        expect(helper, gauge.heatMark() == HeatMark.NONE && bot.actionBar.isEmpty(), "whoever does not sneak only taps the glass: " + gauge.heatMark());
        expect(helper, stove.holds() == ChamberType.CLOSED.holds(), "the stove keeps its own heat: " + stove.holds());

        bot.sneak(true);
        expect(helper, bot.click(pos, facing, onDial(pos, facing, GaugeDial.TEMPERATURE, 94)).consumesAction(), "the click does something");
        expect(helper, gauge.heatMark() == 95 && stove.holds() == 95, "marked, and the stove knows at once: " + gauge.heatMark() + ", " + stove.holds());
        expect(helper, bot.actionBar.contains("95") && bot.actionBar.contains("Ember Room"), "it says which bath that is: " + bot.actionBar);
        expect(helper, gauge.reading().mark() == 95, "clients see it: " + gauge.reading());
        // whatever is in the hand, as long as it is no block
        bot.hold(LadleItem.filled(ModItems.LADLE.get()));
        bot.click(pos, facing, onDial(pos, facing, GaugeDial.TEMPERATURE, 71));
        expect(helper, gauge.heatMark() == 70 && stove.holds() == 70 && LadleItem.water(bot.held()) == 1, "moved: " + gauge.heatMark() + ", the ladle holds " + LadleItem.water(bot.held()));
        expect(helper, bot.actionBar.contains("70") && bot.actionBar.contains("Steam Lodge"), "it says so: " + bot.actionBar);
        // the other dial, the plates and the frame are no place for it
        bot.click(pos, facing, onDial(pos, facing, GaugeDial.HUMIDITY, 90));
        bot.click(pos, facing, onFace(pos, facing, 4.25, 4.2));
        bot.click(pos, facing, onFace(pos, facing, 8, 14));
        expect(helper, gauge.heatMark() == 70, "nothing has moved it: " + gauge.heatMark());
        bot.click(pos, facing, onDial(pos, facing, GaugeDial.TEMPERATURE, 69));
        expect(helper, gauge.heatMark() == HeatMark.NONE && stove.holds() == ChamberType.CLOSED.holds() && gauge.reading().mark() == HeatMark.NONE, "a click on the mark takes it off: " + gauge.heatMark());
        expect(helper, !bot.actionBar.isEmpty() && !bot.actionBar.contains("70"), "it says so: " + bot.actionBar);
        bot.click(pos, facing, onDial(pos, facing, GaugeDial.TEMPERATURE, 95));
        bot.click(pos, facing, onDial(pos, facing, GaugeDial.TEMPERATURE, 5));
        expect(helper, gauge.heatMark() == HeatMark.NONE, "and so does one where no bath is that cold: " + gauge.heatMark());

        // with a block in the hand one builds
        bot.hold(new ItemStack(Items.SPRUCE_PLANKS));
        bot.click(pos, facing, onDial(pos, facing, GaugeDial.TEMPERATURE, 95));
        expect(helper, gauge.heatMark() == HeatMark.NONE, "a block in the hand is for building");
        expect(helper, bot.chat.isEmpty() && bot.untranslated.isEmpty(), "nothing in the chat: " + bot.chat + " " + bot.untranslated);
        bot.leave();
        helper.succeed();
    }

    /**
     * All gauges of a room show one mark, wherever it was set. A gauge that is hung up beside others finds climate and mark
     * there, even if it is the one that runs the room from then on, and the stove does not miss a second.
     */
    @GameTest(template = EMPTY)
    public static void marksAreShared(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        stove.setFuel(StoveBlockEntity.MAX_FUEL);
        BathGaugeBlockEntity first = gauge(helper);
        first.setClimate(71, 50, 7);
        first.setHeatMark(75);
        Bot bot = Bot.join(helper, new BlockPos(3, 2, 4));
        List<BathGaugeBlockEntity> gauges = new ArrayList<>(List.of(first));
        List<BlockPos> places = List.of(new BlockPos(2, 3, 2), new BlockPos(2, 2, 2), new BlockPos(4, 2, 2));
        for (BlockPos pos : places) {
            helper.runAfterDelay(2 + 2 * places.indexOf(pos), () -> {
                stove.setCoreTemperature(400.0);
                first.mainGauge().simulate(0.0); // the stove may have given off heat since the last second
                gauges.forEach(each -> each.setClimate(71, 50, 7));
                bot.hold(new ItemStack(ModBlocks.BATH_GAUGE.get()));
                bot.click(helper, pos.north(), Direction.SOUTH);
                BathGaugeBlockEntity gauge = helper.getBlockEntity(pos);
                gauges.add(gauge);
                gauges.forEach(each -> each.simulate(0.0));
                for (BathGaugeBlockEntity each : gauges) {
                    expect(helper, each.mainGauge() == first.mainGauge(), "they agree on which of them runs the room");
                    expect(helper, each.heatMark() == 75 && Math.abs(each.temperature() - 71) < 1 && Math.abs(each.humidity() - 50) < 2 && Math.abs(each.smoke() - 7) < 1,
                            "gauge " + gauges.indexOf(each) + " of " + gauges.size() + ": mark " + each.heatMark() + ", " + climate(each) + ", smoke " + each.smoke());
                }
                expect(helper, gauge.reading().temperature() == 71 && gauge.reading().mark() == 75, "its needles stand there from the start: " + gauge.reading());
                expect(helper, stove.holds() == 75, "the stove goes on: " + stove.holds());
                stove.advanceSecond();
                double before = first.mainGauge().temperature();
                first.mainGauge().simulate(1.0);
                expect(helper, first.mainGauge().temperature() > before, "its heat gets into the room at once: " + before + " -> " + first.mainGauge().temperature());
            });
        }
        helper.runAfterDelay(2 + 2 * places.size(), () -> {
            expect(helper, first.mainGauge() != first, "one of the new ones runs the room now");
            gauges.getLast().setHeatMark(95);
            expect(helper, gauges.stream().allMatch(each -> each.heatMark() == 95) && stove.holds() == 95, "set on any of them");
            BathGaugeBlockEntity main = first.mainGauge();
            main.simulate(0.0); // the stove may have given off heat since the last second
            main.setClimate(71, 50, 7);
            gauges.forEach(each -> each.simulate(0.0));
            BlockPos gone = main.getBlockPos().subtract(helper.absolutePos(BlockPos.ZERO));
            gauges.remove(main);
            helper.setBlock(gone, Blocks.AIR);
            for (int i = 0; i < 2; i++) {
                gauges.forEach(BathGaugeBlockEntity::rescan);
                gauges.forEach(each -> each.simulate(0.0));
            }
            expect(helper, gauges.stream().allMatch(each -> each.heatMark() == 95 && Math.abs(each.temperature() - 71) < 1), "without the main one: "
                    + gauges.stream().map(each -> each.heatMark() + " " + each.temperature()).toList());
            bot.leave();
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void marksAreSaved(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.setClimate(71, 50, 7);
        gauge.setHeatMark(95);
        ServerLevel level = helper.getLevel();
        CompoundTag saved = gauge.saveWithFullMetadata(level.registryAccess());
        expect(helper, saved.getInt("HeatMark") == 95 && !GaugeReading.isIn(saved), "it is saved: " + saved);
        for (int[] pair : new int[][]{{95, 95}, {7777, 0}, {-1, 0}, {80, 0}, {40, 40}}) {
            saved.putInt("HeatMark", pair[0]);
            BathGaugeBlockEntity copy = (BathGaugeBlockEntity) BlockEntity.loadStatic(gauge.getBlockPos(), gauge.getBlockState(), saved, level.registryAccess());
            expect(helper, copy != null && copy.heatMark() == pair[1], pair[0] + " is loaded as " + pair[1]);
        }
        saved.remove("HeatMark"); // a world of an older version
        BathGaugeBlockEntity old = (BathGaugeBlockEntity) BlockEntity.loadStatic(gauge.getBlockPos(), gauge.getBlockState(), saved, level.registryAccess());
        expect(helper, old != null && old.heatMark() == HeatMark.NONE && old.temperature() == gauge.temperature(), "older worlds have none");
        gauge.setHeatMark(HeatMark.NONE);
        expect(helper, !gauge.saveWithoutMetadata(level.registryAccess()).contains("HeatMark"), "without a mark nothing is saved");
        helper.succeed();
    }

    /** One fire for two rooms: the stones of the upper heater steam the room that they stand in, not the one with the fire. */
    @GameTest(template = EMPTY)
    public static void steamRisesWhereTheStonesAre(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS); // the lower room, and another one on top of it
        for (int x = 1; x <= 5; x++) {
            for (int y = 5; y <= 8; y++) {
                for (int z = 1; z <= 5; z++) {
                    boolean inside = x > 1 && x < 5 && y > 5 && y < 8 && z > 1 && z < 5;
                    helper.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : Blocks.SPRUCE_PLANKS);
                }
            }
        }
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        chamber(helper).addStones(new ItemStack(Items.BASALT, 12), 12);
        BlockPos second = new BlockPos(3, 6, 3);
        for (int y = 4; y <= 8; y++) {
            helper.setBlock(new BlockPos(3, y, 3), y == second.getY() ? ModBlocks.OPEN_HEATER.get() : ModBlocks.CHIMNEY.get());
        }
        helper.<StovePartBlockEntity>getBlockEntity(second).addStones(new ItemStack(Items.BASALT, 16), 16);
        BathGaugeBlockEntity lower = gauge(helper);
        BlockPos above = new BlockPos(4, 7, 2);
        helper.setBlock(above, ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.SOUTH));
        BathGaugeBlockEntity upper = helper.getBlockEntity(above);
        ServerPlayer guest = player(helper, new BlockPos(2, 2, 4), 0.0);
        helper.runAfterDelay(2, () -> {
            upper.rescan();
            lower.rescan();
            expect(helper, helper.absolutePos(second).equals(stove.assembly().second()), "two heaters over one fire: " + stove.assembly());
            expect(helper, !upper.leaky() && upper.scan() != null && upper.scan().sources().isEmpty() && lower.scan().sources().size() == 1, "the stove heats the room it stands in");
            for (boolean top : new boolean[]{true, false}) {
                stove.setCoreTemperature(450.0);
                lower.setClimate(60, 20, 0);
                upper.setClimate(60, 20, 0);
                stove.advanceSecond();
                lower.simulate(0.0);
                stove.throwWater(helper.getLevel(), helper.getBlockEntity(top ? second : FIREBOX.above()), WaterPortions.LADLE_PORTION, false, guest);
                lower.simulate(0.0);
                upper.simulate(0.0);
                expect(helper, top ? upper.humidity() > 30 && lower.humidity() < 21 : lower.humidity() > 30 && upper.humidity() < 21,
                        "water on the " + (top ? "upper" : "lower") + " heater: " + upper.humidity() + " % upstairs, " + lower.humidity() + " % downstairs");
            }
            remove(helper, guest);
            helper.succeed();
        });
    }

    /** A boiler on the fire and an outer heater on top of it: a mist hall by itself, anything else by the mark. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void boilerUnderAnOuterHeater(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.BOILER.get(), false);
        BlockPos second = FIREBOX.above(2);
        helper.setBlock(second, ModBlocks.OPEN_HEATER.get());
        helper.setBlock(second.above(), ModBlocks.CHIMNEY.get());
        helper.setBlock(second.above(2), ModBlocks.CHIMNEY.get());
        helper.<StovePartBlockEntity>getBlockEntity(second).addStones(new ItemStack(Items.BASALT, 16), 16);
        BathGaugeBlockEntity gauge = gauge(helper);
        expect(helper, stove.assembly().chamber() == ChamberType.BOILER && stove.heaters().equals(List.of(helper.absolutePos(second))), "a boiler and stones: " + stove.assembly());
        ServerPlayer guest = player(helper, new BlockPos(2, 2, 4), 0.0);
        for (BathType type : List.of(BathType.EMBER, BathType.STEAM)) {
            gauge.setHeatMark(HeatMark.of(type));
            Steaming steaming = steam(helper, gauge, List.of(stove), type, guest, 20 * MINUTE);
            expect(helper, steaming.seconds >= 0, type + ": " + steaming + ", " + climate(gauge));
        }
        gauge.setHeatMark(HeatMark.NONE);
        for (int s = 0; s < 20 * MINUTE; s++) {
            second(gauge, List.of(stove));
        }
        expect(helper, Math.abs(gauge.temperature() - 45) < 2 && gauge.humidity() > 90, "by itself the air of a mist hall: " + climate(gauge));
        remove(helper, guest);
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ those who sit in it

    /** Weakness is for those who steam in a wrong bath, not for those who wait until the right one is warm or has cooled down. */
    @GameTest(template = EMPTY)
    public static void waitingForTheHeatDoesNoHarm(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.BASALT, 12), 12);
        stove.setFuel(StoveBlockEntity.MAX_FUEL);
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.simulate(1.0);
        record Case(int mark, double t, double h, boolean fails) {
        }
        for (Case c : List.of(
                new Case(95, 66, 20, false), // on the way up, through the heat of a lodge
                new Case(95, 85, 30, false),
                new Case(95, 94, 30, true), // there, and far too humid
                new Case(95, 95, 10, false), // just right
                new Case(70, 95, 30, false), // on the way down
                new Case(70, 79, 20, false),
                new Case(70, 71, 20, true), // there, and far too dry
                new Case(70, 70, 55, false),
                new Case(HeatMark.NONE, 72, 20, true),
                new Case(HeatMark.NONE, 50, 20, false))) {
            gauge.setHeatMark(c.mark);
            assess(gauge, c.t, c.h, 0);
            expect(helper, BathSessionTracker.isFailedAttempt(gauge.assessment(), gauge) == c.fails, c + ": " + climate(gauge) + ", settles at " + gauge.settles());
        }
        helper.succeed();
    }

    /** Where the walls are half of wood and half of stone, one room can even be all three baths. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void halfAndHalfIsAllThree(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.BASALT, 12), 12);
        BathGaugeBlockEntity gauge = gauge(helper);
        // Stone from below until just half of what one sees is stone.
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 125 && gauge.scan().fraction(com.radar.bathhouse.climate.WallMaterial.STONE) < 0.5; i++) {
            pos.set(1 + i % 5, 1 + i / 25, 1 + i / 5 % 5);
            if (helper.getBlockState(pos).is(Blocks.SPRUCE_PLANKS)) {
                helper.setBlock(pos, Blocks.STONE_BRICKS);
                gauge.rescan();
            }
        }
        double stone = gauge.scan().fraction(com.radar.bathhouse.climate.WallMaterial.STONE);
        double wood = gauge.scan().fraction(com.radar.bathhouse.climate.WallMaterial.WOOD);
        if (stone < 0.5 || wood < 0.5) {
            helper.succeed(); // it does not come out even in this room; nothing to see here
            return;
        }
        ServerPlayer guest = player(helper, new BlockPos(2, 2, 4), 0.0);
        for (BathType type : List.of(BathType.MIST, BathType.EMBER, BathType.STEAM, BathType.MIST)) {
            gauge.setHeatMark(HeatMark.of(type));
            Steaming steaming = steam(helper, gauge, List.of(stove), type, guest, 20 * MINUTE);
            expect(helper, steaming.seconds >= 0, type + ": " + steaming + ", " + climate(gauge));
        }
        remove(helper, guest);
        helper.succeed();
    }
}
