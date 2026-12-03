package dev.aeroschematics.nbt;

import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/**
 * Simulated rope strands store the positions of their segments ({@code Strand.points}) in <b>world</b> coordinates. A
 * copy built anywhere else than the original would get a rope whose segments lie where the original's rope is, and the
 * rope physics would drag the copy over there. So:
 * <ul>
 *     <li>while saving, the points are turned into plot coordinates of the structure owning the rope
 *     ({@link #toPlot}) and marked as such;</li>
 *     <li>while placing, they are moved into the new plot and turned into world coordinates of the copy
 *     ({@link #toWorld}). Schematics saved before this existed carry world points: the rope is moved so that it starts
 *     at the copy's start connector.</li>
 * </ul>
 */
public final class RopePoints {
    private static final String STRAND = "Strand";
    private static final String POINTS = "points";
    private static final String ATTACHMENTS = "attachments";
    /** Marker: the points are plot coordinates of the structure that saved them. */
    public static final String PLOT_POINTS = "aeroschematics:plot_points";

    private RopePoints() {
    }

    @Nullable
    private static ListTag points(CompoundTag data) {
        if (data.get(STRAND) instanceof CompoundTag strand && strand.contains(POINTS, Tag.TAG_LIST)) {
            return strand.getList(POINTS, Tag.TAG_LIST);
        }
        return null;
    }

    /** Whether {@code data} holds a rope strand with segment positions. */
    public static boolean has(@Nullable CompoundTag data) {
        return data != null && points(data) != null;
    }

    /** Save side: world points to plot coordinates of the owning structure. */
    public static void toPlot(CompoundTag data, UnaryOperator<Vector3d> worldToPlot) {
        ListTag points = points(data);
        if (points == null || data.getCompound(STRAND).getBoolean(PLOT_POINTS)) {
            return;
        }
        transform(points, worldToPlot);
        data.getCompound(STRAND).putBoolean(PLOT_POINTS, true);
    }

    /**
     * Place side.
     *
     * @param plotShift   how far the copy's plot is from the original's (new plot center - old plot center)
     * @param plotToWorld world position of a position in the copy's plot
     */
    public static void toWorld(CompoundTag data, BlockPos plotShift, UnaryOperator<Vector3d> plotToWorld) {
        ListTag points = points(data);
        if (points == null || points.isEmpty()) {
            return;
        }
        CompoundTag strand = data.getCompound(STRAND);
        if (strand.getBoolean(PLOT_POINTS)) {
            transform(points, p -> plotToWorld.apply(p.add(plotShift.getX(), plotShift.getY(), plotShift.getZ())));
        } else {
            // Saved by an older version: world points of the original. Move the rope to the copy's start connector
            // (already re-targeted into the copy's plot); the physics settles the rest.
            BlockPos start = startAttachment(strand);
            if (start != null) {
                Vector3d target = plotToWorld.apply(new Vector3d(start.getX() + 0.5, start.getY() + 0.5, start.getZ() + 0.5));
                Vector3d first = point(points.getList(0));
                if (first != null) {
                    Vector3d delta = target.sub(first);
                    transform(points, p -> p.add(delta));
                }
            }
        }
        strand.remove(PLOT_POINTS);
    }

    @Nullable
    private static BlockPos startAttachment(CompoundTag strand) {
        for (Tag tag : strand.getList(ATTACHMENTS, Tag.TAG_COMPOUND)) {
            CompoundTag attachment = (CompoundTag) tag;
            if ("START".equals(attachment.getString("point"))) {
                return NbtUtils.readBlockPos(attachment, "blockAttachment").orElse(null);
            }
        }
        return null;
    }

    @Nullable
    private static Vector3d point(ListTag xyz) {
        if (xyz.size() != 3 || xyz.getElementType() != Tag.TAG_DOUBLE) {
            return null;
        }
        return new Vector3d(xyz.getDouble(0), xyz.getDouble(1), xyz.getDouble(2));
    }

    private static void transform(ListTag points, UnaryOperator<Vector3d> transform) {
        for (int i = 0; i < points.size(); i++) {
            Vector3d p = point(points.getList(i));
            if (p == null) {
                continue;
            }
            Vector3d moved = transform.apply(p);
            ListTag xyz = new ListTag();
            xyz.add(DoubleTag.valueOf(moved.x));
            xyz.add(DoubleTag.valueOf(moved.y));
            xyz.add(DoubleTag.valueOf(moved.z));
            points.set(i, xyz);
        }
    }
}
