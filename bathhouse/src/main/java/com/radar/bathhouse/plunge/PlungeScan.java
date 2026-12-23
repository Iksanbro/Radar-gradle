package com.radar.bathhouse.plunge;

import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** The inside of a plunge basin found by {@link PlungeScanner}. */
public final class PlungeScan {
    /** Heat capacity per block of water / sawdust, kJ/°C. */
    public static final double WATER_CAPACITY = 4.0;
    public static final double SAWDUST_CAPACITY = 1.5;
    /** Heat lost through the open surface per block, kW/°C. */
    public static final double WATER_SURFACE_LOSS = 0.02;
    public static final double SAWDUST_SURFACE_LOSS = 0.008;

    private final boolean valid;
    @Nullable
    private final Component problem;
    private final LongSet interior;
    private final int water;
    private final int sawdust;
    private final int benches;
    private final Map<BlockPos, Integer> stoves;
    private final Set<BlockPos> chillers;
    @Nullable
    private final AABB bounds;
    private final int wallFaces;
    private final double insulatedFraction;
    private final double conductance;

    /**
     * @param surface number of water or shavings blocks open to the air above
     * @param faces   number of wall faces by {@link PlungeMaterial} ordinal
     */
    PlungeScan(boolean valid, @Nullable Component problem, LongSet interior, int water, int sawdust, int benches, int surface,
               int[] faces, Map<BlockPos, Integer> stoves, Set<BlockPos> chillers, @Nullable AABB bounds) {
        this.valid = valid;
        this.problem = problem;
        this.interior = interior;
        this.water = water;
        this.sawdust = sawdust;
        this.benches = benches;
        this.stoves = stoves;
        this.chillers = chillers;
        this.bounds = bounds;

        int total = 0;
        int insulated = 0;
        double ua = surface * (sawdust > 0 ? SAWDUST_SURFACE_LOSS : WATER_SURFACE_LOSS);
        for (PlungeMaterial material : PlungeMaterial.values()) {
            int count = faces[material.ordinal()];
            total += count;
            insulated += material.insulated() ? count : 0;
            ua += material.conductance() * count;
        }
        this.wallFaces = total;
        this.insulatedFraction = total == 0 ? 0.0 : (double) insulated / total;
        this.conductance = ua;
    }

    static PlungeScan invalid(Component problem) {
        return new PlungeScan(false, problem, LongSet.of(), 0, 0, 0, 0, new int[PlungeMaterial.values().length], Map.of(), Set.of(), null);
    }

    public boolean valid() {
        return valid;
    }

    @Nullable
    public Component problem() {
        return problem;
    }

    public boolean contains(BlockPos pos) {
        return interior.contains(pos.asLong());
    }

    public int volume() {
        return interior.size();
    }

    public int water() {
        return water;
    }

    public int sawdust() {
        return sawdust;
    }

    public int benches() {
        return benches;
    }

    /** Stove position → number of its faces touching the basin. */
    public Map<BlockPos, Integer> stoves() {
        return stoves;
    }

    public Set<BlockPos> chillers() {
        return chillers;
    }

    @Nullable
    public AABB bounds() {
        return bounds;
    }

    public int wallFaces() {
        return wallFaces;
    }

    /** Share of wooden and composite walls, 0..1. */
    public double insulatedFraction() {
        return insulatedFraction;
    }

    /** Heat loss to the outside, kW/°C. */
    public double conductance() {
        return conductance;
    }

    /** Heat capacity of what is in the basin, kJ/°C. */
    public double capacity() {
        return Math.max(1.0, water * WATER_CAPACITY + sawdust * SAWDUST_CAPACITY);
    }
}
