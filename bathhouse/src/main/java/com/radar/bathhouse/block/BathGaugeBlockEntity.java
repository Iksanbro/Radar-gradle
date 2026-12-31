package com.radar.bathhouse.block;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.climate.Ambient;
import com.radar.bathhouse.climate.BathAssessment;
import com.radar.bathhouse.climate.BathClassifier;
import com.radar.bathhouse.climate.BathQuality;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.Climate;
import com.radar.bathhouse.climate.Demand;
import com.radar.bathhouse.climate.GaugeReading;
import com.radar.bathhouse.climate.HeatMark;
import com.radar.bathhouse.climate.HeatSource;
import com.radar.bathhouse.climate.RoomLink;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.RoomScanner;
import com.radar.bathhouse.climate.Rooms;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.climate.SourceInfo;
import com.radar.bathhouse.clue.BathClues;
import com.radar.bathhouse.clue.Clue;
import com.radar.bathhouse.network.CluesPayload;
import com.radar.bathhouse.registry.ModBlockEntities;
import com.radar.bathhouse.registry.ModSounds;
import com.radar.bathhouse.session.BathSessionTracker;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * The room controller. Once a second it:
 * <ol>
 *     <li>re-scans the room (flood fill from the gauge): every other second, or every ten seconds with nobody around,</li>
 *     <li>collects heat, vapour and smoke from the appliances bordering the room,</li>
 *     <li>updates air temperature, absolute humidity and smoke,</li>
 *     <li>classifies the room as one of the {@link BathType}s and its {@link SmokeVariant},</li>
 *     <li>advances the bath session of every player inside.</li>
 * </ol>
 * Of several gauges in one room one does all that; the others show the same. A {@link HeatMark} on the thermometer tells
 * the stoves how warm the room should be.
 */
public class BathGaugeBlockEntity extends BlockEntity {
    private static final double BASE_AIR_EXCHANGE = 0.003;
    private static final double BASE_SMOKE_EXCHANGE = 0.002;
    private static final double LEAK_AIR_EXCHANGE = 0.05;
    private static final double LEAK_SMOKE_EXCHANGE = 0.15;
    /** Boilers and generators start again after the humidity has fallen this much, percent. */
    private static final double STEAM_PAUSE = 3.0;
    private static final int SCAN_INTERVAL = 2;
    private static final int IDLE_SCAN_INTERVAL = 10;
    /** With no player this close (blocks) the room is idle and scanned rarely. */
    private static final double WATCHED_DISTANCE = 32.0;
    /** The climate is written to disk again after it has changed this much, not every second. */
    private static final double SAVED_TOLERANCE = 1.0;
    /** Share of the way to its new place that a needle goes in one tick. */
    private static final float NEEDLE_SPEED = 0.12F;
    /** How far a needle jumps when somebody taps the glass, degrees or percent, and for how long. */
    private static final float SHAKE = 7.0F;
    private static final int SHAKE_TICKS = 24;
    private static final int TAPPED = 1;
    /** One player need not be told the same several times a second. */
    private static final int TAP_COOLDOWN = 8;
    private static final long NEVER = Long.MIN_VALUE / 2;
    /** The bath does not ring again within this time: its climate may hover at the edge. */
    private static final int BELL_COOLDOWN = 20 * 60;
    /** This close to the temperature that the stoves keep up, a room no longer warms up or cools down, °C. */
    private static final double SETTLED = 5.0;

    private final int phase;
    private final Ambient ambient = new Ambient();
    private double temperature = Double.NaN;
    private double vapour = Double.NaN;
    private double smoke;
    private double monoxide;
    private int heatMark = HeatMark.NONE;
    /** Share of the air that goes out every second. */
    private double airExchange = BASE_AIR_EXCHANGE;
    private boolean steams = true;

    @Nullable
    private RoomScan scan;
    private boolean leaky = true;
    private final List<SourceInfo> sources = new ArrayList<>(2);
    private SmokeVariant variant = SmokeVariant.WHITE;
    private BathAssessment assessment = BathAssessment.NONE;
    private int seconds;
    private int lastSignal = -1;
    private double savedTemperature = Double.NaN;
    private double savedVapour = Double.NaN;
    private double savedSmoke;
    private GaugeReading reading = GaugeReading.NONE;
    private final float[] needles = new float[2];
    private final float[] oldNeedles = new float[2];
    private long tappedAt = NEVER;
    @Nullable
    private UUID tappedBy;
    private long rangAt = NEVER;

    public BathGaugeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BATH_GAUGE.get(), pos, state);
        this.phase = Math.floorMod(pos.hashCode(), 20);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) {
            Rooms.add(level, this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) {
            Rooms.remove(level, this);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null) {
            Rooms.remove(level, this);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BathGaugeBlockEntity gauge) {
        if ((level.getGameTime() + gauge.phase) % 20 == 0 && level instanceof ServerLevel serverLevel) {
            gauge.secondTick(serverLevel);
        }
    }

    private void secondTick(ServerLevel level) {
        boolean watched = level.hasNearbyAlivePlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                WATCHED_DISTANCE);
        if (seconds % (watched ? SCAN_INTERVAL : IDLE_SCAN_INTERVAL) == 0) {
            rescan();
        }
        seconds++;
        simulate(1.0);
        reassess();
        if (mainGauge() == this) {
            visitPlayers(level);
        }
        updateBlockState();
        show(level);
        saveIfChanged();
    }

    // ----------------------------------------------------------------------------------------------------------
    // Room

    public void rescan() {
        if (level == null) {
            return;
        }
        RoomScan fresh = RoomScanner.scan(level, worldPosition, BathConfig.MAX_ROOM_VOLUME.get());
        if (fresh.enclosed()) {
            scan = fresh;
            leaky = false;
        } else {
            leaky = true;
        }
        for (BlockPos pos : sourcePositions()) {
            HeatSource source = source(pos);
            if (source != null) {
                source.refresh();
            }
        }
        refreshSources();
    }

    /** Looks at the sources again: stones, fuel and power change between scans. */
    private void refreshSources() {
        sources.clear();
        boolean smoky = false;
        for (BlockPos pos : sourcePositions()) {
            HeatSource source = source(pos);
            if (source != null) {
                SourceInfo info = source.info(scan);
                sources.add(info);
                smoky |= info.smoky();
            }
        }
        if (scan == null || !smoky) {
            variant = SmokeVariant.WHITE;
        } else {
            variant = scan.draftFlues().isEmpty() ? SmokeVariant.BLACK : SmokeVariant.GRAY;
        }
    }

    private List<BlockPos> sourcePositions() {
        return scan == null ? List.of() : scan.sources();
    }

    @Nullable
    private HeatSource source(BlockPos pos) {
        return level != null && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof HeatSource source ? source : null;
    }

    /** The gauge that runs this room: this one, unless there is another in the same room that comes first and has begun. */
    public BathGaugeBlockEntity mainGauge() {
        BlockPos pos = scan == null ? null : scan.mainGauge();
        return pos == null || pos.equals(worldPosition) || level == null || !level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof BathGaugeBlockEntity main) || Double.isNaN(main.temperature) ? this : main;
    }

    /** It has just been hung up: all gauges of the room look around, to agree on which of them runs it from now on. */
    public void join() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        rescan();
        gaugesOfTheRoom().forEach(BathGaugeBlockEntity::rescan);
        simulate(0.0);
        reassess();
        show(server);
    }

    /** This gauge, the main one, and all others that hang in the same room. */
    private Set<BathGaugeBlockEntity> gaugesOfTheRoom() {
        Set<BathGaugeBlockEntity> gauges = new LinkedHashSet<>(List.of(this, mainGauge()));
        if (level != null && scan != null) {
            for (BathGaugeBlockEntity other : Rooms.gauges(level)) {
                if (scan.contains(other.worldPosition)) {
                    gauges.add(other);
                }
            }
        }
        return gauges;
    }

    // ----------------------------------------------------------------------------------------------------------
    // Climate

    public void simulate(double realSeconds) {
        if (level == null) {
            return;
        }
        BathGaugeBlockEntity main = mainGauge();
        if (main != this) {
            takeOver(main);
            return;
        }
        if (Double.isNaN(temperature) && scan != null) { // it has just been hung up beside another one that ran the room so far
            Rooms.gauges(level).stream().filter(other -> other != this && scan.contains(other.worldPosition) && !Double.isNaN(other.temperature))
                    .findFirst().ifPresent(this::takeOver);
        }
        double dt = realSeconds * BathConfig.SIMULATION_SPEED.get();
        double outside = ambient.temperature(level, worldPosition);
        double outsideVapour = Climate.ambientVapour(outside);
        if (Double.isNaN(temperature)) {
            temperature = outside;
        }
        if (Double.isNaN(vapour)) {
            vapour = outsideVapour;
        }

        double volume = scan == null ? Climate.REFERENCE_VOLUME : Math.max(1, scan.volume());
        double conductance = scan == null ? 0.5 : scan.conductance();
        double capacity = scan == null ? 20.0 : scan.heatCapacity();
        double exchange = BASE_AIR_EXCHANGE + (scan == null ? 0.0 : scan.vapourVentilation());
        double smokeExchange = BASE_SMOKE_EXCHANGE + (scan == null ? 0.0 : scan.smokeVentilation());
        if (leaky || scan == null) {
            conductance = conductance * 3.0 + 0.3;
            exchange += LEAK_AIR_EXCHANGE;
            smokeExchange += LEAK_SMOKE_EXCHANGE;
        }

        Demand demand = demand();
        double steam = 0.0;
        double smokeIn = 0.0;
        double monoxideIn = 0.0;
        double warmed = temperature - Math.min(1.0, conductance * dt / capacity) * (temperature - outside);
        for (BlockPos pos : sourcePositions()) {
            HeatSource source = source(pos);
            if (source == null) {
                continue;
            }
            RoomLink link = source.link();
            link.accept(worldPosition, scan, temperature, !leaky, demand, level.getGameTime());
            if (link.serves(worldPosition)) {
                warmed += link.collect((source.holds() - warmed) * capacity) / capacity;
                steam += link.vapour();
                smokeIn += link.smoke();
                monoxideIn += link.monoxide();
                exchange += source.drying();
                link.clear();
            }
        }

        temperature = warmed;
        airExchange = exchange;
        vapour += steam / volume - Math.min(1.0, exchange * dt) * (vapour - outsideVapour);
        vapour = Mth.clamp(vapour, 0.0, Climate.saturation(temperature)); // the rest condenses on the walls
        double aired = Math.min(1.0, smokeExchange * dt);
        smoke = Mth.clamp(smoke + smokeIn * Climate.REFERENCE_VOLUME / volume - aired * smoke, 0.0, 100.0);
        monoxide = Mth.clamp(monoxide + monoxideIn * Climate.REFERENCE_VOLUME / volume - aired * monoxide, 0.0, 100.0);
    }

    /** Steam from stones that no stove of this room heats, grams. */
    public void addVapour(double grams) {
        if (scan != null && !Double.isNaN(vapour)) {
            vapour += grams / Math.max(1, scan.volume());
        }
    }

    private void takeOver(BathGaugeBlockEntity other) {
        temperature = other.temperature;
        vapour = other.vapour;
        smoke = other.smoke;
        monoxide = other.monoxide;
        heatMark = other.heatMark;
        airExchange = other.airExchange;
    }

    /** What the stoves are to do: keep up the marked heat, and steam until the air is humid enough for the bath they heat for. */
    private Demand demand() {
        BathType aim = assessment.aim();
        double enough = aim == null ? Double.POSITIVE_INFINITY : aim.steamsTo();
        steams = humidity() < (steams ? enough : enough - STEAM_PAUSE);
        return new Demand(heatMark, steams);
    }

    public void reassess() {
        if (level == null) {
            return;
        }
        refreshSources();
        assessment = BathClassifier.assess(scan, leaky, temperature(), humidity(), smoke, variant, sources,
                BathConfig.MIN_ROOM_VOLUME.get(), BathConfig.MAX_ROOM_VOLUME.get());
    }

    /** Marks the chunk for saving only when the climate has moved: most of the time it hardly does. */
    private void saveIfChanged() {
        if (Math.abs(temperature - savedTemperature) < SAVED_TOLERANCE && Math.abs(vapour - savedVapour) < SAVED_TOLERANCE
                && Math.abs(smoke - savedSmoke) < SAVED_TOLERANCE) {
            return;
        }
        savedTemperature = temperature;
        savedVapour = vapour;
        savedSmoke = smoke;
        setChanged();
    }

    // ----------------------------------------------------------------------------------------------------------
    // Players

    private void visitPlayers(ServerLevel level) {
        AABB bounds = scan == null ? null : scan.bounds();
        if (bounds == null) {
            return;
        }
        boolean guests = false;
        List<ServerPlayer> players = level.players();
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer player = players.get(i);
            if (player.getX() >= bounds.minX && player.getX() < bounds.maxX && player.getZ() >= bounds.minZ && player.getZ() < bounds.maxZ
                    && player.isAlive() && !player.isSpectator() && isInside(player)) {
                BathSessionTracker.visit(player, this);
                guests = true;
            }
        }
        if (guests && monoxide >= GaugeReading.FUMES && seconds % 2 == 0 && BathConfig.GAUGE_SOUNDS.get()) {
            level.playSound(null, worldPosition, ModSounds.GAUGE_ALARM.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
        }
    }

    /** The bath has just become ready. */
    private void ring(Level level) {
        long now = level.getGameTime();
        if (now - rangAt >= BELL_COOLDOWN && mainGauge() == this && BathConfig.GAUGE_SOUNDS.get()) {
            rangAt = now;
            level.playSound(null, worldPosition, ModSounds.GAUGE_READY.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    public boolean isInside(Player player) {
        return scan != null && (scan.contains(player.getX(), player.getY(), player.getZ())
                || scan.contains(player.getX(), player.getEyeY(), player.getZ()));
    }

    private void updateBlockState() {
        if (level == null) {
            return;
        }
        BlockState state = getBlockState();
        if (state.getBlock() instanceof BathGaugeBlock) {
            boolean ready = assessment.ready();
            if (state.getValue(BathGaugeBlock.ACTIVE) != ready) {
                level.setBlock(worldPosition, state.setValue(BathGaugeBlock.ACTIVE, ready), Block.UPDATE_ALL);
                if (ready) {
                    ring(level);
                }
            }
        }
        int signal = comparatorSignal();
        if (signal != lastSignal) {
            lastSignal = signal;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** Tells the clients that can see the gauge what it shows now. */
    private void show(ServerLevel level) {
        GaugeReading now = GaugeReading.of(temperature(), humidity(), smoke, monoxide, heatMark());
        if (!now.equals(reading)) {
            reading = now;
            level.getChunkSource().blockChanged(worldPosition);
        }
    }

    /** What the gauge shows, on both sides. */
    public GaugeReading reading() {
        return reading;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        reading.write(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The needles swing to their new place. */
    public static void clientTick(Level level, BlockPos pos, BlockState state, BathGaugeBlockEntity gauge) {
        gauge.oldNeedles[0] = gauge.needles[0];
        gauge.oldNeedles[1] = gauge.needles[1];
        gauge.needles[0] += (gauge.reading.temperature() - gauge.needles[0]) * NEEDLE_SPEED;
        gauge.needles[1] += (gauge.reading.humidity() - gauge.needles[1]) * NEEDLE_SPEED;
    }

    /** Where a needle stands: 0 is the temperature, 1 the humidity. After a tap on the glass it shakes for a moment. */
    public float needle(int which, float partialTick) {
        float place = Mth.lerp(partialTick, oldNeedles[which], needles[which]);
        float age = level == null ? SHAKE_TICKS : level.getGameTime() - tappedAt + partialTick;
        if (age < 0.0F || age >= SHAKE_TICKS) {
            return place;
        }
        float calm = 1.0F - age / SHAKE_TICKS;
        return place + Mth.sin(age * 1.7F + which * 2.0F) * SHAKE * calm * calm;
    }

    public int comparatorSignal() {
        return Double.isNaN(temperature) ? 0 : Mth.clamp((int) Math.round(temperature / 8.0), 0, 15);
    }

    /** The temperature outside, °C. */
    public double outside() {
        return level == null ? temperature() : ambient.temperature(level, worldPosition);
    }

    /**
     * The temperature the closed room comes to, °C: with the stoves and appliances that are at work, or if none is, with
     * all of them. Each is taken at its full power.
     */
    public double settles() {
        return scan == null ? temperature() : balance(scan.conductance(), true);
    }

    /** What it would come to with wool against every wall that has no insulation yet, °C. */
    public double settlesInWool() {
        return scan == null ? temperature() : balance(scan.woolConductance(), true);
    }

    /** The highest temperature the same stoves and appliances have the power for in this room, °C, were they not to stop at what they keep up. */
    public double limit() {
        return scan == null ? temperature() : balance(scan.conductance(), false);
    }

    /** The most heat that the same stoves and appliances can give the room at a temperature, kW. */
    public double power(double temperature) {
        List<HeatSource> heaters = heaters();
        double steam = keepsHumid(temperature) / Math.max(1, steaming(heaters));
        double power = 0.0;
        for (HeatSource source : heaters) {
            power += source.output(temperature, steam);
        }
        return power;
    }

    /**
     * Where the heat that comes in and the heat that is lost are the same, °C.
     *
     * @param conductance how well the room loses heat, kW/°C
     * @param held        whether a source stops at the temperature it keeps up
     */
    private double balance(double conductance, boolean held) {
        List<HeatSource> heaters = heaters();
        int steaming = Math.max(1, steaming(heaters));
        double outside = outside();
        double low = outside;
        double high = Math.max(outside, 500.0);
        while (high - low > 0.1) {
            double middle = (low + high) / 2.0;
            double steam = keepsHumid(middle) / steaming;
            double balance = -conductance * (middle - outside);
            for (HeatSource source : heaters) {
                if (!held || middle < source.holds()) {
                    balance += source.output(middle, steam);
                }
            }
            if (balance > 0.0) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return low;
    }

    /** The sources of this room that are at work, or if none is, all of them. */
    private List<HeatSource> heaters() {
        List<HeatSource> all = new ArrayList<>(2);
        for (BlockPos pos : sourcePositions()) {
            HeatSource source = source(pos);
            if (source != null) {
                all.add(source);
            }
        }
        List<HeatSource> working = all.stream().filter(HeatSource::working).toList();
        return working.isEmpty() ? all : working;
    }

    private int steaming(List<HeatSource> heaters) {
        int steaming = 0;
        for (HeatSource source : heaters) {
            steaming += source.steam(temperature()) > 0.0 ? 1 : 0;
        }
        return steaming;
    }

    /** Whether the room is about as warm as its stoves are going to make it. */
    public boolean isSettled() {
        return Math.abs(temperature() - settles()) <= SETTLED;
    }

    /**
     * The bath to talk about: the one that the air makes. But a room that only comes through the climate of another bath
     * while it warms up or cools down is taken for the one it is going to be.
     */
    @Nullable
    public BathType bath() {
        return assessment.ready() || assessment.aim() == assessment.closest() || isSettled() ? assessment.closest() : assessment.aim();
    }

    /** The steam that keeps the room at this temperature as humid as boilers and generators are to make it, g/s. */
    private double keepsHumid(double temperature) {
        BathType aim = assessment.aim();
        double humidity = aim == null ? Double.POSITIVE_INFINITY : aim.steamsTo();
        return scan == null || Double.isInfinite(humidity) ? Double.POSITIVE_INFINITY
                : Math.max(0.0, airExchange * scan.volume() * (Climate.saturation(temperature) * humidity / 100.0 - Climate.ambientVapour(outside())));
    }

    /** The humidity that the boilers and generators at work can keep up by themselves in a room as warm as it is now, percent. */
    public double steamsUpTo() {
        if (scan == null) {
            return humidity();
        }
        double t = temperature();
        double steam = 0.0;
        for (BlockPos pos : sourcePositions()) {
            HeatSource source = source(pos);
            steam += source != null && source.working() ? source.steam(t) : 0.0;
        }
        return Climate.relativeHumidity(t, Climate.ambientVapour(outside()) + steam / (airExchange * Math.max(1, scan.volume())));
    }

    // ----------------------------------------------------------------------------------------------------------
    // The heat mark

    /** The temperature that is marked on the dial, °C; {@link HeatMark#NONE} if none is. */
    public int heatMark() {
        return mainGauge().heatMark;
    }

    /** Puts the mark somewhere else, for all gauges of the room; the stoves know at once. */
    public void setHeatMark(int mark) {
        BathGaugeBlockEntity main = mainGauge();
        main.heatMark = HeatMark.valid(mark);
        main.simulate(0.0);
        main.reassess();
        for (BathGaugeBlockEntity gauge : gaugesOfTheRoom()) {
            gauge.heatMark = main.heatMark;
            gauge.setChanged();
            if (level instanceof ServerLevel server) {
                gauge.show(server);
            }
        }
    }

    /** A sneaking player points at a temperature on the dial: the mark goes there. Where it is already, or where no bath is that cold, it comes off. */
    public void markHeat(ServerPlayer player, double temperature) {
        if (level == null) {
            return;
        }
        rescan();
        int mark = HeatMark.nearest(temperature);
        setHeatMark(mark == heatMark() ? HeatMark.NONE : mark);
        mark = heatMark();
        level.playSound(null, worldPosition, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.5F, mark == HeatMark.NONE ? 0.8F : 1.3F);
        player.displayClientMessage(mark == HeatMark.NONE ? Component.translatable("bathhouse.mark.none").withStyle(ChatFormatting.GRAY)
                : Component.translatable("bathhouse.mark", mark, Component.translatable(HeatMark.bath(mark).translationKey()))
                .withStyle(HeatMark.bath(mark).color()), true);
    }

    // ----------------------------------------------------------------------------------------------------------
    // Tapping the glass

    /** The needles shake, and whoever tapped sees around them what the gauge knows about the bath: everything in its own place. */
    public void tap(ServerPlayer player) {
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        if (now - tappedAt < TAP_COOLDOWN && player.getUUID().equals(tappedBy)) {
            return;
        }
        tappedAt = now;
        tappedBy = player.getUUID();
        level.blockEvent(worldPosition, getBlockState().getBlock(), TAPPED, 0);
        level.playSound(null, worldPosition, ModSounds.GAUGE_TAP.get(), SoundSource.BLOCKS, 0.8F, 0.95F + level.random.nextFloat() * 0.1F);
        new CluesPayload(worldPosition, clues(player)).sendTo(player);
    }

    /** What there is to say about the bath as it is at this moment. */
    public List<Clue> clues(@Nullable ServerPlayer guest) {
        rescan();
        if (seconds == 0) {
            simulate(0.0);
        }
        reassess();
        return BathClues.of(this, guest);
    }

    @Override
    public boolean triggerEvent(int id, int parameter) {
        if (id != TAPPED) {
            return super.triggerEvent(id, parameter);
        }
        if (level != null && level.isClientSide) {
            tappedAt = level.getGameTime();
        }
        return true;
    }

    /** The bath criteria of the steam level for the given type in this room right now. */
    public List<BathQuality.Criterion> bathCriteria(BathType type) {
        return scan == null ? List.of() : BathQuality.bathCriteria(type, scan, sources);
    }

    public List<SourceInfo> sources() {
        return sources;
    }

    // ----------------------------------------------------------------------------------------------------------
    // Accessors (also used by game tests)

    public double temperature() {
        return !Double.isNaN(temperature) ? temperature : level == null ? 0.0 : ambient.temperature(level, worldPosition);
    }

    public double humidity() {
        if (Double.isNaN(temperature) || Double.isNaN(vapour)) {
            return Climate.AMBIENT_HUMIDITY * 100.0;
        }
        return Climate.relativeHumidity(temperature, vapour);
    }

    public double smoke() {
        return smoke;
    }

    /** Carbon monoxide, percent of a deadly dose. */
    public double monoxide() {
        return monoxide;
    }

    public void setMonoxide(double monoxide) {
        this.monoxide = monoxide;
    }

    /** Sets the room climate directly (relative humidity in percent). */
    public void setClimate(double temperature, double humidity, double smoke) {
        this.temperature = temperature;
        this.vapour = Climate.saturation(temperature) * humidity / 100.0;
        this.smoke = smoke;
    }

    @Nullable
    public RoomScan scan() {
        return scan;
    }

    public boolean leaky() {
        return leaky;
    }

    public SmokeVariant variant() {
        return variant;
    }

    public BathAssessment assessment() {
        return assessment;
    }

    // ----------------------------------------------------------------------------------------------------------
    // Persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!Double.isNaN(temperature)) {
            tag.putDouble("Temperature", temperature);
        }
        if (!Double.isNaN(vapour)) {
            tag.putDouble("Vapour", vapour);
        }
        tag.putDouble("Smoke", smoke);
        tag.putDouble("Monoxide", monoxide);
        if (heatMark != HeatMark.NONE) {
            tag.putInt("HeatMark", heatMark);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (GaugeReading.isIn(tag)) { // from the server
            boolean first = reading.equals(GaugeReading.NONE);
            reading = GaugeReading.read(tag);
            if (first) { // needles do not swing up from zero whenever one comes near
                needles[0] = oldNeedles[0] = reading.temperature();
                needles[1] = oldNeedles[1] = reading.humidity();
            }
            return;
        }
        temperature = load(tag, "Temperature", -50.0, 500.0, Double.NaN);
        vapour = load(tag, "Vapour", 0.0, 5000.0, Double.NaN);
        smoke = load(tag, "Smoke", 0.0, 100.0, 0.0);
        monoxide = load(tag, "Monoxide", 0.0, 100.0, 0.0);
        heatMark = HeatMark.valid(tag.getInt("HeatMark"));
    }

    private static double load(CompoundTag tag, String key, double min, double max, double otherwise) {
        double value = tag.contains(key, Tag.TAG_DOUBLE) ? tag.getDouble(key) : Double.NaN;
        return Double.isFinite(value) ? Mth.clamp(value, min, max) : otherwise;
    }
}
