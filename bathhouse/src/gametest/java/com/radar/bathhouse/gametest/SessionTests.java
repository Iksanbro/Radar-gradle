package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.FIREBOX;
import static com.radar.bathhouse.gametest.TestWorld.GAUGE;
import static com.radar.bathhouse.gametest.TestWorld.basin;
import static com.radar.bathhouse.gametest.TestWorld.chamber;
import static com.radar.bathhouse.gametest.TestWorld.everyTick;
import static com.radar.bathhouse.gametest.TestWorld.expect;
import static com.radar.bathhouse.gametest.TestWorld.fill;
import static com.radar.bathhouse.gametest.TestWorld.gauge;
import static com.radar.bathhouse.gametest.TestWorld.shell;
import static com.radar.bathhouse.gametest.TestWorld.stove;

import com.mojang.logging.LogUtils;
import com.radar.bathhouse.block.ApplianceBlockEntity;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.item.BathBroomItem;
import com.radar.bathhouse.item.LadleItem;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.plunge.PlungeStoveBlockEntity;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModEffects;
import com.radar.bathhouse.registry.ModItems;
import com.radar.bathhouse.session.BathSessionTracker;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Whole baths from the first log to the buff, in real server ticks: a bot stokes the stove, watches the gauge, throws
 * water, opens the vent and steams — the way a player would. Nothing is set by hand except the building itself.
 */
@GameTestHolder("bathhouse_sessions")
@PrefixGameTestTemplate(false)
public class SessionTests {
    private static final BlockPos STAND = new BlockPos(2, 2, 4);
    private static final BlockPos VENT = new BlockPos(2, 4, 1);

    /** A steam room, the bot that runs it, and the log of how it went. */
    private static final class Steamer {
        final GameTestHelper helper;
        final String name;
        final StoveBlockEntity stove;
        final BathGaugeBlockEntity gauge;
        final Bot bot;
        final BathType goal;
        final int logs;
        final boolean vent;
        final List<String> timeline = new ArrayList<>();
        int readyAt = -1;
        int throwsDone;

        Steamer(GameTestHelper helper, String name, BathType goal, @Nullable StoveBlockEntity stove, int logs, boolean vent) {
            this.helper = helper;
            this.name = name;
            this.goal = goal;
            this.stove = stove;
            this.logs = logs;
            this.vent = vent;
            this.gauge = gauge(helper);
            this.bot = Bot.join(helper, STAND);
            if (logs > 0) {
                bot.hold(new ItemStack(Items.OAK_LOG, logs));
                for (int i = 0; i < logs; i++) {
                    bot.click(helper, FIREBOX, Direction.NORTH);
                }
                expect(helper, stove.fuel() == logs * 1200, name + ": loaded " + logs + " logs, fuel " + stove.fuel());
            }
        }

        void openVent(boolean open) {
            if (vent && helper.getBlockState(VENT).getValue(com.radar.bathhouse.block.SmokeVentBlock.OPEN) != open) {
                bot.hold(ItemStack.EMPTY);
                bot.click(helper, VENT, Direction.SOUTH);
            }
        }

        /** One second at the bath. */
        void second(int second) {
            double t = gauge.temperature();
            double rh = gauge.humidity();
            if (second % 30 == 0) {
                timeline.add(String.format(Locale.ROOT, "%d:%02d %.0fC %.0f%% smoke %.0f stones %.0f %s", second / 60, second % 60, t, rh,
                        gauge.smoke(), stove == null ? 0 : stove.stoneTemperature(), gauge.assessment().ready() ? "READY" : ""));
            }
            if (gauge.assessment().ready() && readyAt < 0) {
                readyAt = second;
            }
            // Too hot or too wet or smoky: open the vent. Otherwise keep it shut.
            openVent(t > goal.maxTemperature() - 4 || rh > goal.maxHumidity() - 3 && goal != BathType.MIST || gauge.smoke() > 8);
            boolean hot = t >= goal.minTemperature() + 3;
            boolean dry = goal == BathType.STEAM && rh < 52 || goal == BathType.EMBER && rh < 7;
            if (hot && dry && second % 2 == 0 && gauge.smoke() < 20) {
                if (LadleItem.water(bot.held()) == 0) {
                    bot.hold(LadleItem.filled(ModItems.LADLE.get()));
                }
                bot.click(helper, FIREBOX.above(), Direction.NORTH);
                throwsDone++;
            } else if (goal == BathType.STEAM && gauge.assessment().ready()) {
                bot.hold(BathBroomItem.soaked(ModItems.BATH_BROOM.get()));
                bot.use();
            }
        }

        int level(List<? extends Holder<MobEffect>> parts) {
            int level = 0;
            for (Holder<MobEffect> part : parts) {
                level += bot.player.hasEffect(part) ? 1 : 0;
            }
            return level;
        }

        /** Runs until the buff arrives; fails if it takes longer than the limit or a penalty arrives first. */
        void run(int limitSeconds, int minLevel, SmokeVariant variant) {
            everyTick(helper, tick -> {
                bot.tick();
                if (tick % 20 != 0) {
                    return;
                }
                int second = (int) (tick / 20);
                second(second);
                int level = level(goal.effects());
                if (level > 0) {
                    LogUtils.getLogger().info("STEAMER {}: ready after {} s, buff level {} after {} s, {} throws | {}", name, readyAt, level, second,
                            throwsDone, String.join(" | ", timeline));
                    expect(helper, level >= minLevel, name + ": level " + level + ", expected at least " + minLevel + "; " + bot.chat);
                    expect(helper, gauge.variant() == variant, name + ": heated " + gauge.variant());
                    expect(helper, level(BathType.MIST.penalties()) + level(BathType.STEAM.penalties()) + level(BathType.EMBER.penalties()) == 0,
                            name + ": a well run bath gives no penalties, got " + bot.player.getActiveEffects());
                    expect(helper, bot.untranslated.isEmpty(), "untranslated: " + bot.untranslated);
                    bot.leave();
                    helper.succeed();
                } else if (second > limitSeconds) {
                    LogUtils.getLogger().info("STEAMER {} FAILED: ready after {} s | {}", name, readyAt, String.join(" | ", timeline));
                    helper.fail(name + ": no buff after " + limitSeconds + " s, climate " + timeline.getLast() + ", chat " + bot.chat);
                }
            });
        }
    }

    private static Steamer steamer(GameTestHelper helper, String name, BathType goal, Block wall, Block firebox, Block chamber,
                                   boolean chimney, int logs) {
        shell(helper, wall);
        StoveBlockEntity stove = stove(helper, firebox, firebox != ModBlocks.HEATING_ELEMENT.get(), chamber, chimney);
        if (chamber != ModBlocks.BOILER.get()) {
            chamber(helper).addStones(new ItemStack(Items.BASALT, 16), 16);
        }
        helper.setBlock(VENT, ModBlocks.SMOKE_VENT.get());
        return new Steamer(helper, name, goal, stove, logs, true);
    }

    // ------------------------------------------------------------------------------------------------ the three baths, start to finish

    @GameTest(template = EMPTY, timeoutTicks = 20000)
    public static void whiteLodge(GameTestHelper helper) {
        steamer(helper, "white lodge, brick", BathType.STEAM, Blocks.OAK_PLANKS, ModBlocks.BRICK_FIREBOX.get(),
                ModBlocks.CLOSED_HEATER.get(), true, 8).run(900, 3, SmokeVariant.WHITE);
    }

    @GameTest(template = EMPTY, timeoutTicks = 20000)
    public static void whiteLodgeSteel(GameTestHelper helper) {
        steamer(helper, "white lodge, steel", BathType.STEAM, Blocks.OAK_PLANKS, ModBlocks.STEEL_FIREBOX.get(),
                ModBlocks.CLOSED_HEATER.get(), true, 6).run(900, 2, SmokeVariant.WHITE);
    }

    @GameTest(template = EMPTY, timeoutTicks = 20000)
    public static void grayLodge(GameTestHelper helper) {
        Steamer s = steamer(helper, "gray lodge", BathType.STEAM, Blocks.OAK_PLANKS, ModBlocks.BRICK_FIREBOX.get(),
                ModBlocks.CLOSED_HEATER.get(), false, 8);
        helper.setBlock(new BlockPos(4, 5, 4), ModBlocks.CHIMNEY.get());
        s.gauge.rescan();
        s.run(900, 2, SmokeVariant.GRAY);
    }

    /** Black: burn it out with the vent open, air the smoke, then steam on the heat of the stones. */
    @GameTest(template = EMPTY, timeoutTicks = 30000)
    public static void blackLodge(GameTestHelper helper) {
        steamer(helper, "black lodge", BathType.STEAM, Blocks.OAK_PLANKS, ModBlocks.BRICK_FIREBOX.get(),
                ModBlocks.CLOSED_HEATER.get(), false, 8).run(1400, 2, SmokeVariant.BLACK);
    }

    @GameTest(template = EMPTY, timeoutTicks = 20000)
    public static void whiteEmberRoom(GameTestHelper helper) {
        steamer(helper, "wood ember room", BathType.EMBER, Blocks.SPRUCE_PLANKS, ModBlocks.STEEL_FIREBOX.get(),
                ModBlocks.OPEN_HEATER.get(), true, 10).run(900, 2, SmokeVariant.WHITE);
    }

    @GameTest(template = EMPTY, timeoutTicks = 20000)
    public static void electricEmberRoom(GameTestHelper helper) {
        Steamer s = steamer(helper, "electric ember room", BathType.EMBER, Blocks.SPRUCE_PLANKS, ModBlocks.HEATING_ELEMENT.get(),
                ModBlocks.OPEN_HEATER.get(), false, 0);
        helper.setBlock(FIREBOX.below(), Blocks.REDSTONE_BLOCK);
        s.run(900, 2, SmokeVariant.WHITE);
    }

    @GameTest(template = EMPTY, timeoutTicks = 30000)
    public static void blackEmberRoom(GameTestHelper helper) {
        steamer(helper, "black ember room", BathType.EMBER, Blocks.SPRUCE_PLANKS, ModBlocks.BRICK_FIREBOX.get(),
                ModBlocks.OPEN_HEATER.get(), false, 10).run(1400, 2, SmokeVariant.BLACK);
    }

    @GameTest(template = EMPTY, timeoutTicks = 20000)
    public static void mistHallGenerator(GameTestHelper helper) {
        shell(helper, Blocks.CALCITE);
        helper.setBlock(new BlockPos(4, 2, 4), ModBlocks.STEAM_GENERATOR.get());
        helper.setBlock(new BlockPos(5, 2, 4), Blocks.REDSTONE_BLOCK);
        ApplianceBlockEntity generator = helper.getBlockEntity(new BlockPos(4, 2, 4));
        generator.tank().fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
        helper.setBlock(new BlockPos(2, 1, 4), ModBlocks.WARM_LOUNGER.get());
        helper.setBlock(new BlockPos(2, 0, 4), Blocks.REDSTONE_BLOCK);
        new Steamer(helper, "mist hall, generator", BathType.MIST, null, 0, false).run(900, 2, SmokeVariant.WHITE);
    }

    @GameTest(template = EMPTY, timeoutTicks = 20000)
    public static void mistHallBoiler(GameTestHelper helper) {
        shell(helper, Blocks.STONE_BRICKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.BOILER.get(), true);
        StovePartBlockEntity boiler = chamber(helper);
        boiler.water().fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
        helper.setBlock(VENT, ModBlocks.SMOKE_VENT.get());
        new Steamer(helper, "mist hall, boiler", BathType.MIST, stove, 5, true).run(900, 1, SmokeVariant.WHITE);
    }

    // ------------------------------------------------------------------------------------------------ people coming and going

    /** A ready white lodge that stays ready: the climate is held by hand, everything else ticks for real. */
    private static BathGaugeBlockEntity readyLodge(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.BASALT, 12), 12);
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.setClimate(70, 55, 0);
        return gauge;
    }

    /** Two gauges on the walls of one room: steaming must still work, whichever gauge is the main one. */
    @GameTest(template = EMPTY, timeoutTicks = 2400)
    public static void twoGaugesInOneRoom(GameTestHelper helper) {
        BathGaugeBlockEntity first = readyLodge(helper);
        BlockPos other = new BlockPos(2, 3, 4);
        helper.setBlock(other, ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.NORTH));
        BathGaugeBlockEntity second = helper.getBlockEntity(other);
        Bot bot = Bot.join(helper, STAND);
        everyTick(helper, tick -> {
            bot.tick();
            first.setClimate(70, 55, 0);
            second.setClimate(70, 55, 0);
            if (bot.player.hasEffect(ModEffects.FORTITUDE)) {
                bot.leave();
                helper.succeed();
            } else if (tick > 70 * 20) {
                helper.fail("70 s in a ready lodge with two gauges and still no buff; action bar: " + bot.actionBar);
            }
        });
    }

    /** The main gauge is broken in the middle of a session: the other one takes over the room as warm as it was. */
    @GameTest(template = EMPTY, timeoutTicks = 2400)
    public static void spareGaugeTakesOver(GameTestHelper helper) {
        BathGaugeBlockEntity first = readyLodge(helper);
        BlockPos other = new BlockPos(2, 3, 4);
        helper.setBlock(other, ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.NORTH));
        BathGaugeBlockEntity second = helper.getBlockEntity(other);
        Bot bot = Bot.join(helper, STAND);
        everyTick(helper, tick -> {
            bot.tick();
            BathGaugeBlockEntity main = first.isRemoved() ? second : second.isRemoved() ? first : first.mainGauge();
            main.setClimate(70, 55, 0);
            if (tick == 200) {
                expect(helper, first.assessment().ready() && second.assessment().ready(), "both gauges say ready");
                helper.getLevel().destroyBlock(main.getBlockPos(), false);
            } else if (tick > 200 && bot.player.hasEffect(ModEffects.FORTITUDE)) {
                bot.leave();
                helper.succeed();
            } else if (tick > 90 * 20) {
                helper.fail("80 s after the main gauge broke still no buff; action bar: " + bot.actionBar);
            }
        });
    }

    /** Swinging the broom without a break saves half of the time at most. */
    @GameTest(template = EMPTY, timeoutTicks = 2400)
    public static void broomIsNoShortcut(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = readyLodge(helper);
        Bot bot = Bot.join(helper, STAND);
        bot.hold(BathBroomItem.soaked(ModItems.BATH_BROOM.get()));
        everyTick(helper, tick -> {
            bot.tick();
            gauge.setClimate(70, 55, 0);
            bot.use();
            if (bot.player.hasEffect(ModEffects.FORTITUDE)) {
                expect(helper, tick >= 29 * 20 && tick <= 35 * 20, "a minute with the broom takes half a minute, took " + tick / 20 + " s");
                bot.leave();
                helper.succeed();
            } else if (tick > 40 * 20) {
                helper.fail("40 s with the broom and no buff; action bar: " + bot.actionBar);
            }
        });
    }

    /** Stepping out for ten seconds keeps the progress but costs the "no breaks" point; a minute outside starts over. */
    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void steppingOut(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = readyLodge(helper);
        Bot bot = Bot.join(helper, STAND);
        double[] before = new double[1];
        everyTick(helper, tick -> {
            bot.tick();
            gauge.setClimate(70, 55, 0);
            BathSessionTracker.Session session = BathSessionTracker.active(bot.player);
            if (tick == 400) {
                before[0] = session.progress();
                expect(helper, before[0] >= 18 && before[0] <= 21, "20 s inside, got " + before[0]);
                bot.teleport(helper, new BlockPos(8, 2, 8), 0);
            } else if (tick == 600) {
                bot.teleport(helper, STAND, 0);
            } else if (tick == 700) {
                expect(helper, session.progress() > before[0], "back after 10 s the session goes on: " + session.progress());
                expect(helper, session.criteria().stream().anyMatch(c -> c.key().equals("unbroken") && !c.met()), "but it was interrupted");
                bot.teleport(helper, new BlockPos(8, 2, 8), 0);
            } else if (tick == 2000) {
                bot.teleport(helper, STAND, 0);
            } else if (tick == 2060) {
                expect(helper, session.progress() < 5, "after a minute outside it starts over: " + session.progress());
                expect(helper, session.criteria().stream().noneMatch(c -> c.key().equals("unbroken") && !c.met()), "with a clean slate");
                bot.leave();
                helper.succeed();
            }
        });
    }

    /** Twenty people on one bench: everybody gets the buff, nobody twice. */
    @GameTest(template = EMPTY, timeoutTicks = 2400)
    public static void twentyPeopleSteamTogether(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = readyLodge(helper);
        List<Bot> crowd = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            crowd.add(Bot.join(helper, new BlockPos(2 + i % 2 * 2, 2, 2 + i % 3)));
        }
        everyTick(helper, tick -> {
            crowd.forEach(Bot::tick);
            gauge.setClimate(70, 55, 0);
            if (tick == 65 * 20) {
                for (Bot bot : crowd) {
                    expect(helper, bot.player.hasEffect(ModEffects.FORTITUDE), "someone was left out: " + bot.actionBar);
                    expect(helper, bot.chat.stream().filter(l -> l.contains("Fortitude")).count() == 1, "one reward each: " + bot.chat);
                }
                crowd.forEach(Bot::leave);
                helper.succeed();
            }
        });
    }

    /** Death, disconnect and a change of dimension in the middle of a session must not break anything. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void dyingAndLeavingMidSession(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = readyLodge(helper);
        Bot dies = Bot.join(helper, STAND);
        Bot quits = Bot.join(helper, STAND);
        Bot travels = Bot.join(helper, STAND);
        everyTick(helper, tick -> {
            gauge.setClimate(70, 55, 0);
            if (tick < 200) {
                dies.tick();
                quits.tick();
                travels.tick();
            } else if (tick == 200) {
                expect(helper, BathSessionTracker.active(dies.player) != null, "all three are steaming");
                dies.player.kill();
                quits.leave();
                travels.teleport(helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.END), new Vec3(0, 80, 0));
            } else if (tick == 300) {
                expect(helper, BathSessionTracker.active(dies.player) == null, "the dead don't steam");
                expect(helper, BathSessionTracker.active(travels.player) == null, "nor do travellers");
                dies.leave();
                travels.leave();
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ failed steaming, for real

    /** Standing in a hot but dry lodge: the debuff after 30 s, once in the chat, and milk washes it off. */
    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void failedSteamInRealTime(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = readyLodge(helper);
        Bot bot = Bot.join(helper, STAND);
        everyTick(helper, tick -> {
            bot.tick();
            gauge.setClimate(70, 20, 0);
            if (tick == 28 * 20) {
                expect(helper, !bot.player.hasEffect(ModEffects.FRAILTY), "not before 30 s");
                expect(helper, bot.actionBar.contains("/30"), "the action bar counts: " + bot.actionBar);
            } else if (tick == 33 * 20) {
                expect(helper, bot.player.hasEffect(ModEffects.FRAILTY), "after 30 s: Frailty");
            } else if (tick == 125 * 20) {
                long told = bot.chat.stream().filter(l -> l.contains("Failed steaming")).count();
                expect(helper, told == 1, "two minutes in the same wrong bath: told once, not " + told + " times");
                expect(helper, bot.player.getEffect(ModEffects.FRAILTY).getDuration() > 23000, "but it keeps counting: "
                        + bot.player.getEffect(ModEffects.FRAILTY).getDuration());
                bot.player.removeEffectsCuredBy(net.neoforged.neoforge.common.EffectCures.MILK);
                expect(helper, !bot.player.hasEffect(ModEffects.FRAILTY), "milk helps");
                bot.leave();
                helper.succeed();
            }
        });
    }

    /** Waiting inside while the room heats up is not a failed attempt — whatever the bath, whatever the temperature on the way. */
    @GameTest(template = EMPTY, timeoutTicks = 6000)
    public static void waitingForTheHeatIsFine(GameTestHelper helper) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        stove(helper, ModBlocks.HEATING_ELEMENT.get(), false, ModBlocks.OPEN_HEATER.get(), false);
        BathGaugeBlockEntity gauge = gauge(helper);
        Bot bot = Bot.join(helper, STAND);
        everyTick(helper, tick -> {
            bot.tick();
            double t = 15 + 64.0 * tick / 5000; // up to 79 °C, slowly
            gauge.setClimate(t, 4, 0);
            expect(helper, bot.player.getActiveEffects().isEmpty(), "at " + Math.round(t) + " C on the way to an ember room: "
                    + bot.player.getActiveEffects() + " " + bot.chat);
            if (tick == 5000) {
                bot.leave();
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ plunges, with real movement

    private static PlungeControllerBlockEntity coldPlunge(GameTestHelper helper) {
        BlockPos thermometer = basin(helper, 8, 8, ModBlocks.PLUNGE_WALL_TILE.get());
        fill(helper, 8, 8, true);
        PlungeControllerBlockEntity plunge = helper.getBlockEntity(thermometer);
        plunge.rescan();
        plunge.setTemperature(6);
        return plunge;
    }

    /** Warm up for real, climb in calmly, sit 15 s, climb out: Tempering. */
    @GameTest(template = EMPTY, timeoutTicks = 2400)
    public static void contrastWithRealSteps(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = readyLodge(helper);
        PlungeControllerBlockEntity plunge = coldPlunge(helper);
        Bot bot = Bot.join(helper, STAND);
        everyTick(helper, tick -> {
            bot.tick();
            gauge.setClimate(70, 55, 0);
            plunge.setTemperature(6);
            if (tick == 100) {
                bot.teleport(helper, new BlockPos(8, 4, 10), 0); // on the rim
            } else if (tick > 100 && tick <= 110) {
                bot.step(0, 0, -0.14, true);
            } else if (tick > 110 && tick <= 125) {
                bot.step(0, -0.12, 0, false);
            } else if (tick == 125 + 15 * 20) {
                expect(helper, bot.actionBar.contains("15") || bot.actionBar.contains("14"), "the dip is timed: " + bot.actionBar);
                bot.teleport(helper, new BlockPos(8, 4, 10), 0);
            } else if (tick == 125 + 15 * 20 + 5) {
                expect(helper, bot.player.hasEffect(ModEffects.TEMPERING), "a calm 15 s dip after the steam tempers: " + bot.chat);
                expect(helper, !bot.player.hasEffect(MobEffects.CONFUSION), "without a shock");
                bot.leave();
                helper.succeed();
            }
        });
    }

    /** Jumping in from three blocks up: the fall is noticed even though water resets the fall distance. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void jumpingInIsAbrupt(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = readyLodge(helper);
        PlungeControllerBlockEntity plunge = coldPlunge(helper);
        Bot bot = Bot.join(helper, STAND);
        double[] speed = {0};
        everyTick(helper, tick -> {
            bot.tick();
            gauge.setClimate(70, 55, 0);
            plunge.setTemperature(6);
            if (tick == 100) {
                bot.teleport(helper, new BlockPos(9, 7, 9), 0);
            } else if (tick > 101 && bot.player.getY() > helper.absolutePos(new BlockPos(0, 3, 0)).getY()) {
                speed[0] = (speed[0] - 0.08) * 0.98;
                bot.step(0, speed[0], 0, false);
            } else if (tick > 160) {
                expect(helper, bot.player.hasEffect(MobEffects.CONFUSION), "a jump from 3 blocks into icy water is a shock, chat: " + bot.chat);
                bot.leave();
                helper.succeed();
            }
        });
    }

    /** The hot plunge from cold water to the buff: the stove heats it, the bather sits on the bench, then overstays. */
    @GameTest(template = EMPTY, timeoutTicks = 20000)
    public static void hotPlungeStartToFinish(GameTestHelper helper) {
        BlockPos thermometer = basin(helper, 8, 4, ModBlocks.PLUNGE_WALL_WOOD.get());
        fill(helper, 8, 4, true);
        BlockPos stovePos = new BlockPos(10, 2, 4);
        helper.setBlock(stovePos, ModBlocks.PLUNGE_STOVE.get());
        Bot bot = Bot.join(helper, stovePos.east());
        bot.hold(new ItemStack(Items.OAK_LOG, 10));
        for (int i = 0; i < 10; i++) {
            bot.click(helper, stovePos, Direction.EAST);
        }
        PlungeStoveBlockEntity stove = helper.getBlockEntity(stovePos);
        expect(helper, stove.fuel() == PlungeStoveBlockEntity.MAX_FUEL, "ten logs fill the plunge stove: " + stove.fuel());
        PlungeControllerBlockEntity plunge = helper.getBlockEntity(thermometer);
        int[] in = {-1};
        everyTick(helper, tick -> {
            bot.tick();
            if (in[0] < 0) {
                if (plunge.kind() != null && plunge.temperature() >= 39.5) {
                    in[0] = (int) (long) tick;
                    LogUtils.getLogger().info("STEAMER hot plunge: {} C after {} s, fuel left {}", Math.round(plunge.temperature()), tick / 20, stove.fuel());
                    bot.teleport(helper, new BlockPos(8, 2, 4), 0.5);
                } else if (tick > 12000) {
                    helper.fail("ten minutes and the water is still at " + plunge.temperature());
                }
                return;
            }
            int seconds = (int) (tick - in[0]) / 20;
            if (seconds == 50) {
                expect(helper, bot.player.hasEffect(ModEffects.BLISS), "45 s of soaking: Bliss; " + bot.actionBar);
                expect(helper, !bot.player.hasEffect(MobEffects.CONFUSION), "no overload yet");
            } else if (seconds == 155) {
                expect(helper, bot.player.hasEffect(MobEffects.CONFUSION) && bot.player.hasEffect(MobEffects.WEAKNESS), "overstaying overloads the heart");
                expect(helper, plunge.temperature() >= 38 && plunge.temperature() <= 42.5, "the stove holds 38-42 C: " + plunge.temperature());
                bot.leave();
                helper.succeed();
            }
        });
    }

    /** Ducking the head in icy water, and staying until frozen stiff. */
    @GameTest(template = EMPTY, timeoutTicks = 2400)
    public static void coldPlungeHazards(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = readyLodge(helper);
        PlungeControllerBlockEntity plunge = coldPlunge(helper);
        Bot ducks = Bot.join(helper, STAND);
        Bot stays = Bot.join(helper, STAND);
        everyTick(helper, tick -> {
            ducks.tick();
            stays.tick();
            gauge.setClimate(70, 55, 0);
            plunge.setTemperature(6);
            if (tick == 100) {
                ducks.teleport(helper, new BlockPos(9, 2, 9), 0); // on the floor: eyes at 3.6, water up to 3.9
                stays.teleport(helper, new BlockPos(8, 2, 8), 0.5);
            } else if (tick == 160) {
                expect(helper, ducks.heard("head"), "ducking is noticed: " + ducks.chat);
            } else if (tick == 100 + 45 * 20) {
                expect(helper, stays.player.getTicksFrozen() > 100, "45 s in icy water freezes: " + stays.player.getTicksFrozen());
                ducks.teleport(helper, new BlockPos(6, 2, 10), 0);
                stays.teleport(helper, new BlockPos(6, 2, 10), 0);
            } else if (tick == 100 + 45 * 20 + 5) {
                expect(helper, !ducks.player.hasEffect(ModEffects.TEMPERING) && !stays.player.hasEffect(ModEffects.TEMPERING), "neither gets tempered");
                ducks.leave();
                stays.leave();
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ rooms that change

    /** The door opened while steaming: not ready, no penalty; closed again: ready. */
    @GameTest(template = EMPTY, timeoutTicks = 2400)
    public static void airingIsNoFailure(GameTestHelper helper) {
        BathGaugeBlockEntity gauge = readyLodge(helper);
        BlockPos lower = new BlockPos(2, 2, 1);
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        helper.setBlock(lower, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(lower.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        Bot bot = Bot.join(helper, STAND);
        everyTick(helper, tick -> {
            bot.tick();
            gauge.setClimate(70, 55, 0);
            if (tick == 100) {
                expect(helper, gauge.assessment().ready(), "ready with the door closed");
                bot.hold(ItemStack.EMPTY);
                bot.click(helper, lower, Direction.SOUTH);
            } else if (tick == 160) {
                expect(helper, gauge.leaky() && !gauge.assessment().ready(), "open door: leaky");
            } else if (tick == 1000) {
                expect(helper, bot.player.getActiveEffects().isEmpty(), "airing for 45 s is no failure: " + bot.player.getActiveEffects());
                bot.click(helper, lower, Direction.SOUTH);
            } else if (tick == 1060) {
                expect(helper, gauge.assessment().ready(), "closed again: ready");
                bot.leave();
                helper.succeed();
            }
        });
    }

    /** An old gauge outside a demolished room must not hold on to the stove when a new bath is built around it. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void abandonedGaugeLetsGoOfTheStove(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        BathGaugeBlockEntity old = gauge(helper);
        stove.setFuel(StoveBlockEntity.MAX_FUEL);
        BathGaugeBlockEntity[] fresh = new BathGaugeBlockEntity[1];
        everyTick(helper, tick -> {
            if (tick == 100) {
                expect(helper, stove.isLinked(), "the old gauge runs the stove");
                // A wall goes up in front of the old gauge, cutting it off; a new gauge is hung on the other side.
                helper.setBlock(new BlockPos(1, 4, 1), Blocks.AIR);
                for (int x = 2; x <= 4; x++) {
                    for (int y = 2; y <= 4; y++) {
                        if (x != GAUGE.getX() || y != GAUGE.getY()) {
                            helper.setBlock(new BlockPos(x, y, 2), Blocks.OAK_PLANKS);
                        }
                    }
                }
                helper.setBlock(new BlockPos(5, 3, 2), Blocks.AIR); // the old gauge now hangs in the open
                helper.setBlock(new BlockPos(4, 3, 3), Blocks.OAK_PLANKS);
                BlockPos pos = new BlockPos(2, 3, 4);
                helper.setBlock(pos, ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.EAST));
                fresh[0] = helper.getBlockEntity(pos);
            } else if (tick == 1000) {
                expect(helper, old.leaky() && !old.isRemoved(), "the old gauge is still there, in the open");
                expect(helper, !fresh[0].leaky(), "the new room is closed");
                expect(helper, fresh[0].temperature() > 25, "the new gauge gets the heat: " + fresh[0].temperature() + ", old " + old.temperature());
                helper.succeed();
            }
        });
    }
}
