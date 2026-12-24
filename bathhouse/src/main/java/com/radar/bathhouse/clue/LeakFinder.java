package com.radar.bathhouse.clue;

import com.radar.bathhouse.climate.RoomScanner;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Finds the place where a room is not closed: an open door, or else the smallest opening on the way out whose filling
 * would make a closed room of it.
 */
public final class LeakFinder {
    /** What is larger is no opening in a wall: the wall is not there at all. */
    private static final int LARGEST_OPENING = 36;
    /** The air is followed this many blocks farther than a room may be large, to be sure to come outside. */
    private static final int BEYOND = 1000;
    private static final int SMALLEST_ROOM = 4;
    private static final Direction[] DIRECTIONS = Direction.values();

    public enum Kind {
        /** Doors, trapdoors or gates that stand open. */
        DOOR,
        /** An opening in a wall, the floor or the ceiling. */
        OPENING,
        /** It is closed, but too large for one gauge. */
        TOO_LARGE,
        /** This is no room. */
        NO_ROOM
    }

    /**
     * @param blocks the doors, or the blocks of the opening; empty for the other kinds
     * @param volume blocks of air in a room that is too large
     */
    public record Leak(Kind kind, List<BlockPos> blocks, int volume) {
    }

    private final Level level;
    private final long start;
    private final int most;
    /** Where the air came from, for every block it has got to. */
    private final Long2LongOpenHashMap cameFrom = new Long2LongOpenHashMap();
    private final LongLinkedOpenHashSet doors = new LongLinkedOpenHashSet();
    private long last;

    private LeakFinder(Level level, BlockPos start, int most) {
        this.level = level;
        this.start = start.asLong();
        this.most = most;
    }

    /** @return the leak, or null if the room is closed by now */
    @Nullable
    public static Leak find(Level level, BlockPos gauge, int maxVolume) {
        return new LeakFinder(level, gauge, maxVolume).find();
    }

    @Nullable
    private Leak find() {
        int volume = fill(LongSets.EMPTY_SET, most + BEYOND, true);
        if (volume > most) {
            return new Leak(Kind.TOO_LARGE, List.of(), volume);
        }
        if (volume >= 0) { // closed but for the open doors, which end the room here
            return doors.isEmpty() ? null : new Leak(Kind.DOOR, positions(doors), volume);
        }
        LongSet opening = opening();
        return opening == null ? new Leak(Kind.NO_ROOM, List.of(), 0) : new Leak(Kind.OPENING, positions(opening), 0);
    }

    /** Follows the way of the air from the gauge outside and tries to close it at every step. */
    @Nullable
    private LongSet opening() {
        LongArrayList way = new LongArrayList();
        for (long at = last; at != start; at = cameFrom.get(at)) {
            way.add(at);
        }
        LongSet best = null;
        for (int i = way.size() - 1; i >= 0; i--) {
            long at = way.getLong(i);
            LongSet plug = slice(at, axis(cameFrom.get(at), at));
            if (plug == null || plug.contains(start) || best != null && plug.size() > best.size()) {
                continue; // of two equally large ones, the farther: in a small room its own cross-section is no larger than a hole
            }
            if (fill(plug, most, false) >= SMALLEST_ROOM) {
                best = plug;
            }
        }
        return best;
    }

    private static Direction.Axis axis(long from, long to) {
        return BlockPos.getX(from) != BlockPos.getX(to) ? Direction.Axis.X : BlockPos.getY(from) != BlockPos.getY(to) ? Direction.Axis.Y : Direction.Axis.Z;
    }

    /** The air around a block in the plane across the way of the air; null if there is too much of it. */
    @Nullable
    private LongSet slice(long at, Direction.Axis way) {
        LongLinkedOpenHashSet slice = new LongLinkedOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        slice.add(at);
        queue.enqueue(at);
        while (!queue.isEmpty()) {
            long current = queue.dequeueLong();
            for (Direction side : DIRECTIONS) {
                long next = BlockPos.offset(current, side);
                if (side.getAxis() != way && !slice.contains(next) && isAir(BlockPos.of(next))) {
                    if (slice.size() == LARGEST_OPENING) {
                        return null;
                    }
                    slice.add(next);
                    queue.enqueue(next);
                }
            }
        }
        return slice;
    }

    /**
     * Lets the air spread from the gauge; it goes neither through the given blocks nor through doors.
     *
     * @param remember keeps the way of the air and the open doors it finds
     * @return blocks of air, or -1 if it gets farther than the limit
     */
    private int fill(LongSet closed, int limit, boolean remember) {
        LongLinkedOpenHashSet seen = new LongLinkedOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        seen.add(start);
        queue.enqueue(start);
        while (!queue.isEmpty()) {
            long current = queue.dequeueLong();
            for (Direction side : DIRECTIONS) {
                long next = BlockPos.offset(current, side);
                if (closed.contains(next) || seen.contains(next)) {
                    continue;
                }
                BlockPos pos = BlockPos.of(next);
                if (remember && level.isLoaded(pos) && RoomScanner.isOpenDoor(level.getBlockState(pos))) {
                    doors.add(next);
                    continue;
                }
                if (!isAir(pos)) {
                    continue;
                }
                if (remember) {
                    cameFrom.put(next, current);
                    last = next;
                }
                if (seen.size() == limit || level.isOutsideBuildHeight(pos) || !level.isLoaded(pos)) {
                    return -1;
                }
                seen.add(next);
                queue.enqueue(next);
            }
        }
        return seen.size();
    }

    private boolean isAir(BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.isLoaded(pos)) {
            return true;
        }
        BlockState state = level.getBlockState(pos);
        return RoomScanner.isPassable(level, pos, state) && !RoomScanner.isOpenDoor(state);
    }

    private static List<BlockPos> positions(LongSet blocks) {
        List<BlockPos> list = new ArrayList<>(blocks.size());
        blocks.forEach((long pos) -> list.add(BlockPos.of(pos)));
        return list;
    }
}
