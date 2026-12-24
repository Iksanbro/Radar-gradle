package com.radar.bathhouse.climate;

/**
 * The movable pointer on the thermometer of the gauge: the heat that everything in the room is to keep up. Without it
 * every stove keeps up its own.
 */
public final class HeatMark {
    public static final int NONE = 0;
    private static final int STEP = 5;
    /** Whoever points lower than this wants no mark, °C. */
    private static final double LEAST = 30.0;

    private HeatMark() {
    }

    /**
     * The place for the mark nearest to a temperature, °C; {@link #NONE} if it is no temperature for a bath. There is a
     * place at every five degrees inside the range of a bath, but none at its ends: a room is always a little off its mark.
     */
    public static int nearest(double temperature) {
        if (!(temperature >= LEAST)) {
            return NONE;
        }
        int nearest = NONE;
        for (BathType type : BathType.values()) {
            for (int place = type.minTemperature() + STEP; place < type.maxTemperature(); place += STEP) {
                if (nearest == NONE || Math.abs(place - temperature) < Math.abs(nearest - temperature)) {
                    nearest = place;
                }
            }
        }
        return nearest;
    }

    /** The bath that a room with such a mark becomes. */
    public static BathType bath(int mark) {
        return BathType.of(mark, 0.0);
    }

    /** The place for the mark that makes a certain bath: a little above the middle of its range. */
    public static int of(BathType type) {
        return nearest(type.minTemperature() + 0.55 * (type.maxTemperature() - type.minTemperature()));
    }

    /** A mark as it was saved, or none if there is no such place. */
    public static int valid(int mark) {
        return mark == nearest(mark) ? mark : NONE;
    }
}
