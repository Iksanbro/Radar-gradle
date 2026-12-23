package com.radar.bathhouse.block;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.climate.Ambient;
import com.radar.bathhouse.climate.BathAssessment;
import com.radar.bathhouse.climate.BathClassifier;
import com.radar.bathhouse.climate.BathQuality;
import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.climate.Climate;
import com.radar.bathhouse.climate.GaugeReading;
import com.radar.bathhouse.climate.HeatSource;
import com.radar.bathhouse.climate.RoomLink;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.RoomScanner;
import com.radar.bathhouse.climate.Rooms;
import com.radar.bathhouse.climate.SmokeVariant;
import com.radar.bathhouse.climate.SourceInfo;
import com.radar.bathhouse.climate.WallMaterial;
import com.radar.bathhouse.registry.ModBlockEntities;
import com.radar.bathhouse.session.BathRewards;
import com.radar.bathhouse.session.BathSessionTracker;
import com.radar.bathhouse.stove.ChamberType;
import com.radar.bathhouse.stove.StoneQuality;
import com.radar.bathhouse.stove.StoveBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * Of several gauges in one room one does all that; the others show the same.
 */
public class BathGaugeBlockEntity extends BlockEntity {
    private static final double BASE_AIR_EXCHANGE = 0.003;
    private static final double BASE_SMOKE_EXCHANGE = 0.002;
    private static final double LEAK_AIR_EXCHANGE = 0.05;
    private static final double LEAK_SMOKE_EXCHANGE = 0.15;
    private static final int SCAN_INTERVAL = 2;
    private static final int IDLE_SCAN_INTERVAL = 10;
    /** With no player this close (blocks) the room is idle and scanned rarely. */
    private static final double WATCHED_DISTANCE = 32.0;
    /** The climate is written to disk again after it has changed this much, not every second. */
    private static final double SAVED_TOLERANCE = 1.0;
    /** Share of the way to its new place that a needle goes in one tick. */
    private static final float NEEDLE_SPEED = 0.12F;

    private final int phase;
    private final Ambient ambient = new Ambient();
    private double temperature = Double.NaN;
    private double vapour = Double.NaN;
    private double smoke;
    private double monoxide;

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

    /** The gauge that runs this room: this one, unless there is another in the same room that comes first. */
    public BathGaugeBlockEntity mainGauge() {
        BlockPos pos = scan == null ? null : scan.mainGauge();
        return pos == null || pos.equals(worldPosition) || level == null || !level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof BathGaugeBlockEntity main) ? this : main;
    }

    // ----------------------------------------------------------------------------------------------------------
    // Climate

    public void simulate(double realSeconds) {
        if (level == null) {
            return;
        }
        BathGaugeBlockEntity main = mainGauge();
        if (main != this) {
            if (!Double.isNaN(main.temperature)) {
                temperature = main.temperature;
                vapour = main.vapour;
                smoke = main.smoke;
                monoxide = main.monoxide;
            }
            return;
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
        double airExchange = BASE_AIR_EXCHANGE + (scan == null ? 0.0 : scan.vapourVentilation());
        double smokeExchange = BASE_SMOKE_EXCHANGE + (scan == null ? 0.0 : scan.smokeVentilation());
        if (leaky || scan == null) {
            conductance = conductance * 3.0 + 0.3;
            airExchange += LEAK_AIR_EXCHANGE;
            smokeExchange += LEAK_SMOKE_EXCHANGE;
        }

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
            link.accept(worldPosition, scan, temperature, !leaky, level.getGameTime());
            if (link.serves(worldPosition)) {
                warmed += link.collect((source.holds() - warmed) * capacity) / capacity;
                steam += link.vapour();
                smokeIn += link.smoke();
                monoxideIn += link.monoxide();
                airExchange += source.drying();
                link.clear();
            }
        }

        temperature = warmed;
        vapour += steam / volume - Math.min(1.0, airExchange * dt) * (vapour - outsideVapour);
        vapour = Mth.clamp(vapour, 0.0, Climate.saturation(temperature)); // the rest condenses on the walls
        double aired = Math.min(1.0, smokeExchange * dt);
        smoke = Mth.clamp(smoke + smokeIn * Climate.REFERENCE_VOLUME / volume - aired * smoke, 0.0, 100.0);
        monoxide = Mth.clamp(monoxide + monoxideIn * Climate.REFERENCE_VOLUME / volume - aired * monoxide, 0.0, 100.0);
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
        List<ServerPlayer> players = level.players();
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer player = players.get(i);
            if (player.getX() >= bounds.minX && player.getX() < bounds.maxX && player.getZ() >= bounds.minZ && player.getZ() < bounds.maxZ
                    && player.isAlive() && !player.isSpectator() && isInside(player)) {
                BathSessionTracker.visit(player, this);
            }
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
        GaugeReading now = GaugeReading.of(temperature(), humidity(), smoke, monoxide);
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

    /** Where a needle stands: 0 is the temperature, 1 the humidity. */
    public float needle(int which, float partialTick) {
        return Mth.lerp(partialTick, oldNeedles[which], needles[which]);
    }

    public int comparatorSignal() {
        return Double.isNaN(temperature) ? 0 : Mth.clamp((int) Math.round(temperature / 8.0), 0, 15);
    }

    // ----------------------------------------------------------------------------------------------------------
    // Report

    /** The temperature the closed room comes to with all its stoves and appliances at full power, °C. */
    public double settles() {
        if (scan == null || level == null) {
            return temperature();
        }
        double outside = ambient.temperature(level, worldPosition);
        double low = outside;
        double high = Math.max(outside, 500.0);
        while (high - low > 0.1) {
            double middle = (low + high) / 2.0;
            double balance = -scan.conductance() * (middle - outside);
            for (BlockPos pos : sourcePositions()) {
                HeatSource source = source(pos);
                if (source != null && middle < source.holds()) {
                    balance += source.output(middle);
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

    public void sendReport(ServerPlayer player) {
        if (scan == null || seconds == 0) {
            rescan();
            simulate(0.0);
            reassess();
        }
        player.sendSystemMessage(Component.translatable("bathhouse.report.header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

        if (scan == null) {
            player.sendSystemMessage(Component.translatable("bathhouse.report.no_room", BathConfig.MAX_ROOM_VOLUME.get())
                    .withStyle(ChatFormatting.RED));
            return;
        }

        MutableComponent room = Component.translatable("bathhouse.report.room", scan.volume()).withStyle(ChatFormatting.GRAY);
        for (WallMaterial material : WallMaterial.values()) {
            if (scan.faces(material) > 0) {
                room.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
                room.append(Component.translatable("bathhouse.report.material", Component.translatable(material.translationKey()),
                        BathClassifier.fmt(scan.fraction(material) * 100.0)).withStyle(ChatFormatting.GRAY));
            }
        }
        if (!scan.draftFlues().isEmpty()) {
            room.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
            room.append(Component.translatable("bathhouse.report.flues", scan.draftFlues().size()).withStyle(ChatFormatting.GRAY));
        }
        if (!scan.openVents().isEmpty() || !scan.closedVents().isEmpty()) {
            room.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
            room.append(Component.translatable("bathhouse.report.vents", scan.openVents().size(),
                    scan.openVents().size() + scan.closedVents().size()).withStyle(ChatFormatting.GRAY));
        }
        player.sendSystemMessage(room);

        player.sendSystemMessage(Component.translatable("bathhouse.report.climate",
                        BathClassifier.fmt(temperature()), BathClassifier.fmt(humidity()), BathClassifier.fmt(smoke),
                        BathClassifier.fmt(level == null ? 0 : ambient.temperature(level, worldPosition)))
                .withStyle(ChatFormatting.WHITE));
        if (monoxide >= 1.0) {
            player.sendSystemMessage(Component.translatable(monoxide >= GaugeReading.FUMES ? "bathhouse.report.fumes_danger" : "bathhouse.report.fumes",
                    BathClassifier.fmt(monoxide)).withStyle(monoxide >= GaugeReading.FUMES ? ChatFormatting.RED : ChatFormatting.GRAY));
        }

        if (sources.isEmpty()) {
            player.sendSystemMessage(Component.translatable("bathhouse.report.no_appliances").withStyle(ChatFormatting.YELLOW));
        }
        for (BlockPos pos : sourcePositions()) {
            HeatSource source = source(pos);
            if (source != null) {
                player.sendSystemMessage(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY).append(describe(source, scan)));
            }
        }

        BathType aim = assessment.type() != null ? assessment.type() : assessment.closest();
        if (!sources.isEmpty() && aim != null) {
            double settles = settles();
            if (settles < aim.minTemperature()) {
                boolean choked = sources.stream().anyMatch(info -> info.woodFired() && !info.ashPit());
                player.sendSystemMessage(Component.translatable(choked ? "bathhouse.report.weak_draft" : "bathhouse.report.weak_stove",
                        BathClassifier.fmt(settles), aim.minTemperature()).withStyle(ChatFormatting.YELLOW));
            } else if (temperature() < aim.minTemperature()) {
                player.sendSystemMessage(Component.translatable("bathhouse.report.settles", BathClassifier.fmt(settles))
                        .withStyle(ChatFormatting.GRAY));
            }
        }

        player.sendSystemMessage(Component.translatable("bathhouse.report.variant",
                        Component.translatable(variant.translationKey()).withStyle(variant.color()),
                        Component.translatable(variant.translationKey() + ".hint"))
                .withStyle(ChatFormatting.GRAY));

        BathType type = assessment.type();
        if (type != null) {
            player.sendSystemMessage(Component.translatable("bathhouse.report.ready",
                            Component.translatable(type.translationKey()).withStyle(type.color()),
                            Component.translatable(variant.translationKey()).withStyle(variant.color()))
                    .withStyle(ChatFormatting.GREEN));
            List<BathQuality.Criterion> criteria = bathCriteria(type);
            player.sendSystemMessage(Component.translatable("bathhouse.report.bath_quality").withStyle(ChatFormatting.GRAY)
                    .append(BathQuality.line(criteria, variant)));
            player.sendSystemMessage(Component.translatable("bathhouse.report.session_hint." + type.id(),
                    Math.round(type.idealMinTemperature()), Math.round(type.idealMaxTemperature()),
                    Math.round(type.idealMinHumidity()), Math.round(type.idealMaxHumidity())).withStyle(ChatFormatting.DARK_GRAY));
            BathSessionTracker.Session session = BathSessionTracker.active(player);
            if (session != null && session.type() == type) {
                player.sendSystemMessage(Component.translatable("bathhouse.report.session").withStyle(ChatFormatting.GRAY)
                        .append(BathQuality.line(session.criteria(), SmokeVariant.WHITE)));
            }
            player.sendSystemMessage(Component.translatable("bathhouse.report.stay", BathConfig.SESSION_SECONDS.get(),
                    BathRewards.describeParts(type, variant)).withStyle(ChatFormatting.DARK_GREEN));
        } else {
            BathType closest = assessment.closest();
            player.sendSystemMessage(closest == null
                    ? Component.translatable("bathhouse.report.not_ready").withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("bathhouse.report.closest",
                    Component.translatable(closest.translationKey()).withStyle(closest.color())).withStyle(ChatFormatting.YELLOW));
            for (Component problem : assessment.problems()) {
                player.sendSystemMessage(Component.literal("   ✘ ").withStyle(ChatFormatting.RED).append(problem.copy().withStyle(ChatFormatting.GRAY)));
            }
            if (closest != null && BathConfig.FAILED_STEAM_DEBUFFS.get() && BathSessionTracker.isFailedAttempt(assessment, this)) {
                int parts = BathRewards.penaltyParts(assessment.problemCount());
                player.sendSystemMessage(Component.translatable("bathhouse.report.fail_warning",
                        BathConfig.FAILED_STEAM_SECONDS.get(), Component.translatable(closest.translationKey()), parts)
                        .withStyle(ChatFormatting.RED));
            }
        }
    }

    private static Component describe(HeatSource source, @Nullable RoomScan room) {
        SourceInfo info = source.info(room);
        if (info.kind() != SourceInfo.Kind.STOVE || info.firebox() == null) {
            String key = info.kind() == SourceInfo.Kind.STEAM_GENERATOR ? "block.bathhouse.steam_generator" : "block.bathhouse.warm_lounger";
            MutableComponent line = Component.translatable(key).withStyle(ChatFormatting.GOLD);
            if (info.running()) {
                line.append(Component.literal(" — ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(Component.translatable("bathhouse.report.running").withStyle(ChatFormatting.GREEN));
            }
            return line;
        }
        MutableComponent line = Component.translatable(info.firebox().translationKey()).withStyle(ChatFormatting.GOLD);
        if (info.chamber() != ChamberType.NONE) {
            line.append(Component.literal(" + ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable(info.chamber().translationKey()).withStyle(ChatFormatting.GOLD));
        }
        line.append(Component.literal(" — ").withStyle(ChatFormatting.DARK_GRAY));
        MutableComponent parts = Component.empty();
        if (info.woodFired()) {
            parts.append(mark(info.ashPit(), "bathhouse.report.part.ash_pit")).append(" ");
            parts.append(mark(info.chimney(), "bathhouse.report.part.chimney")).append(" ");
        }
        if (info.chamber().hasStones()) {
            parts.append(Component.translatable("bathhouse.stove.stones", info.stones(), info.stoneCapacity(),
                    Component.translatable(StoneQuality.translationKey(info.stoneQuality()))).withStyle(ChatFormatting.GRAY)).append(" ");
        }
        if (info.cladding() > 0) {
            parts.append(Component.translatable("bathhouse.stove.cladding", info.cladding()).withStyle(ChatFormatting.GRAY)).append(" ");
        }
        if (source instanceof StoveBlockEntity stove) {
            double core = stove.coreTemperature();
            parts.append(Component.translatable("bathhouse.appliance.core", Double.isNaN(core) ? "?" : BathClassifier.fmt(core))
                    .withStyle(ChatFormatting.GRAY));
        }
        if (info.running()) {
            parts.append(Component.literal(", ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("bathhouse.report.running").withStyle(ChatFormatting.GREEN));
        }
        if (info.smoky()) {
            parts.append(Component.literal(", ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("bathhouse.report.smoky").withStyle(ChatFormatting.DARK_GRAY));
        }
        return line.append(parts);
    }

    private static Component mark(boolean ok, String key) {
        return Component.literal(ok ? "✔" : "✘").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED)
                .append(Component.translatable(key).withStyle(ChatFormatting.GRAY));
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
    }

    private static double load(CompoundTag tag, String key, double min, double max, double otherwise) {
        double value = tag.contains(key, Tag.TAG_DOUBLE) ? tag.getDouble(key) : Double.NaN;
        return Double.isFinite(value) ? Mth.clamp(value, min, max) : otherwise;
    }
}
