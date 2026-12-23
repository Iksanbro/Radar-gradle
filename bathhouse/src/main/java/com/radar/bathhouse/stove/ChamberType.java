package com.radar.bathhouse.stove;

/**
 * What sits directly on the firebox.
 * <ul>
 *     <li>NONE — a bare stove: radiates harshly, no steam.</li>
 *     <li>CLOSED — inner (closed) stone chamber: stones sit in the flame path and get very hot; light, fine steam;
 *     soft heat for the room. The heart of a steam lodge.</li>
 *     <li>OPEN — outer (open) stone basket on top: stones are cooler but the room heats fast. Ember rooms.</li>
 *     <li>BOILER — a boiler that turns water into steam: a wood-fired source for mist halls.</li>
 * </ul>
 * Each keeps up the heat of its own kind of bath: once the room is that warm, the casing lets no more heat out.
 */
public enum ChamberType {
    //    mass transfer stones heat holds
    NONE(0, 1.6, 0, 1.0, 110),
    CLOSED(6, 0.75, 12, 1.0, 72),
    OPEN(3, 1.0, 16, 0.8, 97),
    BOILER(10, 1.0, 0, 1.0, 45);

    private final double mass;
    private final double transferFactor;
    private final int stoneCapacity;
    private final double stoneHeat;
    private final double holds;

    ChamberType(double mass, double transferFactor, int stoneCapacity, double stoneHeat, double holds) {
        this.mass = mass;
        this.transferFactor = transferFactor;
        this.stoneCapacity = stoneCapacity;
        this.stoneHeat = stoneHeat;
        this.holds = holds;
    }

    public double mass() {
        return mass;
    }

    public double transferFactor() {
        return transferFactor;
    }

    public int stoneCapacity() {
        return stoneCapacity;
    }

    public boolean hasStones() {
        return stoneCapacity > 0;
    }

    /** How hot the stones get relative to the core (1 = as hot as the fire). */
    public double stoneHeat() {
        return stoneHeat;
    }

    /** Room temperature a stove with this chamber keeps up by itself, °C. */
    public double holds() {
        return holds;
    }

    public String translationKey() {
        return "bathhouse.chamber." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
