package com.radar.bathhouse.climate;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Snapshot of an enclosed room found by {@link RoomScanner}: its air volume, what its surfaces are made of and how well they
 * keep the heat in, and which appliances and smoke vents border it.
 */
public final class RoomScan {
    /** Extra heat loss through an open smoke vent, kW/°C. */
    private static final double OPEN_VENT_CONDUCTANCE = 0.03;
    private static final double CLOSED_VENT_CONDUCTANCE = 0.003;
    /** Air exchange through an open vent, fraction of vapour per second. */
    private static final double OPEN_VENT_AIR_EXCHANGE = 0.01;
    /** Smoke removal through an open vent, fraction per second. */
    private static final double OPEN_VENT_SMOKE_EXCHANGE = 0.08;
    /** A flue opening in the ceiling draws smoke (and a little air and heat) out of the room. */
    private static final double FLUE_CONDUCTANCE = 0.005;
    private static final double FLUE_AIR_EXCHANGE = 0.005;
    private static final double FLUE_SMOKE_EXCHANGE = 0.08;
    /** Heat capacity of the air and furnishings per block of volume, kJ/°C. */
    private static final double AIR_CAPACITY = 0.2;
    private static final Direction[] SIDES = Direction.values();

    /** The fill escaped (open door, hole, too large) or ran into unloaded chunks. */
    static final RoomScan OPEN = new RoomScan(false, new LongOpenHashSet(0), new long[0], new WallTally(),
            List.of(), List.of(), List.of(), List.of(), null, null);

    private final boolean enclosed;
    private final LongSet interior;
    private final long[] cells;
    private final WallTally walls;
    private final int wallFaces;
    /** Heat loss through smoke windows and chimney openings, kW/°C. */
    private final double openings;
    private final double heatCapacity;
    private final List<BlockPos> sources;
    private final List<BlockPos> openVents;
    private final List<BlockPos> closedVents;
    private final List<BlockPos> draftFlues;
    @Nullable
    private final BlockPos mainGauge;
    @Nullable
    private final AABB bounds;

    /**
     * @param interior the air blocks of the room
     * @param cells    the same blocks in the order they were found
     */
    RoomScan(boolean enclosed, LongSet interior, long[] cells, WallTally walls, List<BlockPos> sources,
             List<BlockPos> openVents, List<BlockPos> closedVents, List<BlockPos> draftFlues, @Nullable BlockPos mainGauge,
             @Nullable AABB bounds) {
        this.enclosed = enclosed;
        this.interior = interior;
        this.cells = cells;
        this.walls = walls;
        this.sources = sources;
        this.openVents = openVents;
        this.closedVents = closedVents;
        this.draftFlues = draftFlues;
        this.mainGauge = mainGauge;
        this.bounds = bounds;

        int total = 0;
        double capacity = AIR_CAPACITY * Math.max(1, cells.length);
        for (WallMaterial material : WallMaterial.values()) {
            int count = walls.faces[material.ordinal()];
            total += count;
            capacity += material.capacity() * count;
        }
        this.wallFaces = total;
        this.openings = openVents.size() * OPEN_VENT_CONDUCTANCE + closedVents.size() * CLOSED_VENT_CONDUCTANCE
                + draftFlues.size() * FLUE_CONDUCTANCE;
        this.heatCapacity = Math.max(1.0, capacity);
    }

    public boolean enclosed() {
        return enclosed;
    }

    public int volume() {
        return cells.length;
    }

    public boolean contains(BlockPos pos) {
        return interior.contains(pos.asLong());
    }

    public boolean contains(double x, double y, double z) {
        return interior.contains(BlockPos.asLong((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)));
    }

    /** Whether one of its sides is in the room. */
    public boolean borders(BlockPos pos) {
        for (Direction side : SIDES) {
            if (interior.contains(BlockPos.asLong(pos.getX() + side.getStepX(), pos.getY() + side.getStepY(), pos.getZ() + side.getStepZ()))) {
                return true;
            }
        }
        return false;
    }

    /** The packed positions of the room's air blocks. */
    public long[] cells() {
        return cells;
    }

    @Nullable
    public AABB bounds() {
        return bounds;
    }

    /** Heat sources bordering the room: stove cores (fireboxes) and single-block appliances. */
    public List<BlockPos> sources() {
        return sources;
    }

    /** Share of surfaces that are marble-like (calcite, quartz, white concrete…), 0..1. */
    public double marbleFraction() {
        return wallFaces == 0 ? 0.0 : (double) walls.marble / wallFaces;
    }

    public List<BlockPos> openVents() {
        return openVents;
    }

    public List<BlockPos> closedVents() {
        return closedVents;
    }

    /** Chimney openings in the room's ceiling or walls that are not stacked on a stove. */
    public List<BlockPos> draftFlues() {
        return draftFlues;
    }

    /** The gauge that runs the room. Any other gauge in it only repeats what this one shows. */
    @Nullable
    public BlockPos mainGauge() {
        return mainGauge;
    }

    public int faces(WallMaterial material) {
        return walls.faces[material.ordinal()];
    }

    public int wallFaces() {
        return wallFaces;
    }

    /** Share of the room's wall, floor and ceiling faces made of the given material, 0..1. */
    public double fraction(WallMaterial material) {
        return wallFaces == 0 ? 0.0 : (double) faces(material) / wallFaces;
    }

    /** Share of the wall, floor and ceiling faces where the best insulation in the wall is of this quality, 0..1. */
    public double insulated(Insulation quality) {
        return wallFaces == 0 ? 0.0 : (double) walls.insulated[quality.ordinal()] / wallFaces;
    }

    /** Share of the faces that have any insulation, 0..1. */
    public double insulatedFraction() {
        return wallFaces == 0 ? 0.0 : 1.0 - insulated(Insulation.NONE);
    }

    /** Heat loss to the outside, kW/°C. */
    public double conductance() {
        return openings + walls.conductance;
    }

    /** What the heat loss would be without any insulation. */
    public double bareConductance() {
        return openings + walls.bareConductance;
    }

    /** What it would be with wool against every wall that has no insulation yet. */
    public double woolConductance() {
        return openings + walls.woolConductance;
    }

    /** Heat capacity of air, furnishings and walls, kJ/°C. */
    public double heatCapacity() {
        return heatCapacity;
    }

    public double vapourVentilation() {
        return openVents.size() * OPEN_VENT_AIR_EXCHANGE + draftFlues.size() * FLUE_AIR_EXCHANGE;
    }

    public double smokeVentilation() {
        return openVents.size() * OPEN_VENT_SMOKE_EXCHANGE + draftFlues.size() * FLUE_SMOKE_EXCHANGE;
    }
}
