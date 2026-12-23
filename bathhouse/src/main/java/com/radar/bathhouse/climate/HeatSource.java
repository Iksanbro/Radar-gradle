package com.radar.bathhouse.climate;

import org.jetbrains.annotations.Nullable;

/**
 * Anything that heats, steams or smokes a steam room: a multiblock stove (its firebox is the core),
 * the electric steam generator or the warm lounger. The room's gauge talks to it once a second.
 */
public interface HeatSource {
    /** Where the output goes and how warm it is there. */
    RoomLink link();

    /** Room temperature the source keeps up by itself, °C: a warmer room gets no more heat from it. */
    double holds();

    /** The most heat it can give a room of this temperature for hours on end, kW. */
    double output(double roomTemperature);

    /** Extra air exchange while running: a burning firebox draws moist air out of the room. */
    default double drying() {
        return 0.0;
    }

    /** Looks at the surrounding blocks again; {@link #info} may otherwise be up to a second behind them. */
    default void refresh() {
    }

    /** What the source is to the given room, for classifying the bath and judging its quality. */
    SourceInfo info(@Nullable RoomScan room);
}
