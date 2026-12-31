package com.radar.bathhouse.climate;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * The tie between a heat source and the gauge of its room: how warm the room is, and what the source has given off
 * since the gauge last collected it.
 */
public final class RoomLink {
    /** Ticks without a word from the gauge after which the source heats the street. */
    private static final int TIMEOUT = 60;

    @Nullable
    private BlockPos gauge;
    private boolean enclosed;
    private long time = Long.MIN_VALUE / 2;
    private double roomTemperature;
    @Nullable
    private RoomScan room;
    private Demand demand = Demand.NONE;
    private double heat;
    private double vapour;
    private double smoke;
    private double monoxide;
    private double taken;
    private double heldBack;

    /**
     * A gauge reports for the source. First come, first served — but a closed room takes the source over from a gauge
     * that hangs in the open, such as one left behind by a demolished bath, and another gauge may come to run the same room.
     */
    public void accept(BlockPos gauge, @Nullable RoomScan room, double roomTemperature, boolean enclosed, Demand demand, long gameTime) {
        if (!gauge.equals(this.gauge)) {
            boolean sameRoom = enclosed && this.gauge != null && room != null && room.contains(this.gauge);
            if (isActive(gameTime) && (this.enclosed || !enclosed) && !sameRoom) {
                return;
            }
            this.gauge = gauge.immutable();
        }
        this.enclosed = enclosed;
        this.room = room;
        this.roomTemperature = roomTemperature;
        this.demand = demand;
        this.time = gameTime;
    }

    public boolean isActive(long gameTime) {
        return gauge != null && gameTime - time <= TIMEOUT;
    }

    public boolean serves(BlockPos gauge) {
        return gauge.equals(this.gauge);
    }

    public double roomTemperature() {
        return roomTemperature;
    }

    /** What the gauge asked for last. */
    public Demand demand() {
        return demand;
    }

    /** The room, as the gauge last saw it. */
    @Nullable
    public RoomScan room() {
        return room;
    }

    /** Heat in kJ, vapour in g, smoke and carbon monoxide in percent of a small room. */
    public void give(double heat, double vapour, double smoke, double monoxide) {
        this.heat += heat;
        this.vapour += vapour;
        this.smoke += smoke;
        this.monoxide += monoxide;
    }

    /**
     * The gauge collects the heat, kJ, but no more than the room still wants. The source keeps the rest behind its
     * casing and gets it with {@link #takeBack()}. A cold source draws heat out of the room: that is collected in full.
     */
    public double collect(double wanted) {
        taken = heat <= 0.0 ? heat : Mth.clamp(wanted, 0.0, heat);
        heldBack += heat - taken;
        heat = 0.0;
        return taken;
    }

    /** What the gauge took last, kJ. */
    public double taken() {
        return taken;
    }

    /** Heat that the room did not want, kJ. */
    public double takeBack() {
        double heat = heldBack;
        heldBack = 0.0;
        return heat;
    }

    public double vapour() {
        return vapour;
    }

    public double smoke() {
        return smoke;
    }

    public double monoxide() {
        return monoxide;
    }

    /** The gauge has collected the output, or there is no room to give it to. */
    public void clear() {
        heat = 0.0;
        vapour = 0.0;
        smoke = 0.0;
        monoxide = 0.0;
    }
}
