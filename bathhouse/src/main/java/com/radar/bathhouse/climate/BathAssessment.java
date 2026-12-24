package com.radar.bathhouse.climate;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Result of classifying a room. Rooms are classified every second but people rarely ask why, so the flaws are kept as
 * bits and put into words on demand.
 */
public final class BathAssessment {
    static final int NO_ROOM = 1;
    static final int LEAKY = 1 << 1;
    static final int TOO_SMALL = 1 << 2;
    static final int OVERHEAT = 1 << 3;
    static final int WALLS = 1 << 4;
    static final int VARIANT = 1 << 5;
    static final int TEMPERATURE = 1 << 6;
    static final int HUMIDITY = 1 << 7;
    static final int SMOKE = 1 << 8;

    public static final BathAssessment NONE = new BathAssessment(null, null, SmokeVariant.WHITE, NO_ROOM, null, 0, 0, 0, 0, 0);

    @Nullable
    private final BathType closest;
    @Nullable
    private final BathType aim;
    private final SmokeVariant variant;
    private final int flaws;
    @Nullable
    private final RoomScan scan;
    private final double temperature;
    private final double humidity;
    private final double smoke;
    private final int minVolume;
    private final int maxVolume;
    @Nullable
    private List<Component> problems;

    BathAssessment(@Nullable BathType closest, @Nullable BathType aim, SmokeVariant variant, int flaws, @Nullable RoomScan scan,
                   double temperature, double humidity, double smoke, int minVolume, int maxVolume) {
        this.closest = closest;
        this.aim = aim;
        this.variant = variant;
        this.flaws = flaws;
        this.scan = scan;
        this.temperature = temperature;
        this.humidity = humidity;
        this.smoke = smoke;
        this.minVolume = minVolume;
        this.maxVolume = maxVolume;
    }

    public boolean ready() {
        return flaws == 0;
    }

    /** The bath the room is right now, or null if something is wrong with it. */
    @Nullable
    public BathType type() {
        return ready() ? closest : null;
    }

    /** The bath that the air of the room makes, or else the one it is on its way to. */
    @Nullable
    public BathType closest() {
        return closest;
    }

    /** The bath that the heat leads to, whatever the room is by now: a lodge that is being heated further is going to be an ember room. */
    @Nullable
    public BathType aim() {
        return aim;
    }

    /** White, gray or black. */
    public SmokeVariant variant() {
        return variant;
    }

    public int problemCount() {
        return Integer.bitCount(flaws);
    }

    /** What is wrong with the {@link #closest()} bath, in words; empty when ready. */
    public List<Component> problems() {
        if (problems == null) {
            problems = describe();
        }
        return problems;
    }

    private boolean has(int flaw) {
        return (flaws & flaw) != 0;
    }

    private List<Component> describe() {
        List<Component> list = new ArrayList<>();
        if (has(NO_ROOM) || scan == null || closest == null) {
            if (!ready()) {
                list.add(Component.translatable("bathhouse.problem.no_room"));
            }
            return List.copyOf(list);
        }
        if (has(LEAKY)) {
            list.add(Component.translatable("bathhouse.problem.leaky", maxVolume));
        }
        if (has(TOO_SMALL)) {
            list.add(Component.translatable("bathhouse.problem.too_small", scan.volume(), minVolume));
        }
        if (has(OVERHEAT)) {
            list.add(Component.translatable("bathhouse.problem.overheat", BathClassifier.fmt(temperature)));
        }
        if (has(WALLS)) {
            list.add(Component.translatable("bathhouse.problem.walls", Component.translatable(closest.walls().translationKey()),
                    BathClassifier.fmt(Math.floor(scan.fraction(closest.walls()) * 100.0)), BathClassifier.fmt(BathType.REQUIRED_WALL_FRACTION * 100.0)));
        }
        if (has(VARIANT)) {
            list.add(Component.translatable("bathhouse.problem.variant", Component.translatable(closest.translationKey()),
                    Component.translatable(variant.translationKey())));
        }
        if (has(TEMPERATURE)) {
            list.add(Component.translatable("bathhouse.problem.temperature", BathClassifier.fmt(temperature),
                    closest.minTemperature(), closest.maxTemperature()));
        }
        if (has(HUMIDITY)) {
            list.add(Component.translatable("bathhouse.problem.humidity", BathClassifier.fmt(humidity),
                    closest.minHumidity(), closest.maxHumidity()));
        }
        if (has(SMOKE)) {
            list.add(Component.translatable("bathhouse.problem.smoke", BathClassifier.fmt(smoke),
                    Component.translatable(variant.translationKey()), BathClassifier.fmt(variant.maxSmoke())));
        }
        return List.copyOf(list);
    }
}
