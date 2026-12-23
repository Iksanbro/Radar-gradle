package com.radar.bathhouse.stove;

import net.minecraft.util.StringRepresentable;

/** What a stove is made of on the outside. The parts of a stove take the look of its firebox. */
public enum StoveLook implements StringRepresentable {
    STEEL("steel"),
    CAST_IRON("cast_iron"),
    BRICK("brick");

    private final String id;

    StoveLook(String id) {
        this.id = id;
    }

    public static StoveLook of(FireboxType firebox) {
        return switch (firebox) {
            case STEEL, ELECTRIC -> STEEL;
            case CAST_IRON -> CAST_IRON;
            case BRICK -> BRICK;
        };
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
