package com.radar.bathhouse.climate;

/**
 * What the gauge asks of everything that heats and steams its room.
 *
 * @param heat  the temperature to keep up, °C: the {@link HeatMark} on the dial; {@link HeatMark#NONE} leaves it to each source
 * @param steam whether the air may still take the steam of boilers and generators
 */
public record Demand(int heat, boolean steam) {
    public static final Demand NONE = new Demand(HeatMark.NONE, true);
}
