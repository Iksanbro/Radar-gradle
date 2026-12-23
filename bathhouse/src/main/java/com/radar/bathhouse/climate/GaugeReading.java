package com.radar.bathhouse.climate;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/**
 * What clients know about a room: whole degrees and percents, so that they are told of a change only when one can see it.
 *
 * @param temperature °C
 * @param humidity    percent
 * @param smoke       percent
 * @param monoxide    percent
 */
public record GaugeReading(int temperature, int humidity, int smoke, int monoxide) {
    public static final GaugeReading NONE = new GaugeReading(0, 0, 0, 0);
    /** From here on the fumes make people sick, percent. */
    public static final int FUMES = 40;
    private static final String KEY = "Reading";

    public static GaugeReading of(double temperature, double humidity, double smoke, double monoxide) {
        return new GaugeReading((int) Math.round(temperature), (int) Math.round(humidity), Mth.ceil(smoke - 0.5), Mth.ceil(monoxide - 0.5));
    }

    /** Whether it is dangerous to stay in the room. */
    public boolean fumes() {
        return monoxide >= FUMES;
    }

    public void write(CompoundTag tag) {
        tag.putIntArray(KEY, new int[]{temperature, humidity, smoke, monoxide});
    }

    public static boolean isIn(CompoundTag tag) {
        return tag.getIntArray(KEY).length == 4;
    }

    public static GaugeReading read(CompoundTag tag) {
        int[] values = tag.getIntArray(KEY);
        return values.length == 4 ? new GaugeReading(values[0], values[1], values[2], values[3]) : NONE;
    }
}
