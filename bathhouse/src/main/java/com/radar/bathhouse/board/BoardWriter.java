package com.radar.bathhouse.board;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.block.ApplianceBlockEntity;
import com.radar.bathhouse.block.ApplianceType;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.board.BoardPage.Line;
import com.radar.bathhouse.climate.BathClassifier;
import com.radar.bathhouse.climate.BathQuality;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.Climate;
import com.radar.bathhouse.climate.GaugeReading;
import com.radar.bathhouse.climate.HeatMark;
import com.radar.bathhouse.climate.Insulation;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.climate.SourceInfo;
import com.radar.bathhouse.climate.WallMaterial;
import com.radar.bathhouse.clue.BathClues;
import com.radar.bathhouse.clue.Clue;
import com.radar.bathhouse.clue.Pictogram;
import com.radar.bathhouse.clue.PlungeClues;
import com.radar.bathhouse.item.WaterPortions;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.plunge.PlungeKind;
import com.radar.bathhouse.plunge.PlungeScan;
import com.radar.bathhouse.session.BathRewards;
import com.radar.bathhouse.session.BathSessionTracker;
import com.radar.bathhouse.stove.ChamberType;
import com.radar.bathhouse.stove.FireboxType;
import com.radar.bathhouse.stove.Flue;
import com.radar.bathhouse.stove.StoneQuality;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import com.radar.bathhouse.stove.StovePartType;
import com.radar.bathhouse.stove.StoveStructure;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Writes the pages of a bath board: its climate, what to do about it, its stoves, its room, how that keeps the heat, its steam
 * level, its guests, and the plunge beside it.
 */
final class BoardWriter {
    private static final int CHALK = 0xF0EDE4;
    private static final int DIM = 0xB4B3AC;
    private static final int YELLOW = 0xF2D77A;
    private static final int RED = 0xEE8A78;
    private static final int GREEN = 0xA5D68C;
    private static final int BLUE = 0x9CCBE8;
    private static final int MOST_GUESTS = 3;
    /** What the guests can add to the points of the bath. */
    private static final int GUEST_POINTS = 3;
    private static final int TICKS_PER_MINUTE = 20 * 60;
    /** All walls and the ceiling of a room make up about this share of its faces. */
    private static final double WELL_INSULATED = 0.65;
    private static final String CLUE = "bathhouse.clue.";
    /** Remarks that say "here" at their block in the room: the board has to name the place, and has its own words for that. */
    private static final Set<String> HERE = Set.of("door", "opening", "let_smoke_out", "flue_blocked", "no_signal", "no_water", "no_steam", "no_ash_pit",
            "window_open", "too_hot", "walls.wood", "walls.stone", "bare_walls", "ash_pit", "plunge.gap");

    enum Kind {
        BATH, ADVICE, STOVE, ROOM, HEAT, LEVEL, GUESTS, PLUNGE
    }

    /** What a page is about. @param index which of the heat sources; one page is enough for all appliances of a kind */
    record Topic(Kind kind, int index) {
        static final Topic FIRST = new Topic(Kind.BATH, 0);

        static Topic of(String kind, int index) {
            return Arrays.stream(Kind.values()).filter(some -> some.name().equals(kind)).findFirst().map(some -> new Topic(some, index)).orElse(FIRST);
        }
    }

    @Nullable
    private final Level level;
    @Nullable
    private final BathGaugeBlockEntity gauge;
    @Nullable
    private final PlungeControllerBlockEntity plunge;
    private final List<Line> lines = new ArrayList<>();

    BoardWriter(@Nullable Level level, @Nullable BathGaugeBlockEntity gauge, @Nullable PlungeControllerBlockEntity plunge) {
        this.level = level;
        this.gauge = gauge;
        this.plunge = plunge;
    }

    /** All there is to write about at the moment; at least one page, if only to say that there is nothing. */
    List<Topic> topics() {
        List<Topic> topics = new ArrayList<>();
        if (gauge != null) {
            topics.add(new Topic(Kind.BATH, 0));
            topics.add(new Topic(Kind.ADVICE, 0));
            RoomScan scan = gauge.scan();
            if (scan != null && gauge.bath() != null) {
                Set<ApplianceType> written = EnumSet.noneOf(ApplianceType.class);
                for (int i = 0; i < scan.sources().size(); i++) {
                    if (level == null || !(level.getBlockEntity(scan.sources().get(i)) instanceof ApplianceBlockEntity appliance) || written.add(appliance.type())) {
                        topics.add(new Topic(Kind.STOVE, i));
                    }
                }
                topics.add(new Topic(Kind.ROOM, 0));
                topics.add(new Topic(Kind.HEAT, 0));
                topics.add(new Topic(Kind.LEVEL, 0));
                topics.add(new Topic(Kind.GUESTS, 0));
            }
        }
        if (plunge != null) {
            topics.add(new Topic(Kind.PLUNGE, 0));
        }
        return topics.isEmpty() ? List.of(Topic.FIRST) : topics;
    }

    /** @param topic one of {@link #topics()} */
    BoardPage write(Topic topic) {
        lines.clear();
        BathType type = gauge == null ? null : gauge.bath();
        RoomScan scan = gauge == null ? null : gauge.scan();
        Component title;
        if (topic.kind() == Kind.PLUNGE && plunge != null) {
            title = plunge(plunge);
        } else if (gauge == null) {
            sentence(DIM, text("none", BathBoardBlockEntity.REACH));
            title = text("none.title");
        } else if (topic.kind() == Kind.ADVICE) {
            title = advice(gauge);
        } else if (scan == null || type == null) {
            sentence(RED, text("no_room", BathConfig.MAX_ROOM_VOLUME.get()));
            title = text("bath");
        } else {
            title = switch (topic.kind()) {
                case STOVE -> source(scan, scan.sources().get(topic.index()));
                case ROOM -> room(scan, type);
                case HEAT -> heat(gauge, scan, type);
                case LEVEL -> level(gauge, type);
                case GUESTS -> guests(gauge, type);
                case BATH, ADVICE, PLUNGE -> bath(gauge, scan, type);
            };
        }
        List<Topic> topics = topics();
        return new BoardPage(title, List.copyOf(lines), Math.max(0, topics.indexOf(topic)), topics.size());
    }

    // ------------------------------------------------------------------------------------------------ the bath

    private Component bath(BathGaugeBlockEntity gauge, RoomScan scan, BathType type) {
        double t = gauge.temperature();
        double h = gauge.humidity();
        double fumes = gauge.monoxide();
        SmokeVariant variant = gauge.variant();
        if (gauge.leaky()) {
            sentence(RED, text("open"));
        }
        row(Pictogram.THERMOMETER, "temperature", t < type.minTemperature() ? YELLOW : t > type.maxTemperature() ? RED : GREEN,
                text("degrees_of", fmt(t), type.minTemperature(), type.maxTemperature()));
        row(Pictogram.DROP, "humidity", h < type.minHumidity() || h > type.maxHumidity() ? YELLOW : GREEN,
                text("percent_of", fmt(h), type.minHumidity(), type.maxHumidity()));
        row(Pictogram.SMOKE, "smoke", gauge.smoke() > variant.maxSmoke() ? RED : GREEN, text("percent_up_to", fmt(gauge.smoke()), fmt(variant.maxSmoke())));
        row(Pictogram.SKULL, "fumes", fumes >= GaugeReading.FUMES ? RED : fumes >= GaugeReading.FUMES / 2.0 ? YELLOW : GREEN, text("percent", fmt(fumes)));
        if (!scan.sources().isEmpty() && !gauge.leaky()) {
            double settles = gauge.settles();
            row(Pictogram.ARROW, "settles", settles < type.minTemperature() ? RED : settles > type.maxTemperature() ? YELLOW : CHALK, text("degrees", fmt(settles)));
        }
        int mark = gauge.heatMark();
        row(Pictogram.FIRE, "mark", mark == HeatMark.NONE ? DIM : GREEN, mark == HeatMark.NONE ? text("mark.none") : text("degrees", mark));
        double ladle = Climate.humidityFrom(WaterPortions.LADLE_PORTION, scan.volume(), t);
        row(Pictogram.LADLE, "ladle", CHALK, text("ladle.value", ladle < 9.95 ? String.format(Locale.ROOT, "%.1f", ladle) : fmt(ladle)));
        row(Pictogram.SNOW, "outside", CHALK, text("degrees", fmt(gauge.outside())));
        return paint(text("title", Component.translatable(type.translationKey()), Component.translatable(variant.translationKey())),
                gauge.assessment().ready() ? GREEN : YELLOW);
    }

    /** What the walls are made of, the most common first, and what there is to let the smoke out. */
    private Component room(RoomScan scan, BathType type) {
        row(Pictogram.ROOM, "air", CHALK, text("blocks", scan.volume()));
        Arrays.stream(WallMaterial.values()).filter(material -> scan.faces(material) > 0)
                .sorted(Comparator.comparingInt(scan::faces).reversed().thenComparing(Comparator.naturalOrder())).forEach(material -> {
                    double share = scan.fraction(material);
                    boolean right = material == type.walls();
                    lines.add(new Line(sign(Pictogram.WALL, text("material." + material.id()), right ? GREEN : DIM),
                            paint(right ? text("percent_from", percent(share), fmt(BathType.REQUIRED_WALL_FRACTION * 100.0)) : text("percent", percent(share)),
                                    !right ? CHALK : share < BathType.REQUIRED_WALL_FRACTION ? RED : GREEN)));
                });
        if (scan.fraction(type.walls()) == 0.0) {
            lines.add(new Line(sign(Pictogram.WALL, text("material." + type.walls().id()), RED),
                    paint(text("percent_from", 0, fmt(BathType.REQUIRED_WALL_FRACTION * 100.0)), RED)));
        }
        int windows = scan.openVents().size() + scan.closedVents().size();
        row(Pictogram.WINDOW, "windows", CHALK, windows == 0 ? text("nothing") : text("windows.open", scan.openVents().size(), windows));
        row(Pictogram.FLUE, "draft_flues", CHALK, scan.draftFlues().isEmpty() ? text("nothing") : number(scan.draftFlues().size()));
        return text("room");
    }

    /** What the walls let out, what the insulation keeps in, and what the stoves can do. */
    private Component heat(BathGaugeBlockEntity gauge, RoomScan scan, BathType type) {
        double insulated = scan.insulatedFraction();
        row(Pictogram.WALL, "insulated", insulated >= WELL_INSULATED ? GREEN : YELLOW, insulated == 0.0 ? text("nothing") : text("percent", percent(insulated)));
        for (Insulation quality : List.of(Insulation.EXCELLENT, Insulation.GOOD, Insulation.FAIR)) {
            if (scan.insulated(quality) > 0.0) {
                row(Pictogram.DOT, "insulation." + quality.id(), CHALK, text("percent", percent(scan.insulated(quality))));
            }
        }
        boolean heated = !scan.sources().isEmpty();
        double warm = heated ? gauge.settles() : type.minTemperature();
        double difference = Math.max(0.0, warm - gauge.outside());
        lines.add(new Line(sign(Pictogram.ARROW, text("heat_loss", fmt(warm)), CHALK), paint(kilowatts(scan.conductance() * difference), CHALK)));
        double saved = (scan.bareConductance() - scan.conductance()) * difference;
        if (saved > 0.0) {
            row(Pictogram.TICK, "heat_saved", GREEN, kilowatts(saved));
        }
        if (heated) {
            row(Pictogram.FIRE, "heat_power", CHALK, kilowatts(gauge.power(warm)));
            row(Pictogram.THERMOMETER, "heat_limit", gauge.limit() < type.minTemperature() ? RED : GREEN, text("degrees", fmt(gauge.limit())));
        }
        if (insulated == 0.0) {
            sentence(BLUE, remark(Pictogram.WALL, text("heat_advice")));
        }
        return text("heat_page");
    }

    private Component advice(BathGaugeBlockEntity gauge) {
        clues(BathClues.of(gauge, null));
        if (lines.isEmpty()) {
            sentence(GREEN, text("advice.nothing"));
        }
        return text("advice");
    }

    /** All but the headline. */
    private void clues(List<Clue> clues) {
        clues.stream().skip(1).forEach(clue -> sentence(switch (clue.tone()) {
            case GOOD -> GREEN;
            case TIP -> BLUE;
            case SOON -> YELLOW;
            case BAD -> RED;
        }, remark(clue.sign(), withPlace(clue.text()))));
    }

    private static Component remark(Pictogram sign, Component text) {
        return Component.empty().append(sign.component()).append(" ").append(text);
    }

    private static Component withPlace(Component remark) {
        return remark.getContents() instanceof TranslatableContents contents && contents.getKey().startsWith(CLUE) && HERE.contains(contents.getKey().substring(CLUE.length()))
                ? text("clue." + contents.getKey().substring(CLUE.length()), contents.getArgs()) : remark;
    }

    // ------------------------------------------------------------------------------------------------ stoves

    private Component source(RoomScan scan, BlockPos pos) {
        if (level != null && level.getBlockEntity(pos) instanceof StoveBlockEntity stove) {
            return stove(stove, scan);
        }
        if (level != null && level.getBlockEntity(pos) instanceof ApplianceBlockEntity appliance) {
            return appliances(scan.sources().stream().map(level::getBlockEntity)
                    .filter(other -> other instanceof ApplianceBlockEntity same && same.type() == appliance.type()).map(ApplianceBlockEntity.class::cast).toList(), appliance.type());
        }
        return text("bath");
    }

    private Component stove(StoveBlockEntity stove, RoomScan scan) {
        StoveStructure.Assembly assembly = stove.assembly();
        boolean wood = stove.firebox().burnsFuel();
        if (wood) {
            row(Pictogram.LOG, "fire", stove.fuel() > 0 ? GREEN : RED,
                    stove.fuel() > 0 ? text("fire.burns", StringUtil.formatTickDuration(stove.fuelLasts(), 20.0F)) : text("fire.out"));
        } else {
            signal(List.of(stove.getBlockPos()));
        }
        String heat = fmt(Double.isNaN(stove.coreTemperature()) ? 0.0 : stove.coreTemperature());
        StovePartBlockEntity chamber = part(assembly.chamberPos());
        if (chamber == null) {
            row(Pictogram.STONES, "heater", RED, text("nothing"));
            row(Pictogram.FIRE, "heat", CHALK, text("degrees", heat));
        } else if (assembly.chamber() == ChamberType.BOILER) {
            water("boiler", chamber.waterAmount(), StovePartType.BOILER.waterCapacity());
            row(Pictogram.FIRE, "heat", CHALK, text("degrees", heat));
        } else {
            int stones = chamber.stoneCount();
            row(Pictogram.STONES, "stones", stones == 0 ? RED : SourceInfo.goodStones(stones, chamber.stoneCapacity(), chamber.stoneQuality()) ? GREEN : YELLOW,
                    stones == 0 ? text("nothing") : text("stones.value", stones, chamber.stoneCapacity(), Component.translatable(StoneQuality.translationKey(chamber.stoneQuality()))));
            row(Pictogram.FIRE, "heat_both", CHALK, text("heat_both.value", heat, fmt(stove.stoneTemperature())));
        }
        StovePartBlockEntity second = part(assembly.second());
        if (second != null) {
            row(Pictogram.STONES, "second", second.stoneCount() == 0 ? YELLOW : CHALK, second.stoneCount() == 0 ? text("nothing")
                    : text("second.value", second.stoneCount(), second.stoneCapacity(), fmt(stove.stoneTemperature(assembly.second()))));
        }
        if (assembly.apart()) {
            row(Pictogram.ARROW, "pipe", CHALK, text("blocks_count", assembly.pipe()));
        }
        if (wood) {
            StovePartBlockEntity ashPit = part(assembly.ashPit());
            row(Pictogram.ASH, "ash", ashPit == null || ashPit.ashFull() ? RED : GREEN, ashPit == null ? text("nothing")
                    : text("ash.value", ashPit.ash(), StovePartBlockEntity.MAX_ASH));
            flue(assembly.flue(), scan);
        }
        if (assembly.cladding() > 0) {
            row(Pictogram.WALL, "cladding", CHALK, text("blocks_count", assembly.cladding()));
        }
        holds(stove.holds());
        return Component.translatable(stove.firebox().translationKey());
    }

    /** Where the smoke goes, and whether anything is in its way. */
    private void flue(Flue flue, RoomScan scan) {
        Flue.Way way = flue.way(scan);
        Flue.Opening exit = flue.exit(scan);
        if (flue.damper() != null && !flue.damperOpen()) {
            row(Pictogram.FLUE, "flue", RED, text("flue.damper"));
        } else if (exit != null && exit.pull() < 1.0) {
            row(Pictogram.FLUE, "flue", YELLOW, text("flue.pull", fmt(exit.pull() * 100.0)));
        } else {
            row(Pictogram.FLUE, "flue", way == Flue.Way.INSIDE || way == Flue.Way.BLOCKED ? RED : way == Flue.Way.OUT ? GREEN : CHALK,
                    text("flue." + way.name().toLowerCase(Locale.ROOT)));
        }
    }

    /** The marble bench of a mist hall is made of many loungers; where they differ, the one that lags behind counts. */
    private Component appliances(List<ApplianceBlockEntity> all, ApplianceType type) {
        int running = (int) all.stream().filter(ApplianceBlockEntity::running).count();
        row(Pictogram.DOT, "works", running == all.size() ? GREEN : running > 0 ? YELLOW : RED,
                all.size() == 1 ? text(running > 0 ? "yes" : "no") : text("works.some", running, all.size()));
        if (type == ApplianceType.STEAM_GENERATOR) {
            water("water", all.stream().mapToInt(appliance -> appliance.tank().getFluidAmount()).min().orElse(0), ApplianceBlockEntity.TANK_CAPACITY);
        } else {
            row(Pictogram.BENCH, "marble_heat", CHALK, text("degrees", fmt(all.stream().mapToDouble(ApplianceBlockEntity::coreTemperature).min().orElse(0.0))));
        }
        signal(all.stream().map(ApplianceBlockEntity::getBlockPos).toList());
        holds(all.getFirst().holds());
        Component name = Component.translatable(type.translationKey());
        return all.size() == 1 ? name : text("several", name, all.size());
    }

    /** How warm it keeps the room, and which bath that makes. */
    private void holds(double heat) {
        row(Pictogram.ROOM, "holds", CHALK, text("holds.value", fmt(heat), Component.translatable(BathType.of(heat, 0.0).translationKey())));
    }

    private void signal(List<BlockPos> blocks) {
        IntSummaryStatistics signals = blocks.stream().mapToInt(pos -> level == null ? 0 : level.getBestNeighborSignal(pos)).summaryStatistics();
        row(Pictogram.SIGNAL, "signal", signals.getMin() > 0 ? GREEN : signals.getMax() > 0 ? YELLOW : RED,
                signals.getMin() > 0 ? text("signal.value", signals.getMin()) : text(signals.getMax() > 0 ? "signal.some" : "nothing"));
    }

    private void water(String key, int millibuckets, int capacity) {
        row(Pictogram.DROP, key, millibuckets == 0 ? RED : BLUE,
                text("buckets", String.format(Locale.ROOT, "%.1f", millibuckets / 1000.0), capacity / 1000));
    }

    @Nullable
    private StovePartBlockEntity part(@Nullable BlockPos pos) {
        return pos != null && level != null && level.getBlockEntity(pos) instanceof StovePartBlockEntity part ? part : null;
    }

    // ------------------------------------------------------------------------------------------------ steam level and guests

    private Component level(BathGaugeBlockEntity gauge, BathType type) {
        SmokeVariant variant = gauge.variant();
        List<BathQuality.Criterion> criteria = gauge.bathCriteria(type);
        for (BathQuality.Criterion criterion : criteria) {
            lines.add(new Line(sign(criterion.met() ? Pictogram.TICK : Pictogram.CROSS, text("criterion." + criterion.key()), criterion.met() ? GREEN : RED),
                    paint(text("bonus", 1), criterion.met() ? GREEN : DIM)));
        }
        if (variant == SmokeVariant.BLACK) {
            row(Pictogram.TICK, "criterion.black", GREEN, text("bonus", BathConfig.BLACK_BONUS_POINTS.get()));
        }
        int points = BathQuality.points(criteria, variant);
        int most = BathQuality.level(points + GUEST_POINTS);
        int[] needed = {0, BathConfig.LEVEL_2_POINTS.get(), BathConfig.LEVEL_3_POINTS.get()};
        List<Holder<MobEffect>> effects = type.effects();
        for (int i = 0; i < effects.size(); i++) {
            int color = i < most ? YELLOW : DIM;
            lines.add(new Line(sign(Pictogram.STAR, i == 0 ? text("level.first") : text("level.next", i + 1, needed[i]), color),
                    paint(Component.translatable(effects.get(i).value().getDescriptionId()), color)));
        }
        row(Pictogram.HOURGLASS, "lasts", CHALK, text("minutes", BathRewards.duration(variant) / TICKS_PER_MINUTE));
        return text("level", points, GUEST_POINTS);
    }

    private Component guests(BathGaugeBlockEntity gauge, BathType type) {
        List<ServerPlayer> guests = level instanceof ServerLevel server
                ? server.players().stream().filter(player -> !player.isSpectator() && gauge.isInside(player)).toList() : List.of();
        if (guests.isEmpty()) {
            return rules(gauge, type);
        }
        guests.stream().limit(MOST_GUESTS).forEach(guest -> guest(gauge, type, guest));
        if (guests.size() > MOST_GUESTS) {
            sentence(DIM, text("guests.more", guests.size() - MOST_GUESTS));
        }
        return text("guests");
    }

    private void guest(BathGaugeBlockEntity gauge, BathType type, ServerPlayer guest) {
        BathSessionTracker.Session session = BathSessionTracker.active(guest);
        if (session == null || session.type() != type || !session.ready()) {
            int failing = session == null ? 0 : session.failSeconds();
            lines.add(new Line(sign(Pictogram.GUEST, guest.getName(), failing > 0 ? RED : DIM),
                    failing > 0 ? paint(text("guest.fails", failing, BathConfig.FAILED_STEAM_SECONDS.get()), RED) : paint(text("guest.waits"), DIM)));
            return;
        }
        List<BathQuality.Criterion> own = session.criteria();
        List<BathQuality.Criterion> all = new ArrayList<>(gauge.bathCriteria(type));
        all.addAll(own);
        lines.add(new Line(sign(Pictogram.GUEST, guest.getName(), GREEN), paint(text("guest.steams", (int) session.progress(),
                BathConfig.SESSION_SECONDS.get(), BathQuality.level(BathQuality.points(all, gauge.variant()))), GREEN)));
        MutableComponent marks = Component.empty();
        for (BathQuality.Criterion criterion : own) {
            marks.append(marks.getSiblings().isEmpty() ? "" : "  ")
                    .append(sign(criterion.met() ? Pictogram.TICK : Pictogram.CROSS, criterion.label(), criterion.met() ? GREEN : DIM));
        }
        lines.add(new Line(Component.literal(" "), marks));
    }

    /** Nobody is there: time to read how it is done. */
    private Component rules(BathGaugeBlockEntity gauge, BathType type) {
        row(Pictogram.CLOCK, "rules.stay", CHALK, text("seconds", BathConfig.SESSION_SECONDS.get()));
        row(Pictogram.THERMOMETER, "rules.steady", YELLOW, text("rules.steady.value", Math.round(type.idealMinTemperature()),
                Math.round(type.idealMaxTemperature()), Math.round(type.idealMinHumidity()), Math.round(type.idealMaxHumidity())));
        row(switch (type) {
            case MIST -> Pictogram.MITT;
            case STEAM -> Pictogram.BROOM;
            case EMBER -> Pictogram.LADLE;
        }, "rules.ritual", YELLOW, Component.translatable("bathhouse.criterion.ritual." + type.id()));
        row(Pictogram.DOOR, "rules.unbroken", YELLOW, text("rules.unbroken.value"));
        sentence(DIM, text("rules.points"));
        if (BathConfig.FAILED_STEAM_DEBUFFS.get() && BathSessionTracker.isFailedAttempt(gauge.assessment(), gauge)) {
            MutableComponent names = Component.empty();
            for (Holder<MobEffect> effect : type.penalties().subList(0, BathRewards.penaltyParts(gauge.assessment().problemCount()))) {
                names.append(names.getSiblings().isEmpty() ? "" : ", ").append(Component.translatable(effect.value().getDescriptionId()));
            }
            sentence(RED, text("rules.fails", BathConfig.FAILED_STEAM_SECONDS.get(), names));
        }
        return text("rules");
    }

    // ------------------------------------------------------------------------------------------------ the plunge

    private Component plunge(PlungeControllerBlockEntity plunge) {
        PlungeScan scan = plunge.scan();
        PlungeKind kind = plunge.kind();
        if (scan == null || kind == null) {
            Component problem = plunge.problem();
            sentence(RED, problem == null ? text("plunge.none") : problem);
            return text("plunge");
        }
        double t = plunge.temperature();
        double settles = plunge.settles();
        boolean reaches = kind.heated() ? settles >= kind.minTemperature() : settles <= kind.maxTemperature();
        row(Pictogram.THERMOMETER, kind == PlungeKind.SAWDUST ? "plunge.sawdust" : "plunge.water", kind.inRange(t) ? GREEN : YELLOW,
                text("degrees_of", fmt(t), kind.minTemperature(), kind.maxTemperature()));
        row(Pictogram.STAR, "plunge.best", CHALK, text("degrees_from_to", kind.idealMin(), kind.idealMax()));
        row(Pictogram.ARROW, "plunge.settles", reaches ? CHALK : RED, text("degrees", fmt(settles)));
        if (kind.heated()) {
            row(Pictogram.BENCH, "plunge.basin", CHALK, text("plunge.basin.heated", scan.volume(), scan.benches(), scan.stoves().size()));
            row(Pictogram.WALL, "plunge.insulated", scan.insulatedFraction() < BathQuality.FINE_FINISH ? YELLOW : GREEN, text("percent", percent(scan.insulatedFraction())));
            row(Pictogram.FLOWER, "plunge.herbs", plunge.hasHerbs() ? GREEN : YELLOW, text(plunge.hasHerbs() ? "yes" : "no"));
        } else {
            row(Pictogram.ROOM, "plunge.basin", CHALK, text("plunge.basin.cold", scan.volume(), scan.chillers().size()));
        }
        clues(PlungeClues.of(plunge).stream().filter(clue -> clue.tone() != Clue.Tone.TIP || clue.sign() == Pictogram.CLOCK).toList());
        return paint(Component.translatable(kind.translationKey()), kind.inRange(t) ? GREEN : YELLOW);
    }

    // ------------------------------------------------------------------------------------------------ samples

    static List<BoardPage> samples() {
        BathType type = BathType.STEAM;
        List<BoardWriter> pages = Stream.generate(() -> new BoardWriter(null, null, null)).limit(4).toList();
        BoardWriter page = pages.get(0);
        page.row(Pictogram.THERMOMETER, "temperature", GREEN, text("degrees_of", 71, type.minTemperature(), type.maxTemperature()));
        page.row(Pictogram.DROP, "humidity", YELLOW, text("percent_of", 34, type.minHumidity(), type.maxHumidity()));
        page.row(Pictogram.SMOKE, "smoke", GREEN, text("percent_up_to", 2, fmt(SmokeVariant.WHITE.maxSmoke())));
        page.row(Pictogram.SKULL, "fumes", GREEN, text("percent", 0));
        page.row(Pictogram.ARROW, "settles", CHALK, text("degrees", 72));
        page.row(Pictogram.FIRE, "mark", DIM, text("mark.none"));
        page.row(Pictogram.LADLE, "ladle", CHALK, text("ladle.value", "8.9"));
        page.row(Pictogram.SNOW, "outside", CHALK, text("degrees", 14));

        page = pages.get(1);
        page.sentence(RED, remark(Pictogram.LADLE, Component.translatable(CLUE + "too_dry", 34, type.minHumidity(), 1)));
        page.sentence(BLUE, remark(Pictogram.STONES, Component.translatable(CLUE + "more_stones", 7, 9)));

        page = pages.get(2);
        page.row(Pictogram.LOG, "fire", GREEN, text("fire.burns", "12:40"));
        page.row(Pictogram.STONES, "stones", YELLOW, text("stones.value", 7, 12, Component.translatable(StoneQuality.translationKey(3.0))));
        page.row(Pictogram.FIRE, "heat_both", CHALK, text("heat_both.value", 480, 430));
        page.row(Pictogram.ASH, "ash", GREEN, text("ash.value", 2, StovePartBlockEntity.MAX_ASH));
        page.row(Pictogram.FLUE, "flue", GREEN, text("flue.out"));

        page = pages.get(3);
        page.row(Pictogram.TICK, "criterion.canon.steam", GREEN, text("bonus", 1));
        page.row(Pictogram.TICK, "criterion.finish.steam", GREEN, text("bonus", 1));
        page.row(Pictogram.CROSS, "criterion.stones", RED, text("bonus", 1));
        List<Holder<MobEffect>> effects = type.effects();
        for (int i = 0; i < effects.size(); i++) {
            page.lines.add(new Line(sign(Pictogram.STAR, i == 0 ? text("level.first") : text("level.next", i + 1, 1 + 2 * i), YELLOW),
                    paint(Component.translatable(effects.get(i).value().getDescriptionId()), YELLOW)));
        }

        List<Component> titles = List.of(paint(text("title", Component.translatable(type.translationKey()), Component.translatable(SmokeVariant.WHITE.translationKey())), YELLOW),
                text("advice"), Component.translatable(FireboxType.BRICK.translationKey()), text("level", 2, GUEST_POINTS));
        return IntStream.range(0, pages.size()).mapToObj(i -> new BoardPage(titles.get(i), List.copyOf(pages.get(i).lines), i, pages.size())).toList();
    }

    // ------------------------------------------------------------------------------------------------ chalk

    private void row(Pictogram sign, String key, int color, Component value) {
        lines.add(new Line(sign(sign, text(key), color), paint(value, color)));
    }

    /** A small picture, and then the text in plain white. */
    private static Component sign(Pictogram sign, Component text, int color) {
        return Component.empty().append(sign.component().withColor(color)).append(" ").append(paint(text, CHALK));
    }

    private void sentence(int color, Component text) {
        lines.add(Line.sentence(paint(text, color)));
    }

    private static Component paint(Component text, int color) {
        return text.copy().withColor(color);
    }

    private static Component kilowatts(double value) {
        return text("kilowatts", String.format(Locale.ROOT, "%.1f", value));
    }

    private static Component number(int value) {
        return Component.literal(Integer.toString(value));
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("bathhouse.board." + key, args);
    }

    private static String fmt(double value) {
        return BathClassifier.fmt(value);
    }

    /** A share that is almost enough does not look like enough. */
    private static String percent(double share) {
        return fmt(Math.floor(share * 100.0));
    }
}
