package com.radar.bathhouse.stove;

import net.minecraft.util.StringRepresentable;

/** What a flue is made of. Both kinds join each other. */
public enum FlueMaterial implements StringRepresentable {
    BRICK("chimney", 4),
    /** Thin steel pipe: the way from a firebox to an outer heater standing away from it. */
    METAL("stove_pipe", 3);

    private final String id;
    private final int radius;

    FlueMaterial(String id, int radius) {
        this.id = id;
        this.radius = radius;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    /** Half its width, in sixteenths of a block. */
    public int radius() {
        return radius;
    }
}
