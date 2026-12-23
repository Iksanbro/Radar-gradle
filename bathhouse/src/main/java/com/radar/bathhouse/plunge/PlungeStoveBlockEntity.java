package com.radar.bathhouse.plunge;

import com.radar.bathhouse.registry.ModBlockEntities;
import com.radar.bathhouse.stove.FuelBin;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/** Fuel of a plunge stove. The thermometer opens the damper just as far as the water needs, and that is how fast the fuel burns. */
public class PlungeStoveBlockEntity extends BlockEntity {
    public static final int MAX_FUEL = 12000;
    private static final int DEMAND_WINDOW = 40;
    private static final long NEVER = Long.MIN_VALUE / 2;
    /** The fuel is written to disk again after this much has burnt, not every second. */
    private static final int SAVED_FUEL_TOLERANCE = 600;

    private final int phase;
    private final FuelBin fuel = new FuelBin(MAX_FUEL, this::setChanged);
    private int savedFuel;
    private long lastDemand = NEVER;
    /** How far the damper is open, 0..1. */
    private double open = 1.0;
    /** Fuel that has burnt but does not make a whole tick yet. */
    private double burnt;

    public PlungeStoveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLUNGE_STOVE.get(), pos, state);
        this.phase = Math.floorMod(pos.hashCode(), 20);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PlungeStoveBlockEntity stove) {
        if (stove.lastDemand == NEVER && state.getValue(PlungeStoveBlock.LIT)) {
            stove.lastDemand = level.getGameTime(); // it was burning when the world was saved
        }
        if ((level.getGameTime() + stove.phase) % 20 == 0) {
            stove.burnSecond();
        }
    }

    public void burnSecond() {
        boolean burning = isBurning();
        if (burning) {
            burnt += 20.0 * open;
            fuel.burn((int) burnt);
            burnt -= (int) burnt;
            if (fuel.isEmpty() || Math.abs(savedFuel - fuel.ticks()) >= SAVED_FUEL_TOLERANCE) {
                savedFuel = fuel.ticks();
                setChanged();
            }
        }
        if (level != null && getBlockState().getValue(PlungeStoveBlock.LIT) != burning) {
            level.setBlock(worldPosition, getBlockState().setValue(PlungeStoveBlock.LIT, burning), Block.UPDATE_ALL);
        }
    }

    /** The thermometer wants this share of the stove's heat this second. */
    public void demand(long gameTime, double share) {
        lastDemand = gameTime;
        open = share;
    }

    public boolean isBurning() {
        return !fuel.isEmpty() && level != null && level.getGameTime() - lastDemand <= DEMAND_WINDOW;
    }

    public void addFuel(ItemStack stack, Player player, InteractionHand hand) {
        if (level == null || FuelBin.burnTicks(stack) <= 0) {
            return;
        }
        if (fuel.load(stack, player, hand) == 0) {
            player.displayClientMessage(Component.translatable("bathhouse.appliance.fuel_full").withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        level.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 1.0F);
        player.displayClientMessage(statusLine(), true);
    }

    /** The stove is taken down: charcoal is all that is left of its fuel. */
    public void dropContents(Level level, BlockPos pos) {
        fuel.drop(level, pos);
    }

    public Component statusLine() {
        MutableComponent line = Component.translatable("block.bathhouse.plunge_stove").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
        line.append(!fuel.isEmpty()
                ? Component.translatable("bathhouse.appliance.fuel", StringUtil.formatTickDuration(lasts(), 20f))
                : Component.translatable("bathhouse.appliance.no_fuel").withStyle(ChatFormatting.RED));
        if (!fuel.isEmpty() && !isBurning()) {
            line.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("bathhouse.plunge.stove_idle").withStyle(ChatFormatting.GRAY));
        }
        return line;
    }

    /** How long the fuel will last with the damper open as it is now, ticks. */
    private int lasts() {
        return (int) (fuel.ticks() / (isBurning() ? Math.max(0.05, open) : 1.0));
    }

    public int fuel() {
        return fuel.ticks();
    }

    public void setFuel(int ticks) {
        fuel.set(ticks);
        setChanged();
    }

    public IItemHandler fuelHandler() {
        return fuel;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Fuel", fuel.ticks());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel.set(tag.getInt("Fuel"));
    }
}
