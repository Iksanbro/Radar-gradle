package dev.aeroschematics.ship;

import com.simibubi.create.content.schematics.SchematicAndQuillItem;
import dev.aeroschematics.AeroSchematics;
import dev.aeroschematics.capture.SubLevelCaptureMeta;
import dev.aeroschematics.nbt.LinkRemapper;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.schematic.SubLevelSchematicSerializationContext;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.util.SableNBTUtils;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Saves a ship on the server, where every block entity holds its complete data (a schematic saved by Create's Schematic
 * and Quill is made on the client, which only knows what the server sends it: ropes, for instance, are missing there).
 * <p>
 * The ship is the structure that was clicked plus every structure connected to it (bearings, ropes, Flight Control
 * links to thrusters on swivel bearings, ...). Each one is written exactly like Sable writes the structures of a Create
 * schematic, under a Sable SAVE context, so mods re-target their links to the saved copy and this mod's capture hooks
 * strip stored contents and record links and wires. Reading block entity data does not change the original.
 */
public final class ShipCapture {
    /** How far around a structure other structures are looked for (blocks). */
    private static final double SEARCH_RADIUS = 16;
    /** Never save more than this many structures at once. */
    private static final int MAX_STRUCTURES = 64;
    /** See {@link #origin}. */
    private static final double SNAP = 0.05;

    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> false);

    public record Result(CompoundTag file, ShipData data) {
    }

    private ShipCapture() {
    }

    /** True while a ship schematic is being saved on this thread. */
    public static boolean isActive() {
        return ACTIVE.get();
    }

    public static Result capture(ServerLevel level, SubLevel clicked, Direction playerFacing) {
        List<SubLevel> ships = connected(level, clicked);
        BoundingBox3d bounds = bounds(ships);
        BlockPos origin = origin(bounds);
        BlockPos last = BlockPos.containing(Math.ceil(bounds.maxX()) - 1, Math.ceil(bounds.maxY()) - 1, Math.ceil(bounds.maxZ()) - 1);

        SubLevelSchematicSerializationContext context = new SubLevelSchematicSerializationContext(
                SubLevelSchematicSerializationContext.Type.SAVE, new BoundingBox3i(origin, last));
        context.setSetupTransform(block -> (BlockPos) block);
        context.setPlaceTransform(block -> ((BlockPos) block).subtract(origin));
        for (SubLevel ship : ships) {
            BlockPos plotOrigin = plotOrigin(ship);
            Vec3 corner = ship.logicalPose().transformPosition(Vec3.atLowerCornerOf(plotOrigin));
            Vector3d position = new Vector3d(corner.x - origin.getX(), corner.y - origin.getY(), corner.z - origin.getZ());
            context.getMappings().put(ship.getUniqueId(), new SubLevelSchematicSerializationContext.SchematicMapping(
                    position, new Quaterniond(ship.logicalPose().orientation()), UUID.randomUUID(),
                    block -> ((BlockPos) block).subtract(plotOrigin)));
        }

        ListTag subLevels = new ListTag();
        int blocks = 0;
        SubLevelSchematicSerializationContext previous = SubLevelSchematicSerializationContext.getCurrentContext();
        SubLevelSchematicSerializationContext.setCurrentContext(context);
        ACTIVE.set(true);
        try {
            for (SubLevel ship : ships) {
                BoundingBox3ic plotBounds = ship.getPlot().getBoundingBox();
                BlockPos plotOrigin = plotOrigin(ship);
                BlockPos size = new BlockPos(plotBounds.maxX() - plotBounds.minX() + 1, plotBounds.maxY() - plotBounds.minY() + 1,
                        plotBounds.maxZ() - plotBounds.minZ() + 1);
                StructureTemplate template = new StructureTemplate();
                template.fillFromWorld(level, plotOrigin, size, true, Blocks.AIR);
                CompoundTag data = template.save(new CompoundTag());
                SchematicAndQuillItem.replaceStructureVoidWithAir(data);
                SchematicAndQuillItem.clampGlueBoxes(level, new AABB(Vec3.atLowerCornerOf(plotOrigin), Vec3.atLowerCornerOf(plotOrigin.offset(size))), data);
                SubLevelSchematicSerializationContext.SchematicMapping mapping = context.getMapping(ship);
                data.putUUID("uuid", mapping.newUUID());
                data.put("position", SableNBTUtils.writeVector3d(mapping.newCorner()));
                data.put("orientation", SableNBTUtils.writeQuaternion(mapping.newOrientation()));
                if (!data.contains(SubLevelCaptureMeta.KEY, Tag.TAG_COMPOUND)) {
                    AeroSchematics.LOGGER.warn("Ship structure {} saved without link metadata", ship);
                }
                blocks += countBlocks(data);
                subLevels.add(data);
            }
        } finally {
            ACTIVE.set(false);
            SubLevelSchematicSerializationContext.setCurrentContext(previous);
        }

        int sizeX = (int) Math.ceil(bounds.maxX() - origin.getX());
        int sizeY = (int) Math.ceil(bounds.maxY() - origin.getY());
        int sizeZ = (int) Math.ceil(bounds.maxZ() - origin.getZ());
        CompoundTag file = new CompoundTag();
        file.putInt("DataVersion", SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        ListTag sizeTag = new ListTag();
        sizeTag.add(IntTag.valueOf(sizeX));
        sizeTag.add(IntTag.valueOf(sizeY));
        sizeTag.add(IntTag.valueOf(sizeZ));
        file.put("size", sizeTag);
        file.put("blocks", new ListTag());
        file.put("palette", new ListTag());
        file.put("entities", new ListTag());
        file.put("sub_levels", subLevels);
        // Exact size of the bounding box (the integer "size" is what Create shows).
        CompoundTag extent = new CompoundTag();
        extent.putDouble("x", bounds.maxX() - origin.getX());
        extent.putDouble("y", bounds.maxY() - origin.getY());
        extent.putDouble("z", bounds.maxZ() - origin.getZ());
        file.put(ShipPlacement.EXTENT, extent);

        String name = clicked.getName() == null ? "" : clicked.getName();
        ShipData data = new ShipData(UUID.randomUUID(), name, blocks, ships.size(), sizeX, sizeY, sizeZ, playerFacing.get2DDataValue());
        return new Result(file, data);
    }

    /** World bounding box of the given structures. */
    public static BoundingBox3d bounds(List<? extends SubLevel> ships) {
        BoundingBox3d bounds = null;
        for (SubLevel ship : ships) {
            if (bounds == null) {
                bounds = new BoundingBox3d(ship.boundingBox());
            } else {
                bounds.expandTo(ship.boundingBox());
            }
        }
        return bounds;
    }

    /**
     * Lower corner of the saved box, on whole blocks. A bound a hair below a block boundary (a ship resting on the
     * ground, its bounds computed in floating point) counts as on it, so the copy is not built one block too high.
     */
    public static BlockPos origin(BoundingBox3d bounds) {
        return BlockPos.containing(bounds.minX() + SNAP, bounds.minY() + SNAP, bounds.minZ() + SNAP);
    }

    private static BlockPos plotOrigin(SubLevel ship) {
        BoundingBox3ic plotBounds = ship.getPlot().getBoundingBox();
        return new BlockPos(plotBounds.minX(), plotBounds.minY(), plotBounds.minZ());
    }

    private static int countBlocks(CompoundTag template) {
        ListTag palette = template.getList("palette", Tag.TAG_COMPOUND);
        int count = 0;
        for (Tag tag : template.getList("blocks", Tag.TAG_COMPOUND)) {
            int state = ((CompoundTag) tag).getInt("state");
            if (state >= 0 && state < palette.size() && !"minecraft:air".equals(palette.getCompound(state).getString("Name"))) {
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------------------------------------------------------
    // Which structures belong to the ship
    // ------------------------------------------------------------------------------------------------------------------

    /**
     * The clicked structure and every structure connected to it, in either direction: through Sable's connection
     * dependencies (bearings), or because one of them stores a reference to the other (its id, or a position of one of
     * its blocks: ropes, Flight Control links to mounted thrusters, ...).
     */
    public static List<SubLevel> connected(ServerLevel level, SubLevel start) {
        Set<SubLevel> found = new LinkedHashSet<>();
        Deque<SubLevel> queue = new ArrayDeque<>();
        found.add(start);
        queue.add(start);
        while (!queue.isEmpty() && found.size() < MAX_STRUCTURES) {
            SubLevel current = queue.poll();
            List<SubLevel> candidates = new ArrayList<>();
            for (SubLevel linked : SubLevelHelper.getConnectedChain(current)) {
                candidates.add(linked);
            }
            BoundingBox3d search = new BoundingBox3d(current.boundingBox()).expand(SEARCH_RADIUS);
            for (SubLevel nearby : Sable.HELPER.getAllIntersecting(level, search)) {
                if (!found.contains(nearby) && !nearby.isRemoved()
                        && (SubLevelHelper.getConnectedChain(nearby).contains(current) || references(level, current, nearby) || references(level, nearby, current))) {
                    candidates.add(nearby);
                }
            }
            for (SubLevel candidate : candidates) {
                if (!candidate.isRemoved() && found.add(candidate)) {
                    queue.add(candidate);
                }
            }
        }
        return new ArrayList<>(found);
    }

    /** Whether some block entity of {@code from} refers to {@code to} (its id or a block position in its plot). */
    private static boolean references(ServerLevel level, SubLevel from, SubLevel to) {
        if (from == to) {
            return false;
        }
        LevelPlot plot = to.getPlot();
        LinkRemapper.Table table = new LinkRemapper.Table(level.getMinBuildHeight(), level.getMaxBuildHeight())
                .uuid(to.getUniqueId(), UUID.randomUUID())
                .shift(new LinkRemapper.PlotShift(plot.getChunkMin().getMinBlockX(), plot.getChunkMin().getMinBlockZ(),
                        plot.getChunkMax().getMaxBlockX() + 1, plot.getChunkMax().getMaxBlockZ() + 1, 0, 0, 0));
        for (BlockEntity blockEntity : blockEntities(from)) {
            try {
                CompoundTag tag = blockEntity.saveWithoutMetadata(level.registryAccess());
                if (LinkRemapper.remap(tag, table).total() > 0) {
                    return true;
                }
            } catch (RuntimeException e) {
                AeroSchematics.LOGGER.debug("Could not read {} while looking for connected structures", blockEntity.getType(), e);
            }
        }
        return false;
    }

    private static List<BlockEntity> blockEntities(SubLevel subLevel) {
        List<BlockEntity> result = new ArrayList<>();
        for (PlotChunkHolder holder : subLevel.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            if (chunk != null) {
                result.addAll(chunk.getBlockEntities().values());
            }
        }
        return result;
    }
}
