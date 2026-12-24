package com.radar.bathhouse.climate;

import org.jetbrains.annotations.Nullable;

/**
 * Anything that heats, steams or smokes a steam room: a multiblock stove (its firebox is the core),
 * the electric steam generator or the warm lounger. The room's gauge talks to it once a second.
 */
public interface HeatSource {
    /** A source that is this much hotter than the room it makes still warms it, °C. */
    double WARMER = 5.0;

    /** Where the output goes and how warm it is there. */
    RoomLink link();

    /** Room temperature the source keeps up, °C: the one marked on the gauge, or else its own. A warmer room gets no more heat from it. */
    double holds();

    /** Whether it has what it needs: a fire, or power and water. */
    boolean working();

    /** Whether it warms the room: it works, or there is still some of its heat left. */
    boolean heating();

    /**
     * The most heat it can give a room for hours on end, kW.
     *
     * @param roomTemperature °C
     * @param steam           how much of its steam the room takes meanwhile, g/s: that costs heat
     */
    double output(double roomTemperature, double steam);

    /** The most steam it can make by itself for hours on end in a room of this temperature, g/s. */
    default double steam(double roomTemperature) {
        return 0.0;
    }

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
