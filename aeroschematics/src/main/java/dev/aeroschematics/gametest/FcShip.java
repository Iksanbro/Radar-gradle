package dev.aeroschematics.gametest;

import ace.flight.block.FlightControlComputerBlockEntity;
import ace.flight.item.NavigationProfileItem;
import ace.flight.navigation.NavigationProfileDefinition;
import com.mojang.authlib.GameProfile;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A small airship flown by Create: Flight Control: a flight control computer, four small smart vector thrusters
 * (nozzles fitted, lava fuel) and an altitude stabilizer, all linked with the Flight Control tool gun like a player
 * does it; plus a navigation terminal carrying an autopilot profile ("fly to") linked to the computer.
 * Rotational power for the computer and the stabilizer comes from creative motors on board.
 */
final class FcShip {
    static final int TARGET_CLIMB = 6;
    static final List<String> THRUSTERS = List.of("thruster_nw", "thruster_ne", "thruster_sw", "thruster_se");
    /** Full-size thrusters: their nozzle is a separate item (dropped again when the thruster is broken). */
    static final List<String> FULL_THRUSTERS = List.of("thruster_nw", "thruster_se");

    final Map<String, BlockPos> devices = new LinkedHashMap<>();
    final List<BlockPos> allBlocks = new ArrayList<>();
    final Map<String, BlockPos> plotPositions = new LinkedHashMap<>();
    ServerSubLevel subLevel;
    /** Where the autopilot profile flies to (world coordinates). */
    Vec3 autopilotTarget;
    private final GameTestHelper helper;

    /** {@code true}: the flying ship (computer, four thrusters, stabilizer, autopilot, creative motors). */
    final boolean flying;

    FcShip(GameTestHelper helper) {
        this(helper, true);
    }

    FcShip(GameTestHelper helper, boolean flying) {
        this.helper = helper;
        this.flying = flying;
        if (flying) {
            this.build();
        } else {
            this.buildSurvivalKit();
        }
    }

    /**
     * Survival variant (every block obtainable): deck, one full-size thruster with its nozzle, computer, navigation
     * terminal with an autopilot profile, two rope connectors joined by a rope and a chest with items.
     */
    private void buildSurvivalKit() {
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                this.put(null, new BlockPos(x, 4, z), TestShip.block("minecraft:stone").defaultBlockState());
            }
        }
        BlockState full = TestShip.block("create_flight_control:smart_vector_thruster").defaultBlockState()
                .trySetValue(BlockStateProperties.FACING, Direction.DOWN).setValue(ace.flight.block.SmartVectorThrusterBlock.FULL_COLLISION, false);
        this.put("thruster_nw", new BlockPos(2, 3, 2), full);
        this.put("computer", new BlockPos(3, 5, 3), TestShip.block("create_flight_control:flight_control_computer").defaultBlockState());
        this.put("terminal", new BlockPos(4, 5, 3), TestShip.block("create_flight_control:navigation_terminal").defaultBlockState());
        this.put("rope_a", new BlockPos(2, 5, 2), TestShip.block("simulated:rope_connector").defaultBlockState());
        this.put("rope_b", new BlockPos(4, 5, 2), TestShip.block("simulated:rope_connector").defaultBlockState());
        this.put("chest", new BlockPos(2, 5, 4), TestShip.block("minecraft:chest").defaultBlockState());
    }

    static Item item(String id) {
        ResourceLocation rl = ResourceLocation.parse(id);
        if (!BuiltInRegistries.ITEM.containsKey(rl)) {
            throw new GameTestAssertException("Item " + id + " is not registered");
        }
        return BuiltInRegistries.ITEM.get(rl);
    }

    private void put(String name, BlockPos relative, BlockState state) {
        if (this.flying) {
            // Built one block lower than drawn, so its feet touch the platform floor (y=1): assembled in mid-air the
            // ship would drop and could land tilted.
            relative = relative.below();
        }
        this.helper.setBlock(relative, state);
        BlockPos absolute = this.helper.absolutePos(relative);
        this.allBlocks.add(absolute);
        if (name != null) {
            this.devices.put(name, absolute);
        }
    }

    private void build() {
        // Deck at y=4 with the thrusters hanging below it, nozzles pointing down.
        for (int x = 2; x <= 6; x++) {
            for (int z = 2; z <= 6; z++) {
                if ((x == 2 || x == 4) && z == 4 || x == 3 && z == 6) {
                    continue; // creative motors go here
                }
                this.put(null, new BlockPos(x, 4, z), TestShip.block("minecraft:stone").defaultBlockState());
            }
        }
        // Two full-size thrusters (the nozzle is a separate item installed by hand) and two small ones (built-in nozzle).
        BlockState full = TestShip.block("create_flight_control:smart_vector_thruster").defaultBlockState()
                .trySetValue(BlockStateProperties.FACING, Direction.DOWN);
        full = full.setValue(ace.flight.block.SmartVectorThrusterBlock.FULL_COLLISION, false); // compact, no extension blocks
        BlockState small = TestShip.block("create_flight_control:smart_vector_thruster_small").defaultBlockState()
                .trySetValue(BlockStateProperties.FACING, Direction.DOWN);
        // Four legs, so the ship stands level on the platform (two full-size thrusters alone would let it rock).
        for (BlockPos leg : List.of(new BlockPos(4, 3, 2), new BlockPos(4, 3, 6), new BlockPos(2, 3, 4), new BlockPos(6, 3, 4))) {
            this.put(null, leg, TestShip.block("minecraft:stone").defaultBlockState());
        }
        this.put("thruster_nw", new BlockPos(2, 3, 2), full);
        this.put("thruster_ne", new BlockPos(6, 3, 2), small);
        this.put("thruster_sw", new BlockPos(2, 3, 6), small);
        this.put("thruster_se", new BlockPos(6, 3, 6), full);

        BlockState motor = TestShip.block("create:creative_motor").defaultBlockState().trySetValue(BlockStateProperties.FACING, Direction.UP);
        BlockState shaft = TestShip.block("create:shaft").defaultBlockState().trySetValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        this.put("motor_alt", new BlockPos(2, 4, 4), motor);
        this.put("shaft_alt", new BlockPos(2, 5, 4), shaft);
        this.put("altitude", new BlockPos(2, 6, 4), TestShip.block("create_flight_control:altitude_hold").defaultBlockState());
        this.put("motor_fcc", new BlockPos(4, 4, 4), motor);
        this.put("shaft_fcc", new BlockPos(4, 5, 4), shaft);
        this.put("computer", new BlockPos(4, 6, 4), TestShip.block("create_flight_control:flight_control_computer").defaultBlockState());
        // The autopilot steers through a velocity coupler (body velocity control port).
        this.put("motor_vel", new BlockPos(3, 4, 6), motor);
        this.put("shaft_vel", new BlockPos(3, 5, 6), shaft);
        this.put("velocity", new BlockPos(3, 6, 6), TestShip.block("create_flight_control:velocity_coupler").defaultBlockState());
        this.put("terminal", new BlockPos(6, 5, 4), TestShip.block("create_flight_control:navigation_terminal").defaultBlockState());
        this.put("rope_a", new BlockPos(3, 5, 2), TestShip.block("simulated:rope_connector").defaultBlockState());
        this.put("rope_b", new BlockPos(5, 5, 2), TestShip.block("simulated:rope_connector").defaultBlockState());
        this.put("chest", new BlockPos(4, 5, 6), TestShip.block("minecraft:chest").defaultBlockState());
    }

    ServerSubLevel assemble() {
        ServerLevel level = this.helper.getLevel();
        BlockPos anchor = this.devices.get("computer");
        this.subLevel = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level, anchor, this.allBlocks,
                dev.ryanhcode.sable.companion.math.BoundingBox3i.from(this.allBlocks).expand(1, 1, 1));
        BlockPos plotAnchor = this.subLevel.getPlot().getCenterBlock();
        this.devices.forEach((name, pos) -> this.plotPositions.put(name, pos.subtract(anchor).offset(plotAnchor)));
        return this.subLevel;
    }

    FakePlayer player() {
        return FakePlayerFactory.get(this.helper.getLevel(), new GameProfile(UUID.fromString("0a0e0500-0000-4000-8000-00000000fc01"), "aerotest_pilot"));
    }

    /** Right-clicks {@code pos} with {@code stack} in the main hand, like a player. */
    void use(ItemStack stack, BlockPos pos) {
        FakePlayer player = this.player();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ServerLevel level = this.helper.getLevel();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        BlockState state = level.getBlockState(pos);
        if (!state.useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit).consumesAction()) {
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        }
    }

    List<String> thrusters() {
        return this.flying ? THRUSTERS : List.of("thruster_nw");
    }

    /** Sets everything up on the assembled ship, the way a player would. */
    void configure() {
        ServerLevel level = this.helper.getLevel();
        Item nozzle = item("create_flight_control:smart_vector_thruster_nozzle");
        for (String name : this.thrusters()) {
            BlockPos pos = this.plotPositions.get(name);
            if (FULL_THRUSTERS.contains(name)) {
                ItemStack stack = new ItemStack(nozzle);
                this.use(stack, pos);
                if (!stack.isEmpty()) {
                    throw new GameTestAssertException("setup: the nozzle was not installed on " + name);
                }
            }
            FluidFill.fill(level, pos, new FluidStack(Fluids.LAVA, 4000));
            TestShip.merge(level, pos, TestShip.nbt("{defaultEnabled:1b,flameColor:65280}"));
        }
        // Link thrusters, the altitude stabilizer and the navigation terminal with the tool gun.
        ItemStack toolGun = new ItemStack(item("create_flight_control:flight_control_tool_gun"));
        List<String> linked = new ArrayList<>(this.thrusters());
        if (this.flying) {
            linked.add("altitude");
            linked.add("velocity");
        }
        linked.add("terminal");
        for (String name : linked) {
            this.use(toolGun, this.plotPositions.get(name));
            this.use(toolGun, this.plotPositions.get("computer"));
        }
        // A rope between the two connectors, made with a rope coupling like a player does.
        ItemStack coupling = new ItemStack(item("simulated:rope_coupling"));
        this.use(coupling, this.plotPositions.get("rope_a"));
        this.use(coupling, this.plotPositions.get("rope_b"));
        if (this.strandId(this.subLevel) == null) {
            throw new GameTestAssertException("setup: the rope was not created");
        }
        // A chest with valuables.
        TestShip.merge(level, this.plotPositions.get("chest"), TestShip.nbt("{Items:[{Slot:0b,id:\"minecraft:diamond\",count:64},{Slot:1b,id:\"create_flight_control:smart_vector_thruster_nozzle\",count:16}]}"));
        // Altitude stabilizer: hold a set altitude TARGET_CLIMB blocks above the current one, through the computer.
        double targetY = Math.floor(this.worldY()) + TARGET_CLIMB;
        if (this.flying) {
            // Configured but switched off: the autopilot (navigation terminal) flies the ship.
            TestShip.merge(level, this.plotPositions.get("altitude"), TestShip.nbt(
                    "{defaultEnabled:0b,applyForceDirectly:0b,altitudeMode:1,hasSetAltitude:1b,presetAltitude:" + targetY + "d,kp:2.0d,kd:1.0d}"));
        }
        if (this.flying) {
            TestShip.merge(level, this.plotPositions.get("velocity"), TestShip.nbt("{defaultEnabled:1b,maxVyPos:3.0d,maxVyNeg:3.0d,kpY:1.5d}"));
        }
        this.autopilotTarget = new Vec3(this.worldPos("computer").x, targetY, this.worldPos("computer").z);
        // Autopilot: a navigation profile flying to a point above the ship.
        ItemStack profile = new ItemStack(item("create_flight_control:navigation_profile"));
        Vec3 here = this.worldPos("computer");
        NavigationProfileItem.createProfile(profile,
                new NavigationProfileDefinition.Target(level.dimension().location(), here.x, targetY, here.z),
                new NavigationProfileDefinition.DirectFlyTo(4.0, 4.0, 1.5, 1.5, 1.0, 20, false));
        this.use(profile, this.plotPositions.get("terminal"));
        if (!this.heldProfile(this.subLevel).is(item("create_flight_control:navigation_profile"))) {
            throw new GameTestAssertException("setup: the navigation terminal did not take the profile");
        }
        TestShip.merge(level, this.plotPositions.get("terminal"), TestShip.nbt("{navigationTerminalDefaultEnabled:1b}"));
        FlightControlComputerBlockEntity computer = this.computer(this.subLevel);
        computer.setMode(0);
        computer.workDryRun = false; // "Preview Thrust" off: actually fly (the GUI toggle)
        computer.setWorking(true);
        computer.setChanged();
    }

    /** Gives the navigation terminal of {@code in} a new "fly to" profile (the player swaps the profile item). */
    void setRoute(ServerSubLevel in, Vec3 target) {
        ServerLevel level = this.helper.getLevel();
        if (level.getBlockEntity(this.in(in, "terminal")) instanceof ace.flight.block.NavigationProfileHolderBlockEntity holder) {
            holder.clearContent();
        }
        ItemStack profile = new ItemStack(item("create_flight_control:navigation_profile"));
        NavigationProfileItem.createProfile(profile,
                new NavigationProfileDefinition.Target(level.dimension().location(), target.x, target.y, target.z),
                new NavigationProfileDefinition.DirectFlyTo(4.0, 4.0, 1.5, 1.5, 1.0, 20, false));
        this.use(profile, this.in(in, "terminal"));
        if (!this.heldProfile(in).is(item("create_flight_control:navigation_profile"))) {
            throw new GameTestAssertException("setup: the navigation terminal did not take the new profile");
        }
    }

    /** Fuels every thruster of {@code in} through its fluid capability (what a player does with a pipe). */
    void refuel(ServerSubLevel in) {
        for (String name : this.thrusters()) {
            FluidFill.fill(this.helper.getLevel(), this.in(in, name), new FluidStack(Fluids.LAVA, 4000));
        }
    }

    /** UUID of the rope strand owned by a connector of {@code in}, or null. */
    @org.jetbrains.annotations.Nullable
    String strandId(ServerSubLevel in) {
        for (String name : List.of("rope_a", "rope_b")) {
            net.minecraft.nbt.CompoundTag tag = TestShip.saved(this.helper.getLevel(), this.in(in, name));
            if (tag.getBoolean("OwnStrand") && tag.contains("Strand")) {
                return tag.getCompound("Strand").getString("uuid");
            }
        }
        return null;
    }

    /** The navigation profile item sitting in the navigation terminal of {@code in}. */
    ItemStack heldProfile(ServerSubLevel in) {
        if (this.helper.getLevel().getBlockEntity(this.in(in, "terminal")) instanceof ace.flight.block.NavigationProfileHolderBlockEntity holder) {
            return holder.getHeldItem();
        }
        return ItemStack.EMPTY;
    }

    FlightControlComputerBlockEntity computer(ServerSubLevel in) {
        if (this.helper.getLevel().getBlockEntity(this.in(in, "computer")) instanceof FlightControlComputerBlockEntity computer) {
            return computer;
        }
        throw new GameTestAssertException("No flight control computer in " + in);
    }

    BlockPos in(ServerSubLevel copy, String name) {
        BlockPos original = this.plotPositions.get(name);
        return original.subtract(this.subLevel.getPlot().getCenterBlock()).offset(copy.getPlot().getCenterBlock());
    }

    double worldY() {
        return this.subLevel.logicalPose().position().y;
    }

    Vec3 worldPos(String name) {
        return this.subLevel.logicalPose().transformPosition(Vec3.atCenterOf(this.plotPositions.get(name)));
    }

    Vec3 worldPos(ServerSubLevel in, String name) {
        return in.logicalPose().transformPosition(Vec3.atCenterOf(this.in(in, name)));
    }
}
