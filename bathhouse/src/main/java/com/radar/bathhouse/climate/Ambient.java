package com.radar.bathhouse.climate;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** The outside temperature at a fixed spot. Biomes hardly ever change, so it is looked up once a minute. */
public final class Ambient {
    private static final int REFRESH = 20 * 60;

    private double temperature;
    private long next = Long.MIN_VALUE;

    public double temperature(Level level, BlockPos pos) {
        long now = level.getGameTime();
        if (now >= next || now < next - REFRESH) {
            temperature = Climate.ambientTemperature(level, pos);
            next = now + REFRESH;
        }
        return temperature;
    }
}
