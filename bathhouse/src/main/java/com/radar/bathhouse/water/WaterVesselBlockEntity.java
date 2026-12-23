package com.radar.bathhouse.water;

import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.block.WaterTank;
import com.radar.bathhouse.climate.Ambient;
import com.radar.bathhouse.climate.Rooms;
import com.radar.bathhouse.item.BathBroomItem;
import com.radar.bathhouse.registry.ModBlockEntities;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The water in a barrel or basin: how much there is, how warm it is, and the broom soaking in it. */
public class WaterVesselBlockEntity extends BlockEntity {
    /** From here on water counts as hot, °C. Slightly cooler water stays hot until it has clearly cooled down. */
    public static final double HOT = 40.0;
    private static final double STILL_HOT = 37.0;
    /** Water from the stove's tank, °C. */
    public static final double TANK_WATER = 80.0;
    /** Seconds a broom has to soak. */
    public static final int SOAK_SECONDS = 60;
    public static final int SOAK_SECONDS_HOT = 20;
    /** A drift of so many degrees is worth saving. */
    private static final double SAVED_TOLERANCE = 2.0;
    /** The leaves need some water around them, mB. */
    private static final int SOAK_WATER = 125;

    private final int phase;
    private final WaterTank tank = new WaterTank(type().capacity(), this::waterChanged);
    private final Ambient ambient = new Ambient();
    private double temperature = Double.NaN;
    private double savedTemperature;
    /** Temperature of the water being poured in, if it is not simply cold. */
    private double pouring = Double.NaN;
    private int amount;
    private ItemStack broom = ItemStack.EMPTY;
    /** 0 dry .. 1 soaked through. */
    private double soaked;

    public WaterVesselBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WATER_VESSEL.get(), pos, state);
        this.phase = Math.floorMod(pos.hashCode(), 20);
    }

    public VesselType type() {
        return getBlockState().getBlock() instanceof WaterVesselBlock block ? block.type() : VesselType.WOODEN_BASIN;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WaterVesselBlockEntity vessel) {
        if ((level.getGameTime() + vessel.phase) % 20 == 0) {
            vessel.advanceSecond();
        }
    }

    public void advanceSecond() {
        if (level == null || tank.isEmpty()) {
            return;
        }
        double around = Rooms.temperature(level, worldPosition, ambient);
        temperature += (around - temperature) * type().exchange() * BathConfig.SIMULATION_SPEED.get();
        if (Math.abs(temperature - savedTemperature) >= SAVED_TOLERANCE) {
            savedTemperature = temperature;
            level.blockEntityChanged(worldPosition);
        }
        if (!broom.isEmpty() && soaked < 1.0 && tank.getFluidAmount() >= SOAK_WATER) {
            soaked = Math.min(1.0, soaked + 1.0 / (isHot() ? SOAK_SECONDS_HOT : SOAK_SECONDS));
            level.blockEntityChanged(worldPosition);
            if (soaked >= 1.0 && level instanceof ServerLevel serverLevel) {
                serverLevel.playSound(null, worldPosition, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
                serverLevel.sendParticles(ParticleTypes.SPLASH, worldPosition.getX() + 0.5, worldPosition.getY() + (type().low() ? 0.4 : 1.0),
                        worldPosition.getZ() + 0.5, 8, 0.2, 0.05, 0.2, 0.05);
            }
        }
        updateBlockState();
    }

    // ------------------------------------------------------------------------------------------------ water

    /** Water came in or went out: what came in mixes with what was there. */
    private void waterChanged() {
        int now = tank.getFluidAmount();
        if (now > amount) {
            double incoming = Double.isNaN(pouring) ? coldWater() : pouring;
            temperature = amount == 0 || Double.isNaN(temperature) ? incoming : (temperature * amount + incoming * (now - amount)) / now;
        }
        amount = now;
        savedTemperature = temperature;
        setChanged();
        updateBlockState();
    }

    private double coldWater() {
        return level == null ? 10.0 : Mth.clamp(ambient.temperature(level, worldPosition), 4.0, 15.0);
    }

    public WaterTank tank() {
        return tank;
    }

    public int waterAmount() {
        return tank.getFluidAmount();
    }

    /** Pours water in and returns whether all of it fitted. */
    public boolean pourIn(int millibuckets, boolean hot) {
        if (tank.getSpace() < millibuckets) {
            return false;
        }
        pouring = hot ? TANK_WATER : Double.NaN;
        tank.fill(new FluidStack(Fluids.WATER, millibuckets), IFluidHandler.FluidAction.EXECUTE);
        pouring = Double.NaN;
        return true;
    }

    public boolean drawOut(int millibuckets) {
        if (tank.getFluidAmount() < millibuckets) {
            return false;
        }
        tank.drain(millibuckets, IFluidHandler.FluidAction.EXECUTE);
        return true;
    }

    /** °C; NaN without water. */
    public double temperature() {
        return tank.isEmpty() ? Double.NaN : temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
        updateBlockState();
    }

    public boolean isHot() {
        return !tank.isEmpty() && temperature >= (getBlockState().getValue(WaterVesselBlock.HOT) ? STILL_HOT : HOT);
    }

    // ------------------------------------------------------------------------------------------------ broom

    public ItemStack broom() {
        return broom;
    }

    public double soaked() {
        return soaked;
    }

    /** Puts a broom in; one that is still wet needs less time. */
    public void putBroom(ItemStack stack) {
        broom = stack;
        soaked = (double) BathBroomItem.soaked(stack) / BathBroomItem.SOAKED_USES;
        setChanged();
        updateBlockState();
    }

    /** Takes the broom out, as wet as it has become. */
    public ItemStack takeBroom() {
        ItemStack taken = removeBroom();
        setChanged();
        updateBlockState();
        return taken;
    }

    /** The same for a vessel that is being broken: it must not touch the block any more. */
    ItemStack removeBroom() {
        ItemStack taken = broom;
        if (!taken.isEmpty()) {
            BathBroomItem.setSoaked(taken, (int) Math.floor(soaked * BathBroomItem.SOAKED_USES + 1e-6));
        }
        broom = ItemStack.EMPTY;
        soaked = 0.0;
        return taken;
    }

    // ------------------------------------------------------------------------------------------------ showing it

    private void updateBlockState() {
        if (level == null || level.isClientSide || isRemoved()) {
            return;
        }
        BlockState state = getBlockState();
        int marks = WaterVesselBlock.FULL;
        BlockState shown = state.setValue(WaterVesselBlock.WATER, tank.isEmpty() ? 0 : Mth.clamp(Mth.ceil((float) marks * amount / type().capacity()), 1, marks))
                .setValue(WaterVesselBlock.BROOM, !broom.isEmpty())
                .setValue(WaterVesselBlock.HOT, isHot());
        if (shown != state) {
            level.setBlock(worldPosition, shown, Block.UPDATE_CLIENTS);
        }
    }

    public int comparatorSignal() {
        return tank.isEmpty() ? 0 : Mth.clamp(Mth.ceil(15.0F * tank.getFluidAmount() / type().capacity()), 1, 15);
    }

    public Component statusLine() {
        MutableComponent line = Component.translatable(type().translationKey()).withStyle(ChatFormatting.GOLD)
                .append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
        if (tank.isEmpty()) {
            line.append(Component.translatable("bathhouse.vessel.empty").withStyle(ChatFormatting.YELLOW));
        } else {
            line.append(Component.translatable("bathhouse.vessel.water", String.format(Locale.ROOT, "%.1f", tank.getFluidAmount() / 1000.0),
                    type().capacity() / 1000, Math.round(temperature)).withStyle(isHot() ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        }
        if (!broom.isEmpty()) {
            line.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
            line.append(soaked >= 1.0
                    ? Component.translatable("bathhouse.vessel.soaked").withStyle(ChatFormatting.GREEN)
                    : tank.getFluidAmount() < SOAK_WATER
                    ? Component.translatable("bathhouse.vessel.no_water").withStyle(ChatFormatting.RED)
                    : Component.translatable("bathhouse.vessel.soaking", (int) (soaked * 100)).withStyle(ChatFormatting.WHITE));
        }
        return line;
    }

    // ------------------------------------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
        if (!Double.isNaN(temperature)) {
            tag.putDouble("Temperature", temperature);
        }
        if (!broom.isEmpty()) {
            tag.put("Broom", broom.save(registries));
            tag.putDouble("Soaked", soaked);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("Tank"));
        amount = tank.getFluidAmount();
        double saved = tag.contains("Temperature", Tag.TAG_DOUBLE) ? tag.getDouble("Temperature") : Double.NaN;
        temperature = Double.isFinite(saved) ? Mth.clamp(saved, -50.0, 200.0) : 10.0;
        savedTemperature = temperature;
        broom = tag.contains("Broom", Tag.TAG_COMPOUND) ? ItemStack.parseOptional(registries, tag.getCompound("Broom")) : ItemStack.EMPTY;
        double savedSoak = tag.getDouble("Soaked");
        soaked = Double.isFinite(savedSoak) ? Mth.clamp(savedSoak, 0.0, 1.0) : 0.0;
    }
}
