package com.radar.bathhouse.stove;

import com.radar.bathhouse.block.ChimneyBlock;
import com.radar.bathhouse.climate.RoomScan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The way of the smoke: a run of chimneys, stove pipes, dampers and water tanks, straight up or with bends in it.
 * <p>Blocks standing on each other always join. Sideways only chimneys and pipes join, and only where the builder has put
 * one against the other, so the flues of two stoves standing side by side stay apart. An outer heater may stand anywhere
 * along the run, or right on top of the stove's own chamber: the pipe brings it the heat of the fire.</p>
 */
public final class Flue {
    /** The longest run, in blocks. */
    public static final int MAX_LENGTH = 32;
    private static final Direction[] SIDES = Direction.values();

    /** What becomes of the smoke. */
    public enum Way {
        /** No flue at all. */
        NONE("none"),
        /** The flue ends inside the steam room. */
        INSIDE("inside"),
        /** Something stands on its opening. */
        BLOCKED("blocked"),
        /** It leads outside. */
        OUT("out");

        private final String id;

        Way(String id) {
            this.id = id;
        }

        public String translationKey() {
            return "bathhouse.flue." + id;
        }
    }

    /**
     * A place where the flue opens into the air.
     *
     * @param cell  the block of air in front of it
     * @param side  where it faces
     * @param clear nothing stands in front of it
     * @param open  no closed damper on the way here
     * @param run   blocks the smoke travels sideways
     * @param rise  and how much higher it comes out than it went in
     */
    public record Opening(BlockPos cell, Direction side, boolean clear, boolean open, int run, int rise) {
        /** How well it draws: every block sideways needs one of height to make up for it. */
        public double pull() {
            return run <= rise ? 1.0 : Math.max(0.5, 1.0 - 0.1 * (run - rise));
        }
    }

    private record Step(BlockPos pos, int run, int length, boolean open) {
    }

    private final BlockGetter level;
    private final int bottom;
    private final List<Step> steps = new ArrayList<>(4);
    private final List<BlockPos> cores = new ArrayList<>(1);
    private final List<Opening> openings = new ArrayList<>(1);
    private final List<BlockPos> tanks = new ArrayList<>(0);
    @Nullable
    private BlockPos damper;
    private boolean damperOpen = true;
    @Nullable
    private BlockPos heater;
    private int heaterDistance;

    private Flue(BlockGetter level, int bottom) {
        this.level = level;
        this.bottom = bottom;
    }

    /** The flue of a stove, followed from the stove on. */
    public static Flue of(BlockGetter level, BlockPos core, @Nullable BlockPos chamber) {
        Flue flue = new Flue(level, core.getY());
        BlockPos top = (chamber == null ? core : chamber).above();
        BlockState above = level.getBlockState(top);
        if (isFlue(above) || chamber != null && isHeaterOnPipe(level, top, above)) {
            flue.steps.add(new Step(top, 0, 1, true));
        }
        for (int i = 0; i < (chamber == null ? 1 : 2); i++) { // out of its back or side
            BlockPos body = i == 0 ? core : chamber;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos beside = body.relative(side);
                BlockState state = level.getBlockState(beside);
                if (ChimneyBlock.reaches(state, side.getOpposite()) && flue.stoveAt(state, side.getOpposite(), body, level.getBlockState(body)) != null) {
                    flue.steps.add(new Step(beside, 1, 1, true));
                }
            }
        }
        flue.follow();
        return flue;
    }

    /** The flue that a chimney, pipe, damper, tank or outer heater is a part of, followed from there on in all directions. */
    public static Flue through(BlockGetter level, BlockPos pos) {
        Flue flue = new Flue(level, pos.getY());
        flue.steps.add(new Step(pos.immutable(), 0, 1, true));
        flue.follow();
        return flue;
    }

    private void follow() {
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            BlockPos pos = step.pos();
            BlockState state = level.getBlockState(pos);
            StovePartType part = StoveStructure.partType(state);
            boolean open = step.open();
            if (part == StovePartType.DAMPER) {
                boolean opened = state.getValue(StovePartBlock.ACTIVE);
                if (damper == null || damperOpen && !opened) {
                    damper = pos;
                    damperOpen = opened;
                }
                open &= opened;
            } else if (part == StovePartType.WATER_TANK) {
                tanks.add(pos);
            } else if (part == StovePartType.OPEN_HEATER && heater == null) {
                heater = pos;
                heaterDistance = step.length() - 1;
            }

            int joined = 0;
            for (Direction side : SIDES) {
                BlockPos next = pos.relative(side);
                BlockState neighbour = level.getBlockState(next);
                if (joins(state, side, next, neighbour)) {
                    joined |= 1 << side.ordinal();
                    if (steps.size() < MAX_LENGTH && !contains(next)) {
                        steps.add(new Step(next, step.run() + (side.getAxis().isHorizontal() ? 1 : 0), step.length() + 1, open));
                    }
                } else {
                    BlockPos core = isFlue(state) || side == Direction.DOWN ? stoveAt(state, side, next, neighbour) : null;
                    if (core != null) {
                        joined |= 1 << side.ordinal();
                        if (!cores.contains(core)) {
                            cores.add(core);
                        }
                    }
                }
            }
            for (Direction side : SIDES) {
                if (opens(state, side, joined)) {
                    BlockPos cell = pos.relative(side);
                    openings.add(new Opening(cell, side, !level.getBlockState(cell).isCollisionShapeFullBlock(level, cell), open,
                            step.run() + (side.getAxis().isHorizontal() ? 1 : 0), cell.getY() - bottom));
                }
            }
        }
    }

    private boolean contains(BlockPos pos) {
        return distance(pos) >= 0;
    }

    /** How many blocks the smoke has travelled when it gets to this one, starting with 0; -1 if it never does. */
    public int distance(BlockPos pos) {
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).pos().equals(pos)) {
                return steps.get(i).length() - 1;
            }
        }
        return -1;
    }

    public static boolean isFlue(BlockState state) {
        StovePartType type = StoveStructure.partType(state);
        return state.getBlock() instanceof ChimneyBlock || (type != null && type.slot() == StovePartType.Slot.FLUE);
    }

    /** Whether a flue block next to this one would find something to go on with: another flue block or a heater on the pipe. */
    public static boolean goesOn(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return isFlue(state) || isHeaterOnPipe(level, pos, state);
    }

    /** An outer heater that does not stand on a firebox: the pipe goes through it. */
    static boolean isHeaterOnPipe(BlockGetter level, BlockPos pos, BlockState state) {
        return StoveStructure.partType(state) == StovePartType.OPEN_HEATER && !StoveStructure.isFirebox(level.getBlockState(pos.below()));
    }

    /** Whether the smoke goes on from a flue block or heater to its neighbour. */
    private boolean joins(BlockState state, Direction side, BlockPos next, BlockState neighbour) {
        boolean flue = isFlue(state);
        boolean nextFlue = isFlue(neighbour);
        if (!nextFlue && !(flue && isHeaterOnPipe(level, next, neighbour))) {
            return false;
        }
        return side.getAxis().isVertical()
                || (!flue || ChimneyBlock.reaches(state, side)) && (!nextFlue || ChimneyBlock.reaches(neighbour, side.getOpposite()));
    }

    /** The core of the stove that a flue block touches on this side: it stands on it, or was put against its back or side. */
    @Nullable
    private BlockPos stoveAt(BlockState flue, Direction side, BlockPos next, BlockState neighbour) {
        if (side != Direction.DOWN && !ChimneyBlock.reaches(flue, side)) {
            return null;
        }
        if (StoveStructure.isFirebox(neighbour)) {
            return neighbour.getValue(FireboxBlock.FACING) == side.getOpposite() ? null : next; // not through the door
        }
        StovePartType type = StoveStructure.partType(neighbour);
        return type != null && type.slot() == StovePartType.Slot.CHAMBER && StoveStructure.isFirebox(level.getBlockState(next.below()))
                ? next.below() : null;
    }

    /** A block with one end joined is open at the other. */
    private static boolean opens(BlockState state, Direction side, int joined) {
        if ((joined & 1 << side.ordinal()) != 0 || Integer.bitCount(joined) >= 2) {
            return false;
        }
        if (!(state.getBlock() instanceof ChimneyBlock)) {
            return side == Direction.UP || side == Direction.DOWN && isFlue(state);
        }
        if (state.getValue(ChimneyBlock.BUILT_IN)) {
            return true; // a plate with a hole on every side; what stands before them closes the others
        }
        return joined == 0 ? side.getAxis().isVertical() : (joined & 1 << side.getOpposite().ordinal()) != 0;
    }

    // ---------------------------------------------------------------------------------------------- the result

    /** Every block of the flue, nearest first; outer heaters on the way included. */
    public List<BlockPos> blocks() {
        return steps.stream().map(Step::pos).toList();
    }

    /** Whether there is no pipe at all: a heater on top of another is none. */
    public boolean isEmpty() {
        return steps.isEmpty() || steps.size() == 1 && heater != null;
    }

    /** The stoves that smoke into it. */
    public List<BlockPos> cores() {
        return cores;
    }

    public List<Opening> openings() {
        return openings;
    }

    public List<BlockPos> tanks() {
        return tanks;
    }

    /** A damper in the flue: a closed one, if there is any. */
    @Nullable
    public BlockPos damper() {
        return damper;
    }

    public boolean damperOpen() {
        return damperOpen;
    }

    /** The nearest outer heater that hangs on the pipe. */
    @Nullable
    public BlockPos heater() {
        return heater;
    }

    /** Blocks of pipe between the stove and that heater. */
    public int heaterDistance() {
        return heaterDistance;
    }

    /** Where the smoke leaves the given room (null: any place will do), or null if it does not. */
    @Nullable
    public Opening exit(@Nullable RoomScan room) {
        if (isEmpty()) {
            return null;
        }
        Opening closed = null;
        for (int i = 0; i < openings.size(); i++) {
            Opening opening = openings.get(i);
            if (opening.clear() && (room == null || !room.contains(opening.cell()))) {
                if (opening.open()) {
                    return opening;
                }
                closed = closed == null ? opening : closed;
            }
        }
        return closed;
    }

    public Way way(@Nullable RoomScan room) {
        if (isEmpty()) {
            return Way.NONE;
        }
        if (exit(room) != null) {
            return Way.OUT;
        }
        for (int i = 0; i < openings.size(); i++) {
            if (openings.get(i).clear()) {
                return Way.INSIDE;
            }
        }
        return Way.BLOCKED;
    }
}
