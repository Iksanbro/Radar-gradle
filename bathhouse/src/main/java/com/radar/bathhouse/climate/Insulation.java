package com.radar.bathhouse.climate;

import com.radar.bathhouse.registry.ModTags;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How well a block keeps the heat in. It does so wherever it is in a wall, as long as the blocks touch each other: every
 * layer adds its resistance to that of the wall. So the first layer saves the most, and a wall that leaks more gains more.
 */
public enum Insulation {
    NONE("none", 0.0),
    /** Leaves, snow, clay with straw: a layer is worth half a wooden wall. */
    FAIR("fair", 0.5),
    /** Hay, moss, dried kelp, sawdust, a carpet: like a second wooden wall. */
    GOOD("good", 1.0),
    /** Wool: like two more wooden walls. */
    EXCELLENT("excellent", 2.0);

    private static final Insulation[] VALUES = values();

    private final String id;
    private final double resistance;

    /** @param walls a layer keeps back as much heat as so many wooden walls */
    Insulation(String id, double walls) {
        this.id = id;
        this.resistance = walls / WallMaterial.WOOD.conductance();
    }

    /** On the server only, see {@link WallMaterial}. */
    public static Insulation of(BlockState state) {
        return WallMaterial.insulation(state);
    }

    static Insulation byOrdinal(int ordinal) {
        return VALUES[ordinal];
    }

    static Insulation lookUp(BlockState state) {
        if (state.is(ModTags.INSULATION_EXCELLENT)) {
            return EXCELLENT;
        }
        if (state.is(ModTags.INSULATION_FAIR)) {
            return FAIR;
        }
        return state.is(ModTags.INSULATION_GOOD) || state.is(ModTags.BATH_INSULATION) ? GOOD : NONE;
    }

    public String id() {
        return id;
    }

    /** What a layer adds to the wall on one face, °C/kW. */
    public double resistance() {
        return resistance;
    }
}
