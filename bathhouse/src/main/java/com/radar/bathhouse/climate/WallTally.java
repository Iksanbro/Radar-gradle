package com.radar.bathhouse.climate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** The faces that a room has on the inside, added up: what they are made of, what insulates them, and the heat they let through. */
final class WallTally {
    /** Number of faces by {@link WallMaterial} ordinal. */
    final int[] faces = new int[WallMaterial.values().length];
    /** Number of faces by the ordinal of the best {@link Insulation} in the wall there. */
    final int[] insulated = new int[Insulation.values().length];
    int marble;
    /** Heat loss, kW/°C: as it is, without any insulation, and with wool against every wall that has none. */
    double conductance;
    double bareConductance;
    double woolConductance;
    private final WallCut cut = new WallCut();

    /** @param outwards from the room into the wall */
    void add(Level level, BlockPos pos, BlockState state, Direction outwards) {
        faces[WallMaterial.of(state).ordinal()]++;
        if (WallMaterial.isMarble(state)) {
            marble++;
        }
        cut.at(level, pos, state, outwards);
        insulated[cut.best().ordinal()]++;
        conductance += cut.conductance();
        bareConductance += cut.bareConductance();
        woolConductance += cut.woolConductance();
    }
}
