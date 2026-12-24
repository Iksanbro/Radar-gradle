package com.radar.bathhouse.clue;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.block.ApplianceBlockEntity;
import com.radar.bathhouse.block.ApplianceType;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.BathClassifier;
import com.radar.bathhouse.climate.BathQuality;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.GaugeReading;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.RoomScanner;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.climate.SourceInfo;
import com.radar.bathhouse.climate.WallMaterial;
import com.radar.bathhouse.clue.Clue.Tone;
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
    /** Stones give steam from here on, °C. */
    private static final double STEAMING = 100.0;
    private static final int ENOUGH_CLADDING = 2;
    /** Squared distance in blocks from which on something is no longer right beside the gauge. */
    private static final double BESIDE = 5.0;

    private final BathGaugeBlockEntity gauge;
    private final Level level;
    private final BlockPos at;
    @Nullable
    private final RoomScan scan;
    private final List<StoveBlockEntity> stoves = new ArrayList<>(1);
    private final List<ApplianceBlockEntity> appliances = new ArrayList<>(1);
    private final List<Clue> clues = new ArrayList<>();

    private BathClues(BathGaugeBlockEntity gauge, Level level) {
        this.gauge = gauge;
        this.level = level;
        this.at = gauge.getBlockPos();
        this.scan = gauge.scan();
        if (scan != null) {
            for (BlockPos pos : scan.sources()) {
                if (level.getBlockEntity(pos) instanceof StoveBlockEntity stove) {
                    stoves.add(stove);
                } else if (level.getBlockEntity(pos) instanceof ApplianceBlockEntity appliance) {
                    appliances.add(appliance);
                }
            }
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
        BathType type = gauge.assessment().closest();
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
            equipment(type);
            variant(type);
            walls(type);
            temperature(type);
            humidity(type);
            if (BathConfig.FAILED_STEAM_DEBUFFS.get() && BathSessionTracker.isFailedAttempt(gauge.assessment(), gauge)) {
                add(Tone.BAD, Pictogram.HOURGLASS, "fails", at, BathConfig.FAILED_STEAM_SECONDS.get());
            }
            if (clues.stream().noneMatch(clue -> clue.tone() == Tone.BAD)) {
                level(type);
                if (guest != null) {
                    ritual(guest, type);
                }
            }
        }
        clues.sort(Comparator.comparing(Clue::tone).reversed());
        List<Clue> all = new ArrayList<>(clues.subList(0, Math.min(MOST, clues.size())));
        all.addFirst(whole(type));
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

    private void equipment(BathType type) {
        if (stoves.stream().anyMatch(stove -> serves(stove, type)) || type == BathType.MIST && generator() != null) {
            return;
        }
        if (stoves.isEmpty()) {
            add(Tone.BAD, Pictogram.FIRE, "no_stove." + type.id(), at);
            return;
        }
        StoveBlockEntity stove = stoves.getFirst();
        if (type == BathType.STEAM && !stove.firebox().burnsFuel()) {
            add(Tone.BAD, Pictogram.LOG, "wood_firebox", stove.getBlockPos());
        }
        ChamberType wanted = switch (type) {
            case MIST -> ChamberType.BOILER;
            case STEAM -> ChamberType.CLOSED;
            case EMBER -> ChamberType.OPEN;
        };
        if (stove.assembly().chamber() != wanted) {
            BlockPos chamber = stove.assembly().chamberPos();
            add(Tone.BAD, Pictogram.STONES, "chamber." + type.id(), chamber == null ? stove.getBlockPos().above() : chamber);
        }
    }

    /** A mist hall is no place for smoke: its stove needs a flue of its own. */
    private void variant(BathType type) {
        if (!type.allows(gauge.variant())) {
            stoves.stream().filter(stove -> stove.info(scan).smoky()).forEach(stove -> add(Tone.BAD, Pictogram.FLUE, "only_white", top(stove)));
        }
    }

    private boolean serves(StoveBlockEntity stove, BathType type) {
        return type.equipment().matches(stove.info(scan));
    }

    @Nullable
    private ApplianceBlockEntity generator() {
        for (ApplianceBlockEntity appliance : appliances) {
            if (appliance.type() == ApplianceType.STEAM_GENERATOR) {
                return appliance;
            }
        }
        return null;
    }

    /** Where the flue of a stove begins, or should. */
    private static BlockPos top(StoveBlockEntity stove) {
        StoveStructure.Assembly assembly = stove.assembly();
        return assembly.chamberPos() == null || assembly.apart() ? stove.getBlockPos().above() : assembly.chamberPos().above();
    }

    private void temperature(BathType type) {
        double t = gauge.temperature();
        if (t > type.maxTemperature()) {
            add(Tone.BAD, Pictogram.THERMOMETER, "too_hot", airing(), fmt(t), type.maxTemperature());
            return;
        }
        if (t >= type.minTemperature()) {
            return;
        }
        BlockPos working = null;
        for (StoveBlockEntity stove : stoves) {
            if (!serves(stove, type)) {
                continue;
            }
            BlockPos core = stove.getBlockPos();
            if (stove.firebox().burnsFuel() ? stove.fuel() > 0 : level.getBestNeighborSignal(core) > 0) {
                working = working == null ? core : working;
            } else if (stove.firebox().burnsFuel()) {
                add(Tone.BAD, Pictogram.LOG, "no_fuel", core);
            } else {
                add(Tone.BAD, Pictogram.SIGNAL, "no_signal", core);
            }
        }
        ApplianceBlockEntity generator = type == BathType.MIST ? generator() : null;
        if (generator != null && generatorWorks(generator)) {
            working = working == null ? generator.getBlockPos() : working;
        }
        if (working == null || gauge.leaky()) {
            return;
        }
        double settles = gauge.settles();
        if (settles >= type.minTemperature()) {
            add(Tone.SOON, Pictogram.THERMOMETER, "warming", working, fmt(t), type.minTemperature());
        } else {
            weak(type, working, settles);
        }
    }

    /** A steam generator needs water and a signal. */
    private boolean generatorWorks(ApplianceBlockEntity generator) {
        BlockPos pos = generator.getBlockPos();
        if (generator.tank().isEmpty()) {
            add(Tone.BAD, Pictogram.DROP, "no_water", pos);
            return false;
        }
        if (level.getBestNeighborSignal(pos) == 0) {
            add(Tone.BAD, Pictogram.SIGNAL, "no_signal", pos);
            return false;
        }
        return true;
    }

    /** With all it has, the stove cannot warm the room: why? */
    private void weak(BathType type, BlockPos working, double settles) {
        int reasons = clues.size();
        for (StoveBlockEntity stove : stoves) {
            if (!serves(stove, type) || !stove.firebox().burnsFuel()) {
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
        add(Tone.BAD, Pictogram.THERMOMETER, clues.size() > reasons ? "reaches_only" : "too_weak", working, fmt(settles), type.minTemperature());
    }

    // ------------------------------------------------------------------------------------------------ steam and stones

    private void humidity(BathType type) {
        double h = gauge.humidity();
        for (StoveBlockEntity stove : stoves) {
            StovePartBlockEntity chamber = serves(stove, type) ? part(stove.assembly().chamberPos()) : null;
            if (chamber == null) {
                continue;
            }
            if (type == BathType.MIST ? chamber.waterAmount() == 0 : chamber.stoneCount() == 0) {
                add(Tone.BAD, type == BathType.MIST ? Pictogram.DROP : Pictogram.STONES, type == BathType.MIST ? "no_water" : "no_stones",
                        chamber.getBlockPos());
                return;
            }
        }
        if (h > type.maxHumidity()) {
            add(Tone.SOON, Pictogram.DROP, "too_humid", airing(), fmt(h), type.maxHumidity());
        } else if (h < type.minHumidity() && gauge.temperature() >= type.minTemperature() - NEARLY_WARM) {
            tooDry(type, h);
        }
    }

    private void tooDry(BathType type, double h) {
        if (type == BathType.MIST) {
            ApplianceBlockEntity generator = generator();
            StoveBlockEntity stove = stoves.stream().filter(some -> serves(some, type)).findFirst().orElse(null);
            boolean works = generator != null && generatorWorks(generator);
            if (works || stove != null && stove.fuel() > 0) {
                add(Tone.SOON, Pictogram.DROP, "steaming_up", works ? generator.getBlockPos() : stove.assembly().chamberPos(), fmt(h), type.minHumidity());
            } else if (stove != null) {
                add(Tone.BAD, Pictogram.LOG, "no_fuel", stove.getBlockPos());
            }
            return;
        }
        for (StoveBlockEntity stove : stoves) {
            BlockPos heater = serves(stove, type) ? stove.assembly().chamberPos() : null;
            if (heater == null) {
                continue;
            }
            if (stove.stoneTemperature() < STEAMING) {
                add(Tone.SOON, Pictogram.STONES, "stones_cold", heater, fmt(stove.stoneTemperature()), fmt(STEAMING));
            } else {
                add(Tone.BAD, Pictogram.LADLE, "too_dry", heater, fmt(h), type.minHumidity());
            }
            return;
        }
    }

    // ------------------------------------------------------------------------------------------------ the walls

    private void walls(BathType type) {
        if (scan != null && scan.fraction(type.walls()) < BathType.REQUIRED_WALL_FRACTION) {
            finish(Tone.BAD, "walls." + type.walls().id(), state -> WallMaterial.of(state) == type.walls(),
                    scan.fraction(type.walls()), BathType.REQUIRED_WALL_FRACTION);
        }
    }

    /** Marks just as many of the nearest wrong blocks as have to be replaced. */
    private void finish(Tone tone, String key, Predicate<BlockState> right, double share, double needed) {
        if (scan == null) {
            return;
        }
        Map<BlockPos, Integer> wrong = new LinkedHashMap<>(); // and how many of its sides are in the room
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        for (long cell : scan.cells()) {
            for (Direction side : Direction.values()) {
                next.set(BlockPos.offset(cell, side));
                if (scan.contains(next)) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (RoomScanner.wall(level, next, state) != null && !right.test(state)) {
                    wrong.merge(next.immutable(), 1, Integer::sum);
                }
            }
        }
        List<BlockPos> nearest = new ArrayList<>(wrong.keySet());
        nearest.sort(Comparator.comparingDouble(pos -> pos.distSqr(at)));
        int missing = Mth.ceil((needed - share) * scan.wallFaces());
        List<BlockPos> marked = new ArrayList<>();
        for (int i = 0; i < nearest.size() && missing > 0 && marked.size() < Clue.MOST_BLOCKS; i++) {
            marked.add(nearest.get(i));
            missing -= wrong.get(nearest.get(i));
        }
        marked.stream().filter(pos -> pos.distSqr(at) >= BESIDE).findFirst().ifPresent(pos -> { // the label hangs here, not right over the gauge
            marked.remove(pos);
            marked.addFirst(pos);
        });
        addAll(tone, Pictogram.WALL, key, marked.isEmpty() ? List.of(at) : marked, fmt(Math.floor(share * 100.0)), fmt(needed * 100.0));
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
                betterStones(type);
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
            if (!serves(stove, type)) {
                continue;
            }
            SourceInfo info = stove.info(scan);
            if (info.woodFired() && !info.ashPit()) {
                add(Tone.TIP, Pictogram.ASH, "ash_pit", stove.getBlockPos().below());
            }
            if (type == BathType.STEAM && info.firebox() != FireboxType.BRICK && info.cladding() < ENOUGH_CLADDING) {
                addAll(Tone.TIP, Pictogram.WALL, "cladding", placesForCladding(stove, ENOUGH_CLADDING - info.cladding()), ENOUGH_CLADDING - info.cladding());
            }
            return;
        }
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

    private void betterStones(BathType type) {
        for (StoveBlockEntity stove : stoves) {
            SourceInfo info = stove.info(scan);
            BlockPos heater = serves(stove, type) ? stove.assembly().chamberPos() : null;
            if (heater == null) {
                continue;
            }
            int enough = Mth.ceil(info.stoneCapacity() * 0.75);
            if (info.stones() < enough) {
                add(Tone.TIP, Pictogram.STONES, "more_stones", heater, info.stones(), enough);
            } else {
                add(Tone.TIP, Pictogram.STONES, "better_stones", heater);
            }
            return;
        }
    }

    private void ritual(ServerPlayer guest, BathType type) {
        BathSessionTracker.Session session = BathSessionTracker.active(guest);
        if (session == null || session.type() != type || !session.ready() || session.ritualLeft() <= 0) {
            return;
        }
        BlockPos place = at;
        if (type == BathType.EMBER) {
            place = stoves.stream().filter(stove -> serves(stove, type)).map(stove -> stove.assembly().chamberPos()).findFirst().orElse(at);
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
                BlockState state = level.getBlockState(next);
                if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock) {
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
