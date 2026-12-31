package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.FIREBOX;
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
import com.radar.bathhouse.board.BathBoardBlock;
import com.radar.bathhouse.board.BathBoardBlock.Half;
import com.radar.bathhouse.board.BathBoardBlockEntity;
import com.radar.bathhouse.board.BoardPage;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.session.BathSessionTracker;
import com.radar.bathhouse.stove.StoveBlockEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The bath board: hanging it up, taking it down, and whether what stands on it is true. */
@GameTestHolder(Bathhouse.MOD_ID)
@PrefixGameTestTemplate(false)
public class BoardTests {
    /** Where the left and the right half of a board on the wall at z = 5 are. */
    private static final BlockPos LEFT = new BlockPos(4, 3, 4);
    private static final BlockPos RIGHT = new BlockPos(3, 3, 4);

    private static void wall(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            for (int y = 1; y <= 4; y++) {
                helper.setBlock(new BlockPos(x, y, 5), Blocks.SPRUCE_PLANKS);
            }
        }
    }

    /** Hangs a board there directly, facing north. */
    private static BathBoardBlockEntity board(GameTestHelper helper, BlockPos left) {
        BlockState state = ModBlocks.BATH_BOARD.get().defaultBlockState().setValue(BathBoardBlock.FACING, Direction.NORTH);
        helper.getLevel().setBlock(helper.absolutePos(left), state, 2 | 16);
        helper.getLevel().setBlock(helper.absolutePos(left.west()), state.setValue(BathBoardBlock.HALF, Half.RIGHT), 2 | 16);
        return helper.getBlockEntity(left);
    }

    private static void expectBoard(GameTestHelper helper, BlockPos left, BlockPos right, Direction facing) {
        for (Half half : Half.values()) {
            BlockPos pos = half == Half.LEFT ? left : right;
            BlockState state = helper.getBlockState(pos);
            expect(helper, state.is(ModBlocks.BATH_BOARD.get()) && state.getValue(BathBoardBlock.HALF) == half && state.getValue(BathBoardBlock.FACING) == facing,
                    "the " + half + " half should be at " + pos + ", there is " + state);
            expect(helper, BathBoardBlock.left(helper.absolutePos(pos), state).equals(helper.absolutePos(left)), half + " half leads to the left one");
        }
        expect(helper, helper.getLevel().getBlockEntity(helper.absolutePos(left)) instanceof BathBoardBlockEntity, "the left half is written on");
        expect(helper, helper.getLevel().getBlockEntity(helper.absolutePos(right)) == null, "the right half has nothing of its own");
    }

    private static boolean isBoard(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).is(ModBlocks.BATH_BOARD.get());
    }

    private static int drops(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1.0),
                item -> item.getItem().is(ModBlocks.BATH_BOARD.get().asItem())).stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    // ------------------------------------------------------------------------------------------------ two halves

    @GameTest(template = EMPTY)
    public static void boardsHangOnWalls(GameTestHelper helper) {
        wall(helper);
        Bot bot = Bot.join(helper, new BlockPos(3, 1, 2));
        BlockPos behind = LEFT.south();
        bot.hold(new ItemStack(ModBlocks.BATH_BOARD.get(), 8));
        bot.click(helper, behind, Direction.NORTH);
        expectBoard(helper, LEFT, RIGHT, Direction.NORTH);
        expect(helper, bot.held().getCount() == 7, "one item makes both halves");

        // no room to the right: it goes to the left
        helper.setBlock(LEFT, Blocks.AIR);
        expect(helper, !isBoard(helper, RIGHT), "a half does not stay alone");
        helper.setBlock(RIGHT, Blocks.SPRUCE_PLANKS);
        bot.click(helper, behind, Direction.NORTH);
        expectBoard(helper, LEFT.east(), LEFT, Direction.NORTH);

        // the same if there is nothing to hang the other half on
        helper.setBlock(LEFT, Blocks.AIR);
        helper.setBlock(RIGHT, Blocks.AIR);
        helper.setBlock(RIGHT.south(), Blocks.GLASS_PANE);
        bot.click(helper, behind, Direction.NORTH);
        expectBoard(helper, LEFT.east(), LEFT, Direction.NORTH);

        // no room at all
        helper.setBlock(LEFT, Blocks.AIR);
        helper.setBlock(LEFT.east(), Blocks.SPRUCE_PLANKS);
        int before = bot.held().getCount();
        bot.click(helper, behind, Direction.NORTH);
        expect(helper, helper.getBlockState(LEFT).isAir() && bot.held().getCount() == before, "half a board is no board");
        bot.leave();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void boardsDropOnce(GameTestHelper helper) {
        Bot bot = Bot.join(helper, new BlockPos(3, 1, 2));
        List<Consumer<GameTestHelper>> ways = List.of(
                test -> bot.player.gameMode.destroyBlock(test.absolutePos(LEFT)),
                test -> bot.player.gameMode.destroyBlock(test.absolutePos(RIGHT)),
                test -> test.setBlock(LEFT.south(), Blocks.AIR),
                test -> test.setBlock(RIGHT.south(), Blocks.AIR));
        for (int i = 0; i < 2 * ways.size(); i++) {
            boolean creative = i >= ways.size();
            if (creative && i % ways.size() >= 2) {
                break; // a wall that goes does not care who took it away
            }
            wall(helper);
            board(helper, LEFT);
            bot.player.setGameMode(creative ? GameType.CREATIVE : GameType.SURVIVAL);
            ways.get(i % ways.size()).accept(helper);
            expect(helper, !isBoard(helper, LEFT) && !isBoard(helper, RIGHT), "way " + i + ": both halves are gone");
            expect(helper, drops(helper) == (creative ? 0 : 1), "way " + i + ": " + drops(helper) + " boards dropped");
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1.0)).forEach(ItemEntity::discard);
        }
        bot.leave();
        helper.succeed();
    }

    /** Structures can be turned and mirrored; the halves have to stay together. */
    @GameTest(template = EMPTY)
    public static void boardsCanBeTurned(GameTestHelper helper) {
        BlockPos left = BlockPos.ZERO;
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos right = left.relative(facing.getCounterClockWise());
            BlockState state = ModBlocks.BATH_BOARD.get().defaultBlockState().setValue(BathBoardBlock.FACING, facing);
            BlockState other = state.setValue(BathBoardBlock.HALF, Half.RIGHT);
            for (Mirror mirror : Mirror.values()) {
                for (Rotation rotation : Rotation.values()) {
                    BlockPos a = StructureTemplate.transform(left, mirror, rotation, BlockPos.ZERO);
                    BlockPos b = StructureTemplate.transform(right, mirror, rotation, BlockPos.ZERO);
                    BlockState turnedA = state.mirror(mirror).rotate(helper.getLevel(), a, rotation);
                    BlockState turnedB = other.mirror(mirror).rotate(helper.getLevel(), b, rotation);
                    BlockPos leftA = BathBoardBlock.left(a, turnedA);
                    BlockPos leftB = BathBoardBlock.left(b, turnedB);
                    expect(helper, leftA.equals(leftB) && (leftA.equals(a) || leftA.equals(b)) && turnedA.getValue(BathBoardBlock.HALF) != turnedB.getValue(BathBoardBlock.HALF),
                            facing + ", " + mirror + ", " + rotation + ": " + turnedA + " at " + a + ", " + turnedB + " at " + b);
                }
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ what stands on it

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
    }

    /** Turns to the page with this title; fails if there is none. */
    private static BoardPage turnTo(GameTestHelper helper, BathBoardBlockEntity board, String title) {
        board.write();
        for (int i = 0; i <= board.page().count(); i++) {
            if (key(board.page().title()).equals(title)) {
                return board.page();
            }
            board.turn(1);
        }
        helper.fail("no page " + title + ", the last one is " + board.page());
        return board.page();
    }

    private static String text(BoardPage page) {
        return page.title().getString() + "\n" + page.lines().stream().map(line -> line.left().getString() + " | " + line.right().getString())
                .collect(Collectors.joining("\n"));
    }

    private static void expectText(GameTestHelper helper, BoardPage page, String... parts) {
        String text = text(page);
        for (String part : parts) {
            expect(helper, text.contains(part), "\"" + part + "\" should stand on the page:\n" + text);
        }
    }

    /** Builds a steam lodge that lacks nothing. It takes a tick until the blocks know of each other: then comes the test. */
    private static void inLodge(GameTestHelper helper, Consumer<BathGaugeBlockEntity> test) {
        shell(helper, Blocks.SPRUCE_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        chamber(helper).addStones(new ItemStack(Items.SMOOTH_BASALT, 12), 12);
        BathGaugeBlockEntity gauge = gauge(helper);
        helper.runAfterDelay(2, () -> {
            stove.setFuel(24000);
            stove.setCoreTemperature(500.0);
            gauge.setClimate(71, 55, 3);
            gauge.reassess();
            test.accept(gauge);
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void boardsTellAboutTheBath(GameTestHelper helper) {
        inLodge(helper, gauge -> {
            BathBoardBlockEntity board = board(helper, new BlockPos(3, 3, 4));
            expect(helper, board.gauge() == gauge, "the board finds the gauge of its room");
            BoardPage page = turnTo(helper, board, "bathhouse.board.title");
            expectText(helper, page, "Steam Lodge (white)", "71° (60–80°)", "55% (40–70%)", "3% (up to 20%)");
            gauge.setClimate(48, 30, 3);
            gauge.reassess();
            board.write();
            expectText(helper, board.page(), "48° (60–80°)", "30% (40–70%)");

            expectText(helper, turnTo(helper, board, "bathhouse.board.advice"), "Warming up", "What to Do");
            expectText(helper, turnTo(helper, board, "block.bathhouse.brick_firebox"), "20:00 left", "12 of 12, excellent", "ash 0 of 8", "goes up the flue", "72°");
            expectText(helper, turnTo(helper, board, "bathhouse.board.room"), "24 m³", "100% (needs 50%)");
            expectText(helper, turnTo(helper, board, "bathhouse.board.level"), "Points: bath 3, guest up to 3", "Massive stove, ash pit | +1", "Level 2, from 3 points", "40 min");
            expectText(helper, turnTo(helper, board, "bathhouse.board.rules"), "60 s", "broom ×3");
        });
    }

    /** What the walls let out, and what wool or hay outside of them does about it. */
    @GameTest(template = EMPTY)
    public static void boardsTellAboutTheHeat(GameTestHelper helper) {
        inLodge(helper, gauge -> {
            BathBoardBlockEntity board = board(helper, new BlockPos(3, 3, 4));
            BoardPage page = turnTo(helper, board, "bathhouse.board.heat_page");
            double difference = gauge.settles() - gauge.outside();
            expect(helper, Math.abs(gauge.settles() - 72) < 0.2 && gauge.scan().wallFaces() == 52, "a stove in a closet: " + gauge.settles() + " " + gauge.scan().wallFaces());
            expectText(helper, page, "Insulated walls | none", "Heat lost at 72° | " + kilowatts(gauge.scan().conductance() * difference), "Heating power | ", "Enough heat for | ",
                    "Wool, hay or moss against the walls outside");
            expect(helper, !text(page).contains("Kept in by insulation"), "nothing keeps it in: " + text(page));
            double bare = gauge.scan().conductance();
            double limit = gauge.limit();

            for (int x = 2; x <= 4; x++) {
                for (int y = 2; y <= 4; y++) {
                    helper.setBlock(new BlockPos(0, y, x), Blocks.WHITE_WOOL);
                    helper.setBlock(new BlockPos(6, y, x), Blocks.HAY_BLOCK);
                    helper.setBlock(new BlockPos(x, y, 0), Blocks.HAY_BLOCK);
                }
                helper.setBlock(new BlockPos(x, 6, 2), Blocks.OAK_LEAVES);
            }
            gauge.rescan();
            page = turnTo(helper, board, "bathhouse.board.heat_page");
            double saved = (bare - gauge.scan().conductance()) * difference;
            expectText(helper, page, "Insulated walls | 57%", "excellent, like wool | 17%", "good, like hay | 34%", "fair, like leaves | 5%", "Kept in by insulation | " + kilowatts(saved),
                    "Enough heat for | " + Math.round(gauge.limit()) + "°");
            expect(helper, saved > 1.5 && gauge.limit() > limit + 20, "it was worth it: " + saved + " kW, " + limit + " -> " + gauge.limit());
            expect(helper, page.lines().size() <= 9 && !text(page).contains("Wool, hay or moss"), "it fits, and good advice is no longer needed: " + text(page));

            // Without a stove one can still see how much heat the bath would take.
            helper.setBlock(FIREBOX, Blocks.AIR);
            gauge.rescan();
            page = turnTo(helper, board, "bathhouse.board.heat_page");
            expectText(helper, page, "Heat lost at 60°");
            expect(helper, !text(page).contains("Heating power") && !text(page).contains("Enough heat for"), "no stove, no power: " + text(page));
        });
    }

    private static String kilowatts(double value) {
        return String.format(Locale.ROOT, "%.1f kW", value);
    }

    /** Every page there is, in every state of the bath: the words are all translated, and nothing has gone to the chat. */
    @GameTest(template = EMPTY)
    public static void boardsAreTurnedLikeABook(GameTestHelper helper) {
        inLodge(helper, gauge -> {
            BathBoardBlockEntity board = board(helper, new BlockPos(3, 3, 4));
            board.write();
            int count = board.page().count();
            expect(helper, count >= 7 && board.page().number() == 0, "bath, advice, stove, room, heat, level, guests: " + board.page());
            Bot bot = Bot.join(helper, new BlockPos(2, 2, 2));
            Set<String> titles = new HashSet<>();
            for (int i = 1; i <= count; i++) {
                bot.click(helper, new BlockPos(2, 3, 4), Direction.NORTH);
                expect(helper, board.page().number() == i % count, "the right half turns to page " + i % count + ", not " + board.page().number());
                titles.add(key(board.page().title()));
            }
            expect(helper, titles.size() >= 7, "every page is about something else: " + titles);
            bot.click(helper, new BlockPos(3, 3, 4), Direction.NORTH);
            expect(helper, board.page().number() == count - 1, "the left half turns back, from the first page to the last one");

            List<Runnable> states = List.of(
                    () -> gauge.setClimate(71, 55, 3),
                    () -> gauge.setClimate(20, 40, 0),
                    () -> gauge.setClimate(119, 90, 80),
                    () -> gauge.setMonoxide(70),
                    () -> helper.setBlock(FIREBOX.above(3), Blocks.STONE),
                    () -> helper.setBlock(FIREBOX.above(), Blocks.AIR),
                    () -> helper.setBlock(FIREBOX.below(), Blocks.STONE),
                    () -> helper.setBlock(FIREBOX, Blocks.AIR),
                    () -> helper.setBlock(new BlockPos(1, 3, 3), Blocks.AIR));
            for (Runnable state : states) {
                state.run();
                gauge.rescan();
                gauge.reassess();
                for (int i = 0; i < count; i++) {
                    board.turn(1);
                    BoardPage page = board.page();
                    expect(helper, !page.isBlank() && page.number() < page.count(), "a page of the book: " + page);
                    bot.read(page.title());
                    page.lines().forEach(line -> {
                        bot.read(line.left());
                        bot.read(line.right());
                    });
                    expect(helper, !page.lines().isEmpty(), "nothing on the page " + page.title().getString());
                }
            }
            expect(helper, bot.untranslated.isEmpty(), "without a translation: " + bot.untranslated);
            expect(helper, bot.chat.isEmpty(), "the chat has nothing to do with it: " + bot.chat);
            bot.leave();
        });
    }

    /** It also hangs in the room before the bath, but it does not know of baths far away. */
    @GameTest(template = EMPTY)
    public static void boardsReachTheNextRoom(GameTestHelper helper) {
        inLodge(helper, gauge -> {
            BlockState board = ModBlocks.BATH_BOARD.get().defaultBlockState().setValue(BathBoardBlock.FACING, Direction.NORTH);
            BlockPos outside = helper.absolutePos(new BlockPos(3, 3, 0));
            helper.getLevel().setBlock(outside, board, 2 | 16);
            expect(helper, helper.getLevel().getBlockEntity(outside) instanceof BathBoardBlockEntity near && near.gauge() == gauge, "it hangs on the outer wall of this bath");

            // a room that is not closed is a reason to look at the board
            helper.setBlock(new BlockPos(1, 3, 3), Blocks.AIR);
            gauge.rescan();
            gauge.reassess();
            if (helper.getLevel().getBlockEntity(outside) instanceof BathBoardBlockEntity near) {
                expect(helper, near.gauge() == gauge, "the gauge is still there");
                expectText(helper, turnTo(helper, near, "bathhouse.board.title"), "Steam Lodge (white)", "The steam room is open");
                expectText(helper, turnTo(helper, near, "bathhouse.board.advice"), "Fill the hole");
            }

            BlockPos far = outside.above(40);
            helper.getLevel().setBlock(far, board, 2 | 16);
            if (helper.getLevel().getBlockEntity(far) instanceof BathBoardBlockEntity alone) {
                alone.write();
                expect(helper, alone.gauge() == null && alone.plunge() == null, "nothing within reach");
                expect(helper, alone.page().count() == 1 && key(alone.page().title()).equals("bathhouse.board.none.title"), "it says so: " + alone.page());
                alone.turn(1);
                expect(helper, alone.page().count() == 1, "there is nothing to turn to");
            } else {
                helper.fail("no board up there");
            }
            helper.getLevel().setBlock(far, Blocks.AIR.defaultBlockState(), 2 | 16);
        });
    }

    /** A gauge that has never seen a closed room. */
    @GameTest(template = EMPTY)
    public static void boardsTellOfOpenRooms(GameTestHelper helper) {
        wall(helper);
        helper.setBlock(new BlockPos(5, 3, 4), ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.NORTH));
        BathBoardBlockEntity board = board(helper, LEFT);
        helper.runAfterDelay(2, () -> {
            BathGaugeBlockEntity gauge = helper.getBlockEntity(new BlockPos(5, 3, 4));
            gauge.rescan();
            gauge.reassess();
            expect(helper, board.gauge() == gauge, "the gauge beside it");
            expectText(helper, turnTo(helper, board, "bathhouse.board.bath"), "The steam room is not closed", "up to 300 blocks");
            expectText(helper, turnTo(helper, board, "bathhouse.board.advice"), "Hang the gauge on the wall of a closed room");
            expect(helper, board.page().count() == 2, "nothing is known about the room yet: " + board.page());
            helper.succeed();
        });
    }

    /** All loungers of a mist hall share one page. */
    @GameTest(template = EMPTY)
    public static void boardsTellAboutLoungers(GameTestHelper helper) {
        shell(helper, Blocks.CALCITE);
        for (int x = 2; x <= 4; x++) {
            helper.setBlock(new BlockPos(x, 2, 4), ModBlocks.WARM_LOUNGER.get());
        }
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.STEAM_GENERATOR.get());
        helper.setBlock(new BlockPos(2, 1, 4), Blocks.REDSTONE_BLOCK);
        BathGaugeBlockEntity gauge = gauge(helper);
        helper.runAfterDelay(2, () -> {
            for (int x = 2; x <= 4; x++) {
                ApplianceBlockEntity lounger = helper.getBlockEntity(new BlockPos(x, 2, 4));
                lounger.advanceSecond();
            }
            gauge.rescan();
            gauge.setClimate(42, 95, 0);
            gauge.reassess();
            BathBoardBlockEntity board = board(helper, new BlockPos(4, 3, 4));
            expectText(helper, turnTo(helper, board, "bathhouse.board.several"), "Warm Marble Lounger ×3", "1 of 3", "not for all", "45°");
            expect(helper, board.page().count() == 8, "bath, advice, loungers, generator, room, heat, level, guests: " + board.page());
            expectText(helper, turnTo(helper, board, "block.bathhouse.steam_generator"), "Works | no", "0.0 of 8 buckets", "Redstone signal | none");
            expectText(helper, turnTo(helper, board, "bathhouse.board.level"), "Warm marble lounger | +1");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void boardsTellAboutThePlunge(GameTestHelper helper) {
        BlockPos thermometer = basin(helper, 3, 3, ModBlocks.PLUNGE_WALL_WOOD.get());
        PlungeControllerBlockEntity plunge = helper.getBlockEntity(thermometer);
        plunge.rescan();
        BathBoardBlockEntity board = board(helper, new BlockPos(4, 5, 2));
        expectText(helper, turnTo(helper, board, "bathhouse.board.plunge"), "The basin is empty");
        expect(helper, board.plunge() == plunge, "the nearest plunge");

        fill(helper, 3, 3, false);
        plunge.rescan();
        plunge.setTemperature(7.0);
        board.write();
        BoardPage page = turnTo(helper, board, "bathhouse.plunge.kind.cold");
        expectText(helper, page, "7° (4–12°)", "4–8°", "8 m³, chillers 0");

        helper.setBlock(thermometer, Blocks.STONE);
        board.write();
        expect(helper, board.plunge() == null || board.plunge() != plunge, "it is not there any more");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void boardsTellWhoIsSteaming(GameTestHelper helper) {
        inLodge(helper, gauge -> {
            BathBoardBlockEntity board = board(helper, new BlockPos(3, 3, 4));
            Bot bot = Bot.join(helper, new BlockPos(2, 2, 3));
            for (int i = 0; i < 5; i++) {
                BathSessionTracker.visit(bot.player, gauge);
            }
            BoardPage page = turnTo(helper, board, "bathhouse.board.guests");
            expectText(helper, page, "bot", "5 of 60 s, level 3", "steady climate", "broom ×3", "no breaks");
            expect(helper, page.lines().size() == 2, "one guest, two rows: " + text(page));
            bot.leave();
            board.write();
            expect(helper, key(board.page().title()).equals("bathhouse.board.rules"), "nobody there: how to steam, on the same page: " + board.page());
            expect(helper, board.page().number() == page.number() && board.page().count() == page.count(), "the pages stay in their order");
        });
    }

    /** The open page is remembered, and clients get to see it. */
    @GameTest(template = EMPTY)
    public static void boardsKeepTheirPage(GameTestHelper helper) {
        inLodge(helper, gauge -> {
            BlockPos at = new BlockPos(3, 3, 4);
            BathBoardBlockEntity board = board(helper, at);
            BoardPage page = turnTo(helper, board, "bathhouse.board.level");
            HolderLookup.Provider registries = helper.getLevel().registryAccess();

            CompoundTag saved = board.saveWithFullMetadata(registries);
            expect(helper, !saved.contains("Page"), "what stands there is written again, not saved: " + saved);
            BlockEntity loaded = BlockEntity.loadStatic(helper.absolutePos(at), board.getBlockState(), saved, registries);
            expect(helper, loaded instanceof BathBoardBlockEntity, "it loads");
            loaded.setLevel(helper.getLevel());
            ((BathBoardBlockEntity) loaded).write();
            expect(helper, key(((BathBoardBlockEntity) loaded).page().title()).equals("bathhouse.board.level"), "still the same page");

            BathBoardBlockEntity client = new BathBoardBlockEntity(helper.absolutePos(at), board.getBlockState());
            client.loadWithComponents(board.getUpdateTag(registries), registries);
            expect(helper, client.page().equals(page), "a client gets the page as it is:\n" + client.page() + "\n" + page);
            List<BoardPage> all = new ArrayList<>();
            for (int i = 0; i < page.count(); i++) {
                board.turn(1);
                all.add(board.page());
                client.loadWithComponents(board.getUpdateTag(registries), registries);
                expect(helper, client.page().equals(board.page()), "page " + i + " arrives: " + client.page() + "\n" + board.page());
            }
            expect(helper, new HashSet<>(all).size() == page.count(), "all pages differ");
        });
    }
}
