package dev.radarfcs.compat.sim;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import dev.radarfcs.block.GunDriveBlock;
import dev.simulated_team.simulated.util.extra_kinetics.ExtraKinetics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Привод орудия при Simulated (Create Aeronautics): вал проходит насквозь и питает привод, управляемый выход -
 * встроенная шестерня на оси вала (вторая кинетика блока, как кольцо подшипника орудия). Шестерня зацепляется с
 * шестернями рядом (малая - вплотную сбоку, большая - по диагонали) и с кольцом подшипника орудия, поставленного вплотную.
 */
public class GunDriveCogBlock extends GunDriveBlock implements ExtraKinetics.ExtraKineticsBlock {
    /** Выходная шестерня: малая шестерня на оси вала привода, без своего вала. */
    private static final ICogWheel COG = new ICogWheel() {
        @Override
        public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
            return false;
        }

        @Override
        public Direction.Axis getRotationAxis(BlockState state) {
            return state.getValue(DirectionalKineticBlock.FACING).getAxis();
        }
    };

    public GunDriveCogBlock(Properties props) {
        super(props);
    }

    @Override
    public IRotate getExtraKineticsRotationConfiguration() {
        return COG;
    }
}
