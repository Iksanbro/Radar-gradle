package com.radar.bathhouse.clue;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.climate.BathClassifier;
import com.radar.bathhouse.climate.BathQuality;
import com.radar.bathhouse.clue.Clue.Tone;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.plunge.PlungeKind;
import com.radar.bathhouse.plunge.PlungeScan;
import com.radar.bathhouse.plunge.PlungeStoveBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** The same as {@link BathClues} for a plunge: what is wrong with the basin or its water, and where. */
public final class PlungeClues {
    private final PlungeControllerBlockEntity plunge;
    private final Level level;
    private final BlockPos at;
    private final List<Clue> clues = new ArrayList<>();

    private PlungeClues(PlungeControllerBlockEntity plunge, Level level) {
        this.plunge = plunge;
        this.level = level;
        this.at = plunge.getBlockPos();
    }

    /** @return first how it stands with the plunge as a whole, at the thermometer; then the rest, most urgent first */
    public static List<Clue> of(PlungeControllerBlockEntity plunge) {
        return plunge.getLevel() == null ? List.of() : new PlungeClues(plunge, plunge.getLevel()).look();
    }

    private List<Clue> look() {
        PlungeScan scan = plunge.scan();
        PlungeKind kind = plunge.kind();
        if (scan == null || kind == null) {
            BlockPos gap = scan == null ? null : scan.gap();
            Component problem = plunge.problem();
            Clue whole = BathClues.clue(Tone.BAD, Pictogram.CROSS, "plunge.not_ready", List.of(at));
            return List.of(whole, gap != null ? BathClues.clue(Tone.BAD, Pictogram.WALL, "plunge.gap", List.of(gap))
                    : new Clue(Tone.BAD, Pictogram.WALL, problem == null ? Component.empty() : problem, List.of(at)));
        }

        double t = plunge.temperature();
        if (t < kind.minTemperature()) {
            tooCold(kind, scan, t);
        } else if (t > kind.maxTemperature()) {
            tooWarm(kind, scan, t);
        } else {
            add(Tone.TIP, Pictogram.CLOCK, "plunge.rules." + kind.id(), at, BathConfig.COLD_DIP_MIN_SECONDS.get(), BathConfig.COLD_DIP_MAX_SECONDS.get(),
                    BathConfig.HOT_SOAK_SECONDS.get(), BathConfig.HOT_SOAK_MAX_SECONDS.get());
        }
        if (kind.heated() && !plunge.hasHerbs()) {
            add(Tone.TIP, Pictogram.FLOWER, "plunge.herbs", at);
        }
        if (kind.heated() && scan.insulatedFraction() < BathQuality.FINE_FINISH) {
            add(Tone.TIP, Pictogram.WALL, "plunge.insulated", at, BathClassifier.fmt(BathQuality.FINE_FINISH * 100.0));
        }
        if (kind == PlungeKind.COLD && kind.inRange(t) && !kind.ideal(t)) {
            add(Tone.TIP, Pictogram.SNOW, "plunge.icy", at, kind.idealMax());
        }
        clues.sort(Comparator.comparing(Clue::tone).reversed());

        Component name = Component.translatable(kind.translationKey());
        boolean ready = kind.inRange(t);
        boolean bad = clues.stream().anyMatch(clue -> clue.tone() == Tone.BAD);
        clues.addFirst(BathClues.clue(ready ? Tone.GOOD : bad ? Tone.BAD : Tone.SOON, ready ? Pictogram.TICK : Pictogram.THERMOMETER,
                ready ? "plunge.ready" : "plunge.temperature", List.of(at), name, BathClassifier.fmt(t), kind.minTemperature(), kind.maxTemperature()));
        return List.copyOf(clues);
    }

    private void tooCold(PlungeKind kind, PlungeScan scan, double t) {
        BlockPos working = null;
        for (BlockPos pos : scan.stoves().keySet()) {
            if (level.getBlockEntity(pos) instanceof PlungeStoveBlockEntity stove) {
                if (stove.fuel() > 0) {
                    working = pos;
                } else {
                    add(Tone.BAD, Pictogram.LOG, "no_fuel", pos);
                }
            }
        }
        if (working != null) {
            double settles = plunge.settles();
            if (settles < kind.minTemperature()) {
                add(Tone.BAD, Pictogram.THERMOMETER, "plunge.too_weak", working, BathClassifier.fmt(settles));
            } else {
                add(Tone.SOON, Pictogram.THERMOMETER, "warming", working, BathClassifier.fmt(t), kind.minTemperature());
            }
        }
    }

    private void tooWarm(PlungeKind kind, PlungeScan scan, double t) {
        if (kind.heated()) {
            add(Tone.SOON, Pictogram.SNOW, "plunge.too_hot", at);
            return;
        }
        for (BlockPos chiller : scan.chillers()) {
            if (level.getBestNeighborSignal(chiller) == 0) {
                add(Tone.BAD, Pictogram.SIGNAL, "no_signal", chiller);
            }
        }
        double settles = plunge.settles();
        if (settles > kind.maxTemperature()) {
            add(Tone.BAD, Pictogram.SNOW, "plunge.too_warm", at, BathClassifier.fmt(settles));
        } else {
            add(Tone.SOON, Pictogram.SNOW, "plunge.cooling", at);
        }
    }

    private void add(Tone tone, Pictogram sign, String key, BlockPos pos, Object... args) {
        clues.add(BathClues.clue(tone, sign, key, List.of(pos), args));
    }
}
