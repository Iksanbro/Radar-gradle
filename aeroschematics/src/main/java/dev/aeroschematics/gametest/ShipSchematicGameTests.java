package dev.aeroschematics.gametest;

import dev.aeroschematics.AeroSchematics;
import dev.aeroschematics.capture.SubLevelCaptureMeta;
import dev.aeroschematics.config.AeroConfig;
import dev.aeroschematics.ship.ShipSchematicItem;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The Ship Schematic item (see also the Flight Control tests, which fly ships copied with it). */
@GameTestHolder(AeroSchematics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipSchematicGameTests {
    private static final int OFFSET = AeroSchematicsGameTests.OFFSET;
    private static final int SETTLE_TICKS = 20;

    private ShipSchematicGameTests() {
    }

    /**
     * Saved by a player looking south, built by the same player looking west: the ship is turned a quarter to the right
     * (it stands in front of the player the same way), with every setting, link and wire, and without contents.
     */
    @GameTest(template = "platform", timeoutTicks = 200, batch = "aeroschematics_ship_rotation")
    public static void shipSchematicTurnsWithThePlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestShip ship = TestShip.full(helper);
        ServerSubLevel original = ship.assemble();
        helper.startSequence().thenIdle(AeroSchematicsGameTests.SETTLE_TICKS).thenExecute(() -> {
            CompoundTag originalThruster = TestShip.saved(level, ship.plotPositions.get("thruster"));
            FakePlayer player = ShipItems.player(level, GameType.CREATIVE);
            BlockPos savedOrigin = ShipItems.savedOrigin(level, original);
            ItemStack stack = ShipItems.save(level, player, original, ship.plotPositions.get("thruster"), 1);
            AeroSchematicsGameTests.assertSchematicFile(helper, ShipItems.file(level, stack), true);

            Set<UUID> before = AeroSchematicsGameTests.subLevelIds(level);
            player.setYRot(90);
            player.setYHeadRot(90);
            if (player.getDirection() != Direction.WEST) {
                throw new GameTestAssertException("setup: the player looks " + player.getDirection());
            }
            BlockPos target = ShipItems.targetAt(level, stack, savedOrigin, new BlockPos(0, 0, OFFSET));
            ShipItems.makeRoom(level, stack, target, net.minecraft.world.level.block.Rotation.CLOCKWISE_90, original);
            ShipItems.build(player, stack, target);
            ServerSubLevel copy = AeroSchematicsGameTests.single(AeroSchematicsGameTests.newSubLevels(level, before), "the ship schematic");
            AeroSchematicsGameTests.assertCopy(level, ship, copy, originalThruster);

            Quaterniond expected = new Quaterniond(original.logicalPose().orientation()).premul(new Quaterniond().rotateY(-Math.PI / 2));
            double dot = Math.abs(expected.dot(new Quaterniond(copy.logicalPose().orientation())));
            if (dot < 0.999) {
                throw new GameTestAssertException("the copy is not turned a quarter to the right: original " + original.logicalPose().orientation()
                        + ", copy " + copy.logicalPose().orientation());
            }
            AeroSchematicsGameTests.removeCopies(level, before);
        }).thenSucceed();
    }

    /** Nothing is built into another structure or into solid blocks; on free space it is. */
    @GameTest(template = "platform", timeoutTicks = 200, batch = "aeroschematics_ship_room")
    public static void shipSchematicNeedsRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestShip ship = TestShip.small(helper);
        ServerSubLevel original = ship.assemble();
        helper.startSequence().thenIdle(SETTLE_TICKS).thenExecute(() -> {
            FakePlayer player = ShipItems.player(level, GameType.CREATIVE);
            BlockPos savedOrigin = ShipItems.savedOrigin(level, original);
            ItemStack stack = ShipItems.save(level, player, original, ship.plotPositions.values().iterator().next(), 1);
            Set<UUID> before = AeroSchematicsGameTests.subLevelIds(level);

            // Into the original.
            ShipItems.build(player, stack, ShipItems.targetAt(level, stack, savedOrigin, BlockPos.ZERO));
            assertNothingBuilt(level, before, "a copy was built inside the original");
            // Into the floor.
            SubLevelContainer.getContainer(level).removeSubLevel(original, SubLevelRemovalReason.REMOVED);
            before.remove(original.getUniqueId());
            ShipItems.build(player, stack, ShipItems.targetAt(level, stack, savedOrigin, new BlockPos(0, -1, 0)));
            assertNothingBuilt(level, before, "a copy was built inside the floor");
            // Where the original stood.
            ShipItems.build(player, stack, ShipItems.targetAt(level, stack, savedOrigin, BlockPos.ZERO));
            AeroSchematicsGameTests.single(AeroSchematicsGameTests.newSubLevels(level, before), "the ship schematic on free space");
            AeroSchematicsGameTests.removeCopies(level, before);
        }).thenSucceed();
    }

    private static void assertNothingBuilt(ServerLevel level, Set<UUID> before, String message) {
        List<ServerSubLevel> built = AeroSchematicsGameTests.newSubLevels(level, before);
        if (!built.isEmpty()) {
            AeroSchematicsGameTests.removeCopies(level, before);
            throw new GameTestAssertException(message);
        }
    }

    /**
     * Two structures joined only by a rope are one ship: clicking one saves both, and the copy is two new structures
     * joined by their own rope (which hangs between the copies, not between the originals).
     */
    @GameTest(template = "platform", timeoutTicks = 300, batch = "aeroschematics_ship_connected")
    public static void shipSchematicSavesStructuresJoinedByARope(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState connector = TestShip.block("simulated:rope_connector").defaultBlockState();
        List<BlockPos> blocksA = new ArrayList<>();
        List<BlockPos> blocksB = new ArrayList<>();
        for (int x = 2; x <= 4; x++) {
            helper.setBlock(new BlockPos(x, 2, 2), stone);
            blocksA.add(helper.absolutePos(new BlockPos(x, 2, 2)));
            helper.setBlock(new BlockPos(x, 2, 6), stone);
            blocksB.add(helper.absolutePos(new BlockPos(x, 2, 6)));
        }
        helper.setBlock(new BlockPos(3, 3, 2), connector);
        blocksA.add(helper.absolutePos(new BlockPos(3, 3, 2)));
        helper.setBlock(new BlockPos(3, 3, 6), connector);
        blocksB.add(helper.absolutePos(new BlockPos(3, 3, 6)));
        ServerSubLevel a = SubLevelAssemblyHelper.assembleBlocks(level, blocksA.get(0), blocksA, BoundingBox3i.from(blocksA).expand(1, 1, 1));
        BlockPos connectorA = blocksA.get(3).subtract(blocksA.get(0)).offset(a.getPlot().getCenterBlock());
        ServerSubLevel b = SubLevelAssemblyHelper.assembleBlocks(level, blocksB.get(0), blocksB, BoundingBox3i.from(blocksB).expand(1, 1, 1));
        BlockPos connectorB = blocksB.get(3).subtract(blocksB.get(0)).offset(b.getPlot().getCenterBlock());
        AtomicReference<String> originalRope = new AtomicReference<>();

        helper.startSequence().thenIdle(SETTLE_TICKS).thenExecute(() -> {
            FakePlayer player = ShipItems.player(level, GameType.CREATIVE);
            ItemStack coupling = new ItemStack(FcShip.item("simulated:rope_coupling"));
            useOnBlock(level, player, coupling, connectorA);
            useOnBlock(level, player, coupling, connectorB);
            CompoundTag rope = strand(level, connectorA, connectorB);
            if (rope == null) {
                throw new GameTestAssertException("setup: the rope between the two structures was not created");
            }
            originalRope.set(rope.getString("uuid"));
            assertRopeBetween(rope, Set.of(a.getUniqueId(), b.getUniqueId()), "the original rope");
        }).thenIdle(5).thenExecute(() -> {
            FakePlayer player = ShipItems.player(level, GameType.CREATIVE);
            BlockPos savedOrigin = ShipItems.savedOrigin(level, a);
            ItemStack stack = ShipItems.save(level, player, a, connectorA, 2);
            if (ShipItems.file(level, stack).getList("sub_levels", Tag.TAG_COMPOUND).size() != 2) {
                throw new GameTestAssertException("the ship file does not hold both structures");
            }
            Set<UUID> before = AeroSchematicsGameTests.subLevelIds(level);
            BlockPos target = ShipItems.targetAt(level, stack, savedOrigin, new BlockPos(0, 0, OFFSET));
            ShipItems.makeRoom(level, stack, target, net.minecraft.world.level.block.Rotation.NONE, a, b);
            ShipItems.build(player, stack, target);
            List<ServerSubLevel> copies = AeroSchematicsGameTests.newSubLevels(level, before);
            if (copies.size() != 2) {
                dev.aeroschematics.ship.ShipPlacement.Plan plan = dev.aeroschematics.ship.ShipPlacement.plan(level, ShipItems.file(level, stack), target,
                        net.minecraft.world.level.block.Rotation.NONE);
                throw new GameTestAssertException("expected 2 new structures, got " + copies.size() + "; extent "
                        + ShipItems.file(level, stack).getCompound(dev.aeroschematics.ship.ShipPlacement.EXTENT) + ", box " + plan.bounds()
                        + ", obstruction " + dev.aeroschematics.ship.ShipPlacement.obstruction(level, plan, player)
                        + ", originals " + a.boundingBox() + " / " + b.boundingBox());
            }
            Set<UUID> copyIds = new HashSet<>();
            List<BlockPos> copyConnectors = new ArrayList<>();
            // Both structures have their connector at the same offset from their plot center.
            for (ServerSubLevel copy : copies) {
                copyIds.add(copy.getUniqueId());
                for (BlockPos pos : List.of(connectorA, connectorB)) {
                    ServerSubLevel source = pos == connectorA ? a : b;
                    BlockPos inCopy = pos.subtract(source.getPlot().getCenterBlock()).offset(copy.getPlot().getCenterBlock());
                    if (level.getBlockState(inCopy).is(connector.getBlock()) && !copyConnectors.contains(inCopy)) {
                        copyConnectors.add(inCopy);
                    }
                }
            }
            if (copyConnectors.size() != 2) {
                throw new GameTestAssertException("the copies have " + copyConnectors.size() + " rope connectors, expected 2");
            }
            CompoundTag copyRope = strand(level, copyConnectors.get(0), copyConnectors.get(1));
            if (copyRope == null) {
                throw new GameTestAssertException("the copy has no rope");
            }
            assertRopeBetween(copyRope, copyIds, "the copy's rope");
            if (copyRope.getString("uuid").equals(originalRope.get())) {
                throw new GameTestAssertException("the copy's rope has the original's id");
            }
            CompoundTag rope = strand(level, connectorA, connectorB);
            if (rope == null || !rope.getString("uuid").equals(originalRope.get())) {
                throw new GameTestAssertException("the original rope changed: " + rope);
            }
            assertRopeBetween(rope, Set.of(a.getUniqueId(), b.getUniqueId()), "the original rope after copying");
            AeroSchematicsGameTests.removeCopies(level, before);
        }).thenSucceed();
    }

    private static void useOnBlock(ServerLevel level, FakePlayer player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        if (!level.getBlockState(pos).useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit).consumesAction()) {
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        }
    }

    /** The rope strand owned by one of the two connectors. */
    private static CompoundTag strand(ServerLevel level, BlockPos first, BlockPos second) {
        for (BlockPos pos : List.of(first, second)) {
            CompoundTag tag = TestShip.saved(level, pos);
            if (tag.getBoolean("OwnStrand") && tag.contains("Strand", Tag.TAG_COMPOUND)) {
                return tag.getCompound("Strand");
            }
        }
        return null;
    }

    private static void assertRopeBetween(CompoundTag strand, Set<UUID> structures, String what) {
        ListTag attachments = strand.getList("attachments", Tag.TAG_COMPOUND);
        Set<UUID> ends = new HashSet<>();
        for (Tag attachment : attachments) {
            ends.add(UUID.fromString(((CompoundTag) attachment).getString("subLevelID")));
        }
        if (!ends.equals(structures)) {
            throw new GameTestAssertException(what + " hangs between " + ends + ", expected " + structures);
        }
    }

    /** With the option off (the default), Create's own schematics are saved exactly as without this mod. */
    @GameTest(template = "platform", timeoutTicks = 200, batch = "aeroschematics_ship_create_stock")
    public static void createSchematicsAreUntouchedByDefault(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestShip ship = TestShip.small(helper);
        ship.assemble();
        helper.startSequence().thenIdle(AeroSchematicsGameTests.SETTLE_TICKS).thenExecute(() -> {
            CompoundTag schematic;
            try {
                // save() switches the option on for the other tests: switch it off right after.
                schematic = saveStock(helper);
            } finally {
                AeroConfig.CREATE_SCHEMATICS.set(true);
            }
            ListTag subLevels = schematic.getList("sub_levels", Tag.TAG_COMPOUND);
            if (subLevels.size() != 1) {
                throw new GameTestAssertException("Sable did not save the structure: " + subLevels.size());
            }
            if (subLevels.getCompound(0).contains(SubLevelCaptureMeta.KEY)) {
                throw new GameTestAssertException("this mod changed a Create schematic although the option is off");
            }
            if (ShipSchematicItem.data(new ItemStack(dev.aeroschematics.AeroRegistries.SHIP_SCHEMATIC.get())) != null) {
                throw new GameTestAssertException("a new ship schematic is not empty");
            }
        }).thenSucceed();
    }

    private static CompoundTag saveStock(GameTestHelper helper) {
        AeroConfig.CREATE_SCHEMATICS.set(false);
        java.nio.file.Path dir = com.simibubi.create.foundation.utility.CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve(AeroSchematicsGameTests.OWNER);
        com.simibubi.create.content.schematics.SchematicExport.SchematicExportResult result = com.simibubi.create.content.schematics.SchematicExport.saveSchematic(
                dir, "stock_" + UUID.randomUUID() + ".nbt", true, helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)), helper.absolutePos(new BlockPos(9, 6, 9)));
        if (result == null) {
            throw new GameTestAssertException("Create could not save the schematic");
        }
        try {
            return net.minecraft.nbt.NbtIo.readCompressed(result.file(), net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("Cannot read saved schematic: " + e);
        }
    }
}
