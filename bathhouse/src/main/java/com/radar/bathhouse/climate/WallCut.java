package com.radar.bathhouse.climate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * A cut through the wall of a room at one face: the block that borders the air, and what lies behind it for as long as the
 * blocks touch each other. The wall proper is the first block that is no insulation; however thick it is, only that one
 * counts. {@link Insulation} counts with every layer, be it outside, in the middle or on the inner side.
 */
public final class WallCut {
    /** So many blocks behind the inner one are looked at. */
    public static final int REACH = 3;

    private final BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
    /** Resistance of every block of the cut, from the room outwards, °C/kW. */
    private final double[] layers = new double[REACH + 1];
    private int depth;
    @Nullable
    private WallMaterial wall;
    private double insulation;
    private Insulation best = Insulation.NONE;

    /** @param inner a block of the wall that borders the air of the room */
    public static WallCut through(Level level, BlockPos inner, Direction outwards) {
        WallCut cut = new WallCut();
        BlockState state = cut.read(level, inner);
        return state == null ? cut : cut.at(level, inner, state, outwards);
    }

    /** Makes the cut somewhere else. */
    WallCut at(Level level, BlockPos inner, BlockState state, Direction outwards) {
        depth = 0;
        wall = null;
        insulation = 0.0;
        best = Insulation.NONE;
        next.set(inner);
        add(state);
        while (depth <= REACH) {
            next.move(outwards);
            BlockState behind = read(level, next);
            if (behind == null || Insulation.of(behind) == Insulation.NONE && RoomScanner.isPassable(level, next, behind)) {
                break;
            }
            add(behind);
        }
        return this;
    }

    private void add(BlockState state) {
        WallMaterial material = WallMaterial.of(state);
        Insulation layer = Insulation.of(state);
        double resistance = layer.resistance();
        insulation += resistance;
        if (layer.compareTo(best) > 0) {
            best = layer;
        }
        if (wall == null && material != WallMaterial.INSULATION) {
            wall = material;
            resistance += 1.0 / material.conductance();
        }
        layers[depth++] = resistance;
    }

    /** Never loads a chunk: what is not there keeps no heat in. */
    @Nullable
    private BlockState read(Level level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        return chunk == null ? null : chunk.getBlockState(pos);
    }

    /** The number of blocks that touch each other, the inner one included. */
    public int depth() {
        return depth;
    }

    /** The best insulation in the wall. */
    public Insulation best() {
        return best;
    }

    private WallMaterial wall() {
        return wall == null ? WallMaterial.INSULATION : wall;
    }

    /** How much heat gets through this face, kW/°C. */
    public double conductance() {
        if (wall != null) {
            return best == Insulation.NONE ? wall.conductance() : 1.0 / (1.0 / wall.conductance() + insulation);
        }
        return Math.min(wall().conductance(), 1.0 / insulation); // even a wall of leaves is a wall
    }

    /** The same for the wall proper, without the insulation. */
    double bareConductance() {
        return wall().conductance();
    }

    /** The same if somebody lays wool against the wall, unless there is insulation already. */
    double woolConductance() {
        return best == Insulation.NONE ? 1.0 / (1.0 / wall().conductance() + Insulation.EXCELLENT.resistance()) : conductance();
    }

    /**
     * How warm a side of one of the blocks is: 1 is as warm as the room, 0 as cold as it is outside. The less heat gets
     * through a wall, the closer its two sides are to the air they are in.
     *
     * @param index  which block, 0 for the inner one
     * @param inside the side towards the room, or else the opposite one
     */
    double warmth(int index, boolean inside) {
        double felt = wall().felt() * conductance() / bareConductance();
        double all = 0.0;
        double before = 0.0;
        for (int i = 0; i < depth; i++) {
            all += layers[i];
            before += i < index || i == index && !inside ? layers[i] : 0.0;
        }
        return 1.0 - felt - (1.0 - 2.0 * felt) * (all == 0.0 ? 1.0 : before / all);
    }
}
