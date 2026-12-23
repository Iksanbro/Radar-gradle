package com.radar.bathhouse.plunge;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.climate.Ambient;
import com.radar.bathhouse.climate.BathClassifier;
import com.radar.bathhouse.climate.Climate;
import com.radar.bathhouse.registry.ModBlockEntities;
import java.util.Map;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Controller of a plunge basin: finds it, keeps the temperature of its water or shavings, drives stoves and chillers. */
public class PlungeControllerBlockEntity extends BlockEntity {
    /** Plunge stove output, kW, scaled by how many faces touch the basin. */
    public static final double STOVE_POWER = 16.0;
    public static final double CHILLER_POWER = 8.0;
    /** Colder than this, water rises to the top and freezes there; below the ice it is always 4 °C. */
    public static final double MIN_WATER_TEMPERATURE = 4.0;
    /** A chiller switches itself off here. */
    public static final double CHILLED = 5.0;
    /** The damper shuts at the upper end of the ideal range and opens again when the water has cooled by this much. */
    private static final double DAMPER_SPAN = 1.0;
    /** Above this the basin visibly steams. */
    private static final double STEAM_THRESHOLD = 30.0;

    private static final int SCAN_INTERVAL = 2;
    private static final int IDLE_SCAN_INTERVAL = 10;
    /** With no player this close (blocks) the plunge is idle: scanned rarely, and no steam to look at. */
    private static final double WATCHED_DISTANCE = 32.0;
    /** The temperature is written to disk again after it has changed this much, not every second. */
    private static final double SAVED_TOLERANCE = 0.5;

    private final int phase;
    private final Ambient ambient = new Ambient();
    private double temperature = Double.NaN;
    private double savedTemperature = Double.NaN;
    private boolean herbs;
    @Nullable
    private PlungeScan scan;
    /** The basin under which the plunge is known to {@link PlungeRegistry}, or null. */
    @Nullable
    private AABB registered;
    @Nullable
    private PlungeKind kind;
    @Nullable
    private Component problem;
    private boolean damperShut;
    private int seconds;

    public PlungeControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLUNGE.get(), pos, state);
        this.phase = Math.floorMod(pos.hashCode(), 20);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PlungeControllerBlockEntity plunge) {
        if ((level.getGameTime() + plunge.phase) % 20 == 0) {
            plunge.secondTick(level);
        }
    }

    private void secondTick(Level level) {
        boolean watched = level.hasNearbyAlivePlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                WATCHED_DISTANCE);
        if (seconds % (watched ? SCAN_INTERVAL : IDLE_SCAN_INTERVAL) == 0) {
            rescan();
        }
        seconds++;
        simulate(1.0);
        showTemperature(level);
        if (watched && level instanceof ServerLevel serverLevel && kind != null && kind.heated() && temperature >= STEAM_THRESHOLD
                && scan != null && scan.bounds() != null) {
            AABB box = scan.bounds();
            serverLevel.sendParticles(ParticleTypes.WHITE_SMOKE, box.getCenter().x, box.maxY - 0.1, box.getCenter().z,
                    3, box.getXsize() * 0.3, 0.05, box.getZsize() * 0.3, 0.01);
        }
        if (!(Math.abs(temperature - savedTemperature) < SAVED_TOLERANCE)) {
            savedTemperature = temperature;
            setChanged();
        }
    }

    private void showTemperature(Level level) {
        BlockState state = getBlockState();
        int shown = state.getValue(PlungeThermometerBlock.HEAT);
        int heat = Climate.needle(shown, 7, temperature(), PlungeThermometerBlock.DEGREES_PER_MARK);
        if (heat != shown) {
            level.setBlock(worldPosition, state.setValue(PlungeThermometerBlock.HEAT, heat), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    public void rescan() {
        if (level == null) {
            return;
        }
        scan = PlungeScanner.scan(level, worldPosition, getBlockState().getValue(PlungeThermometerBlock.FACING),
                BathConfig.MAX_PLUNGE_VOLUME.get());
        classify();
        boolean active = kind != null;
        register(active ? scan.bounds() : null);
        BlockState state = getBlockState();
        if (state.getValue(PlungeThermometerBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(PlungeThermometerBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
    }

    private void register(@Nullable AABB basin) {
        if (level == null || Objects.equals(basin, registered)) {
            return;
        }
        if (registered != null) {
            PlungeRegistry.unregister(this, level, registered);
        }
        if (basin != null) {
            PlungeRegistry.register(this, level, basin);
        }
        registered = basin;
    }

    private void classify() {
        kind = null;
        problem = null;
        if (scan == null || !scan.valid()) {
            problem = scan == null ? Component.translatable("bathhouse.plunge.problem.no_basin") : scan.problem();
            return;
        }
        int medium = scan.water() + scan.sawdust();
        if (medium == 0) {
            problem = Component.translatable("bathhouse.plunge.problem.empty");
        } else if (scan.water() > 0 && scan.sawdust() > 0) {
            problem = Component.translatable("bathhouse.plunge.problem.mixed");
        } else if (medium * 2 < scan.volume()) {
            problem = Component.translatable("bathhouse.plunge.problem.half_empty", medium, scan.volume());
        } else if (scan.volume() < 2) {
            problem = Component.translatable("bathhouse.plunge.problem.too_small");
        } else if (scan.sawdust() > 0) {
            if (scan.stoves().isEmpty()) {
                problem = Component.translatable("bathhouse.plunge.problem.sawdust_needs_stove");
            } else {
                kind = PlungeKind.SAWDUST;
            }
        } else if (scan.stoves().isEmpty()) {
            kind = PlungeKind.COLD;
        } else if (scan.benches() == 0) {
            problem = Component.translatable("bathhouse.plunge.problem.no_bench");
        } else {
            kind = PlungeKind.HOT;
        }
    }

    public void simulate(double realSeconds) {
        if (level == null) {
            return;
        }
        double dt = realSeconds * BathConfig.SIMULATION_SPEED.get();
        double outside = ambient.temperature(level, worldPosition);
        if (Double.isNaN(temperature)) {
            temperature = outside;
        }
        if (scan == null || !scan.valid() || scan.water() + scan.sawdust() == 0) {
            temperature += Math.min(1.0, 0.05 * dt) * (outside - temperature);
            return;
        }
        double heat = 0.0;
        if (wantsHeat()) {
            for (Map.Entry<BlockPos, Integer> entry : scan.stoves().entrySet()) {
                if (level.getBlockEntity(entry.getKey()) instanceof PlungeStoveBlockEntity stove) {
                    stove.demand(level.getGameTime());
                    if (stove.isBurning()) {
                        heat += stovePower(entry.getValue());
                    }
                }
            }
        }
        double cold = temperature > CHILLED ? chillerPower() : 0.0;
        double next = scan.advance(temperature, outside, heat - cold, dt);
        if (heat > 0.0 && kind != null) {
            next = Math.min(next, Math.max(temperature, kind.idealMax())); // the damper shuts in time
        }
        if (cold > 0.0) {
            next = Math.max(next, CHILLED);
        }
        temperature = scan.sawdust() == 0 ? Math.max(MIN_WATER_TEMPERATURE, next) : next;
    }

    private boolean wantsHeat() {
        if (kind == null || !kind.heated()) {
            return false;
        }
        if (temperature >= kind.idealMax()) {
            damperShut = true;
        } else if (temperature <= kind.idealMax() - DAMPER_SPAN) {
            damperShut = false;
        }
        return !damperShut;
    }

    /** Heat of one stove, kW: a stove in the wall touches the water with one side, one inside the basin with most of them. */
    private static double stovePower(int sides) {
        return STOVE_POWER * Math.min(1.0, 0.25 + 0.25 * sides);
    }

    private double chillerPower() {
        double power = 0.0;
        if (scan != null && level != null) {
            for (BlockPos chiller : scan.chillers()) {
                power += CHILLER_POWER * level.getBestNeighborSignal(chiller) / 15.0;
            }
        }
        return power;
    }

    /** Where the temperature is heading, °C: with every stove burning, or with the chillers that have power. */
    public double settles() {
        if (scan == null || level == null) {
            return temperature();
        }
        double heat = 0.0;
        if (kind != null && kind.heated()) {
            for (int sides : scan.stoves().values()) {
                heat += stovePower(sides);
            }
        }
        return scan.settles(ambient.temperature(level, worldPosition), heat - chillerPower());
    }

    // ------------------------------------------------------------------------------------------- players

    /** Whether the player stands in this basin's water or shavings. */
    public boolean isInMedium(Player player) {
        if (scan == null || !scan.valid() || level == null) {
            return false;
        }
        BlockPos feet = player.blockPosition();
        if (!scan.contains(feet)) {
            return false;
        }
        return PlungeScanner.isMedium(level.getBlockState(feet)) || PlungeScanner.isMedium(level.getBlockState(feet.above()));
    }

    /** How deep the player is in the water or shavings, measured from the feet. */
    public double mediumDepth(Player player) {
        if (level == null) {
            return 0.0;
        }
        BlockPos.MutableBlockPos cursor = player.blockPosition().mutable();
        double top = player.getY();
        for (int i = 0; i < 4; i++) {
            BlockState state = level.getBlockState(cursor);
            FluidState fluid = state.getFluidState();
            if (state.getBlock() instanceof SawdustBlock) {
                top = cursor.getY() + 1.0;
            } else if (fluid.is(FluidTags.WATER)) {
                top = cursor.getY() + fluid.getHeight(level, cursor);
            } else {
                break;
            }
            cursor.move(0, 1, 0);
        }
        return top - player.getY();
    }

    /** Head under the water or in the shavings. */
    public boolean eyeInMedium(Player player) {
        if (level == null) {
            return false;
        }
        Vec3 eye = player.getEyePosition();
        BlockPos pos = BlockPos.containing(eye);
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof SawdustBlock) {
            return true;
        }
        FluidState fluid = state.getFluidState();
        return fluid.is(FluidTags.WATER) && eye.y < pos.getY() + fluid.getHeight(level, pos);
    }

    // ------------------------------------------------------------------------------------------- interaction

    public void chill(double energy) {
        temperature = temperature();
        double capacity = scan == null ? 20.0 : scan.capacity();
        temperature -= energy / capacity;
        if (scan == null || scan.sawdust() == 0) {
            temperature = Math.max(MIN_WATER_TEMPERATURE, temperature);
        }
        setChanged();
    }

    public Component statusLine() {
        MutableComponent line = Component.translatable("block.bathhouse.plunge_thermometer").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
        if (kind == null) {
            return line.append(problem == null ? Component.literal("?") : problem.copy().withStyle(ChatFormatting.RED));
        }
        double t = temperature();
        line.append(Component.translatable(kind.translationKey()).withStyle(ChatFormatting.AQUA))
                .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.translatable("bathhouse.plunge.temperature", Math.round(t), kind.minTemperature(), kind.maxTemperature())
                        .withStyle(kind.inRange(t) ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        if (herbs) {
            line.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("bathhouse.plunge.herbs").withStyle(ChatFormatting.GREEN));
        }
        return line;
    }

    public void sendReport(ServerPlayer player) {
        if (scan == null) {
            rescan();
        }
        player.sendSystemMessage(Component.translatable("bathhouse.plunge.report.header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (scan == null || !scan.valid()) {
            player.sendSystemMessage(Component.literal("✘ ").withStyle(ChatFormatting.RED)
                    .append(problem == null ? Component.literal("?") : problem.copy().withStyle(ChatFormatting.GRAY)));
            return;
        }
        player.sendSystemMessage(Component.translatable("bathhouse.plunge.report.basin", scan.volume(), scan.water(), scan.sawdust(),
                        scan.benches(), scan.stoves().size(), scan.chillers().size(),
                        BathClassifier.fmt(scan.insulatedFraction() * 100.0))
                .withStyle(ChatFormatting.GRAY));
        if (kind == null) {
            player.sendSystemMessage(Component.literal("✘ ").withStyle(ChatFormatting.RED)
                    .append(problem == null ? Component.literal("?") : problem.copy().withStyle(ChatFormatting.GRAY)));
            return;
        }
        player.sendSystemMessage(statusLine());
        double settles = settles();
        if (kind.heated() && settles < kind.minTemperature()) {
            player.sendSystemMessage(Component.translatable("bathhouse.plunge.report.weak_stove", BathClassifier.fmt(settles)).withStyle(ChatFormatting.YELLOW));
        } else if (!kind.heated() && settles > kind.maxTemperature()) {
            player.sendSystemMessage(Component.translatable("bathhouse.plunge.report.too_warm", BathClassifier.fmt(settles)).withStyle(ChatFormatting.YELLOW));
        }
        player.sendSystemMessage(Component.translatable("bathhouse.plunge.report.rules." + kind.id(),
                kind.idealMin(), kind.idealMax(), BathConfig.COLD_DIP_MIN_SECONDS.get(), BathConfig.COLD_DIP_MAX_SECONDS.get(),
                BathConfig.HOT_SOAK_SECONDS.get()).withStyle(ChatFormatting.DARK_GREEN));
    }

    // ------------------------------------------------------------------------------------------- accessors

    @Nullable
    public PlungeKind kind() {
        return kind;
    }

    @Nullable
    public PlungeScan scan() {
        return scan;
    }

    @Nullable
    public Component problem() {
        return problem;
    }

    public double temperature() {
        if (Double.isNaN(temperature)) {
            return level == null ? 15.0 : ambient.temperature(level, worldPosition);
        }
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
        setChanged();
    }

    public boolean hasHerbs() {
        return herbs;
    }

    public void setHerbs(boolean herbs) {
        this.herbs = herbs;
        setChanged();
    }

    @Override
    public void setRemoved() {
        register(null);
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!Double.isNaN(temperature)) {
            tag.putDouble("Temperature", temperature);
        }
        tag.putBoolean("Herbs", herbs);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        double saved = tag.contains("Temperature", Tag.TAG_DOUBLE) ? tag.getDouble("Temperature") : Double.NaN;
        temperature = Double.isFinite(saved) ? Mth.clamp(saved, -50.0, 100.0) : Double.NaN;
        herbs = tag.getBoolean("Herbs");
    }
}
