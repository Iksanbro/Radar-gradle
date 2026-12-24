package com.radar.bathhouse.climate;

import com.radar.bathhouse.registry.ModTags;
import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** What the room's surfaces are made of. Affects heat loss, thermal mass and which bath types are possible. */
public enum WallMaterial {
    //          U (kW/°C per face), heat capacity per face (kJ/°C)
    WOOD("wood", 0.003, 0.3),
    STONE("stone", 0.004, 0.5),
    GLASS("glass", 0.0125, 0.2),
    INSULATION("insulation", 0.0015, 0.2),
    OTHER("other", 0.005, 0.4);

    private static final WallMaterial[] VALUES = values();
    private static final int MARBLE = 0x10;
    private static final byte UNKNOWN = -1;
    /** Tag lookups remembered per block (server thread only): a scan asks for the same few blocks over and over. */
    private static final Reference2ByteOpenHashMap<Block> KNOWN = new Reference2ByteOpenHashMap<>();
    private static int knownEpoch = -1;

    private final String id;
    private final double conductance;
    private final double capacity;

    WallMaterial(String id, double conductance, double capacity) {
        this.id = id;
        this.conductance = conductance;
        this.capacity = capacity;
    }

    public static WallMaterial of(BlockState state) {
        return VALUES[traits(state) & 0xF];
    }

    /** Calcite, quartz, white concrete and the like. */
    public static boolean isMarble(BlockState state) {
        return (traits(state) & MARBLE) != 0;
    }

    private static int traits(BlockState state) {
        if (knownEpoch != ModTags.epoch()) {
            knownEpoch = ModTags.epoch();
            KNOWN.clear();
            KNOWN.defaultReturnValue(UNKNOWN);
        }
        byte traits = KNOWN.getByte(state.getBlock());
        if (traits == UNKNOWN) {
            traits = (byte) (lookUp(state).ordinal() | (state.is(ModTags.BATH_MARBLE) ? MARBLE : 0));
            KNOWN.put(state.getBlock(), traits);
        }
        return traits;
    }

    private static WallMaterial lookUp(BlockState state) {
        if (state.is(ModTags.BATH_WOOD)) {
            return WOOD;
        }
        if (state.is(ModTags.BATH_STONE)) {
            return STONE;
        }
        if (state.is(ModTags.BATH_GLASS)) {
            return GLASS;
        }
        if (state.is(ModTags.BATH_INSULATION)) {
            return INSULATION;
        }
        return OTHER;
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        return "bathhouse.material." + id;
    }

    public double conductance() {
        return conductance;
    }

    public double capacity() {
        return capacity;
    }
}
