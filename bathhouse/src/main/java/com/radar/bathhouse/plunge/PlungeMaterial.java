package com.radar.bathhouse.plunge;

import net.minecraft.util.StringRepresentable;

/**
 * Plunge basin walls:
 * <ul>
 *     <li>WOOD — oak staves with steel hoops: classic, keeps heat reasonably well;</li>
 *     <li>COMPOSITE — polymer liner clad in wood: the best insulation, no maintenance;</li>
 *     <li>TILE — concrete with tiles or mosaic: a stationary basin, loses heat but keeps the cold.</li>
 * </ul>
 */
public enum PlungeMaterial implements StringRepresentable {
    WOOD("wood", 0.002, true),
    COMPOSITE("composite", 0.00125, true),
    TILE("tile", 0.004, false);

    private final String id;
    private final double conductance;
    private final boolean insulated;

    PlungeMaterial(String id, double conductance, boolean insulated) {
        this.id = id;
        this.conductance = conductance;
        this.insulated = insulated;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public String blockId() {
        return "plunge_wall_" + id;
    }

    /** Heat loss per face, kW/°C. */
    public double conductance() {
        return conductance;
    }

    public boolean insulated() {
        return insulated;
    }

    /** Stands in the ground and exchanges heat with it, not with the air: cool in the heat, never icy in the frost. */
    public boolean masonry() {
        return this == TILE;
    }
}
