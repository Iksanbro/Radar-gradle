package com.radar.bathhouse.climate;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Decides which bath a room is, or is going to be, and what is wrong with it. That is up to its air alone: whatever heats
 * and steams it, 72 °C and 55 % are a steam lodge, and 97 °C and 10 % an ember room.
 */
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

        BathType aim = aim(scan, humidity, sources);
        BathType bath = aim;
        for (BathType type : TYPES) {
            if (type.suits(temperature, humidity)) {
                bath = type;
            }
        }
        int flaws = general | flaws(bath, scan, temperature, humidity, variant);
        return new BathAssessment(bath, aim, variant, flaws, scan, temperature, humidity, smoke, minVolume, maxVolume);
    }

    /**
     * The bath that a room is on its way to: the one that its heat leads to. The hottest source at work decides; as long
     * as none is, the hottest there is; and without any, the walls.
     */
    private static BathType aim(RoomScan scan, double humidity, List<SourceInfo> sources) {
        double heat = Double.NaN;
        boolean heating = false;
        for (int i = 0; i < sources.size(); i++) {
            SourceInfo source = sources.get(i);
            if (Double.isNaN(heat) || source.heating() && !heating) {
                heat = source.holds();
                heating = source.heating();
            } else if (source.heating() == heating) {
                heat = Math.max(heat, source.holds());
            }
        }
        if (Double.isNaN(heat)) {
            return scan.fraction(WallMaterial.STONE) > scan.fraction(WallMaterial.WOOD) ? BathType.MIST : BathType.STEAM;
        }
        return BathType.of(heat, humidity);
    }

    private static int flaws(BathType type, RoomScan scan, double temperature, double humidity, SmokeVariant variant) {
        int flaws = 0;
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
