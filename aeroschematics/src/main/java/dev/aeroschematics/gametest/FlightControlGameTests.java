package dev.aeroschematics.gametest;

import static dev.aeroschematics.gametest.AeroSchematicsGameTests.OFFSET;

import ace.flight.block.FlightControlComputerBlockEntity;
import ace.flight.item.NavigationProfileItem;
import ace.flight.navigation.NavigationProfileDefinition;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.simibubi.create.content.schematics.packet.SchematicPlacePacket;
import com.simibubi.create.infrastructure.config.AllConfigs;
import dev.aeroschematics.AeroSchematics;
import dev.aeroschematics.ship.ShipSchematicItem;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import dev.simulated_team.simulated.content.physics_staff.PhysicsStaffServerHandler;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Create: Flight Control end to end: a ship flown by a flight control computer and an autopilot (navigation terminal
 * with a "fly to" profile), with a rope and a chest on board.
 * <ol>
 *     <li>Control experiment: the original flies to the autopilot target.</li>
 *     <li>The ship is saved, removed, and re-created in the same place by the creative tool / the schematicannon. The
 *     copy keeps every link and setting and its autopilot route, carries no fuel, no chest contents and a rope of its
 *     own; it does not fly until a player refuels it, then the autopilot flies it to the same target.</li>
 *     <li>Survival: the schematicannon charges exactly the blocks plus the parts kept inside them (thruster nozzle,
 *     autopilot profile, rope coupling), nothing else, and the original keeps its own rope.</li>
 * </ol>
 */
@GameTestHolder(AeroSchematics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FlightControlGameTests {
    private static final double ARRIVAL_DISTANCE = 2.0;
    /** Ticks for a freshly assembled ship to come to rest on the platform (it is saved standing, as a player would). */
    private static final int SETTLE_TICKS = 40;

    private FlightControlGameTests() {
    }

    @GameTest(template = "platform", timeoutTicks = 900, batch = "aeroschematics_fc_original")
    public static void originalShipFliesOnAutopilot(GameTestHelper helper) {
        FcShip ship = new FcShip(helper);
        ship.assemble();
        Flight flight = new Flight(helper, ship, "original");
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    ship.configure();
                    flight.watch(ship.subLevel);
                })
                .thenWaitUntil(flight::assertArrived)
                .thenSucceed();
    }

    /**
     * Watches a ship fly to the autopilot target: the closest it got counts (after arriving, the autopilot may finish
     * the task and hand the ship back to gravity).
     */
    private static final class Flight {
        private final FcShip ship;
        private final String name;
        private ServerSubLevel subLevel;
        double closest = Double.MAX_VALUE;
        private int ticks;

        Flight(GameTestHelper helper, FcShip ship, String name) {
            this.ship = ship;
            this.name = name;
            helper.onEachTick(() -> {
                if (this.subLevel == null || this.subLevel.isRemoved()) {
                    return;
                }
                double distance = this.distance();
                this.closest = Math.min(this.closest, distance);
                if (++this.ticks % 40 == 0) {
                    AeroSchematics.LOGGER.info("[fc {}] t={} distance={} closest={} orientation={} {}", this.name, this.ticks, distance, this.closest,
                            this.subLevel.logicalPose().orientation(),
                            FcDiagnostics.describe(helper.getLevel(), ship, this.subLevel));
                }
            });
        }

        void watch(ServerSubLevel subLevel) {
            this.watch(subLevel, this.ship.autopilotTarget);
        }

        void watch(ServerSubLevel subLevel, net.minecraft.world.phys.Vec3 target) {
            this.subLevel = subLevel;
            this.target = target;
            this.closest = this.distance();
            this.ticks = 0;
        }

        private net.minecraft.world.phys.Vec3 target;

        double distance() {
            return this.ship.worldPos(this.subLevel, "computer").distanceTo(this.target);
        }

        boolean arrived() {
            return this.closest <= ARRIVAL_DISTANCE;
        }

        double climb(double fromY) {
            return this.ship.worldPos(this.subLevel, "computer").y - fromY;
        }

        void assertArrived() {
            if (this.closest > ARRIVAL_DISTANCE) {
                throw new GameTestAssertException(this.name + ": closest " + this.closest + " blocks to the autopilot target, now " + this.distance());
            }
        }
    }

    /** How the copy is made: Create's schematic placed by the schematic tool or printed by a schematicannon, or the Ship Schematic. */
    enum Mode {
        CREATIVE("creative copy"),
        CANNON("cannon copy"),
        SHIP_ITEM("ship schematic copy");

        final String copyName;

        Mode(String copyName) {
            this.copyName = copyName;
        }
    }

    @GameTest(template = "platform", timeoutTicks = 1400, batch = "aeroschematics_fc_creative")
    public static void creativeCopyFliesOnAutopilotWithoutDupes(GameTestHelper helper) {
        copyFlies(helper, Mode.CREATIVE);
    }

    @GameTest(template = "platform", timeoutTicks = 3000, batch = "aeroschematics_fc_cannon")
    public static void printedCopyFliesOnAutopilotWithoutDupes(GameTestHelper helper) {
        copyFlies(helper, Mode.CANNON);
    }

    @GameTest(template = "platform", timeoutTicks = 1400, batch = "aeroschematics_fc_ship_item")
    public static void shipSchematicCopyFliesOnAutopilotWithoutDupes(GameTestHelper helper) {
        copyFlies(helper, Mode.SHIP_ITEM);
    }

    private static void copyFlies(GameTestHelper helper, Mode mode) {
        ServerLevel level = helper.getLevel();
        boolean schematicannon = mode == Mode.CANNON;
        AllConfigs.server().schematics.schematicannonDelay.set(1);
        FcShip ship = new FcShip(helper);
        ship.assemble();
        String file = "fc_" + mode.name().toLowerCase(java.util.Locale.ROOT) + "_" + UUID.randomUUID() + ".nbt";
        Original original = new Original();
        AtomicReference<Set<UUID>> before = new AtomicReference<>(Set.of());
        AtomicReference<SchematicannonBlockEntity> cannonRef = new AtomicReference<>();
        AtomicReference<ServerSubLevel> copyRef = new AtomicReference<>();
        AtomicReference<Double> restY = new AtomicReference<>();
        Map<String, Integer> checklist = new HashMap<>();
        Flight flight = new Flight(helper, ship, mode.copyName);

        AtomicReference<String> watched = new AtomicReference<>("");
        helper.onEachTick(() -> {
            SchematicannonBlockEntity cannon = cannonRef.get();
            if (cannon != null) {
                AeroSchematicsGameTests.keepRunning(cannon);
                if (cannon.printer.isLoaded() && checklist.isEmpty()) {
                    recordChecklist(cannon, checklist);
                }
                // Diagnostics: how the printed thruster's computer link evolves while printing.
                for (ServerSubLevel printed : AeroSchematicsGameTests.newSubLevels(level, before.get())) {
                    BlockPos pos = ship.in(printed, "thruster_nw");
                    String state = level.getBlockEntity(pos) == null ? "none"
                            : "ocx=" + TestShip.saved(level, pos).get("ocx") + " state=" + level.getBlockState(pos);
                    if (!state.equals(watched.get())) {
                        watched.set(state);
                        AeroSchematics.LOGGER.info("[fc print] placed={} phase={} thruster_nw {}", cannon.blocksPlaced, cannon.statusMsg, state);
                    }
                }
            }
        });

        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    ship.configure();
                    original.record(level, ship);
                    if (mode == Mode.SHIP_ITEM) {
                        FakePlayer player = ShipItems.player(level, GameType.CREATIVE);
                        BlockPos savedOrigin = ShipItems.savedOrigin(level, ship.subLevel);
                        ItemStack shipSchematic = ShipItems.save(level, player, ship.subLevel, ship.plotPositions.get("computer"), 1);
                        AeroSchematicsGameTests.assertSchematicFile(helper, ShipItems.file(level, shipSchematic), false);
                        // The original goes away; the copy is built exactly where it was and must do the same flight.
                        SubLevelContainer.getContainer(level).removeSubLevel(ship.subLevel, SubLevelRemovalReason.REMOVED);
                        before.set(AeroSchematicsGameTests.subLevelIds(level));
                        ShipItems.build(player, shipSchematic, ShipItems.targetAt(level, shipSchematic, savedOrigin, BlockPos.ZERO));
                        return;
                    }
                    AeroSchematicsGameTests.assertSchematicFile(helper, AeroSchematicsGameTests.save(helper, file), false);
                    // The original goes away; the copy is created exactly where it was and must do the same flight.
                    SubLevelContainer.getContainer(level).removeSubLevel(ship.subLevel, SubLevelRemovalReason.REMOVED);
                    before.set(AeroSchematicsGameTests.subLevelIds(level));
                    BlockPos anchor = helper.absolutePos(new BlockPos(1, 2, 1));
                    ItemStack schematic = AeroSchematicsGameTests.schematicItem(level, file, anchor);
                    if (schematicannon) {
                        helper.setBlock(new BlockPos(10, 1, 9), AllBlocks.CREATIVE_CRATE.getDefaultState());
                        cannonRef.set(AeroSchematicsGameTests.schematicannon(helper, new BlockPos(9, 1, 9), schematic));
                    } else {
                        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0a0e0500-0000-4000-8000-00000000ae50"), "aerotest"));
                        player.setGameMode(GameType.CREATIVE);
                        new SchematicPlacePacket(schematic).handle(player);
                    }
                })
                .thenWaitUntil(() -> {
                    SchematicannonBlockEntity cannon = cannonRef.get();
                    if (cannon != null && !"finished".equals(cannon.statusMsg)) {
                        throw new GameTestAssertException("schematicannon: " + cannon.state + " / " + cannon.statusMsg + " placed " + cannon.blocksPlaced);
                    }
                    copyRef.set(AeroSchematicsGameTests.single(AeroSchematicsGameTests.newSubLevels(level, before.get()), "copy"));
                })
                .thenExecute(() -> {
                    ServerSubLevel copy = copyRef.get();
                    AeroSchematics.LOGGER.info("[fc] original plot {} copy plot {}, original computer at {}, copy computer at {}", ship.subLevel.getPlot().plotPos,
                            copy.getPlot().plotPos, original.computerPos, ship.worldPos(copy, "computer"));
                    assertCopyWired(level, ship, copy, original);
                    if (schematicannon) {
                        assertCharged(checklist, Map.of(FcShip.item("create_flight_control:smart_vector_thruster_nozzle"), 2,
                                FcShip.item("create_flight_control:navigation_profile"), 1, FcShip.item("simulated:rope_coupling"), 1));
                        if (PhysicsStaffServerHandler.get(level).isLocked(copy)) {
                            throw new GameTestAssertException("the printed ship is still locked");
                        }
                    }
                    restY.set(ship.worldPos(copy, "computer").y);
                    flight.watch(copy);
                })
                // No fuel was copied: the copy cannot take off on its own.
                .thenIdle(60)
                .thenExecute(() -> {
                    ServerSubLevel copy = copyRef.get();
                    assertOwnRope(level, ship, copy, original, false);
                    double climbed = flight.climb(restY.get());
                    AeroSchematics.LOGGER.info("[fc] copy computer after {} idle ticks: {} (climbed {}), orientation {}, original was saved at orientation {}", 60,
                            ship.worldPos(copy, "computer"), climbed, copy.logicalPose().orientation(), original.orientation);
                    if (climbed > 0.3) {
                        throw new GameTestAssertException("DUPE: the copy flew " + climbed + " blocks up without being refuelled");
                    }
                    // The player refuels it...
                    ship.refuel(copy);
                    flight.watch(copy);
                })
                // ...and the autopilot flies it to the same target as the original.
                .thenWaitUntil(flight::assertArrived)
                .thenSucceed();
    }

    /**
     * Real-client reproduction ({@link ClientRepro}): the selection is saved by the client, like the Schematic and Quill
     * does it, and the copy is placed from that file. Outside the client harness it does nothing.
     */
    @GameTest(template = "platform", timeoutTicks = 1200, batch = "aeroschematics_client_repro")
    public static void clientSavedCopyKeepsLinks(GameTestHelper helper) {
        if (!ClientRepro.enabled()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        FcShip ship = new FcShip(helper);
        ship.assemble();
        Original original = new Original();
        AtomicReference<Set<UUID>> before = new AtomicReference<>(Set.of());
        AtomicReference<CompoundTag> serverFile = new AtomicReference<>();
        AtomicReference<ServerSubLevel> copyRef = new AtomicReference<>();
        String file = "client_repro_" + UUID.randomUUID() + ".nbt";
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    ship.configure();
                    original.record(level, ship);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    serverFile.set(AeroSchematicsGameTests.save(helper, "server_" + file));
                    ClientRepro.SAVE_REQUEST.set(new BlockPos[]{helper.absolutePos(new BlockPos(1, 2, 1)), helper.absolutePos(new BlockPos(9, 6, 9))});
                })
                .thenWaitUntil(() -> {
                    if (ClientRepro.SAVED_FILE.get() == null) {
                        throw new GameTestAssertException("waiting for the client to save");
                    }
                })
                .thenExecute(() -> {
                    String saved = ClientRepro.SAVED_FILE.get();
                    if ("FAILED".equals(saved)) {
                        ClientRepro.RESULT.set("FAIL: the client could not save");
                        throw new GameTestAssertException("the client could not save");
                    }
                    CompoundTag clientFile;
                    try {
                        java.nio.file.Path target = com.simibubi.create.foundation.utility.CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve(AeroSchematicsGameTests.OWNER).resolve(file);
                        java.nio.file.Files.createDirectories(target.getParent());
                        java.nio.file.Files.copy(java.nio.file.Path.of(saved), target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        clientFile = net.minecraft.nbt.NbtIo.readCompressed(target, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                    } catch (java.io.IOException e) {
                        throw new GameTestAssertException("cannot copy the client's file: " + e);
                    }
                    ClientRepro.logDifferences(serverFile.get(), clientFile);
                    SubLevelContainer.getContainer(level).removeSubLevel(ship.subLevel, SubLevelRemovalReason.REMOVED);
                    before.set(AeroSchematicsGameTests.subLevelIds(level));
                    ItemStack schematic = AeroSchematicsGameTests.schematicItem(level, file, helper.absolutePos(new BlockPos(1, 2, 1)));
                    ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0a0e0500-0000-4000-8000-00000000ae51"), "aerorepro"));
                    player.setGameMode(GameType.CREATIVE);
                    new SchematicPlacePacket(schematic).handle(player);
                })
                .thenWaitUntil(() -> copyRef.set(AeroSchematicsGameTests.single(AeroSchematicsGameTests.newSubLevels(level, before.get()), "copy")))
                .thenIdle(5)
                .thenExecute(() -> {
                    ServerSubLevel copy = copyRef.get();
                    java.util.List<String> problems = new java.util.ArrayList<>();
                    try {
                        assertCopyWired(level, ship, copy, original);
                    } catch (GameTestAssertException e) {
                        problems.add(e.getMessage());
                    }
                    try {
                        assertOwnRope(level, ship, copy, original, false);
                    } catch (GameTestAssertException e) {
                        problems.add(e.getMessage());
                    }
                    for (String device : List.of("computer", "thruster_nw", "terminal", "altitude")) {
                        AeroSchematics.LOGGER.info("[client repro] copy {}: {}", device, TestShip.saved(level, ship.in(copy, device)));
                    }
                    ClientRepro.RESULT.set(problems.isEmpty() ? "PASS" : "FAIL: " + problems);
                    if (!problems.isEmpty()) {
                        throw new GameTestAssertException(String.join("; ", problems));
                    }
                })
                .thenSucceed();
    }

    /** How far (blocks along z) the copy is placed beside the original: next to it, not touching. */
    private static final int BESIDE = 7;
    /** The copy is sent this much higher above itself than the original's route leads above the original. */
    private static final double COPY_EXTRA_CLIMB = 1;

    @GameTest(template = "platform", timeoutTicks = 1600, batch = "aeroschematics_fc_together_creative")
    public static void creativeCopyAndOriginalFlyAtTheSameTime(GameTestHelper helper) {
        flyTogether(helper, Mode.CREATIVE);
    }

    @GameTest(template = "platform", timeoutTicks = 3400, batch = "aeroschematics_fc_together_cannon")
    public static void printedCopyAndOriginalFlyAtTheSameTime(GameTestHelper helper) {
        flyTogether(helper, Mode.CANNON);
    }

    @GameTest(template = "platform", timeoutTicks = 1600, batch = "aeroschematics_fc_together_ship_item")
    public static void shipSchematicCopyAndOriginalFlyAtTheSameTime(GameTestHelper helper) {
        flyTogether(helper, Mode.SHIP_ITEM);
    }

    /**
     * The copy is made while the original is still there (parked next to it), and then both fly at the same time, each
     * steered by its own computer and autopilot. The copy's route is checked to be the original's, then the player gives
     * the copy a destination above itself (both routes lead straight up: this small test ship has no attitude hold and
     * cannot fly sideways; the copied route itself is flown in {@link #copyFlies}). Checks:
     * <ul>
     *     <li>each computer is linked only to its own ship's thrusters and controllers, and each ship has its own rope,
     *     hanging between its own connectors (the copy stands 7 blocks away from where the original was saved: rope
     *     segment positions are world coordinates and must be moved with the copy, see {@code RopePoints});</li>
     *     <li>saving and copying took nothing from the original: its fuel, chest, route and rope are still there;</li>
     *     <li>the copy has no fuel and no chest contents, and does not fly until refuelled;</li>
     *     <li>both ships are in the air at the same time, and both reach their targets.</li>
     * </ul>
     */
    private static void flyTogether(GameTestHelper helper, Mode mode) {
        ServerLevel level = helper.getLevel();
        boolean schematicannon = mode == Mode.CANNON;
        AllConfigs.server().schematics.schematicannonDelay.set(1);
        if (!helper.getBlockState(new BlockPos(5, 1, 5)).is(Blocks.STONE)) {
            throw new GameTestAssertException("setup: the platform floor is not at y=1");
        }
        // The test framework walls every test in with barrier blocks (sides and ceiling). The copy stands beside the
        // platform and the ships climb: the barriers go, and the platform (12 blocks deep) gets more floor.
        for (int x = -1; x <= 12; x++) {
            for (int y = 0; y <= 12; y++) {
                for (int z = -1; z <= 16; z++) {
                    if (helper.getBlockState(new BlockPos(x, y, z)).is(Blocks.BARRIER)) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        for (int x = 0; x <= 8; x++) {
            for (int z = 12; z <= 15; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
            }
        }
        FcShip ship = new FcShip(helper);
        ship.assemble();
        String file = "fc_together_" + mode.name().toLowerCase(java.util.Locale.ROOT) + "_" + UUID.randomUUID() + ".nbt";
        Original original = new Original();
        AtomicReference<Set<UUID>> before = new AtomicReference<>(Set.of());
        AtomicReference<SchematicannonBlockEntity> cannonRef = new AtomicReference<>();
        AtomicReference<ServerSubLevel> copyRef = new AtomicReference<>();
        AtomicReference<Double> originalRestY = new AtomicReference<>();
        AtomicReference<Double> copyRestY = new AtomicReference<>();
        AtomicReference<Vec3> copyTarget = new AtomicReference<>();
        AtomicBoolean bothFlying = new AtomicBoolean();
        AtomicBoolean bothWatched = new AtomicBoolean();
        Map<String, Integer> checklist = new HashMap<>();
        String copyName = mode.copyName;
        Flight originalFlight = new Flight(helper, ship, "original next to the " + copyName);
        Flight copyFlight = new Flight(helper, ship, copyName + " next to the original");

        helper.onEachTick(() -> {
            SchematicannonBlockEntity cannon = cannonRef.get();
            if (cannon != null) {
                AeroSchematicsGameTests.keepRunning(cannon);
                if (cannon.printer.isLoaded() && checklist.isEmpty()) {
                    recordChecklist(cannon, checklist);
                }
            }
            ServerSubLevel copy = copyRef.get();
            if (bothWatched.get() && !bothFlying.get() && copy != null && !copy.isRemoved()) {
                double originalUp = originalFlight.climb(originalRestY.get());
                double copyUp = copyFlight.climb(copyRestY.get());
                if (originalUp > 2 && copyUp > 2 && ship.computer(ship.subLevel).working && ship.computer(copy).working) {
                    bothFlying.set(true);
                    AeroSchematics.LOGGER.info("[fc together] both ships in the air: original {} blocks up at {}, {} {} blocks up at {}", originalUp,
                            ship.worldPos("computer"), copyName, copyUp, ship.worldPos(copy, "computer"));
                }
            }
        });

        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    ship.configure();
                    original.record(level, ship);
                    if (mode == Mode.SHIP_ITEM) {
                        // Saved while the computer is still on, and while the original is in use.
                        FakePlayer player = ShipItems.player(level, GameType.CREATIVE);
                        BlockPos savedOrigin = ShipItems.savedOrigin(level, ship.subLevel);
                        ItemStack shipSchematic = ShipItems.save(level, player, ship.subLevel, ship.plotPositions.get("computer"), 1);
                        AeroSchematicsGameTests.assertSchematicFile(helper, ShipItems.file(level, shipSchematic), false);
                        FlightControlComputerBlockEntity computer = ship.computer(ship.subLevel);
                        computer.setWorking(false);
                        computer.setChanged();
                        originalRestY.set(ship.worldPos("computer").y);
                        before.set(AeroSchematicsGameTests.subLevelIds(level));
                        ShipItems.build(player, shipSchematic, ShipItems.targetAt(level, shipSchematic, savedOrigin, new BlockPos(0, 0, BESIDE)));
                        return;
                    }
                    AeroSchematicsGameTests.assertSchematicFile(helper, AeroSchematicsGameTests.save(helper, file), false);
                    // The player parks the original (switches its computer off) and makes the copy next to it.
                    FlightControlComputerBlockEntity computer = ship.computer(ship.subLevel);
                    computer.setWorking(false);
                    computer.setChanged();
                    originalRestY.set(ship.worldPos("computer").y);
                    before.set(AeroSchematicsGameTests.subLevelIds(level));
                    ItemStack schematic = AeroSchematicsGameTests.schematicItem(level, file, helper.absolutePos(new BlockPos(1, 2, 1 + BESIDE)));
                    if (schematicannon) {
                        helper.setBlock(new BlockPos(10, 1, 9), AllBlocks.CREATIVE_CRATE.getDefaultState());
                        cannonRef.set(AeroSchematicsGameTests.schematicannon(helper, new BlockPos(9, 1, 9), schematic));
                    } else {
                        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0a0e0500-0000-4000-8000-00000000ae50"), "aerotest"));
                        player.setGameMode(GameType.CREATIVE);
                        new SchematicPlacePacket(schematic).handle(player);
                    }
                })
                .thenWaitUntil(() -> {
                    SchematicannonBlockEntity cannon = cannonRef.get();
                    if (cannon != null && !"finished".equals(cannon.statusMsg)) {
                        throw new GameTestAssertException("schematicannon: " + cannon.state + " / " + cannon.statusMsg + " placed " + cannon.blocksPlaced);
                    }
                    copyRef.set(AeroSchematicsGameTests.single(AeroSchematicsGameTests.newSubLevels(level, before.get()), "copy"));
                })
                .thenExecute(() -> {
                    ServerSubLevel copy = copyRef.get();
                    AeroSchematics.LOGGER.info("[fc together] original plot {} at {}, copy plot {} at {}", ship.subLevel.getPlot().plotPos,
                            ship.worldPos("computer"), copy.getPlot().plotPos, ship.worldPos(copy, "computer"));
                    assertCopyWired(level, ship, copy, original);
                    assertSeparate(ship, copy);
                    assertOriginalKeepsItsContents(level, ship, original);
                    if (schematicannon) {
                        assertCharged(checklist, Map.of(FcShip.item("create_flight_control:smart_vector_thruster_nozzle"), 2,
                                FcShip.item("create_flight_control:navigation_profile"), 1, FcShip.item("simulated:rope_coupling"), 1));
                        if (PhysicsStaffServerHandler.get(level).isLocked(copy)) {
                            throw new GameTestAssertException("the printed ship is still locked");
                        }
                    }
                    copyRestY.set(ship.worldPos(copy, "computer").y);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    ServerSubLevel copy = copyRef.get();
                    assertOwnRope(level, ship, copy, original, true);
                    double copyUp = ship.worldPos(copy, "computer").y - copyRestY.get();
                    if (copyUp > 0.3) {
                        throw new GameTestAssertException("DUPE: the copy flew " + copyUp + " blocks up without being refuelled");
                    }
                    assertSeparate(ship, copy);
                    assertOriginalKeepsItsContents(level, ship, original);
                    // The player sends the copy somewhere else (above itself), refuels it and switches the original on again:
                    // both fly at once.
                    Vec3 climb = ship.autopilotTarget.subtract(original.computerPos);
                    copyTarget.set(ship.worldPos(copy, "computer").add(0, climb.y + COPY_EXTRA_CLIMB, 0));
                    ship.setRoute(copy, copyTarget.get());
                    ship.refuel(copy);
                    FlightControlComputerBlockEntity computer = ship.computer(ship.subLevel);
                    computer.setWorking(true);
                    computer.setChanged();
                    originalFlight.watch(ship.subLevel);
                    copyFlight.watch(copy, copyTarget.get());
                    bothWatched.set(true);
                })
                .thenWaitUntil(() -> {
                    if (!originalFlight.arrived() || !copyFlight.arrived() || !bothFlying.get()) {
                        throw new GameTestAssertException("original: closest " + originalFlight.closest + " to its target, " + copyName + ": closest "
                                + copyFlight.closest + " to its target, both in the air at once: " + bothFlying.get());
                    }
                })
                .thenExecute(() -> {
                    assertSeparate(ship, copyRef.get());
                    assertOwnRope(level, ship, copyRef.get(), original, true);
                    // Each flew to its own target: the copy is not where the original is.
                    double apart = ship.worldPos("computer").distanceTo(ship.worldPos(copyRef.get(), "computer"));
                    AeroSchematics.LOGGER.info("[fc together] both arrived: original at {}, copy at {}, {} blocks apart", ship.worldPos("computer"),
                            ship.worldPos(copyRef.get(), "computer"), apart);
                    AeroSchematicsGameTests.removeCopies(level, before.get());
                })
                .thenSucceed();
    }

    /** Each computer drives only its own ship. */
    private static void assertSeparate(FcShip ship, ServerSubLevel copy) {
        FlightControlComputerBlockEntity originalComputer = ship.computer(ship.subLevel);
        FlightControlComputerBlockEntity copyComputer = ship.computer(copy);
        for (String thruster : ship.thrusters()) {
            if (!originalComputer.hasLinkedThrusterAt(ship.in(ship.subLevel, thruster))) {
                throw new GameTestAssertException("the original's computer lost its link to its " + thruster);
            }
            if (originalComputer.hasLinkedThrusterAt(ship.in(copy, thruster))) {
                throw new GameTestAssertException("the original's computer is linked to the copy's " + thruster);
            }
            if (copyComputer.hasLinkedThrusterAt(ship.in(ship.subLevel, thruster))) {
                throw new GameTestAssertException("the copy's computer is linked to the original's " + thruster);
            }
        }
        for (String controller : List.of("altitude", "velocity", "terminal")) {
            if (!originalComputer.hasLinkedControllerAt(ship.in(ship.subLevel, controller))) {
                throw new GameTestAssertException("the original's computer lost its link to its " + controller);
            }
            if (originalComputer.hasLinkedControllerAt(ship.in(copy, controller)) || copyComputer.hasLinkedControllerAt(ship.in(ship.subLevel, controller))) {
                throw new GameTestAssertException("the two computers share the " + controller);
            }
        }
        int thrusters = ship.thrusters().size();
        if (originalComputer.linkedThrusters.size() != thrusters || copyComputer.linkedThrusters.size() != thrusters) {
            throw new GameTestAssertException("thruster links: original " + originalComputer.linkedThrusters.size() + ", copy "
                    + copyComputer.linkedThrusters.size() + ", expected " + thrusters + " each");
        }
    }

    /** Saving the original and copying it took nothing away from it. */
    private static void assertOriginalKeepsItsContents(ServerLevel level, FcShip ship, Original original) {
        net.minecraft.nbt.ListTag items = TestShip.saved(level, ship.plotPositions.get("chest")).getList("Items", Tag.TAG_COMPOUND);
        if (!items.equals(original.data.get("chest").getList("Items", Tag.TAG_COMPOUND))) {
            throw new GameTestAssertException("the original's chest changed: " + items);
        }
        for (String thruster : ship.thrusters()) {
            CompoundTag data = TestShip.saved(level, ship.plotPositions.get(thruster));
            if (data.getInt("fluidAmountMb") <= 0 || !data.getBoolean("hasNozzle")) {
                throw new GameTestAssertException("the original's " + thruster + " lost its fuel or nozzle: " + data);
            }
        }
        assertSameRoute(original, ship.heldProfile(ship.subLevel));
        if (!Objects.equals(ship.strandId(ship.subLevel), original.strand)) {
            throw new GameTestAssertException("the original's rope changed: " + original.strand + " -> " + ship.strandId(ship.subLevel));
        }
    }

    @GameTest(template = "platform", timeoutTicks = 1500, batch = "aeroschematics_fc_survival")
    public static void survivalPrintChargesNozzleProfileAndRope(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AllConfigs.server().schematics.schematicannonDelay.set(1);
        FcShip ship = new FcShip(helper, false);
        ship.assemble();
        String file = "fc_survival_" + UUID.randomUUID() + ".nbt";
        Original original = new Original();
        AtomicReference<Set<UUID>> before = new AtomicReference<>(Set.of());
        AtomicReference<SchematicannonBlockEntity> cannonRef = new AtomicReference<>();
        AtomicReference<ChestBlockEntity> supplyRef = new AtomicReference<>();
        Map<String, Integer> checklist = new HashMap<>();
        AtomicReference<String> watched = new AtomicReference<>("");
        helper.onEachTick(() -> {
            SchematicannonBlockEntity cannon = cannonRef.get();
            if (cannon != null) {
                AeroSchematicsGameTests.keepRunning(cannon);
                if (cannon.printer.isLoaded() && checklist.isEmpty()) {
                    recordChecklist(cannon, checklist);
                }
                // Diagnostics: how the printed thruster's computer link evolves while printing.
                for (ServerSubLevel printed : AeroSchematicsGameTests.newSubLevels(level, before.get())) {
                    BlockPos pos = ship.in(printed, "thruster_nw");
                    String state = level.getBlockEntity(pos) == null ? "none"
                            : "ocx=" + TestShip.saved(level, pos).get("ocx") + " state=" + level.getBlockState(pos);
                    if (!state.equals(watched.get())) {
                        watched.set(state);
                        AeroSchematics.LOGGER.info("[fc print] placed={} phase={} thruster_nw {}", cannon.blocksPlaced, cannon.statusMsg, state);
                    }
                }
            }
        });
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    ship.configure();
                    original.record(level, ship);
                    AeroSchematicsGameTests.save(helper, file);
                    before.set(AeroSchematicsGameTests.subLevelIds(level));
                    // Exactly what the structure costs, plus something unrelated that must stay.
                    helper.setBlock(new BlockPos(10, 1, 9), Blocks.CHEST.defaultBlockState());
                    ChestBlockEntity supply = (ChestBlockEntity) level.getBlockEntity(helper.absolutePos(new BlockPos(10, 1, 9)));
                    List<ItemStack> stock = List.of(
                            new ItemStack(Items.STONE, 9),
                            new ItemStack(FcShip.item("create_flight_control:smart_vector_thruster")),
                            new ItemStack(FcShip.item("create_flight_control:smart_vector_thruster_nozzle")),
                            new ItemStack(FcShip.item("create_flight_control:flight_control_computer")),
                            new ItemStack(FcShip.item("create_flight_control:navigation_terminal")),
                            new ItemStack(FcShip.item("create_flight_control:navigation_profile")),
                            new ItemStack(FcShip.item("simulated:rope_connector"), 2),
                            new ItemStack(FcShip.item("simulated:rope_coupling")),
                            new ItemStack(Items.CHEST),
                            new ItemStack(Items.DIAMOND, 5));
                    for (int slot = 0; slot < stock.size(); slot++) {
                        supply.setItem(slot, stock.get(slot));
                    }
                    supplyRef.set(supply);
                    SchematicannonBlockEntity cannon = AeroSchematicsGameTests.schematicannon(helper, new BlockPos(9, 1, 9),
                            AeroSchematicsGameTests.schematicItem(level, file, helper.absolutePos(new BlockPos(1, 2, 1 + OFFSET))));
                    cannon.inventory.setStackInSlot(4, new ItemStack(Items.GUNPOWDER, 4));
                    cannonRef.set(cannon);
                })
                .thenWaitUntil(() -> {
                    SchematicannonBlockEntity cannon = cannonRef.get();
                    if (!"finished".equals(cannon.statusMsg)) {
                        throw new GameTestAssertException("schematicannon: " + cannon.state + " / " + cannon.statusMsg + " missing " + cannon.missingItem
                                + ", placed " + cannon.blocksPlaced);
                    }
                })
                .thenExecute(() -> {
                    ServerSubLevel copy = AeroSchematicsGameTests.single(AeroSchematicsGameTests.newSubLevels(level, before.get()), "survival copy");
                    assertCharged(checklist, Map.of(FcShip.item("create_flight_control:smart_vector_thruster_nozzle"), 1,
                            FcShip.item("create_flight_control:navigation_profile"), 1, FcShip.item("simulated:rope_coupling"), 1));
                    ChestBlockEntity supply = supplyRef.get();
                    StringBuilder left = new StringBuilder();
                    for (int slot = 0; slot < supply.getContainerSize(); slot++) {
                        ItemStack stack = supply.getItem(slot);
                        if (!stack.isEmpty() && !stack.is(Items.DIAMOND)) {
                            left.append(stack).append(' ');
                        }
                    }
                    if (!left.isEmpty() || supply.countItem(Items.DIAMOND) != 5) {
                        throw new GameTestAssertException("supply should hold only the 5 diamonds, holds: " + left + " diamonds=" + supply.countItem(Items.DIAMOND));
                    }
                    // Paid parts are in place...
                    if (!TestShip.saved(level, ship.in(copy, "thruster_nw")).getBoolean("hasNozzle")) {
                        throw new GameTestAssertException("the printed thruster has no nozzle");
                    }
                    assertSameRoute(original, ship.heldProfile(copy));
                    // ...free contents are not.
                    if (!TestShip.saved(level, ship.in(copy, "chest")).getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
                        throw new GameTestAssertException("DUPE: the printed chest has items");
                    }
                    if (TestShip.saved(level, ship.in(copy, "thruster_nw")).getInt("fluidAmountMb") != 0) {
                        throw new GameTestAssertException("DUPE: the printed thruster has fuel");
                    }
                    assertOwnRope(level, ship, copy, original, true);
                })
                .thenExecute(() -> AeroSchematicsGameTests.removeCopies(level, before.get()))
                .thenSucceed();
    }

    /**
     * Survival: the Ship Schematic takes exactly what the schematicannon would charge (blocks, the nozzle, the autopilot
     * profile, the rope) from the player's inventory, all at once. Without enough items nothing is built and nothing is
     * taken. Stored contents (fuel, the chest's items) are never copied.
     */
    @GameTest(template = "platform", timeoutTicks = 400, batch = "aeroschematics_fc_ship_item_survival")
    public static void shipSchematicSurvivalTakesTheBlocksFromTheInventory(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FcShip ship = new FcShip(helper, false);
        ship.assemble();
        Original original = new Original();
        AtomicReference<ServerSubLevel> copyRef = new AtomicReference<>();
        AtomicReference<Set<UUID>> beforeRef = new AtomicReference<>();
        helper.startSequence()
                .thenIdle(SETTLE_TICKS)
                .thenExecute(() -> {
                    ship.configure();
                    original.record(level, ship);
                    FakePlayer player = ShipItems.player(level, GameType.SURVIVAL);
                    BlockPos savedOrigin = ShipItems.savedOrigin(level, ship.subLevel);
                    ItemStack shipSchematic = ShipItems.save(level, player, ship.subLevel, ship.plotPositions.get("computer"), 1);
                    BlockPos target = ShipItems.targetAt(level, shipSchematic, savedOrigin, new BlockPos(0, 0, OFFSET));
                    ShipItems.makeRoom(level, shipSchematic, target, net.minecraft.world.level.block.Rotation.NONE, ship.subLevel);
                    Set<UUID> before = AeroSchematicsGameTests.subLevelIds(level);

                    // Almost everything, but the nozzle is missing: nothing happens.
                    List<ItemStack> stock = List.of(
                            new ItemStack(Items.STONE, 9),
                            new ItemStack(FcShip.item("create_flight_control:smart_vector_thruster")),
                            new ItemStack(FcShip.item("create_flight_control:flight_control_computer")),
                            new ItemStack(FcShip.item("create_flight_control:navigation_terminal")),
                            new ItemStack(FcShip.item("create_flight_control:navigation_profile")),
                            new ItemStack(FcShip.item("simulated:rope_connector"), 2),
                            new ItemStack(FcShip.item("simulated:rope_coupling")),
                            new ItemStack(Items.CHEST),
                            new ItemStack(Items.DIAMOND, 5));
                    for (ItemStack stack : stock) {
                        player.getInventory().add(stack.copy());
                    }
                    ShipItems.build(player, shipSchematic, target);
                    if (!AeroSchematicsGameTests.newSubLevels(level, before).isEmpty()) {
                        AeroSchematicsGameTests.removeCopies(level, before);
                        throw new GameTestAssertException("DUPE: the ship was built without its nozzle being paid for");
                    }
                    for (ItemStack stack : stock) {
                        if (player.getInventory().countItem(stack.getItem()) != stack.getCount()) {
                            throw new GameTestAssertException("a failed build took " + stack.getItem() + " from the player: "
                                    + player.getInventory().countItem(stack.getItem()) + " left of " + stack.getCount());
                        }
                    }

                    // With the nozzle it is built, and the inventory keeps only the unrelated diamonds.
                    player.getInventory().add(new ItemStack(FcShip.item("create_flight_control:smart_vector_thruster_nozzle")));
                    ShipItems.build(player, shipSchematic, target);
                    ServerSubLevel copy = AeroSchematicsGameTests.single(AeroSchematicsGameTests.newSubLevels(level, before), "survival ship schematic");
                    StringBuilder left = new StringBuilder();
                    for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                        ItemStack stack = player.getInventory().getItem(slot);
                        if (!stack.isEmpty() && !stack.is(Items.DIAMOND) && stack != shipSchematic) {
                            left.append(stack).append(' ');
                        }
                    }
                    if (!left.isEmpty() || player.getInventory().countItem(Items.DIAMOND) != 5) {
                        throw new GameTestAssertException("the player should keep only the 5 diamonds (and the schematic), keeps: " + left
                                + " diamonds=" + player.getInventory().countItem(Items.DIAMOND));
                    }
                    if (ShipSchematicItem.data(shipSchematic) == null) {
                        throw new GameTestAssertException("building emptied the ship schematic");
                    }
                    assertCopyWired(level, ship, copy, original);
                    if (!TestShip.saved(level, ship.in(copy, "thruster_nw")).getBoolean("hasNozzle")) {
                        throw new GameTestAssertException("the built thruster has no nozzle");
                    }
                    assertSameRoute(original, ship.heldProfile(copy));
                    if (!TestShip.saved(level, ship.in(copy, "chest")).getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
                        throw new GameTestAssertException("DUPE: the built chest has items");
                    }
                    if (TestShip.saved(level, ship.in(copy, "thruster_nw")).getInt("fluidAmountMb") != 0) {
                        throw new GameTestAssertException("DUPE: the built thruster has fuel");
                    }
                    copyRef.set(copy);
                    beforeRef.set(before);
                })
                // The rope manager picks up new ropes on its next ticks.
                .thenIdle(20)
                .thenExecute(() -> {
                    assertOwnRope(level, ship, copyRef.get(), original, true);
                    AeroSchematicsGameTests.removeCopies(level, beforeRef.get());
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------------------------------------------------------

    /** What the original looked like when it was saved. */
    private static final class Original {
        final Map<String, CompoundTag> data = new HashMap<>();
        final Map<String, Block> blocks = new HashMap<>();
        NavigationProfileDefinition route;
        String strand;
        net.minecraft.world.phys.Vec3 computerPos;
        org.joml.Quaterniond orientation;
        boolean dryRun;

        void record(ServerLevel level, FcShip ship) {
            for (String name : ship.devices.keySet()) {
                this.blocks.put(name, level.getBlockState(ship.plotPositions.get(name)).getBlock());
                if (level.getBlockEntity(ship.plotPositions.get(name)) != null) {
                    this.data.put(name, TestShip.saved(level, ship.plotPositions.get(name)));
                }
            }
            this.route = NavigationProfileItem.readDefinition(ship.heldProfile(ship.subLevel)).definition().orElseThrow();
            this.strand = ship.strandId(ship.subLevel);
            this.dryRun = ship.computer(ship.subLevel).workDryRun;
            this.computerPos = ship.worldPos("computer");
            this.orientation = new org.joml.Quaterniond(ship.subLevel.logicalPose().orientation());
        }
    }

    private static void recordChecklist(SchematicannonBlockEntity cannon, Map<String, Integer> into) {
        cannon.checklist.required.forEach((item, count) -> into.put(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString(), count));
        AeroSchematics.LOGGER.info("[fc] material list: {}", into);
    }

    private static void assertCharged(Map<String, Integer> checklist, Map<Item, Integer> expected) {
        expected.forEach((item, count) -> {
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
            if (!Objects.equals(checklist.get(id), count)) {
                throw new GameTestAssertException("the material list should charge " + count + " x " + id + ", it charges " + checklist.get(id) + " (" + checklist + ")");
            }
        });
    }

    private static void assertSameRoute(Original original, ItemStack heldProfile) {
        NavigationProfileDefinition route = NavigationProfileItem.readDefinition(heldProfile).definition().orElse(null);
        if (!Objects.equals(original.route, route)) {
            throw new GameTestAssertException("autopilot route changed: " + original.route + " -> " + route);
        }
    }

    private static void assertOwnRope(ServerLevel level, FcShip ship, ServerSubLevel copy, Original original, boolean originalAlive) {
        String strand = ship.strandId(copy);
        if (strand == null) {
            throw new GameTestAssertException("the copy has no rope");
        }
        if (strand.equals(original.strand)) {
            throw new GameTestAssertException("the copy's rope uses the original rope's id " + strand + ": both ships would claim the same rope");
        }
        ServerLevelRopeManager ropes = ServerLevelRopeManager.getOrCreate(level);
        if (ropes.getStrand(UUID.fromString(strand)) == null) {
            throw new GameTestAssertException("the copy's rope was not registered with the rope manager");
        }
        if (originalAlive && ropes.getStrand(UUID.fromString(original.strand)) == null) {
            throw new GameTestAssertException("the original rope disappeared");
        }
        // Its ends are the copy's connectors.
        Set<BlockPos> ends = new HashSet<>();
        for (RopeAttachment attachment : ropes.getStrand(UUID.fromString(strand)).getAttachments()) {
            if (!copy.getUniqueId().equals(attachment.subLevelID())) {
                throw new GameTestAssertException("the copy's rope is attached to another ship: " + attachment);
            }
            ends.add(attachment.blockAttachment());
        }
        if (!ends.equals(Set.of(ship.in(copy, "rope_a"), ship.in(copy, "rope_b")))) {
            throw new GameTestAssertException("the copy's rope is not attached to the copy's connectors: " + ends);
        }
        // Its segments hang between the copy's connectors (not where the original's rope is).
        net.minecraft.world.phys.Vec3 a = ship.worldPos(copy, "rope_a");
        net.minecraft.world.phys.Vec3 b = ship.worldPos(copy, "rope_b");
        for (String name : List.of("rope_a", "rope_b")) {
            CompoundTag owner = TestShip.saved(level, ship.in(copy, name));
            if (!owner.getBoolean("OwnStrand")) {
                continue;
            }
            for (Tag point : owner.getCompound("Strand").getList("points", Tag.TAG_LIST)) {
                net.minecraft.nbt.ListTag xyz = (net.minecraft.nbt.ListTag) point;
                net.minecraft.world.phys.Vec3 p = new net.minecraft.world.phys.Vec3(xyz.getDouble(0), xyz.getDouble(1), xyz.getDouble(2));
                if (Math.min(p.distanceTo(a), p.distanceTo(b)) > 2.5) {
                    throw new GameTestAssertException("a segment of the copy's rope is at " + p + ", away from the copy's connectors " + a + " / " + b);
                }
            }
        }
    }

    /** Links, settings and the autopilot route survived; fuel and chest contents did not. */
    private static void assertCopyWired(ServerLevel level, FcShip ship, ServerSubLevel copy, Original original) {
        original.blocks.forEach((name, block) -> {
            if (level.getBlockState(ship.in(copy, name)).getBlock() != block) {
                throw new GameTestAssertException("'" + name + "' was not printed: " + level.getBlockState(ship.in(copy, name)));
            }
        });
        FlightControlComputerBlockEntity computer = ship.computer(copy);
        for (String thruster : ship.thrusters()) {
            if (!computer.hasLinkedThrusterAt(ship.in(copy, thruster))) {
                throw new GameTestAssertException("computer lost its link to " + thruster);
            }
        }
        List<String> controllers = ship.plotPositions.containsKey("altitude") ? List.of("altitude", "velocity", "terminal") : List.of("terminal");
        for (String controller : controllers) {
            if (!computer.hasLinkedControllerAt(ship.in(copy, controller))) {
                throw new GameTestAssertException("computer lost its link to the " + controller);
            }
        }
        if (computer.workDryRun != original.dryRun) {
            throw new GameTestAssertException("computer setting 'preview thrust' changed");
        }
        compare(level, ship, copy, original, "computer", List.of("mode", "working", "considerGravity", "airframeMode", "workDryRun"));
        for (String thruster : ship.thrusters()) {
            compare(level, ship, copy, original, thruster, List.of("defaultEnabled", "flameColor", "maxThrust", "halfAngleDeg", "hasNozzle", "controlMode", "ocx", "ocy", "ocz"));
            CompoundTag data = TestShip.saved(level, ship.in(copy, thruster));
            if (data.getInt("fluidAmountMb") != 0 || data.contains("storedFluidId")) {
                throw new GameTestAssertException("DUPE: printed " + thruster + " has fuel: " + data);
            }
        }
        if (ship.plotPositions.containsKey("altitude")) {
            compare(level, ship, copy, original, "altitude", List.of("defaultEnabled", "altitudeMode", "presetAltitude", "hasSetAltitude", "kp", "kd", "ocx", "ocy", "ocz"));
            compare(level, ship, copy, original, "velocity", List.of("defaultEnabled", "maxVyPos", "maxVyNeg", "kpY", "kdY", "ocx", "ocy", "ocz"));
        }
        compare(level, ship, copy, original, "terminal", List.of("navigationTerminalDefaultEnabled", "ocx", "ocy", "ocz", "PathDisplayEnabled"));
        assertSameRoute(original, ship.heldProfile(copy));
        if (!TestShip.saved(level, ship.in(copy, "chest")).getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
            throw new GameTestAssertException("DUPE: the printed chest has items");
        }
    }

    private static void compare(ServerLevel level, FcShip ship, ServerSubLevel copy, Original original, String device, List<String> keys) {
        CompoundTag before = original.data.get(device);
        CompoundTag after = TestShip.saved(level, ship.in(copy, device));
        for (String key : keys) {
            if (!before.contains(key)) {
                AeroSchematics.LOGGER.warn("[fc] {} has no '{}' to compare: {}", device, key, before);
            }
            if (!Objects.equals(before.get(key), after.get(key))) {
                throw new GameTestAssertException(device + " setting '" + key + "' changed: " + before.get(key) + " -> " + after.get(key) + " in " + after);
            }
        }
    }
}
