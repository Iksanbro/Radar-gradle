package com.radar.bathhouse.climate;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/** Decides which bath type (if any) a room is, or which one it is trying to be and what is wrong with it. */
public final class BathClassifier {
    /** Above this temperature no bath type is valid: it is simply dangerous. */
    public static final double DANGER_TEMPERATURE = 120.0;

    private static final BathType[] TYPES = BathType.values();
    private BathClassifier() {
    }

    /**
     * @param scan        the last enclosed scan of the room, or null if it was never enclosed
     * @param leaky       true if the latest scan escaped (open door etc.)
     * @param temperature room air temperature, °C
     * @param humidity    relative humidity, %
     * @param smoke       smoke concentration, %
     * @param variant     white / gray / black
     * @param sources     heat sources bordering the room
     */
    public static BathAssessment assess(@Nullable RoomScan scan, boolean leaky, double temperature, double humidity,
                                        double smoke, SmokeVariant variant, List<SourceInfo> sources,
                                        int minVolume, int maxVolume) {
        if (scan == null) {
            return BathAssessment.NONE;
        }
        int general = 0;
        if (leaky) {
            general |= BathAssessment.LEAKY;
        }
        if (scan.volume() < minVolume) {
            general |= BathAssessment.TOO_SMALL;
        }
        if (temperature > DANGER_TEMPERATURE) {
            general |= BathAssessment.OVERHEAT;
        }
        if (smoke > variant.maxSmoke()) {
            general |= BathAssessment.SMOKE;
        }

        BathType closest = null;
        int closestFlaws = 0;
        int closestDistance = Integer.MAX_VALUE;
        for (BathType type : TYPES) {
            int flaws = general | typeFlaws(type, scan, temperature, humidity, variant, sources);
            // The fewest flaws; of equals, the bath the room is built for: its climate comes and goes, its stove stays.
            int distance = Integer.bitCount(flaws) * 4
                    + ((flaws & BathAssessment.EQUIPMENT) != 0 ? 2 : 0)
                    + ((flaws & BathAssessment.WALLS) != 0 ? 1 : 0);
            if (distance < closestDistance) {
                closest = type;
                closestFlaws = flaws;
                closestDistance = distance;
            }
        }
        return new BathAssessment(closest, variant, closestFlaws, scan, temperature, humidity, smoke, minVolume, maxVolume);
    }

    private static int typeFlaws(BathType type, RoomScan scan, double temperature, double humidity, SmokeVariant variant,
                                 List<SourceInfo> sources) {
        int flaws = BathAssessment.EQUIPMENT;
        for (int i = 0; i < sources.size(); i++) {
            if (type.equipment().matches(sources.get(i))) {
                flaws = 0;
                break;
            }
        }
        if (scan.fraction(type.walls()) < BathType.REQUIRED_WALL_FRACTION) {
            flaws |= BathAssessment.WALLS;
        }
        if (!type.allows(variant)) {
            flaws |= BathAssessment.VARIANT;
        }
        if (temperature < type.minTemperature() || temperature > type.maxTemperature()) {
            flaws |= BathAssessment.TEMPERATURE;
        }
        if (humidity < type.minHumidity() || humidity > type.maxHumidity()) {
            flaws |= BathAssessment.HUMIDITY;
        }
        return flaws;
    }

    public static String fmt(double value) {
        return Long.toString(Math.round(value));
    }
}
