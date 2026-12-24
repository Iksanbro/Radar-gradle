package com.radar.bathhouse.climate;

import com.radar.bathhouse.registry.ModEffects;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;

/**
 * The three kinds of bathhouse. The air decides which of them a room is, and not what heats it: one room can be a steam
 * lodge now and an ember room later.
 * <ul>
 *     <li>MIST ("Туманница", hammam-like) — 35–50 °C, 90–100 %, walls of stone. Only white.</li>
 *     <li>STEAM ("Парильня", banya-like) — 60–80 °C, 40–70 %, walls of wood.</li>
 *     <li>EMBER ("Калильня", sauna-like) — 80–110 °C, 5–15 %, walls of wood.</li>
 * </ul>
 * Lodges and ember rooms can be heated white, gray or black. Each type's buff is split into three parts that the
 * steam level (1–3) grants cumulatively; steaming too long in a hot but wrong bath gives the parts inverted
 * at half strength and half duration.
 */
public enum BathType {
    MIST("mist", 35, 50, 90, 100, WallMaterial.STONE,
            EnumSet.of(SmokeVariant.WHITE), ModEffects.MIST_PARTS, ModEffects.MIST_PENALTIES, ChatFormatting.AQUA),
    STEAM("steam", 60, 80, 40, 70, WallMaterial.WOOD,
            EnumSet.allOf(SmokeVariant.class), ModEffects.STEAM_PARTS, ModEffects.STEAM_PENALTIES, ChatFormatting.GOLD),
    EMBER("ember", 80, 110, 5, 15, WallMaterial.WOOD,
            EnumSet.allOf(SmokeVariant.class), ModEffects.EMBER_PARTS, ModEffects.EMBER_PENALTIES, ChatFormatting.RED);

    /** Minimum share of the required wall material. */
    public static final double REQUIRED_WALL_FRACTION = 0.5;
    /** The "ideal" band is the range shrunk by this share of its width from each side. */
    private static final double IDEAL_MARGIN = 0.2;
    private static final BathType[] TYPES = values();

    private final String id;
    private final int minTemperature;
    private final int maxTemperature;
    private final int minHumidity;
    private final int maxHumidity;
    private final WallMaterial walls;
    private final Set<SmokeVariant> variants;
    private final List<Holder<MobEffect>> effects;
    private final List<Holder<MobEffect>> penalties;
    private final ChatFormatting color;

    BathType(String id, int minTemperature, int maxTemperature, int minHumidity, int maxHumidity, WallMaterial walls,
             Set<SmokeVariant> variants, List<Holder<MobEffect>> effects, List<Holder<MobEffect>> penalties, ChatFormatting color) {
        this.id = id;
        this.minTemperature = minTemperature;
        this.maxTemperature = maxTemperature;
        this.minHumidity = minHumidity;
        this.maxHumidity = maxHumidity;
        this.walls = walls;
        this.variants = variants;
        this.effects = effects;
        this.penalties = penalties;
        this.color = color;
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        return "bathhouse.type." + id;
    }

    public int minTemperature() {
        return minTemperature;
    }

    public int maxTemperature() {
        return maxTemperature;
    }

    public int minHumidity() {
        return minHumidity;
    }

    public int maxHumidity() {
        return maxHumidity;
    }

    public WallMaterial walls() {
        return walls;
    }

    public Set<SmokeVariant> variants() {
        return variants;
    }

    public boolean allows(SmokeVariant variant) {
        return variants.contains(variant);
    }

    /** The three parts of this bath's buff, in the order the steam levels grant them. */
    public List<Holder<MobEffect>> effects() {
        return effects;
    }

    /** The three parts inverted at half strength: what a failed steaming attempt in this kind of bath gives. */
    public List<Holder<MobEffect>> penalties() {
        return penalties;
    }

    public ChatFormatting color() {
        return color;
    }

    public double idealMinTemperature() {
        return minTemperature + (maxTemperature - minTemperature) * IDEAL_MARGIN;
    }

    public double idealMaxTemperature() {
        return maxTemperature - (maxTemperature - minTemperature) * IDEAL_MARGIN;
    }

    public double idealMinHumidity() {
        return minHumidity + (maxHumidity - minHumidity) * IDEAL_MARGIN;
    }

    public double idealMaxHumidity() {
        // Saturated air is fine for a mist hall.
        return maxHumidity >= 100 ? 100 : maxHumidity - (maxHumidity - minHumidity) * IDEAL_MARGIN;
    }

    /** Whether air like this makes this bath. It never makes two at once. */
    public boolean suits(double temperature, double humidity) {
        return temperature >= minTemperature && temperature <= maxTemperature && humidity >= minHumidity && humidity <= maxHumidity;
    }

    /** The bath that so much heat belongs to, or comes closest to. Where two of them meet, at 80 °C, the humidity decides. */
    public static BathType of(double heat, double humidity) {
        BathType closest = MIST;
        double least = Double.MAX_VALUE;
        for (BathType type : TYPES) {
            double distance = 1000.0 * outside(heat, type.minTemperature, type.maxTemperature) + outside(humidity, type.minHumidity, type.maxHumidity);
            if (distance < least) {
                closest = type;
                least = distance;
            }
        }
        return closest;
    }

    private static double outside(double value, double min, double max) {
        return Math.max(0.0, Math.max(min - value, value - max));
    }

    /**
     * The humidity at which a boiler or a steam generator has made enough steam for this bath: the middle of its range.
     * For a mist hall there is never too much.
     */
    public double steamsTo() {
        return maxHumidity >= 100 ? Double.POSITIVE_INFINITY : (minHumidity + maxHumidity) / 2.0;
    }

    /** Climate in the comfortable middle of the range. */
    public boolean ideal(double temperature, double humidity) {
        return temperature >= idealMinTemperature() && temperature <= idealMaxTemperature()
                && humidity >= idealMinHumidity() && humidity <= idealMaxHumidity();
    }
}
