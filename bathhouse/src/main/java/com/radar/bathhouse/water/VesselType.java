package com.radar.bathhouse.water;

import net.minecraft.util.StringRepresentable;

/** What water is kept in: a tall barrel, or a basin to soak brooms in. */
public enum VesselType implements StringRepresentable {
    /** Eight buckets; so much water warms up slowly. */
    BARREL("water_barrel", 8000, 0.003, false),
    WOODEN_BASIN("wooden_basin", 1000, 0.008, true),
    /** Copper takes on the warmth of the room fast. */
    COPPER_BASIN("copper_basin", 2000, 0.02, true);

    private final String id;
    private final int capacity;
    private final double exchange;
    private final boolean low;

    VesselType(String id, int capacity, double exchange, boolean low) {
        this.id = id;
        this.capacity = capacity;
        this.exchange = exchange;
        this.low = low;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public String translationKey() {
        return "block.bathhouse." + id;
    }

    /** Millibuckets. */
    public int capacity() {
        return capacity;
    }

    /** How fast the water takes on the temperature around it: the share of the difference per second. */
    public double exchange() {
        return exchange;
    }

    /** Air flows over it: it does not divide a room. */
    public boolean low() {
        return low;
    }
}
