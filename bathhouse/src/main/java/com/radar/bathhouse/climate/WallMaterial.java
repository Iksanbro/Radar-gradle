package com.radar.bathhouse.climate;

import com.radar.bathhouse.registry.ModTags;
import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the room's surfaces are made of. Affects heat loss, thermal mass and which bath types are possible. What lies behind
 * them is a matter of {@link Insulation}.
 */
public enum WallMaterial {
    //          U (kW/°C per face), heat capacity per face (kJ/°C), how much of the room's warmth one feels on the outside
    WOOD("wood", 0.003, 0.3, 0.08),
    STONE("stone", 0.004, 0.5, 0.2),
    GLASS("glass", 0.0125, 0.2, 0.35),
    /** Wool, hay, a carpet: how much heat it lets through depends on the {@link Insulation}. The U is what it never exceeds. */
    INSULATION("insulation", 0.005, 0.2, 0.2),
    OTHER("other", 0.005, 0.4, 0.2);

    private static final WallMaterial[] VALUES = values();
    private static final int MARBLE = 0x10;
    /** From this bit on: the ordinal of the insulation. */
    private static final int INSULATION_BITS = 5;
    private static final byte UNKNOWN = -1;
    /** Tag lookups remembered per block (server thread only): a scan asks for the same few blocks over and over. */
    private static final Reference2ByteOpenHashMap<Block> KNOWN = new Reference2ByteOpenHashMap<>();
    private static int knownEpoch = -1;

    private final String id;
    private final double conductance;
    private final double capacity;
    private final double felt;

    WallMaterial(String id, double conductance, double capacity, double felt) {
        this.id = id;
        this.conductance = conductance;
        this.capacity = capacity;
        this.felt = felt;
    }

    public static WallMaterial of(BlockState state) {
        return VALUES[traits(state) & 0xF];
    }

    /** Calcite, quartz, white concrete and the like. */
    public static boolean isMarble(BlockState state) {
        return (traits(state) & MARBLE) != 0;
    }

    static Insulation insulation(BlockState state) {
        return Insulation.byOrdinal(traits(state) >> INSULATION_BITS);
    }

    private static int traits(BlockState state) {
        if (knownEpoch != ModTags.epoch()) {
            knownEpoch = ModTags.epoch();
            KNOWN.clear();
            KNOWN.defaultReturnValue(UNKNOWN);
        }
        byte traits = KNOWN.getByte(state.getBlock());
        if (traits == UNKNOWN) {
            Insulation insulation = Insulation.lookUp(state);
            traits = (byte) (lookUp(state, insulation).ordinal() | (state.is(ModTags.BATH_MARBLE) ? MARBLE : 0) | insulation.ordinal() << INSULATION_BITS);
            KNOWN.put(state.getBlock(), traits);
        }
        return traits;
    }

    private static WallMaterial lookUp(BlockState state, Insulation insulation) {
        if (state.is(ModTags.BATH_WOOD)) {
            return WOOD;
        }
        if (state.is(ModTags.BATH_STONE)) {
            return STONE;
        }
        if (state.is(ModTags.BATH_GLASS)) {
            return GLASS;
        }
        return insulation == Insulation.NONE ? OTHER : INSULATION;
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        return "bathhouse.material." + id;
    }

    /** Heat that a face without insulation lets through, kW/°C. */
    public double conductance() {
        return conductance;
    }

    public double capacity() {
        return capacity;
    }

    /** How much of the room's warmth one feels on the outside of a wall without insulation, 0..1. */
    double felt() {
        return felt;
    }
}
