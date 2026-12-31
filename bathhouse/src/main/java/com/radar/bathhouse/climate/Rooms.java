package com.radar.bathhouse.climate;

import com.radar.bathhouse.block.BathGaugeBlockEntity;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** All loaded gauges, to find the room that a block belongs to. Every level is used by its own thread only. */
public final class Rooms {
    private static final Map<Level, Set<BathGaugeBlockEntity>> GAUGES = new ConcurrentHashMap<>();
    private static final Direction[] DIRECTIONS = Direction.values();

    /**
     * The place of a block in the wall of a room.
     *
     * @param inner    the block of this wall that borders the air of the room
     * @param outwards the way from there to the block
     * @param depth    how many blocks it is behind the inner one
     */
    public record InWall(BathGaugeBlockEntity gauge, BlockPos inner, Direction outwards, int depth) {
    }

    private Rooms() {
    }

    public static void add(Level level, BathGaugeBlockEntity gauge) {
        GAUGES.computeIfAbsent(level, key -> new LinkedHashSet<>()).add(gauge);
    }

    public static void remove(Level level, BathGaugeBlockEntity gauge) {
        Set<BathGaugeBlockEntity> gauges = GAUGES.get(level);
        if (gauges != null) {
            gauges.remove(gauge);
        }
    }

    /** The gauges of a level. */
    public static Set<BathGaugeBlockEntity> gauges(Level level) {
        Set<BathGaugeBlockEntity> gauges = GAUGES.get(level);
        return gauges == null ? Set.of() : gauges;
    }

    /** The gauge of the room that has this block in it, or in its walls; null if there is none. */
    @Nullable
    public static BathGaugeBlockEntity at(Level level, BlockPos pos) {
        for (BathGaugeBlockEntity gauge : gauges(level)) {
            RoomScan scan = gauge.scan();
            if (scan != null && isAt(scan, pos)) {
                return gauge.mainGauge();
            }
        }
        return null;
    }

    private static boolean isAt(RoomScan scan, BlockPos pos) {
        return isNear(scan, pos, 1) && (scan.contains(pos) || scan.borders(pos));
    }

    /** Whether a block is no farther than so many blocks from the air of a room, as if that were a box. */
    private static boolean isNear(RoomScan scan, BlockPos pos, int distance) {
        AABB bounds = scan.bounds();
        return bounds != null && pos.getX() >= bounds.minX - distance && pos.getX() < bounds.maxX + distance && pos.getY() >= bounds.minY - distance
                && pos.getY() < bounds.maxY + distance && pos.getZ() >= bounds.minZ - distance && pos.getZ() < bounds.maxZ + distance;
    }

    /**
     * Looks for a block in the walls of the rooms, not only on the inner side but as deep as insulation counts; null if it is
     * in none of them. Whether it touches the wall is another question, see {@link WallCut#depth}.
     *
     * @param side of a block that belongs to two walls: the one whose room this side faces counts, or else the one it is at the outside of
     */
    @Nullable
    public static InWall inWall(Level level, BlockPos pos, Direction side) {
        InWall best = null;
        int least = Integer.MAX_VALUE;
        for (BathGaugeBlockEntity gauge : gauges(level)) {
            RoomScan scan = gauge.scan();
            if (scan == null || !isNear(scan, pos, 1 + WallCut.REACH) || scan.contains(pos)) {
                continue;
            }
            for (Direction outwards : DIRECTIONS) {
                InWall found = behind(gauge, scan, pos, outwards);
                int rank = found == null ? Integer.MAX_VALUE : 3 * found.depth + (outwards == side.getOpposite() ? 0 : outwards == side ? 1 : 2);
                if (rank < least) {
                    best = found;
                    least = rank;
                }
            }
        }
        return best;
    }

    /** Goes back from a block towards the room until its air begins. */
    @Nullable
    private static InWall behind(BathGaugeBlockEntity gauge, RoomScan scan, BlockPos pos, Direction outwards) {
        for (int depth = 0; depth <= WallCut.REACH; depth++) {
            if (scan.contains(pos.relative(outwards, -depth - 1))) {
                return new InWall(gauge.mainGauge(), pos.relative(outwards, -depth), outwards, depth);
            }
        }
        return null;
    }

    /** Temperature of the air around a block: of its room, or outside. */
    public static double temperature(Level level, BlockPos pos, Ambient ambient) {
        BathGaugeBlockEntity gauge = at(level, pos);
        return gauge == null ? ambient.temperature(level, pos) : gauge.temperature();
    }

    /** A level is gone, on the server or on a client that has left it. */
    public static void forget(LevelAccessor level) {
        GAUGES.remove(level);
    }

    public static void clear() {
        GAUGES.clear();
    }
}
