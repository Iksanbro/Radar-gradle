package dev.aeroschematics.ship;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import dev.aeroschematics.AeroSchematics;
import dev.aeroschematics.capture.SubLevelCaptureMeta;
import dev.aeroschematics.compat.DriveByWireCompat;
import dev.aeroschematics.compat.Mods;
import dev.aeroschematics.config.AeroConfig;
import dev.aeroschematics.place.PlacementSession;
import dev.aeroschematics.place.SchematicPrinterUtil;
import dev.aeroschematics.place.SubLevelBlueprint;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.util.SableNBTUtils;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Builds a saved ship at once as physics structures: the same placement this mod uses for Create schematics (settings,
 * links and wires restored, stored contents never copied, new ids for everything that must be unique), plus a check that
 * the space is free and, in survival, charging the blocks' items from the player's inventory.
 */
public final class ShipPlacement {
    /** Exact size of the saved ship's bounding box ({x, y, z} doubles) in the ship file. */
    public static final String EXTENT = "aeroschematics:extent";

    private ShipPlacement() {
    }

    /** The ship ready to be built at a given place. */
    public record Plan(SubLevelBlueprint blueprint, BlockPos anchor, AABB bounds) {
    }

    /** What building the ship costs (survival), and what cannot be built. */
    public static final class Cost {
        final List<ItemRequirement> requirements = new ArrayList<>();
        /** Blocks (entry schematic UUID → template positions) and entities that have no item and are left out. */
        final Map<UUID, Set<BlockPos>> skippedBlocks = new LinkedHashMap<>();
        final Set<Entity> skippedEntities = new HashSet<>();
        int skipped;

        public int skippedCount() {
            return this.skipped;
        }
    }

    public sealed interface Outcome permits Built, Blocked, Missing {
    }

    /** The ship was built; {@code skipped} blocks/entities had no item (survival) and were left out. */
    public record Built(PlacementSession session, int skipped) implements Outcome {
    }

    /** Something is in the way at {@code where}. */
    public record Blocked(BlockPos where, String what) implements Outcome {
    }

    /** The player lacks these items (stack counts are what is still missing). */
    public record Missing(List<ItemStack> missing) implements Outcome {
    }

    // ------------------------------------------------------------------------------------------------------------------
    // Plan
    // ------------------------------------------------------------------------------------------------------------------

    /**
     * Rotation pivot of a saved ship: the middle of its footprint, on whole blocks so that a ship standing on the block
     * grid when it was saved stands on the grid in the copy too.
     */
    public static BlockPos pivot(double extentX, double extentZ) {
        return new BlockPos((int) Math.ceil(extentX) / 2, 0, (int) Math.ceil(extentZ) / 2);
    }

    static double angle(Rotation rotation) {
        return switch (rotation) {
            case NONE -> 0;
            case CLOCKWISE_90 -> -Math.PI / 2;
            case CLOCKWISE_180 -> Math.PI;
            case COUNTERCLOCKWISE_90 -> Math.PI / 2;
        };
    }

    /**
     * World box the ship occupies when built at {@code target} with {@code rotation}: the saved bounding box turned
     * around {@link #pivot} with the pivot on {@code target}. Also used by the client preview.
     */
    public static AABB bounds(double extentX, double extentY, double extentZ, BlockPos target, Rotation rotation) {
        BlockPos pivot = pivot(extentX, extentZ);
        Quaterniond turn = new Quaterniond().rotateY(angle(rotation));
        double minX = Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            Vector3d corner = new Vector3d((i & 1) == 0 ? 0 : extentX, 0, (i & 2) == 0 ? 0 : extentZ).sub(pivot.getX(), 0, pivot.getZ());
            turn.transform(corner);
            minX = Math.min(minX, corner.x);
            minZ = Math.min(minZ, corner.z);
            maxX = Math.max(maxX, corner.x);
            maxZ = Math.max(maxZ, corner.z);
        }
        return new AABB(minX, 0, minZ, maxX, extentY, maxZ).move(target.getX(), target.getY(), target.getZ());
    }

    public static Plan plan(ServerLevel level, CompoundTag file, BlockPos target, Rotation rotation) {
        CompoundTag extent = file.getCompound(EXTENT);
        double extentX = extent.getDouble("x");
        double extentY = extent.getDouble("y");
        double extentZ = extent.getDouble("z");
        BlockPos pivot = pivot(extentX, extentZ);
        Quaterniond turn = new Quaterniond().rotateY(angle(rotation));

        List<SubLevelBlueprint.Entry> entries = new ArrayList<>();
        for (Tag element : file.getList("sub_levels", Tag.TAG_COMPOUND)) {
            CompoundTag subLevelTag = (CompoundTag) element;
            UUID uuid = subLevelTag.getUUID("uuid");
            Vector3d position = SableNBTUtils.readVector3d(subLevelTag.getCompound("position"));
            Quaterniond orientation = SableNBTUtils.readQuaternion(subLevelTag.getCompound("orientation"));

            StructureTemplate template = new StructureTemplate();
            template.load(level.holderLookup(Registries.BLOCK), subLevelTag);
            SchematicLevel schematicLevel = new SchematicLevel(level);
            template.placeInWorld(schematicLevel, BlockPos.ZERO, BlockPos.ZERO, new StructurePlaceSettings(), level.getRandom(), 2);

            SubLevelCaptureMeta meta = null;
            if (subLevelTag.contains(SubLevelCaptureMeta.KEY, Tag.TAG_COMPOUND)) {
                try {
                    meta = SubLevelCaptureMeta.load(subLevelTag.getCompound(SubLevelCaptureMeta.KEY));
                } catch (RuntimeException e) {
                    AeroSchematics.LOGGER.warn("Ignoring unreadable link metadata of a saved ship structure", e);
                }
            }
            Vector3d corner = turn.transform(position.sub(pivot.getX(), 0, pivot.getZ(), new Vector3d()));
            Quaterniond turned = new Quaterniond(orientation).premul(turn);
            entries.add(SubLevelBlueprint.entry(entries.size(), uuid, corner, turned, schematicLevel, meta));
        }
        return new Plan(SubLevelBlueprint.of(entries), target.immutable(), bounds(extentX, extentY, extentZ, target, rotation));
    }

    // ------------------------------------------------------------------------------------------------------------------
    // Space check
    // ------------------------------------------------------------------------------------------------------------------

    /** World position of the centre of a block of the ship once built (before physics moves anything). */
    private static Vector3d worldCenter(Plan plan, SubLevelBlueprint.Entry entry, BlockPos local) {
        Vector3d center = new Vector3d(local.getX() + 0.5, local.getY() + 0.5, local.getZ() + 0.5);
        entry.orientation.transform(center);
        return center.add(entry.corner).add(plan.anchor().getX(), plan.anchor().getY(), plan.anchor().getZ());
    }

    /** The first block of the ship that would end up inside a solid block, another structure or a player. */
    @Nullable
    public static Blocked obstruction(ServerLevel level, Plan plan, @Nullable Player placer) {
        List<SubLevel> others = new ArrayList<>();
        for (SubLevel other : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(plan.bounds()))) {
            if (!other.isRemoved()) {
                others.add(other);
            }
        }
        List<Player> players = new ArrayList<>(level.getEntitiesOfClass(Player.class, plan.bounds(), player -> !player.isSpectator()));
        for (SubLevelBlueprint.Entry entry : plan.blueprint().entries()) {
            for (BlockPos local : entry.order) {
                BlockState state = entry.stateAt(local);
                if (state.getCollisionShape(entry.level, local).isEmpty()) {
                    continue; // Torches, wires, ... do not get in the way.
                }
                Vector3d center = worldCenter(plan, entry, local);
                BlockPos world = BlockPos.containing(center.x, center.y, center.z);
                if (level.isOutsideBuildHeight(world)) {
                    return new Blocked(world, "build height");
                }
                BlockState there = level.getBlockState(world);
                if (!there.getCollisionShape(level, world).isEmpty()) {
                    return new Blocked(world, there.getBlock().getDescriptionId());
                }
                for (SubLevel other : others) {
                    Vec3 inPlot = other.logicalPose().transformPositionInverse(new Vec3(center.x, center.y, center.z));
                    BlockPos plotPos = BlockPos.containing(inPlot);
                    BlockState plotState = level.getBlockState(plotPos);
                    if (other.getPlot().contains(new net.minecraft.world.level.ChunkPos(plotPos)) && !plotState.getCollisionShape(level, plotPos).isEmpty()) {
                        return new Blocked(world, plotState.getBlock().getDescriptionId());
                    }
                }
                AABB block = new AABB(world);
                for (Player player : players) {
                    if (player.getBoundingBox().intersects(block)) {
                        return new Blocked(world, player == placer ? "you" : player.getScoreboardName());
                    }
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------------------------------
    // Cost
    // ------------------------------------------------------------------------------------------------------------------

    /** Items building the ship takes in survival: exactly what Create's schematicannon would charge for it. */
    public static Cost cost(ServerLevel level, Plan plan) {
        Cost cost = new Cost();
        PlacementSession pricing = new PlacementSession(level, plan.anchor(), plan.blueprint());
        for (SubLevelBlueprint.Entry entry : plan.blueprint().entries()) {
            for (int i = 0; i < entry.order.size(); i++) {
                BlockPos local = entry.order.get(i);
                BlockState state = entry.stateAt(local);
                if (state.isAir() || SchematicPrinterUtil.isImplicitHalf(state)) {
                    continue;
                }
                ItemRequirement requirement = pricing.requirement(entry, local, state, pricing.prepareBlockData(entry, local, state));
                if (requirement.isInvalid()) {
                    // No item can pay for it (Create's schematicannon skips such blocks too).
                    cost.skippedBlocks.computeIfAbsent(entry.schematicUuid, k -> new HashSet<>()).add(local);
                    cost.skipped++;
                } else if (!requirement.isEmpty()) {
                    cost.requirements.add(requirement);
                }
            }
            for (Entity entity : entry.level.getEntityList()) {
                ItemRequirement requirement = ItemRequirement.of(entity);
                if (requirement.isInvalid()) {
                    cost.skippedEntities.add(entity);
                    cost.skipped++;
                } else if (!requirement.isEmpty()) {
                    cost.requirements.add(requirement);
                }
            }
        }
        if (wiresCostItems()) {
            // One wire item per saved connection between structures of this ship (as the schematicannon charges).
            for (SubLevelBlueprint.Entry entry : plan.blueprint().entries()) {
                if (entry.meta == null) {
                    continue;
                }
                for (SubLevelCaptureMeta.WireRecord wire : entry.meta.wires()) {
                    if (plan.blueprint().find(wire.sinkSubLevel()) != null) {
                        cost.requirements.add(new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, DriveByWireCompat.wireStack()));
                    }
                }
            }
        }
        return cost;
    }

    private static boolean wiresCostItems() {
        if (!Mods.DRIVE_BY_WIRE.isLoaded() || !AeroConfig.RESTORE_WIRES.get()) {
            return false;
        }
        return switch (AeroConfig.WIRE_CHARGING.get()) {
            case ALWAYS -> true;
            case NEVER -> false;
            case AUTO -> DriveByWireCompat.wiresCostItems();
        };
    }

    /**
     * Takes the items from the player's inventory, all or nothing.
     *
     * @return what is missing (empty if the items were taken)
     */
    static List<ItemStack> charge(Player player, Cost cost) {
        Inventory inventory = player.getInventory();
        List<ItemStack> slots = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            slots.add(inventory.getItem(i).copy());
        }
        Map<String, ItemStack> missing = new LinkedHashMap<>();
        for (ItemRequirement requirement : cost.requirements) {
            for (ItemRequirement.StackRequirement required : requirement.getRequiredItems()) {
                int remaining = required.usage == ItemRequirement.ItemUseType.DAMAGE ? 1 : required.stack.getCount();
                for (ItemStack slot : slots) {
                    if (remaining <= 0) {
                        break;
                    }
                    if (slot.isEmpty() || !required.matches(slot)) {
                        continue;
                    }
                    if (required.usage == ItemRequirement.ItemUseType.DAMAGE) {
                        if (slot.isDamageableItem()) {
                            slot.setDamageValue(slot.getDamageValue() + 1);
                            if (slot.getDamageValue() >= slot.getMaxDamage()) {
                                slot.shrink(1);
                                slot.setDamageValue(0);
                            }
                        } else {
                            slot.shrink(1);
                        }
                        remaining = 0;
                    } else {
                        int taken = Math.min(remaining, slot.getCount());
                        slot.shrink(taken);
                        remaining -= taken;
                    }
                }
                if (remaining > 0) {
                    ItemStack lacking = required.stack.copyWithCount(remaining);
                    String key = lacking.getItem().toString();
                    ItemStack known = missing.get(key);
                    if (known == null) {
                        missing.put(key, lacking);
                    } else {
                        known.grow(remaining);
                    }
                }
            }
        }
        if (!missing.isEmpty()) {
            return new ArrayList<>(missing.values());
        }
        for (int i = 0; i < slots.size(); i++) {
            if (!ItemStack.matches(inventory.getItem(i), slots.get(i))) {
                inventory.setItem(i, slots.get(i));
            }
        }
        inventory.setChanged();
        return List.of();
    }

    // ------------------------------------------------------------------------------------------------------------------
    // Building
    // ------------------------------------------------------------------------------------------------------------------

    /**
     * Checks the space, charges the player (unless {@code free}) and builds the ship. Nothing is changed unless the
     * whole ship can be built.
     */
    public static Outcome place(ServerLevel level, Plan plan, @Nullable Player player, boolean free) {
        Blocked blocked = obstruction(level, plan, player);
        if (blocked != null) {
            return blocked;
        }
        Cost cost = free ? new Cost() : cost(level, plan);
        if (!free && player != null) {
            List<ItemStack> missing = charge(player, cost);
            if (!missing.isEmpty()) {
                return new Missing(missing);
            }
        }
        PlacementSession session = build(level, plan, cost);
        return new Built(session, cost.skipped);
    }

    /** Builds the ship (no checks): every structure at once, like Create's creative placement of a schematic. */
    public static PlacementSession build(ServerLevel level, Plan plan, Cost cost) {
        SubLevelBlueprint blueprint = plan.blueprint();
        PlacementSession session = new PlacementSession(level, plan.anchor(), blueprint);
        // Allocate every structure first: links between structures (bearings, welds, wires) need all of them mapped.
        for (SubLevelBlueprint.Entry entry : blueprint.entries()) {
            session.allocate(entry);
        }
        // Every block first without the parts that need their partner blocks (flight computer <-> thruster links, rope
        // strands), then those parts once every block of every structure exists: links between structures (a flight
        // computer and thrusters on a swivel bearing) do not depend on which structure is built first.
        for (SubLevelBlueprint.Entry entry : blueprint.entries()) {
            Set<BlockPos> skipped = cost.skippedBlocks.getOrDefault(entry.schematicUuid, Set.of());
            for (BlockPos local : entry.order) {
                if (!entry.stateAt(local).isAir() && !skipped.contains(local)) {
                    session.placeNow(entry, local, true);
                }
            }
        }
        for (SubLevelBlueprint.Entry entry : blueprint.entries()) {
            session.settlePose(entry);
        }
        session.completeDeferredData();
        for (SubLevelBlueprint.Entry entry : blueprint.entries()) {
            for (Entity entity : entry.level.getEntityList()) {
                if (cost.skippedEntities.contains(entity)) {
                    continue;
                }
                Entity copy = session.prepareEntity(entry, entity);
                if (copy != null) {
                    level.addFreshEntity(copy);
                }
            }
        }
        if (AeroConfig.RESTORE_WIRES.get()) {
            boolean anyWire = false;
            for (PlacementSession.PendingWire wire : session.pendingWires()) {
                anyWire |= session.connect(wire);
            }
            if (anyWire) {
                session.syncWires();
            }
        }
        return session;
    }
}
