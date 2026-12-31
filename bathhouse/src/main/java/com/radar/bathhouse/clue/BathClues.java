package com.radar.bathhouse.clue;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.block.ApplianceBlockEntity;
import com.radar.bathhouse.block.ApplianceType;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.BathClassifier;
import com.radar.bathhouse.climate.BathQuality;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.Climate;
import com.radar.bathhouse.climate.GaugeReading;
import com.radar.bathhouse.climate.HeatMark;
import com.radar.bathhouse.climate.HeatSource;
import com.radar.bathhouse.climate.Insulation;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.RoomScanner;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.climate.SourceInfo;
import com.radar.bathhouse.climate.WallCut;
import com.radar.bathhouse.climate.WallMaterial;
import com.radar.bathhouse.clue.Clue.Tone;
import com.radar.bathhouse.item.WaterPortions;
import com.radar.bathhouse.session.BathSessionTracker;
import com.radar.bathhouse.stove.ChamberType;
import com.radar.bathhouse.stove.FireboxType;
import com.radar.bathhouse.stove.Flue;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import com.radar.bathhouse.stove.StoveStructure;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Goes round a steam room and says what one could do about it, and where: what keeps it from being a bath, what will come
 * by itself, and what would raise its level. Whoever taps the gauge gets to see it in the room, and the bath board has it, too.
 */
public final class BathClues {
    /** Nobody reads more than this at once. */
    private static final int MOST = 9;
    /** In air that is much colder than the bath needs, its humidity says nothing yet, °C. */
    private static final double NEARLY_WARM = 5.0;
    /** Stones and boilers give steam from here on, °C. */
    private static final double STEAMING = 100.0;
    /** Squared distance in blocks from which on something is no longer right beside the gauge. */
    private static final double BESIDE = 5.0;
    /** Insulation is worth talking about if the room would get so much warmer with it, °C. */
    private static final double WORTH_WOOL = 3.0;

    private final BathGaugeBlockEntity gauge;
    private final Level level;
    private final BlockPos at;
    @Nullable
    private final RoomScan scan;
    private final List<StoveBlockEntity> stoves = new ArrayList<>(1);
    private final List<ApplianceBlockEntity> appliances = new ArrayList<>(1);
    private final List<ApplianceBlockEntity> generators = new ArrayList<>(1);
    /** The heaters with their stoves, those with the hottest stones first. */
    private final List<Heater> heaters = new ArrayList<>(1);
    private final List<Clue> clues = new ArrayList<>();

    private record Heater(StoveBlockEntity stove, StovePartBlockEntity part, double stones) {
        BlockPos pos() {
            return part.getBlockPos();
        }
    }

    private BathClues(BathGaugeBlockEntity gauge, Level level) {
        this.gauge = gauge;
        this.level = level;
        this.at = gauge.getBlockPos();
        this.scan = gauge.scan();
        if (scan != null) {
            for (BlockPos pos : scan.sources()) {
                if (level.getBlockEntity(pos) instanceof StoveBlockEntity stove) {
                    stoves.add(stove);
                    for (BlockPos heater : stove.heaters()) {
                        if (part(heater) != null && (stove.heaters().size() == 1 || scan.borders(heater))) {
                            heaters.add(new Heater(stove, part(heater), stove.stoneTemperature(heater)));
                        }
                    }
                } else if (level.getBlockEntity(pos) instanceof ApplianceBlockEntity appliance) {
                    appliances.add(appliance);
                    if (appliance.type() == ApplianceType.STEAM_GENERATOR) {
                        generators.add(appliance);
                    }
                }
            }
            heaters.sort(Comparator.comparingDouble(Heater::stones).reversed());
        }
    }

    /**
     * @param guest who is asking, or null: a guest in the middle of a session also hears what is left of its ritual
     * @return first how it stands with the bath as a whole, at the gauge; then the rest, most urgent first
     */
    public static List<Clue> of(BathGaugeBlockEntity gauge, @Nullable ServerPlayer guest) {
        return gauge.getLevel() == null ? List.of() : new BathClues(gauge, gauge.getLevel()).look(guest);
    }

    private List<Clue> look(@Nullable ServerPlayer guest) {
        BathType type = gauge.bath();
        fumes();
        if (scan == null || gauge.leaky()) {
            leak();
        }
        if (scan != null && type != null) {
            if (scan.volume() < BathConfig.MIN_ROOM_VOLUME.get()) {
                add(Tone.BAD, Pictogram.ROOM, "too_small", at, scan.volume(), BathConfig.MIN_ROOM_VOLUME.get());
            }
            flues();
            smoke();
            variant(type);
            walls(type);
            temperature(type);
            humidity(type);
            if (BathConfig.FAILED_STEAM_DEBUFFS.get() && BathSessionTracker.isFailedAttempt(gauge.assessment(), gauge)) {
                add(Tone.BAD, Pictogram.HOURGLASS, "fails", at, BathConfig.FAILED_STEAM_SECONDS.get());
            }
            changing(type);
            if (clues.stream().noneMatch(clue -> clue.tone() == Tone.BAD)) {
                level(type);
                if (guest != null) {
                    ritual(guest, type);
                }
            }
        }
        Clue whole = whole(type);
        clues.sort(Comparator.comparing(Clue::tone).reversed());
        List<Clue> all = new ArrayList<>(clues.subList(0, Math.min(MOST, clues.size())));
        all.addFirst(whole);
        return List.copyOf(all);
    }

    /** How it stands with the bath as a whole. */
    private Clue whole(@Nullable BathType type) {
        if (scan == null || type == null) {
            return clue(Tone.BAD, Pictogram.ROOM, "no_room", List.of(at));
        }
        Component name = Component.translatable(type.translationKey());
        if (gauge.assessment().ready()) {
            // whatever the guests can add to it: three more points
            int level = BathQuality.level(BathQuality.points(gauge.bathCriteria(type), gauge.variant()) + 3);
            return clue(Tone.GOOD, Pictogram.TICK, "ready", List.of(at), name, Component.translatable(gauge.variant().translationKey()), level);
        }
        boolean bad = clues.stream().anyMatch(clue -> clue.tone() == Tone.BAD);
        return clue(bad ? Tone.BAD : Tone.SOON, bad ? Pictogram.CROSS : Pictogram.HOURGLASS, bad ? "not_ready" : "nearly_ready", List.of(at), name);
    }

    // ------------------------------------------------------------------------------------------------ the air

    private void fumes() {
        double monoxide = gauge.monoxide();
        if (monoxide >= GaugeReading.FUMES) {
            BlockPos door = door();
            add(Tone.BAD, Pictogram.SKULL, "fumes", door == null ? at : door, fmt(monoxide));
        } else if (monoxide >= GaugeReading.FUMES / 2.0) {
            add(Tone.SOON, Pictogram.SKULL, "some_fumes", at, fmt(monoxide));
        }
    }

    private void leak() {
        LeakFinder.Leak leak = LeakFinder.find(level, at, BathConfig.MAX_ROOM_VOLUME.get());
        if (leak == null) {
            return;
        }
        switch (leak.kind()) {
            case DOOR -> {
                if (scan != null && smoky()) {
                    addAll(Tone.SOON, Pictogram.SMOKE, "smoke_leaves", leak.blocks(), fmt(gauge.smoke()), fmt(gauge.variant().maxSmoke()));
                } else {
                    addAll(Tone.BAD, Pictogram.DOOR, "door", leak.blocks());
                }
            }
            case OPENING -> addAll(Tone.BAD, Pictogram.WALL, "opening", leak.blocks());
            case TOO_LARGE -> add(Tone.BAD, Pictogram.ROOM, "too_large", at, leak.volume(), BathConfig.MAX_ROOM_VOLUME.get());
            case NO_ROOM -> add(Tone.BAD, Pictogram.ROOM, "no_walls", at, BathConfig.MAX_ROOM_VOLUME.get());
        }
    }

    private boolean smoky() {
        return gauge.smoke() > gauge.variant().maxSmoke();
    }

    private void smoke() {
        if (scan == null || !smoky()) {
            return;
        }
        SmokeVariant variant = gauge.variant();
        String smoke = fmt(gauge.smoke());
        String most = fmt(variant.maxSmoke());
        for (StoveBlockEntity stove : stoves) {
            if (stove.fuel() > 0 && stove.info(scan).smoky()) {
                if (variant == SmokeVariant.BLACK) {
                    add(Tone.SOON, Pictogram.FIRE, "burns_black", stove.getBlockPos());
                } else if (stove.assembly().ashPit() == null) {
                    add(Tone.BAD, Pictogram.ASH, "smokes_without_ash_pit", stove.getBlockPos().below());
                }
            }
        }
        if (gauge.leaky()) {
            return; // it is on its way out through the door
        }
        if (scan.openVents().isEmpty()) {
            add(Tone.BAD, Pictogram.WINDOW, "let_smoke_out", airing(), smoke, most);
        } else {
            addAll(Tone.SOON, Pictogram.SMOKE, "smoke_leaves", scan.openVents(), smoke, most);
        }
    }

    // ------------------------------------------------------------------------------------------------ the stove

    private void flues() {
        for (StoveBlockEntity stove : stoves) {
            if (!stove.firebox().burnsFuel()) {
                continue;
            }
            Flue flue = stove.assembly().flue();
            switch (flue.way(scan)) {
                case INSIDE -> add(Tone.BAD, Pictogram.FLUE, "flue_inside", mouth(flue, true));
                case BLOCKED -> add(Tone.BAD, Pictogram.FLUE, "flue_blocked", mouth(flue, false));
                case OUT, NONE -> {
                }
            }
            if (stove.fuel() > 0 && flue.damper() != null && !flue.damperOpen()) {
                add(Tone.BAD, Pictogram.FLUE, "damper", flue.damper());
            }
        }
    }

    /** The end of a flue, or what stands on it. */
    private static BlockPos mouth(Flue flue, boolean clear) {
        for (Flue.Opening opening : flue.openings()) {
            if (opening.clear() == clear) {
                return clear ? opening.cell().relative(opening.side().getOpposite()) : opening.cell();
            }
        }
        return flue.blocks().getLast();
    }

    /** A mist hall is no place for smoke: its stove needs a flue of its own. */
    private void variant(BathType type) {
        if (!type.allows(gauge.variant())) {
            stoves.stream().filter(stove -> stove.info(scan).smoky()).forEach(stove -> add(Tone.BAD, Pictogram.FLUE, "only_white", top(stove)));
        }
    }

    /** Where the flue of a stove begins, or should. */
    private static BlockPos top(StoveBlockEntity stove) {
        StoveStructure.Assembly assembly = stove.assembly();
        return assembly.chamberPos() == null || assembly.apart() ? stove.getBlockPos().above() : assembly.chamberPos().above();
    }

    private void temperature(BathType type) {
        double t = gauge.temperature();
        if (t > type.maxTemperature()) {
            add(Tone.SOON, Pictogram.THERMOMETER, "too_hot", airing(), fmt(t), type.maxTemperature());
        }
        if (t >= type.minTemperature()) {
            return;
        }
        if (sources().isEmpty()) {
            add(Tone.BAD, Pictogram.FIRE, "no_stove", at);
            return;
        }
        BlockPos working = null;
        double most = 0.0;
        for (HeatSource source : sources()) {
            if (source.working() && source.holds() > most) {
                working = pos(source);
                most = source.holds();
            }
        }
        if (working == null) {
            stoves.forEach(this::unlit);
            generators.forEach(this::idle);
            if (stoves.isEmpty() && generators.isEmpty() && !appliances.isEmpty()) {
                idle(appliances.getFirst());
            }
            return;
        }
        if (gauge.leaky()) {
            return;
        }
        double settles = gauge.settles();
        if (settles >= type.minTemperature()) {
            add(Tone.SOON, Pictogram.THERMOMETER, "warming", working, fmt(t), type.minTemperature());
        } else {
            weak(type, working, settles);
        }
    }

    private List<HeatSource> sources() {
        List<HeatSource> sources = new ArrayList<>(stoves);
        sources.addAll(appliances);
        return sources;
    }

    private static BlockPos pos(HeatSource source) {
        return ((BlockEntity) source).getBlockPos();
    }

    /** A cold stove says how warm it would make the room, and which bath that is. */
    private void unlit(StoveBlockEntity stove) {
        if (!stove.working()) {
            boolean wood = stove.firebox().burnsFuel();
            add(Tone.BAD, wood ? Pictogram.LOG : Pictogram.SIGNAL, wood ? "unlit" : "unpowered", stove.getBlockPos(), fmt(stove.holds()),
                    Component.translatable(BathType.of(stove.holds(), 0.0).translationKey()));
        }
    }

    /** What a steam generator or a lounger lacks: water, or a signal. */
    private void idle(ApplianceBlockEntity appliance) {
        if (appliance.type() == ApplianceType.STEAM_GENERATOR && appliance.tank().isEmpty()) {
            add(Tone.BAD, Pictogram.DROP, "no_water", appliance.getBlockPos());
        } else if (!appliance.working()) {
            add(Tone.BAD, Pictogram.SIGNAL, "no_signal", appliance.getBlockPos());
        }
    }

    /** With all that is at work, the room does not get warm enough: why? */
    private void weak(BathType type, BlockPos working, double settles) {
        int reasons = clues.size();
        for (StoveBlockEntity stove : stoves) {
            unlit(stove);
            if (!stove.working() || !stove.firebox().burnsFuel()) {
                continue;
            }
            StovePartBlockEntity ashPit = part(stove.assembly().ashPit());
            if (ashPit == null) {
                add(Tone.BAD, Pictogram.ASH, "no_ash_pit", stove.getBlockPos().below());
            } else if (ashPit.ashFull()) {
                add(Tone.BAD, Pictogram.ASH, "ash_full", ashPit.getBlockPos());
            }
            Flue.Opening exit = stove.assembly().flue().exit(scan);
            if (exit != null && exit.pull() < 1.0) {
                add(Tone.BAD, Pictogram.FLUE, "weak_pull", exit.cell().relative(exit.side().getOpposite()), fmt(exit.pull() * 100.0));
            }
        }
        if (scan != null && !scan.openVents().isEmpty()) {
            addAll(Tone.BAD, Pictogram.WINDOW, "window_open", scan.openVents());
        }
        if (clues.size() > reasons) {
            add(Tone.BAD, Pictogram.THERMOMETER, "reaches_only", working, fmt(settles), type.minTemperature());
            return;
        }
        double inWool = gauge.settlesInWool();
        boolean helps = inWool >= settles + WORTH_WOOL;
        add(Tone.BAD, Pictogram.THERMOMETER, helps ? "needs_insulation" : "too_weak", working, fmt(settles), type.minTemperature());
        if (helps) {
            bareWalls(inWool);
        }
    }

    /** The bath is ready, but the stoves go on to another heat: then it will be another bath. */
    private void changing(BathType type) {
        if (!gauge.assessment().ready() || sources().stream().noneMatch(HeatSource::working)) {
            return;
        }
        double settles = gauge.settles();
        if (settles > type.maxTemperature() || settles < type.minTemperature()) {
            add(Tone.SOON, Pictogram.ARROW, "changing", at, fmt(settles), Component.translatable(BathType.of(settles, gauge.humidity()).translationKey()));
        }
    }

    // ------------------------------------------------------------------------------------------------ steam and stones

    private void humidity(BathType type) {
        double h = gauge.humidity();
        double t = gauge.temperature();
        if (t > type.maxTemperature() + NEARLY_WARM) {
            return; // as it cools down, the same air becomes more humid
        }
        boolean warm = t >= type.minTemperature() - NEARLY_WARM;
        if (h > type.maxHumidity() && warm) {
            add(Tone.SOON, Pictogram.DROP, "too_humid", airing(), fmt(h), type.maxHumidity());
        } else if (h < type.minHumidity() || !warm) {
            steam(type, h, warm);
        }
    }

    /** Where the steam is to come from. In a room that is still cold only what is missing matters. */
    private void steam(BathType type, double h, boolean warm) {
        BlockPos steamer = steamer();
        if (steamer != null && !warm) {
            return;
        }
        if (steamer != null) {
            double reaches = gauge.steamsUpTo();
            if (reaches >= type.minHumidity()) {
                add(Tone.SOON, Pictogram.DROP, "steaming_up", steamer, fmt(h), type.minHumidity());
                return;
            }
            add(Tone.BAD, Pictogram.DROP, "too_little_steam", steamer, fmt(Math.floor(reaches)), type.minHumidity());
        }
        for (Heater heater : heaters) {
            if (heater.part().stoneCount() == 0 || heater.stones() < STEAMING && !heater.stove().working()) {
                continue; // nothing to throw water on, and no fire that would change it
            }
            if (!warm) {
                return;
            }
            if (heater.stones() < STEAMING) {
                add(Tone.SOON, Pictogram.STONES, "stones_cold", heater.pos(), fmt(heater.stones()), fmt(STEAMING));
            } else {
                add(Tone.BAD, Pictogram.LADLE, "too_dry", heater.pos(), fmt(h), type.minHumidity(), ladles(type, h, heater));
            }
            return;
        }
        if (steamer != null) {
            return;
        }
        for (Heater heater : heaters) {
            if (heater.part().stoneCount() == 0) {
                add(Tone.BAD, Pictogram.STONES, "no_stones", heater.pos());
            } else {
                unlit(heater.stove());
            }
        }
        boolean boilers = false;
        for (StoveBlockEntity stove : stoves) {
            StovePartBlockEntity boiler = boiler(stove);
            if (boiler != null) {
                boilers = true;
                if (boiler.waterAmount() == 0) {
                    add(Tone.BAD, Pictogram.DROP, "no_water", boiler.getBlockPos());
                } else {
                    unlit(stove);
                }
            }
        }
        generators.forEach(this::idle);
        if (heaters.isEmpty() && generators.isEmpty() && !boilers && !sources().isEmpty()) {
            add(Tone.BAD, Pictogram.STONES, "no_steam", stoves.isEmpty() ? at : top(stoves.getFirst()));
        }
    }

    /** A steam generator or a boiler that is at work, or null. */
    @Nullable
    private BlockPos steamer() {
        for (ApplianceBlockEntity generator : generators) {
            if (generator.working()) {
                return generator.getBlockPos();
            }
        }
        for (StoveBlockEntity stove : stoves) {
            StovePartBlockEntity boiler = boiler(stove);
            if (boiler != null && boiler.waterAmount() > 0 && stove.working()) {
                return boiler.getBlockPos();
            }
        }
        return null;
    }

    @Nullable
    private StovePartBlockEntity boiler(StoveBlockEntity stove) {
        return stove.assembly().chamber() == ChamberType.BOILER ? part(stove.assembly().chamberPos()) : null;
    }

    /** How many ladles it takes to make the air humid enough: the hotter it is, the more. */
    private int ladles(BathType type, double h, Heater heater) {
        double one = Climate.humidityFrom(WaterPortions.LADLE_PORTION * Math.max(0.1, StoveBlockEntity.steaming(heater.stones(), false)),
                scan == null ? 1.0 : scan.volume(), gauge.temperature());
        return Math.max(1, Mth.ceil((type.minHumidity() - h) / one));
    }

    // ------------------------------------------------------------------------------------------------ the walls

    private void walls(BathType type) {
        if (scan != null && scan.fraction(type.walls()) < BathType.REQUIRED_WALL_FRACTION) {
            finish(Tone.BAD, "walls." + type.walls().id(), state -> WallMaterial.of(state) == type.walls(),
                    scan.fraction(type.walls()), BathType.REQUIRED_WALL_FRACTION);
            BathType other = type == BathType.MIST ? BathType.STEAM : BathType.MIST;
            if (scan.fraction(other.walls()) >= BathType.REQUIRED_WALL_FRACTION && !scan.sources().isEmpty() && other.allows(gauge.variant())) {
                add(Tone.TIP, Pictogram.THERMOMETER, "walls_suit", at, Component.translatable(other.translationKey()), HeatMark.of(other));
            }
        }
    }

    /** Marks just as many of the nearest wrong blocks as have to be replaced. */
    private void finish(Tone tone, String key, Predicate<BlockState> right, double share, double needed) {
        if (scan != null) {
            mark(tone, key, walls((pos, state, side) -> !right.test(state)), Mth.ceil((needed - share) * scan.wallFaces()),
                    fmt(Math.floor(share * 100.0)), fmt(needed * 100.0));
        }
    }

    /** Where insulation would help: at the nearest walls that have none. Nobody covers up a door, and floors come last. */
    private void bareWalls(double inWool) {
        if (scan == null) {
            return;
        }
        Map<BlockPos, Integer> bare = walls((pos, state, side) -> side != Direction.DOWN && !isDoor(state) && WallCut.through(level, pos, side).best() == Insulation.NONE);
        if (bare.isEmpty()) {
            bare = walls((pos, state, side) -> side == Direction.DOWN && WallCut.through(level, pos, side).best() == Insulation.NONE);
        }
        mark(Tone.TIP, "bare_walls", bare, scan.wallFaces(), fmt(Math.floor(scan.insulatedFraction() * 100.0)), fmt(inWool));
    }

    private interface WallTest {
        /** @param side the way from the room into the wall */
        boolean test(BlockPos pos, BlockState state, Direction side);
    }

    /** The blocks in the walls for which something is true, and how many of their sides in the room it is true for. */
    private Map<BlockPos, Integer> walls(WallTest test) {
        Map<BlockPos, Integer> found = new LinkedHashMap<>();
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        for (long cell : scan == null ? new long[0] : scan.cells()) {
            for (Direction side : Direction.values()) {
                next.set(BlockPos.offset(cell, side));
                if (scan.contains(next)) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (RoomScanner.wall(level, next, state) != null && test.test(next, state, side)) {
                    found.merge(next.immutable(), 1, Integer::sum);
                }
            }
        }
        return found;
    }

    /** Marks the nearest of these blocks, until so many of their sides are marked. */
    private void mark(Tone tone, String key, Map<BlockPos, Integer> blocks, int sides, Object... args) {
        List<BlockPos> nearest = new ArrayList<>(blocks.keySet());
        nearest.sort(Comparator.comparingDouble(pos -> pos.distSqr(at)));
        List<BlockPos> marked = new ArrayList<>();
        for (int i = 0; i < nearest.size() && sides > 0 && marked.size() < Clue.MOST_BLOCKS; i++) {
            marked.add(nearest.get(i));
            sides -= blocks.get(nearest.get(i));
        }
        marked.stream().filter(pos -> pos.distSqr(at) >= BESIDE).findFirst().ifPresent(pos -> { // the label hangs here, not right over the gauge
            marked.remove(pos);
            marked.addFirst(pos);
        });
        addAll(tone, Pictogram.WALL, key, marked.isEmpty() ? List.of(at) : marked, args);
    }

    private static boolean isDoor(BlockState state) {
        return state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock;
    }

    // ------------------------------------------------------------------------------------------------ a better one

    /** What would add a point to the level. */
    private void level(BathType type) {
        if (scan == null) {
            return;
        }
        List<BathQuality.Criterion> criteria = gauge.bathCriteria(type);
        if (!criteria.get(0).met()) {
            betterStove(type);
        }
        if (!criteria.get(1).met()) {
            finish(Tone.TIP, "finish." + type.walls().id(), state -> WallMaterial.of(state) == type.walls(),
                    scan.fraction(type.walls()), BathQuality.FINE_FINISH);
        }
        if (!criteria.get(2).met()) {
            if (type == BathType.MIST) {
                finish(Tone.TIP, "marble", WallMaterial::isMarble, scan.marbleFraction(), BathQuality.MARBLE_SHARE);
            } else {
                betterStones();
            }
        }
    }

    private void betterStove(BathType type) {
        if (type == BathType.MIST) {
            for (ApplianceBlockEntity appliance : appliances) {
                if (appliance.type() == ApplianceType.WARM_LOUNGER) {
                    add(Tone.TIP, Pictogram.SIGNAL, "lounger_cold", appliance.getBlockPos());
                    return;
                }
            }
            add(Tone.TIP, Pictogram.BENCH, "lounger", at);
            return;
        }
        for (StoveBlockEntity stove : stoves) {
            SourceInfo info = stove.info(scan);
            if (type == BathType.STEAM ? !info.woodFired() || info.chamber() != ChamberType.CLOSED : !info.openHeater()) {
                continue;
            }
            if (info.woodFired() && !info.ashPit()) {
                add(Tone.TIP, Pictogram.ASH, "ash_pit", stove.getBlockPos().below());
            }
            int more = BathQuality.ENOUGH_CLADDING - info.cladding();
            if (type == BathType.STEAM && info.firebox() != FireboxType.BRICK && more > 0) {
                addAll(Tone.TIP, Pictogram.WALL, "cladding", placesForCladding(stove, more), more);
            }
            return;
        }
        BlockPos place = stoves.isEmpty() ? at : stoves.getFirst().assembly().chamberPos();
        add(Tone.TIP, Pictogram.STONES, "canon." + type.id(), place == null ? top(stoves.getFirst()) : place);
    }

    /** Free places beside the firebox and the heater. */
    private List<BlockPos> placesForCladding(StoveBlockEntity stove, int count) {
        List<BlockPos> places = new ArrayList<>();
        for (int up = 0; up < 2; up++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos pos = stove.getBlockPos().above(up).relative(side);
                if (places.size() < count && side != stove.assembly().facing() && !pos.equals(at) && level.getBlockState(pos).canBeReplaced()) {
                    places.add(pos);
                }
            }
        }
        return places.isEmpty() ? List.of(stove.getBlockPos()) : places;
    }

    private void betterStones() {
        Heater best = heaters.stream().max(Comparator.comparingInt(heater -> heater.part().stoneCount())).orElse(null);
        if (best == null) {
            return;
        }
        int enough = Mth.ceil(best.part().stoneCapacity() * 0.75);
        if (best.part().stoneCount() < enough) {
            add(Tone.TIP, Pictogram.STONES, "more_stones", best.pos(), best.part().stoneCount(), enough);
        } else {
            add(Tone.TIP, Pictogram.STONES, "better_stones", best.pos());
        }
    }

    private void ritual(ServerPlayer guest, BathType type) {
        BathSessionTracker.Session session = BathSessionTracker.active(guest);
        if (session == null || session.type() != type || !session.ready() || session.ritualLeft() <= 0) {
            return;
        }
        BlockPos place = at;
        if (type == BathType.EMBER) {
            place = heaters.stream().filter(heater -> heater.part().stoneCount() > 0).map(Heater::pos).findFirst().orElse(at);
        }
        add(Tone.TIP, switch (type) {
            case MIST -> Pictogram.MITT;
            case STEAM -> Pictogram.BROOM;
            case EMBER -> Pictogram.LADLE;
        }, "ritual." + type.id(), place, session.ritualLeft());
    }

    // ------------------------------------------------------------------------------------------------ places

    /** What one opens to let air out: the nearest closed window, or the door. */
    private BlockPos airing() {
        if (scan != null && !scan.closedVents().isEmpty()) {
            return scan.closedVents().stream().min(Comparator.comparingDouble(pos -> pos.distSqr(at))).orElse(at);
        }
        BlockPos door = door();
        return door == null ? at : door;
    }

    /** The nearest door, trapdoor or gate of the room, or null. */
    @Nullable
    private BlockPos door() {
        if (scan == null) {
            return null;
        }
        BlockPos nearest = null;
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        for (long cell : scan.cells()) {
            for (Direction side : Direction.values()) {
                next.set(BlockPos.offset(cell, side));
                if (nearest != null && next.distSqr(at) >= nearest.distSqr(at) || scan.contains(next)) {
                    continue;
                }
                if (isDoor(level.getBlockState(next))) {
                    nearest = next.immutable();
                }
            }
        }
        return nearest;
    }

    @Nullable
    private StovePartBlockEntity part(@Nullable BlockPos pos) {
        return pos != null && level.getBlockEntity(pos) instanceof StovePartBlockEntity part ? part : null;
    }

    // ------------------------------------------------------------------------------------------------ remarks

    private void add(Tone tone, Pictogram sign, String key, BlockPos pos, Object... args) {
        addAll(tone, sign, key, List.of(pos), args);
    }

    private void addAll(Tone tone, Pictogram sign, String key, List<BlockPos> blocks, Object... args) {
        Clue clue = clue(tone, sign, key, blocks, args);
        for (Clue other : clues) {
            if (other.pos().equals(clue.pos()) && key(other).equals(key(clue))) {
                return; // said already
            }
        }
        clues.add(clue);
    }

    private static String key(Clue clue) {
        return clue.text().getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
    }

    static Clue clue(Tone tone, Pictogram sign, String key, List<BlockPos> blocks, Object... args) {
        return new Clue(tone, sign, Component.translatable("bathhouse.clue." + key, args),
                blocks.size() > Clue.MOST_BLOCKS ? List.copyOf(blocks.subList(0, Clue.MOST_BLOCKS)) : List.copyOf(blocks));
    }

    private static String fmt(double value) {
        return BathClassifier.fmt(value);
    }
}
