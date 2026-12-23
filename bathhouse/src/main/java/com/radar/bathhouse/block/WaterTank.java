package com.radar.bathhouse.block;

import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** A tank that only takes water and can boil it away a little at a time. */
public final class WaterTank extends FluidTank {
    /** Boiling marks the chunk for saving once per this many millibuckets, not every second. */
    private static final int SAVED_TOLERANCE = 100;

    private final Runnable onChange;
    private double boiled;
    private int saved;

    public WaterTank(int capacity, Runnable onChange) {
        super(capacity, fluid -> fluid.is(Fluids.WATER));
        this.onChange = onChange;
    }

    @Override
    protected void onContentsChanged() {
        saved = getFluidAmount();
        onChange.run();
    }

    /** Boils away some water, in millibuckets; fractions add up. Returns false if the tank is dry. */
    public boolean boilOff(double millibuckets) {
        if (isEmpty()) {
            boiled = 0.0;
            return false;
        }
        boiled += millibuckets;
        int whole = Math.min((int) boiled, getFluidAmount());
        if (whole > 0) {
            boiled -= whole;
            fluid.shrink(whole);
            if (isEmpty() || Math.abs(saved - getFluidAmount()) >= SAVED_TOLERANCE) {
                onContentsChanged();
            }
        }
        return true;
    }
}
