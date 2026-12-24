package com.radar.bathhouse.stove;

import com.radar.bathhouse.block.ChimneyBlock;
import com.radar.bathhouse.climate.RoomScan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A stove is a column built around its firebox (the core):
 * <pre>
 *   chimney / pipe / damper / water tank / open heater   ← flue, any order, with bends (see {@link Flue})
 *   closed heater | open heater | boiler   ← chamber (optional)
 *   FIREBOX (steel, cast iron, brick or heating element) → fuel tunnel in front of its door (optional)
 *   ash pit                         ← for wood fireboxes
 * </pre>
 * Soapstone cladding may stand beside the firebox and the chamber (up to 8 blocks). A firebox with nothing on it may heat
 * an open heater that stands somewhere along its flue instead, even in the next room. With a chamber on it, such a heater
 * is a second one: one fire for both.
 */
public final class StoveStructure {
    public static final int MAX_CLADDING = 8;

    private StoveStructure() {
    }

    /**
     * @param chamberPos the chamber: on the firebox, or an open heater on the flue
     * @param pipe       blocks of flue between the firebox and that heater; 0 for a chamber on the firebox
     * @param second     an open heater on the flue besides a chamber on the firebox
     * @param dressed    every part looks the way it should next to its neighbours
     */
    public record Assembly(BlockPos core, FireboxType firebox, Direction facing, @Nullable BlockPos ashPit,
                           ChamberType chamber, @Nullable BlockPos chamberPos, int pipe, @Nullable BlockPos second,
                           Flue flue, @Nullable BlockPos tunnel, int cladding, boolean dressed) {
        /** Whether the smoke leaves the given room (null: goes out anywhere). */
        public boolean chimney(@Nullable RoomScan room) {
            return flue.exit(room) != null;
        }

        /** The heater stands away from the firebox. */
        public boolean apart() {
            return pipe > 0;
        }
    }

    @Nullable
    public static StovePartType partType(BlockState state) {
        return state.getBlock() instanceof StovePartBlock part ? part.type() : null;
    }

    public static boolean isFirebox(BlockState state) {
        return state.getBlock() instanceof FireboxBlock;
    }

    /** Whether the flue of a stove can stand on this block: a firebox, or the chamber on one. */
    public static boolean isTop(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        StovePartType type = partType(state);
        return isFirebox(state) || type != null && type.slot() == StovePartType.Slot.CHAMBER && isFirebox(level.getBlockState(pos.below()));
    }

    public static StoveLook look(BlockState firebox) {
        return firebox.getBlock() instanceof FireboxBlock block ? StoveLook.of(block.type()) : StoveLook.STEEL;
    }

    private static boolean wears(BlockState part, StoveLook look) {
        return part.getValue(StovePartBlock.LOOK) == look;
    }

    /** The firebox a block belongs to, or null if it is not part of a stove. */
    @Nullable
    public static BlockPos findCore(BlockGetter level, BlockPos pos) {
        return findCore(level, pos, level.getBlockState(pos));
    }

    /** The same for a block that is about to be placed there. */
    @Nullable
    public static BlockPos findCore(BlockGetter level, BlockPos pos, BlockState state) {
        if (isFirebox(state)) {
            return pos;
        }
        if (state.getBlock() instanceof ChimneyBlock) {
            return coreOnFlue(level, pos);
        }
        StovePartType type = partType(state);
        if (type == null) {
            return null;
        }
        return switch (type.slot()) {
            case BELOW -> isFirebox(level.getBlockState(pos.above())) ? pos.above() : null;
            case CHAMBER -> isFirebox(level.getBlockState(pos.below())) ? pos.below()
                    : type == StovePartType.OPEN_HEATER ? coreOfHeaterOnPipe(level, pos) : null;
            case FLUE -> coreOnFlue(level, pos);
            case FRONT -> {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    BlockPos neighbour = pos.relative(dir);
                    BlockState n = level.getBlockState(neighbour);
                    if (isFirebox(n) && n.getValue(FireboxBlock.FACING) == dir.getOpposite()) {
                        yield neighbour;
                    }
                }
                yield null;
            }
            case SIDE -> {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    BlockPos neighbour = pos.relative(dir);
                    BlockState n = level.getBlockState(neighbour);
                    if (isFirebox(n)) {
                        yield neighbour;
                    }
                    StovePartType nType = partType(n);
                    if (nType != null && nType.slot() == StovePartType.Slot.CHAMBER && isFirebox(level.getBlockState(neighbour.below()))) {
                        yield neighbour.below();
                    }
                }
                yield null;
            }
        };
    }

    @Nullable
    private static BlockPos coreOnFlue(BlockGetter level, BlockPos pos) {
        List<BlockPos> cores = Flue.through(level, pos).cores();
        return cores.isEmpty() ? null : cores.getFirst();
    }

    /** The firebox that heats an open heater through the pipe, if there is no other nearer to it. */
    @Nullable
    private static BlockPos coreOfHeaterOnPipe(BlockGetter level, BlockPos pos) {
        for (BlockPos core : Flue.through(level, pos).cores()) {
            if (pos.equals(assemble(level, core).flue().heater())) {
                return core;
            }
        }
        return null;
    }

    public static Assembly assemble(BlockGetter level, BlockPos core) {
        BlockState coreState = level.getBlockState(core);
        FireboxType firebox = coreState.getBlock() instanceof FireboxBlock block ? block.type() : FireboxType.STEEL;
        Direction facing = coreState.hasProperty(FireboxBlock.FACING) ? coreState.getValue(FireboxBlock.FACING) : Direction.NORTH;

        StoveLook look = StoveLook.of(firebox);
        boolean dressed = true;

        BlockState below = level.getBlockState(core.below());
        BlockPos ashPit = null;
        if (partType(below) == StovePartType.ASH_PIT) {
            ashPit = core.below();
            dressed = wears(below, look);
        }

        ChamberType chamber = ChamberType.NONE;
        BlockPos chamberPos = null;
        BlockState above = level.getBlockState(core.above());
        StovePartType aboveType = partType(above);
        if (aboveType != null && aboveType.slot() == StovePartType.Slot.CHAMBER) {
            chamber = aboveType.chamber();
            chamberPos = core.above();
            dressed &= wears(above, look) && StovePartBlock.fits(above, level, chamberPos);
        }

        BlockState front = level.getBlockState(core.relative(facing));
        BlockPos tunnel = null;
        if (partType(front) == StovePartType.FUEL_TUNNEL) {
            tunnel = core.relative(facing);
            dressed &= wears(front, look);
        }

        int cladding = 0;
        for (int i = 0; i < (chamberPos == null ? 1 : 2); i++) {
            BlockPos base = i == 0 ? core : chamberPos;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (partType(level.getBlockState(base.relative(dir))) == StovePartType.CLADDING) {
                    cladding++;
                }
            }
        }

        Flue flue = Flue.of(level, core, chamberPos);
        int pipe = 0;
        BlockPos second = null;
        if (flue.heater() != null) {
            if (chamberPos == null) {
                chamber = ChamberType.OPEN;
                chamberPos = flue.heater();
                pipe = flue.heaterDistance();
            } else {
                second = flue.heater();
            }
            dressed &= StovePartBlock.fits(level.getBlockState(flue.heater()), level, flue.heater());
        }
        if (flue.damper() != null) {
            dressed &= StovePartBlock.fits(level.getBlockState(flue.damper()), level, flue.damper());
        }
        return new Assembly(core, firebox, facing, ashPit, chamber, chamberPos, pipe, second, flue, tunnel, Math.min(cladding, MAX_CLADDING), dressed);
    }
}
