package com.radar.bathhouse.block;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.climate.Ambient;
import com.radar.bathhouse.climate.HeatSource;
import com.radar.bathhouse.climate.RoomLink;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.SourceInfo;
import com.radar.bathhouse.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Steam generator and warm lounger: redstone-powered, hand heat and steam to the room's gauge. */
public class ApplianceBlockEntity extends BlockEntity implements HeatSource {
    public static final int TANK_CAPACITY = 8000;
    /** Grams of vapour per millibucket of water. */
    public static final double GRAMS_PER_MB = 2.0;
    /** Written to disk again after the core has changed this much, not every second. */
    private static final double SAVED_CORE_TOLERANCE = 2.0;

    private final int phase;
    private final RoomLink link = new RoomLink();
    private final Ambient ambient = new Ambient();
    private final WaterTank tank = new WaterTank(TANK_CAPACITY, this::setChanged);
    private double core = Double.NaN;
    private double savedCore = Double.NaN;
    private boolean running;

    public ApplianceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.APPLIANCE.get(), pos, state);
        this.phase = Math.floorMod(pos.hashCode(), 20);
    }

    public ApplianceType type() {
        return getBlockState().getBlock() instanceof ApplianceBlock block ? block.type() : ApplianceType.STEAM_GENERATOR;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ApplianceBlockEntity be) {
        if ((level.getGameTime() + be.phase) % 20 == 0) {
            be.advanceSecond();
        }
    }

    public void advanceSecond() {
        if (level == null) {
            return;
        }
        ApplianceType type = type();
        double dt = BathConfig.SIMULATION_SPEED.get();
        boolean linked = isLinked();
        double environment = linked ? link.roomTemperature() : ambient.temperature(level, worldPosition);
        if (Double.isNaN(core)) {
            core = environment;
        }
        core += link.takeBack() / type.mass();
        double fraction = level.getBestNeighborSignal(worldPosition) / 15.0;
        double steam = 0.0;
        if (type == ApplianceType.STEAM_GENERATOR && fraction > 0) {
            steam = type.steamRate() * fraction * dt;
            if (!tank.boilOff(steam / GRAMS_PER_MB)) {
                fraction = 0.0; // dry: it switches off
                steam = 0.0;
            }
        }
        double power = core >= type.maxCore() ? 0.0 : type.power() * fraction;
        double toRoom = type.transfer() * (core - environment);
        core += (power - toRoom) * dt / type.mass();
        if (linked) {
            link.give(toRoom * dt, steam, 0.0, 0.0);
        } else {
            link.clear();
        }
        running = fraction > 0;
        BlockState state = getBlockState();
        if (state.getValue(ApplianceBlock.LIT) != running) {
            level.setBlock(worldPosition, state.setValue(ApplianceBlock.LIT, running), Block.UPDATE_ALL);
        }
        if (!(Math.abs(core - savedCore) < SAVED_CORE_TOLERANCE)) {
            savedCore = core;
            setChanged();
        }
    }

    @Override
    public RoomLink link() {
        return link;
    }

    @Override
    public double holds() {
        return type().holds();
    }

    @Override
    public double output(double roomTemperature) {
        return Math.min(type().power(), type().transfer() * (type().maxCore() - roomTemperature));
    }

    public boolean isLinked() {
        return level != null && link.isActive(level.getGameTime());
    }

    @Override
    public SourceInfo info(@Nullable RoomScan room) {
        return SourceInfo.appliance(type().kind(), running);
    }

    public Component statusLine() {
        ApplianceType type = type();
        MutableComponent line = Component.translatable(type.translationKey()).withStyle(ChatFormatting.GOLD)
                .append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
        int signal = level == null ? 0 : level.getBestNeighborSignal(worldPosition);
        if (type == ApplianceType.STEAM_GENERATOR) {
            line.append(Component.translatable("bathhouse.appliance.water",
                    String.format(java.util.Locale.ROOT, "%.1f", tank.getFluidAmount() / 1000.0), TANK_CAPACITY / 1000));
            line.append(" · ");
            if (tank.isEmpty()) {
                line.append(Component.translatable("bathhouse.appliance.no_water").withStyle(ChatFormatting.RED));
                line.append(" · ");
            }
        } else {
            line.append(Component.translatable("bathhouse.appliance.core", Math.round(Double.isNaN(core) ? 0 : core)));
            line.append(" · ");
        }
        line.append(signal > 0
                ? Component.translatable("bathhouse.appliance.power", Math.round(signal * 100 / 15.0))
                : Component.translatable("bathhouse.appliance.no_power").withStyle(ChatFormatting.RED));
        line.append(" · ");
        line.append(isLinked()
                ? Component.translatable("bathhouse.appliance.linked").withStyle(ChatFormatting.GREEN)
                : Component.translatable("bathhouse.appliance.unlinked").withStyle(ChatFormatting.DARK_GRAY));
        return line;
    }

    public boolean running() {
        return running;
    }

    public double coreTemperature() {
        return !Double.isNaN(core) ? core : isLinked() ? link.roomTemperature() : level == null ? 15.0 : ambient.temperature(level, worldPosition);
    }

    public WaterTank tank() {
        return tank;
    }

    @Nullable
    public WaterTank waterHandler() {
        return type() == ApplianceType.STEAM_GENERATOR ? tank : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!Double.isNaN(core)) {
            tag.putDouble("Core", core);
        }
        if (!tank.isEmpty()) {
            tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        double saved = tag.contains("Core", Tag.TAG_DOUBLE) ? tag.getDouble("Core") : Double.NaN;
        core = Double.isFinite(saved) ? Mth.clamp(saved, -50.0, 1000.0) : Double.NaN;
        if (tag.contains("Tank")) {
            tank.readFromNBT(registries, tag.getCompound("Tank"));
        }
    }
}
