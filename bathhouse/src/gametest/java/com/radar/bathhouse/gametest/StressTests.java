package com.radar.bathhouse.gametest;

import static com.radar.bathhouse.gametest.TestWorld.EMPTY;
import static com.radar.bathhouse.gametest.TestWorld.FIREBOX;
import static com.radar.bathhouse.gametest.TestWorld.basin;
import static com.radar.bathhouse.gametest.TestWorld.chamber;
import static com.radar.bathhouse.gametest.TestWorld.everyTick;
import static com.radar.bathhouse.gametest.TestWorld.expect;
import static com.radar.bathhouse.gametest.TestWorld.fill;
import static com.radar.bathhouse.gametest.TestWorld.gauge;
import static com.radar.bathhouse.gametest.TestWorld.shell;
import static com.radar.bathhouse.gametest.TestWorld.stove;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.block.ApplianceBlockEntity;
import com.radar.bathhouse.block.BathGaugeBlock;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.Climate;
import com.radar.bathhouse.climate.Insulation;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.RoomScanner;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.climate.WallMaterial;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.plunge.PlungeStoveBlockEntity;
import com.radar.bathhouse.registry.ModBlocks;
import com.radar.bathhouse.registry.ModEffects;
import com.radar.bathhouse.stove.FireboxBlock;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlock;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import com.radar.bathhouse.stove.StoveStructure;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Every combination, random abuse, saving and loading, machines, other worlds and extreme settings. */
@GameTestHolder("bathhouse_stress")
@PrefixGameTestTemplate(false)
public class StressTests {
    private static final List<Block> FIREBOXES = List.of(ModBlocks.STEEL_FIREBOX.get(), ModBlocks.CAST_IRON_FIREBOX.get(),
            ModBlocks.BRICK_FIREBOX.get(), ModBlocks.HEATING_ELEMENT.get());

    private static List<Block> chambers() {
        List<Block> list = new ArrayList<>();
        list.add(null);
        list.addAll(List.of(ModBlocks.CLOSED_HEATER.get(), ModBlocks.OPEN_HEATER.get(), ModBlocks.BOILER.get()));
        return list;
    }

    // ------------------------------------------------------------------------------------------------ physics

    /**
     * Every stove that can be built, fired for an hour in a closed room: temperatures stay finite and bounded, more
     * fuel never makes a colder room, and nothing burns above its limit.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void everyStoveForAnHour(GameTestHelper helper) {
        int built = 0;
        for (Block wall : new Block[]{Blocks.OAK_PLANKS, Blocks.WHITE_WOOL}) {
            for (Block firebox : FIREBOXES) {
                for (Block chamber : chambers()) {
                    for (int options = 0; options < 8; options++) {
                        boolean chimney = (options & 1) != 0;
                        boolean ashPit = (options & 2) != 0;
                        boolean cladding = (options & 4) != 0;
                        shell(helper, wall);
                        for (int y = 6; y <= 7; y++) {
                            helper.setBlock(new BlockPos(3, y, 3), Blocks.AIR);
                        }
                        StoveBlockEntity stove = stove(helper, firebox, ashPit, chamber, chimney);
                        helper.setBlock(FIREBOX.south(), cladding ? ModBlocks.STOVE_CLADDING.get() : Blocks.AIR);
                        helper.setBlock(FIREBOX.south().above(), cladding ? ModBlocks.STOVE_CLADDING.get() : Blocks.AIR);
                        if (firebox == ModBlocks.HEATING_ELEMENT.get()) {
                            helper.setBlock(FIREBOX.west(), Blocks.REDSTONE_BLOCK);
                        }
                        if (chamber != null && helper.getBlockEntity(FIREBOX.above()) instanceof StovePartBlockEntity part) {
                            part.addStones(new ItemStack(Items.BASALT, 16), 16);
                            if (part.water() != null) {
                                part.water().fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
                            }
                        }
                        BathGaugeBlockEntity gauge = gauge(helper);
                        String what = firebox + " + " + chamber + (chimney ? " chimney" : "") + (ashPit ? " ash pit" : "") + (cladding ? " cladding" : "")
                                + " in " + wall;
                        gauge.simulate(1.0);
                        for (int s = 0; s < 3600; s++) {
                            stove.setFuel(StoveBlockEntity.MAX_FUEL);
                            stove.advanceSecond();
                            gauge.simulate(1.0);
                        }
                        double t = gauge.temperature();
                        double core = stove.coreTemperature();
                        expect(helper, Double.isFinite(t) && Double.isFinite(core) && Double.isFinite(gauge.humidity()), what + ": not a number");
                        expect(helper, t > 30 && t < 400, what + ": the room is at " + t);
                        expect(helper, core > 60 && core <= stove.firebox().maxCore() + 40, what + ": the core is at " + core);
                        expect(helper, gauge.smoke() >= 0 && gauge.smoke() <= 100, what + ": smoke " + gauge.smoke());
                        expect(helper, gauge.humidity() >= 0 && gauge.humidity() <= 100, what + ": humidity " + gauge.humidity());
                        built++;
                    }
                }
            }
        }
        expect(helper, built == 2 * 4 * 4 * 8, "all combinations built: " + built);
        helper.succeed();
    }

    /** With the fire out everything returns to the outside temperature and stops there. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void everythingCoolsDown(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), true);
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.setClimate(90, 60, 80);
        stove.setCoreTemperature(480);
        double last = 481;
        for (int s = 0; s < 4 * 3600; s++) {
            stove.advanceSecond();
            gauge.simulate(1.0);
            expect(helper, stove.coreTemperature() <= last + 1e-9, "a stove without fuel only cools, " + last + " -> " + stove.coreTemperature());
            last = stove.coreTemperature();
        }
        double ambient = Climate.ambientTemperature(helper.getLevel(), helper.absolutePos(FIREBOX));
        expect(helper, Math.abs(gauge.temperature() - ambient) < 0.5 && Math.abs(last - ambient) < 1, "back to " + ambient + ": room "
                + gauge.temperature() + ", core " + last);
        expect(helper, Math.abs(gauge.humidity() - 50) < 2 && gauge.smoke() < 0.01, "fresh air again: " + gauge.humidity() + " %, smoke " + gauge.smoke());
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ classification

    /**
     * The ranges from the reference data, checked against the classifier on a fine grid: heat, humidity, walls and smoke
     * decide which bath it is, and whatever stove makes them does not matter. No climate is two baths at once.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void classificationGrid(GameTestHelper helper) {
        record Range(BathType type, Block wall, int t0, int t1, int h0, int h1) {
        }
        List<Range> ranges = List.of(new Range(BathType.STEAM, Blocks.OAK_PLANKS, 60, 80, 40, 70), new Range(BathType.EMBER, Blocks.OAK_PLANKS, 80, 110, 5, 15),
                new Range(BathType.MIST, Blocks.STONE_BRICKS, 35, 50, 90, 100));
        for (Block wall : new Block[]{Blocks.OAK_PLANKS, Blocks.STONE_BRICKS}) {
            for (Block chamber : new Block[]{Blocks.AIR, ModBlocks.CLOSED_HEATER.get(), ModBlocks.OPEN_HEATER.get(), ModBlocks.BOILER.get()}) {
                for (SmokeVariant variant : SmokeVariant.values()) {
                    shell(helper, wall);
                    for (int y = 4; y <= 6; y++) {
                        helper.setBlock(new BlockPos(3, y, 3), y == 5 ? wall : Blocks.AIR);
                    }
                    helper.setBlock(new BlockPos(2, 5, 4), variant == SmokeVariant.GRAY ? ModBlocks.CHIMNEY.get() : wall);
                    stove(helper, ModBlocks.STEEL_FIREBOX.get(), true, chamber, variant == SmokeVariant.WHITE);
                    if (chamber == Blocks.AIR && variant == SmokeVariant.WHITE) {
                        helper.setBlock(FIREBOX.above(), ModBlocks.CHIMNEY.get());
                    }
                    BathGaugeBlockEntity gauge = gauge(helper);
                    expect(helper, gauge.variant() == variant, "expected " + variant + ", got " + gauge.variant());
                    double maxSmoke = switch (variant) {
                        case WHITE -> 20;
                        case GRAY -> 35;
                        case BLACK -> 10;
                    };
                    for (int t = -20; t <= 160; t += 1) {
                        for (int h = 0; h <= 100; h += 1) {
                            for (double smoke : new double[]{0, maxSmoke - 0.1, maxSmoke + 0.1}) {
                                gauge.setClimate(t, h, smoke);
                                gauge.reassess();
                                // compare in the same rounding as the simulation keeps humidity
                                double rh = gauge.humidity();
                                BathType should = null;
                                for (Range r : ranges) {
                                    if (r.wall() == wall && (r.type() != BathType.MIST || variant == SmokeVariant.WHITE) && smoke <= maxSmoke
                                            && t >= r.t0() && t <= r.t1() && rh >= r.h0() && rh <= r.h1()) {
                                        expect(helper, should == null, "two baths at once at " + t + " C, " + h + " %");
                                        should = r.type();
                                    }
                                }
                                BathType got = gauge.assessment().type();
                                if (should != got) {
                                    helper.fail(chamber + " in " + wall + ", " + variant + ", at " + t + " C, " + h + " %, smoke " + smoke + ": should be " + should + ", got " + got);
                                }
                            }
                        }
                    }
                }
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ rooms

    /** A block that borders the air of a room, and the way out of the room there. */
    private record Face(BlockPos block, Direction outwards) {
    }

    /** What the scanner is checked against. */
    private record Textbook(int volume, List<Face> faces, int wood) {
    }

    /** The plain textbook flood fill; null if the room is too large. */
    private static Textbook referenceScan(Level level, BlockPos start, int maxVolume) {
        LongOpenHashSet seen = new LongOpenHashSet();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start.asLong());
        queue.add(start);
        List<Face> faces = new ArrayList<>();
        int wood = 0;
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (seen.contains(next.asLong())) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (RoomScanner.isPassable(level, next, state)) {
                    seen.add(next.asLong());
                    if (seen.size() > maxVolume) {
                        return null;
                    }
                    queue.add(next);
                } else {
                    faces.add(new Face(next, dir));
                    if (WallMaterial.of(state) == WallMaterial.WOOD) {
                        wood++;
                    }
                }
            }
        }
        return new Textbook(seen.size(), faces, wood);
    }

    /** Random caves of planks, stone, slabs, trapdoors and holes: the scanner agrees with the textbook. */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void randomRooms(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RandomSource random = RandomSource.create(20260101L);
        BlockState[] fillers = {Blocks.OAK_PLANKS.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.OAK_SLAB.defaultBlockState(),
                Blocks.GLASS.defaultBlockState(), Blocks.OAK_TRAPDOOR.defaultBlockState(),
                Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.OPEN, true), Blocks.WHITE_CARPET.defaultBlockState(),
                Blocks.TORCH.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState()};
        int closed = 0;
        int open = 0;
        for (int round = 0; round < 300; round++) {
            float density = 0.25F + random.nextFloat() * 0.35F;
            boolean hole = random.nextInt(4) == 0;
            for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 10, 7, 10)) {
                boolean boundary = pos.getX() == 1 || pos.getX() == 10 || pos.getY() == 1 || pos.getY() == 7 || pos.getZ() == 1 || pos.getZ() == 10;
                BlockState state = boundary ? Blocks.OAK_PLANKS.defaultBlockState()
                        : random.nextFloat() < density ? fillers[random.nextInt(fillers.length)] : Blocks.AIR.defaultBlockState();
                level.setBlock(helper.absolutePos(pos), state, Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_CLIENTS);
            }
            if (hole) {
                level.setBlock(helper.absolutePos(new BlockPos(1, 4, 5)), Blocks.AIR.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
                level.setBlock(helper.absolutePos(new BlockPos(2, 4, 5)), Blocks.AIR.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
            }
            BlockPos start = helper.absolutePos(new BlockPos(2, 4, 5));
            level.setBlock(start, ModBlocks.BATH_GAUGE.get().defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
            int max = 60 + random.nextInt(400);
            Textbook expected = referenceScan(level, start, max);
            RoomScan scan = RoomScanner.scan(level, start, max);
            if (expected == null) {
                open++;
                expect(helper, !scan.enclosed(), "round " + round + ": the textbook says too big or open");
            } else {
                closed++;
                expect(helper, scan.enclosed() && scan.volume() == expected.volume(), "round " + round + ": volume " + scan.volume() + ", expected " + expected.volume());
                expect(helper, scan.wallFaces() == expected.faces().size(), "round " + round + ": faces " + scan.wallFaces() + ", expected " + expected.faces().size());
                expect(helper, scan.faces(WallMaterial.WOOD) == expected.wood(), "round " + round + ": wood " + scan.faces(WallMaterial.WOOD) + ", expected " + expected.wood());
            }
        }
        expect(helper, closed > 50 && open > 20, "both kinds were tried: " + closed + " closed, " + open + " open");
        helper.succeed();
    }

    /**
     * Blocks in a wall by hand: how much heat they let through as the wall itself, kW/°C, where 0 stands for insulation that is
     * no wall of its own, and how many wooden walls they are worth as insulation.
     */
    private static final Map<Block, double[]> BY_HAND = Map.ofEntries(
            Map.entry(Blocks.OAK_PLANKS, new double[]{0.003, 0.0}), Map.entry(Blocks.OAK_SLAB, new double[]{0.003, 0.0}),
            Map.entry(Blocks.OAK_TRAPDOOR, new double[]{0.003, 0.0}), Map.entry(Blocks.STONE, new double[]{0.004, 0.0}),
            Map.entry(Blocks.PACKED_MUD, new double[]{0.004, 0.5}), Map.entry(Blocks.GLASS, new double[]{0.0125, 0.0}),
            Map.entry(Blocks.IRON_BLOCK, new double[]{0.005, 0.0}), Map.entry(Blocks.WHITE_WOOL, new double[]{0.0, 2.0}),
            Map.entry(Blocks.HAY_BLOCK, new double[]{0.0, 1.0}), Map.entry(Blocks.WHITE_CARPET, new double[]{0.0, 1.0}),
            Map.entry(Blocks.OAK_LEAVES, new double[]{0.0, 0.5}), Map.entry(Blocks.SNOW_BLOCK, new double[]{0.0, 0.5}));

    /** Heat through one face, worked out step by step, kW/°C: as it is, without any insulation, with wool if there is none; and the best insulation. */
    private static double[] referenceLoss(Level level, Face face) {
        double wall = 0.0;
        double layers = 0.0;
        double best = 0.0;
        BlockPos pos = face.block();
        for (int i = 0; i < 4; i++) {
            BlockState state = level.getBlockState(pos);
            double[] block = BY_HAND.get(state.getBlock());
            if (block == null || state.getOptionalValue(BlockStateProperties.OPEN).orElse(false)) {
                break; // air, a torch, a lone post, an open trapdoor: here the cold comes in
            }
            wall = wall == 0.0 ? block[0] : wall;
            layers += block[1];
            best = Math.max(best, block[1]);
            pos = pos.relative(face.outwards());
        }
        double bare = wall == 0.0 ? 0.005 : wall;
        double loss = wall == 0.0 ? Math.min(0.005, 0.003 / layers) : 1.0 / (1.0 / wall + layers / 0.003);
        return new double[]{loss, bare, layers == 0.0 ? 1.0 / (1.0 / bare + 2.0 / 0.003) : loss, best};
    }

    /** Rooms with random things in them and up to three random layers around them: the loss of heat is that of the textbook. */
    @GameTest(template = "wide", timeoutTicks = 400)
    public static void randomInsulation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RandomSource random = RandomSource.create(20261231L);
        BlockState air = Blocks.AIR.defaultBlockState();
        List<BlockState> fillers = new ArrayList<>();
        BY_HAND.keySet().stream().sorted(Comparator.comparing(Block::getDescriptionId)).forEach(block -> {
            BlockState state = block.defaultBlockState();
            fillers.add(state.hasProperty(BlockStateProperties.PERSISTENT) ? state.setValue(BlockStateProperties.PERSISTENT, true) : state);
        });
        List<BlockState> walls = fillers.stream().filter(state -> state.isSolidRender(level, helper.absolutePos(BlockPos.ZERO)) || state.is(Blocks.GLASS)).toList();
        fillers.add(Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.OPEN, true));
        fillers.add(Blocks.TORCH.defaultBlockState());
        fillers.add(Blocks.OAK_FENCE.defaultBlockState());
        double[] seen = new double[4];
        for (int round = 0; round < 100; round++) {
            float inside = random.nextFloat() * 0.4F;
            float outside = random.nextFloat();
            for (BlockPos pos : BlockPos.betweenClosed(2, 1, 2, 17, 12, 17)) {
                int x = Math.max(5 - pos.getX(), pos.getX() - 14);
                int y = Math.max(4 - pos.getY(), pos.getY() - 9);
                int z = Math.max(5 - pos.getZ(), pos.getZ() - 14);
                int out = Math.max(x, Math.max(y, z)); // 0 in the wall, less than that in the room
                BlockState state = out == 0 ? walls.get(random.nextInt(walls.size()))
                        : random.nextFloat() < (out < 0 ? inside : outside) ? fillers.get(random.nextInt(fillers.size())) : air;
                level.setBlock(helper.absolutePos(pos), state, Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_CLIENTS);
            }
            BlockPos start = helper.absolutePos(new BlockPos(8, 6, 8));
            level.setBlock(start, ModBlocks.BATH_GAUGE.get().defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
            Textbook room = referenceScan(level, start, 300);
            RoomScan scan = RoomScanner.scan(level, start, 300);
            expect(helper, scan.enclosed() && scan.wallFaces() == room.faces().size(), "round " + round + ": the same room");
            double[] sums = new double[3];
            int[] insulated = new int[4];
            for (Face face : room.faces()) {
                double[] loss = referenceLoss(level, face);
                for (int i = 0; i < 3; i++) {
                    sums[i] += loss[i];
                }
                insulated[loss[3] == 0.0 ? 0 : loss[3] == 0.5 ? 1 : loss[3] == 1.0 ? 2 : 3]++;
            }
            double[] got = {scan.conductance(), scan.bareConductance(), scan.woolConductance()};
            for (int i = 0; i < 3; i++) {
                expect(helper, Math.abs(got[i] - sums[i]) < 1.0e-9, "round " + round + ", as it is, bare, in wool: " + List.of(got[0], got[1], got[2])
                        + ", expected " + List.of(sums[0], sums[1], sums[2]));
            }
            expect(helper, scan.conductance() <= scan.bareConductance() + 1.0e-9 && scan.woolConductance() <= scan.conductance() + 1.0e-9, "insulation never makes it worse");
            for (Insulation quality : Insulation.values()) {
                double share = (double) insulated[quality.ordinal()] / room.faces().size();
                expect(helper, Math.abs(scan.insulated(quality) - share) < 1.0e-9, "round " + round + ": " + quality + " " + scan.insulated(quality) + ", expected " + share);
                seen[quality.ordinal()] += share;
            }
        }
        for (double share : seen) {
            expect(helper, share > 5.0, "every kind was tried: " + List.of(seen[0], seen[1], seen[2], seen[3]));
        }
        helper.succeed();
    }

    /** With nobody around the gauge looks at its room only every ten seconds — but it does look. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void idleRoomIsStillWatched(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        helper.runAtTickTime(100, () -> helper.setBlock(new BlockPos(1, 3, 3), Blocks.AIR));
        helper.runAtTickTime(100 + 230, () -> {
            expect(helper, gauge.leaky(), "a hole is noticed within ten seconds");
            helper.setBlock(new BlockPos(1, 3, 3), Blocks.OAK_PLANKS);
        });
        helper.runAtTickTime(100 + 460, () -> {
            expect(helper, !gauge.leaky(), "and that it is mended, too");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------------ random abuse

    /** Thousands of random placements, clicks and breaks, ticking all the while; stones, fuel and water never multiply. */
    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void randomAbuse(GameTestHelper helper) {
        RandomSource random = RandomSource.create(77L);
        List<Block> blocks = new ArrayList<>();
        ModBlocks.BLOCKS.getEntries().forEach(b -> blocks.add(b.get()));
        blocks.add(Blocks.AIR);
        blocks.add(Blocks.AIR);
        blocks.add(Blocks.WATER);
        blocks.add(Blocks.REDSTONE_BLOCK);
        blocks.add(Blocks.OAK_PLANKS);
        Item[] items = {Items.BASALT, Items.COBBLESTONE, Items.OAK_LOG, Items.WATER_BUCKET, Items.BUCKET, Items.LAVA_BUCKET, Items.BLUE_ICE,
                Items.DANDELION, Items.AIR, com.radar.bathhouse.registry.ModItems.LADLE.get(), com.radar.bathhouse.registry.ModItems.BATH_BROOM.get()};
        Bot bot = Bot.join(helper, new BlockPos(3, 5, 3));
        bot.player.setInvulnerable(true);
        int[] basaltIn = {0};
        everyTick(helper, tick -> {
            bot.tick();
            if (tick % 40 == 0) { // hundreds of dropped things on a heap are what takes the time, not the mod
                helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4.0)).forEach(ItemEntity::discard);
            }
            for (int i = 0; i < 12; i++) {
                BlockPos pos = new BlockPos(1 + random.nextInt(6), 2 + random.nextInt(4), 1 + random.nextInt(6));
                BlockState now = helper.getBlockState(pos);
                switch (random.nextInt(4)) {
                    case 0 -> {
                        Block block = blocks.get(random.nextInt(blocks.size()));
                        BlockState state = block.getStateDefinition().getPossibleStates().get(random.nextInt(block.getStateDefinition().getPossibleStates().size()));
                        if (state.getFluidState().isEmpty() || block == Blocks.WATER) {
                            helper.getLevel().setBlock(helper.absolutePos(pos), state, Block.UPDATE_ALL);
                        }
                    }
                    case 1, 2 -> {
                        Item item = items[random.nextInt(items.length)];
                        ItemStack stack = item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, item.getDefaultMaxStackSize() > 1 ? 1 + random.nextInt(8) : 1);
                        if (stack.getBurnTime(null) > 0 && now.isAir()) {
                            continue;
                        }
                        if (stack.is(Items.LAVA_BUCKET) && !(now.getBlock() instanceof FireboxBlock)) {
                            continue; // lava would only burn the test down
                        }
                        bot.hold(stack);
                        bot.sneak(random.nextInt(3) == 0);
                        bot.click(helper, pos, Direction.getRandom(random));
                    }
                    default -> helper.getLevel().destroyBlock(helper.absolutePos(pos), true, bot.player);
                }
            }
            for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 6, 5, 6)) {
                BlockEntity be = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
                if (be instanceof StoveBlockEntity stove) {
                    expect(helper, Double.isNaN(stove.coreTemperature()) || stove.coreTemperature() > -60 && stove.coreTemperature() < 900,
                            "core " + stove.coreTemperature());
                    expect(helper, stove.fuel() >= 0, "fuel " + stove.fuel());
                    stove.statusLine();
                } else if (be instanceof StovePartBlockEntity part) {
                    expect(helper, part.stoneCount() <= part.stoneCapacity() && part.ash() <= StovePartBlockEntity.MAX_ASH, "overfull part");
                    basaltIn[0] = Math.max(basaltIn[0], part.stoneCount());
                } else if (be instanceof BathGaugeBlockEntity gauge) {
                    expect(helper, Double.isFinite(gauge.temperature()) && gauge.temperature() < 900, "room " + gauge.temperature());
                }
            }
            if (tick == 2000) {
                expect(helper, basaltIn[0] > 0, "the abuse did reach the heaters");
                bot.leave();
                for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 7, 7)) {
                    helper.getLevel().setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                helper.killAllEntities();
                helper.succeed();
            }
        });
    }

    /** What goes in comes out: breaking a full heater, ash pit and every block of the mod gives back exactly its contents. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void breakingGivesBackExactly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(5, 3, 5);
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            for (boolean explode : new boolean[]{false, true}) {
                helper.killAllEntities();
                helper.setBlock(pos, block);
                int stones = 0;
                int ash = 0;
                if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof StovePartBlockEntity part) {
                    stones = part.addStones(new ItemStack(Items.TUFF, 64), 64);
                    if (block == ModBlocks.ASH_PIT.get()) {
                        for (int i = 0; i < 5; i++) {
                            part.addAsh();
                        }
                        ash = 5;
                    }
                }
                if (explode) {
                    level.explode(null, helper.absolutePos(pos).getX() + 0.5, helper.absolutePos(pos).getY() + 0.5, helper.absolutePos(pos).getZ() + 0.5,
                            2.0F, Level.ExplosionInteraction.TNT);
                } else {
                    level.destroyBlock(helper.absolutePos(pos), true);
                }
                helper.assertBlockPresent(Blocks.AIR, pos);
                int tuff = 0;
                int meal = 0;
                int self = 0;
                for (ItemEntity item : helper.getEntities(EntityType.ITEM)) {
                    ItemStack stack = item.getItem();
                    tuff += stack.is(Items.TUFF) ? stack.getCount() : 0;
                    meal += stack.is(Items.BONE_MEAL) ? stack.getCount() : 0;
                    self += stack.is(block.asItem()) ? stack.getCount() : 0;
                }
                String how = entry.getId() + (explode ? " blown up" : " broken");
                expect(helper, tuff == stones && meal == ash, how + ": " + tuff + " of " + stones + " stones, " + meal + " of " + ash + " ash");
                expect(helper, explode ? self <= 1 : self == 1, how + ": drops itself, got " + self);
            }
        }
        helper.killAllEntities();
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ saving

    /** Every block entity: save, load into a fresh one, compare. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void saveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        shell(helper, Blocks.OAK_PLANKS);
        StoveBlockEntity stove = stove(helper, ModBlocks.BRICK_FIREBOX.get(), true, ModBlocks.CLOSED_HEATER.get(), false);
        stove.setFuel(12345);
        stove.setCoreTemperature(321.5);
        chamber(helper).addStones(new ItemStack(Items.BASALT, 7), 7);
        chamber(helper).addStones(new ItemStack(Items.COBBLESTONE, 2), 2);
        StovePartBlockEntity pit = helper.getBlockEntity(FIREBOX.below());
        pit.addAsh();
        pit.addAsh();
        helper.setBlock(FIREBOX.above(2), ModBlocks.WATER_TANK.get());
        StovePartBlockEntity tank = helper.getBlockEntity(FIREBOX.above(2));
        tank.water().fill(new FluidStack(Fluids.WATER, 2500), IFluidHandler.FluidAction.EXECUTE);
        for (int i = 0; i < 300; i++) {
            tank.heatWater(true, 10, 1);
        }
        BathGaugeBlockEntity gauge = gauge(helper);
        gauge.setClimate(66, 44, 5);
        helper.setBlock(new BlockPos(8, 2, 2), ModBlocks.STEAM_GENERATOR.get());
        ApplianceBlockEntity generator = helper.getBlockEntity(new BlockPos(8, 2, 2));
        generator.tank().fill(new FluidStack(Fluids.WATER, 3210), IFluidHandler.FluidAction.EXECUTE);
        BlockPos thermometer = basin(helper, 8, 8, ModBlocks.PLUNGE_WALL_WOOD.get());
        fill(helper, 8, 8, true);
        PlungeControllerBlockEntity plunge = helper.getBlockEntity(thermometer);
        plunge.setTemperature(7.25);
        plunge.setHerbs(true);
        helper.setBlock(new BlockPos(10, 2, 8), ModBlocks.PLUNGE_STOVE.get());
        PlungeStoveBlockEntity plungeStove = helper.getBlockEntity(new BlockPos(10, 2, 8));
        plungeStove.setFuel(777);

        for (BlockEntity be : new BlockEntity[]{stove, chamber(helper), pit, tank, gauge, generator, plunge, plungeStove}) {
            CompoundTag saved = be.saveWithFullMetadata(level.registryAccess());
            BlockEntity loaded = BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), saved, level.registryAccess());
            expect(helper, loaded != null && loaded.getClass() == be.getClass(), "loads as itself: " + saved);
            CompoundTag again = loaded.saveWithFullMetadata(level.registryAccess());
            expect(helper, saved.equals(again), "saved " + saved + " but came back as " + again);
        }
        // Broken data must not crash the world.
        CompoundTag junk = new CompoundTag();
        junk.putString("Core", "hot");
        junk.putInt("Fuel", -5);
        junk.putInt("Ash", 999);
        junk.putDouble("Temperature", Double.NaN);
        junk.putDouble("Vapour", Double.POSITIVE_INFINITY);
        junk.putDouble("Smoke", -40);
        for (BlockEntity be : new BlockEntity[]{stove, chamber(helper), pit, tank, gauge, generator, plunge, plungeStove}) {
            be.loadWithComponents(junk, level.registryAccess());
        }
        expect(helper, stove.fuel() >= 0 && pit.ash() <= StovePartBlockEntity.MAX_ASH, "junk is clamped: fuel " + stove.fuel() + ", ash " + pit.ash());
        gauge.rescan();
        gauge.simulate(1);
        gauge.reassess();
        expect(helper, Double.isFinite(gauge.temperature()) && Double.isFinite(gauge.humidity()) && gauge.smoke() >= 0,
                "junk climate is repaired: " + gauge.temperature() + " C, " + gauge.humidity() + " %, smoke " + gauge.smoke());
        helper.succeed();
    }

    /** A running bath in a chunk that is unloaded to disk and loaded again. */
    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void chunkUnloadsAndReturns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(9000, 100, 9000);
        ChunkPos chunk = new ChunkPos(at);
        level.setChunkForced(chunk.x, chunk.z, true);
        int[] phase = {0};
        everyTick(helper, tick -> {
            if (phase[0] == 0 && tick >= 20) {
                for (BlockPos old : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(4, 2, 1))) {
                    level.setBlockAndUpdate(old, Blocks.AIR.defaultBlockState()); // the test world is kept between runs
                }
                level.setBlockAndUpdate(at, ModBlocks.BRICK_FIREBOX.get().defaultBlockState());
                level.setBlockAndUpdate(at.above(), ModBlocks.OPEN_HEATER.get().defaultBlockState());
                level.setBlockAndUpdate(at.east(3).north(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(at.east(3), ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.SOUTH));
                ((StovePartBlockEntity) level.getBlockEntity(at.above())).addStones(new ItemStack(Items.TUFF, 9), 9);
                ((StoveBlockEntity) level.getBlockEntity(at)).setFuel(5000);
                ((StoveBlockEntity) level.getBlockEntity(at)).setCoreTemperature(250);
                phase[0] = 1;
            } else if (phase[0] == 1 && tick >= 60) {
                level.setChunkForced(chunk.x, chunk.z, false);
                phase[0] = 2;
            } else if (phase[0] == 2 && !level.hasChunk(chunk.x, chunk.z)) {
                phase[0] = 3;
                level.setChunkForced(chunk.x, chunk.z, true);
            } else if (phase[0] == 3 && level.hasChunk(chunk.x, chunk.z)) {
                StoveBlockEntity stove = (StoveBlockEntity) level.getBlockEntity(at);
                StovePartBlockEntity heater = (StovePartBlockEntity) level.getBlockEntity(at.above());
                expect(helper, stove != null && heater != null, "the stove is still there");
                expect(helper, heater.stoneCount() == 9 && heater.stoneQuality() == 2.0, "with its stones: " + heater.stoneCount());
                expect(helper, stove.fuel() > 4000 && stove.fuel() <= 5000 && stove.coreTemperature() > 200, "burning on: fuel " + stove.fuel()
                        + ", core " + stove.coreTemperature());
                level.setChunkForced(chunk.x, chunk.z, false);
                helper.succeed();
            }
            expect(helper, tick < 3900, "stuck in phase " + phase[0]);
        });
    }

    /** Blueprint mods and structure blocks rotate and mirror builds: the stove must still assemble. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void rotatedStoves(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = new BlockPos(2, 2, 2);
        helper.setBlock(core, ModBlocks.BRICK_FIREBOX.get().defaultBlockState().setValue(FireboxBlock.FACING, Direction.NORTH));
        helper.setBlock(core.below(), ModBlocks.ASH_PIT.get());
        helper.setBlock(core.above(), ModBlocks.CLOSED_HEATER.get());
        helper.setBlock(core.above(2), ModBlocks.CHIMNEY.get());
        helper.setBlock(core.north(), ModBlocks.FUEL_TUNNEL.get());
        helper.setBlock(core.east(), ModBlocks.STOVE_CLADDING.get());
        ((StovePartBlockEntity) helper.getBlockEntity(core.above())).addStones(new ItemStack(Items.BASALT, 5), 5);
        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(level, helper.absolutePos(new BlockPos(1, 1, 1)), new net.minecraft.core.Vec3i(3, 4, 3), false, null);
        for (Rotation rotation : Rotation.values()) {
            for (net.minecraft.world.level.block.Mirror mirror : net.minecraft.world.level.block.Mirror.values()) {
                BlockPos pivot = helper.absolutePos(new BlockPos(7, 1, 7));
                for (BlockPos pos : BlockPos.betweenClosed(4, 1, 4, 11, 5, 11)) {
                    helper.setBlock(pos, Blocks.AIR);
                }
                template.placeInWorld(level, pivot, pivot, new StructurePlaceSettings().setRotation(rotation).setMirror(mirror), level.random, Block.UPDATE_CLIENTS);
                BlockPos found = null;
                for (BlockPos pos : BlockPos.betweenClosed(4, 1, 4, 11, 5, 11)) {
                    if (StoveStructure.isFirebox(helper.getBlockState(pos))) {
                        found = helper.absolutePos(pos.immutable());
                    }
                }
                String how = rotation + " " + mirror;
                expect(helper, found != null, how + ": no firebox");
                StoveStructure.Assembly asm = StoveStructure.assemble(level, found);
                expect(helper, asm.tunnel() != null && asm.cladding() == 1 && asm.ashPit() != null && asm.chimney(null), how + ": " + asm);
                expect(helper, ((StovePartBlockEntity) level.getBlockEntity(asm.chamberPos())).stoneCount() == 5, how + ": keeps its stones");
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ machines

    /** Hoppers stoke fireboxes, tunnels and plunge stoves, and don't push in what doesn't burn. */
    @GameTest(template = EMPTY, timeoutTicks = 600)
    public static void hoppersFeedFire(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.STEEL_FIREBOX.get());
        hopper(helper, new BlockPos(2, 3, 2), Direction.DOWN);
        helper.setBlock(new BlockPos(6, 2, 4), ModBlocks.BRICK_FIREBOX.get().defaultBlockState().setValue(FireboxBlock.FACING, Direction.NORTH));
        helper.setBlock(new BlockPos(6, 2, 3), ModBlocks.FUEL_TUNNEL.get());
        hopper(helper, new BlockPos(6, 2, 2), Direction.SOUTH);
        helper.setBlock(new BlockPos(9, 2, 2), ModBlocks.PLUNGE_STOVE.get());
        hopper(helper, new BlockPos(9, 3, 2), Direction.DOWN);
        helper.setBlock(new BlockPos(9, 2, 6), ModBlocks.HEATING_ELEMENT.get());
        hopper(helper, new BlockPos(9, 3, 6), Direction.DOWN);
        helper.runAtTickTime(400, () -> {
            StoveBlockEntity a = helper.getBlockEntity(new BlockPos(2, 2, 2));
            StoveBlockEntity b = helper.getBlockEntity(new BlockPos(6, 2, 4));
            PlungeStoveBlockEntity c = helper.getBlockEntity(new BlockPos(9, 2, 2));
            StoveBlockEntity d = helper.getBlockEntity(new BlockPos(9, 2, 6));
            expect(helper, a.fuel() > 18000 && b.fuel() > 18000, "hoppers fill the fireboxes: " + a.fuel() + ", through the tunnel " + b.fuel());
            expect(helper, c.fuel() == 1600 * StoveBlockEntity.FUEL_EFFICIENCY, "and the plunge stove, where one coal fits: " + c.fuel());
            expect(helper, d.fuel() == 0 && count(helper, new BlockPos(9, 3, 6), Items.COAL) == 32, "but not the heating element");
            for (BlockPos pos : new BlockPos[]{new BlockPos(2, 3, 2), new BlockPos(6, 2, 2), new BlockPos(9, 3, 2)}) {
                expect(helper, count(helper, pos, Items.IRON_INGOT) == 5, "iron stays in the hopper");
                int coal = 32 - count(helper, pos, Items.COAL);
                expect(helper, coal >= 1 && coal <= 4, "only as much coal as fits, took " + coal);
            }
            helper.succeed();
        });
    }

    private static void hopper(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing));
        HopperBlockEntity hopper = helper.getBlockEntity(pos);
        hopper.setItem(0, new ItemStack(Items.IRON_INGOT, 5));
        hopper.setItem(1, new ItemStack(Items.COAL, 32));
    }

    private static int count(GameTestHelper helper, BlockPos hopperPos, Item item) {
        HopperBlockEntity hopper = helper.getBlockEntity(hopperPos);
        return hopper.countItem(item);
    }

    /** Pipes: only water, only into things that hold water, never more than fits. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void pipesFillWaterOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(5, 2, 5);
        for (Map.Entry<Block, Integer> e : Map.<Block, Integer>of(ModBlocks.BOILER.get(), 8000, ModBlocks.WATER_TANK.get(), 4000,
                ModBlocks.STEAM_GENERATOR.get(), 8000, ModBlocks.CLOSED_HEATER.get(), 0, ModBlocks.ASH_PIT.get(), 0,
                ModBlocks.WARM_LOUNGER.get(), 0).entrySet()) {
            helper.setBlock(pos, Blocks.AIR);
            helper.setBlock(pos, e.getKey());
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
            if (e.getValue() == 0) {
                expect(helper, tank == null, e.getKey() + " is no vessel");
                continue;
            }
            expect(helper, tank != null, e.getKey() + " takes pipes");
            expect(helper, tank.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "no lava");
            expect(helper, tank.fill(new FluidStack(Fluids.WATER, 100000), IFluidHandler.FluidAction.EXECUTE) == e.getValue(), "holds " + e.getValue());
        }
        helper.succeed();
    }

    /** Pistons may move plain parts but never tear a block entity's contents apart. */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void pistonsAndParts(GameTestHelper helper) {
        List<Block> parts = new ArrayList<>();
        ModBlocks.BLOCKS.getEntries().forEach(b -> parts.add(b.get()));
        int i = 0;
        List<BlockPos> pistons = new ArrayList<>();
        for (Block block : parts) {
            BlockPos piston = new BlockPos(1 + i % 6 * 2, 2, 1 + i / 6 * 2);
            helper.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            helper.setBlock(piston.above(), block);
            pistons.add(piston);
            i++;
        }
        helper.runAtTickTime(5, () -> pistons.forEach(p -> helper.setBlock(p.below(), Blocks.REDSTONE_BLOCK)));
        helper.runAtTickTime(60, () -> {
            for (int k = 0; k < parts.size(); k++) {
                Block block = parts.get(k);
                BlockPos above = pistons.get(k).above();
                boolean stayed = helper.getBlockState(above).is(block);
                boolean moved = helper.getBlockState(above.above()).is(block);
                if (block.defaultBlockState().getPistonPushReaction() == PushReaction.DESTROY) {
                    expect(helper, !stayed && !moved, block + " is only hung up, a push takes it off the wall");
                } else if (block.defaultBlockState().hasBlockEntity()) {
                    boolean keeps = ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(above, block.defaultBlockState()) != null;
                    expect(helper, stayed && keeps == (helper.getLevel().getBlockEntity(helper.absolutePos(above)) != null),
                            block + " must not move, or its contents would be lost");
                } else {
                    expect(helper, stayed || moved || block == ModBlocks.SAWDUST.get(), block + " vanished");
                }
            }
            helper.killAllEntities();
            helper.succeed();
        });
    }

    /** The gauge drives a comparator: one step per 8 °C. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void comparatorReadsTheHeat(GameTestHelper helper) {
        shell(helper, Blocks.OAK_PLANKS);
        BathGaugeBlockEntity gauge = gauge(helper);
        for (double t : new double[]{-20, 0, 8, 40, 64, 80, 119, 120, 300}) {
            gauge.setClimate(t, 10, 0);
            int signal = helper.getBlockState(TestWorld.GAUGE).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(TestWorld.GAUGE));
            int expected = (int) Math.max(0, Math.min(15, Math.round(t / 8.0)));
            expect(helper, signal == expected, t + " C reads " + signal + ", expected " + expected);
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ other worlds

    /** The Nether and the End have no weather or water, but a stove, a gauge and a plunge there must not break anything. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void otherDimensions(GameTestHelper helper) {
        List<ServerLevel> worlds = List.of(helper.getLevel().getServer().getLevel(Level.NETHER), helper.getLevel().getServer().getLevel(Level.END));
        BlockPos at = new BlockPos(40, 90, 40);
        for (ServerLevel world : worlds) {
            world.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        }
        helper.runAtTickTime(100, () -> {
            for (ServerLevel world : worlds) {
                for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 3, 2))) {
                    boolean wall = Math.abs(pos.getX() - at.getX()) == 2 || Math.abs(pos.getZ() - at.getZ()) == 2 || pos.getY() == at.getY() - 1 || pos.getY() == at.getY() + 3;
                    world.setBlock(pos, wall ? Blocks.CRIMSON_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                world.setBlock(at, ModBlocks.STEEL_FIREBOX.get().defaultBlockState(), Block.UPDATE_ALL);
                world.setBlock(at.above(), ModBlocks.OPEN_HEATER.get().defaultBlockState(), Block.UPDATE_ALL);
                world.setBlock(at.offset(1, 1, -1), ModBlocks.BATH_GAUGE.get().defaultBlockState().setValue(BathGaugeBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                ((StoveBlockEntity) world.getBlockEntity(at)).setFuel(StoveBlockEntity.MAX_FUEL);
            }
        });
        helper.runAtTickTime(1000, () -> {
            for (ServerLevel world : worlds) {
                BathGaugeBlockEntity gauge = (BathGaugeBlockEntity) world.getBlockEntity(at.offset(1, 1, -1));
                double ambient = Climate.ambientTemperature(world, at);
                expect(helper, gauge != null && !gauge.leaky(), world.dimension().location() + ": the room is closed");
                expect(helper, gauge.temperature() > ambient + 5, world.dimension().location() + ": heats up from " + ambient + " to " + gauge.temperature());
                for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 3, 2))) {
                    world.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                world.setChunkForced(at.getX() >> 4, at.getZ() >> 4, false);
            }
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------------ settings

    /** Slowest and fastest simulation, tiny and huge limits: nothing diverges. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "settings")
    public static void extremeSettings(GameTestHelper helper) {
        double speed = BathConfig.SIMULATION_SPEED.get();
        int maxVolume = BathConfig.MAX_ROOM_VOLUME.get();
        try {
            for (double s : new double[]{0.1, 5.0}) {
                BathConfig.SIMULATION_SPEED.set(s);
                for (Block firebox : FIREBOXES) {
                    for (Block chamber : chambers()) {
                        shell(helper, Blocks.WHITE_WOOL);
                        StoveBlockEntity stove = stove(helper, firebox, true, chamber, true);
                        if (firebox == ModBlocks.HEATING_ELEMENT.get()) {
                            helper.setBlock(FIREBOX.west(), Blocks.REDSTONE_BLOCK);
                        }
                        BathGaugeBlockEntity gauge = gauge(helper);
                        gauge.simulate(1);
                        double low = 1000;
                        double high = -1000;
                        for (int i = 0; i < 3000; i++) {
                            stove.setFuel(StoveBlockEntity.MAX_FUEL);
                            stove.advanceSecond();
                            gauge.simulate(1);
                            if (i >= 2900) {
                                low = Math.min(low, gauge.temperature());
                                high = Math.max(high, gauge.temperature());
                            }
                        }
                        expect(helper, Double.isFinite(high) && high < 500 && high - low < 25, "speed " + s + ", " + firebox + " + " + chamber
                                + ": swings between " + low + " and " + high);
                    }
                }
            }
            BathConfig.SIMULATION_SPEED.set(speed);
            BathConfig.MAX_ROOM_VOLUME.set(8);
            shell(helper, Blocks.OAK_PLANKS);
            expect(helper, gauge(helper).leaky(), "27 blocks are too many for a limit of 8");
            BathConfig.MAX_ROOM_VOLUME.set(4096);
            expect(helper, !gauge(helper).leaky(), "and fine for a limit of 4096");
        } finally {
            BathConfig.SIMULATION_SPEED.set(speed);
            BathConfig.MAX_ROOM_VOLUME.set(maxVolume);
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ effects

    /** All 24 effects do exactly what the README promises, stack with nothing left behind, and none makes immune. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void effectNumbers(GameTestHelper helper) {
        Bot bot = Bot.join(helper, new BlockPos(5, 2, 5));
        var player = bot.player;
        record Promise(Holder<MobEffect> effect, Holder<Attribute> attribute, Function<Double, Double> change) {
        }
        List<Promise> promises = List.of(
                new Promise(ModEffects.FORTITUDE, Attributes.MAX_HEALTH, v -> v + 2),
                new Promise(ModEffects.PROWESS, Attributes.ATTACK_DAMAGE, v -> v + 0.5),
                new Promise(ModEffects.STEADFASTNESS, Attributes.KNOCKBACK_RESISTANCE, v -> v + 0.1),
                new Promise(ModEffects.LIGHTNESS, Attributes.MOVEMENT_SPEED, v -> v * 1.05),
                new Promise(ModEffects.QUICK_HANDS, Attributes.ATTACK_SPEED, v -> v * 1.05),
                new Promise(ModEffects.KNACK, Attributes.BLOCK_BREAK_SPEED, v -> v * 1.05),
                new Promise(ModEffects.TEMPERING, Attributes.ARMOR, v -> v + 1),
                new Promise(ModEffects.HARDINESS, Attributes.ARMOR_TOUGHNESS, v -> v + 0.5),
                new Promise(ModEffects.BLISS, Attributes.LUCK, v -> v + 0.5),
                new Promise(ModEffects.SUPPLENESS, Attributes.SAFE_FALL_DISTANCE, v -> v + 1),
                new Promise(ModEffects.FEATHERLIGHT, Attributes.FALL_DAMAGE_MULTIPLIER, v -> v * 0.85),
                new Promise(ModEffects.FRAILTY, Attributes.MAX_HEALTH, v -> v - 1),
                new Promise(ModEffects.LIMPNESS, Attributes.ATTACK_DAMAGE, v -> v - 0.25),
                new Promise(ModEffects.HEAVINESS, Attributes.MOVEMENT_SPEED, v -> v * 0.975),
                new Promise(ModEffects.CLUMSINESS, Attributes.ATTACK_SPEED, v -> v * 0.975),
                new Promise(ModEffects.FUMBLING, Attributes.BLOCK_BREAK_SPEED, v -> v * 0.975));
        for (Promise p : promises) {
            double before = player.getAttributeValue(p.attribute());
            player.addEffect(new MobEffectInstance(p.effect(), 200));
            double with = player.getAttributeValue(p.attribute());
            player.removeEffect(p.effect());
            double after = player.getAttributeValue(p.attribute());
            expect(helper, Math.abs(with - p.change().apply(before)) < 1e-6, p.effect().getRegisteredName() + ": " + before + " -> " + with);
            expect(helper, Math.abs(after - before) < 1e-9, p.effect().getRegisteredName() + " leaves nothing behind: " + before + " -> " + after);
        }
        // Everything at once, then every harmful vanilla effect still takes hold: no immunities.
        ModEffects.EFFECTS.getEntries().forEach(e -> player.addEffect(new MobEffectInstance(e, 200)));
        expect(helper, player.getActiveEffects().size() == 24, "24 effects at once, got " + player.getActiveEffects().size());
        for (var effect : List.of(net.minecraft.world.effect.MobEffects.POISON, net.minecraft.world.effect.MobEffects.WITHER,
                net.minecraft.world.effect.MobEffects.HUNGER, net.minecraft.world.effect.MobEffects.CONFUSION,
                net.minecraft.world.effect.MobEffects.WEAKNESS, net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)) {
            expect(helper, player.addEffect(new MobEffectInstance(effect, 100)) && player.hasEffect(effect), "no immunity to " + effect.getRegisteredName());
        }
        player.removeAllEffects();
        bot.leave();
        helper.succeed();
    }
}
