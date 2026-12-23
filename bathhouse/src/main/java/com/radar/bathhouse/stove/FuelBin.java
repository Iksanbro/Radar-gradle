package com.radar.bathhouse.stove;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The fuel in a firebox or a plunge stove, counted in ticks of burning. People load it by hand, hoppers through the
 * item handler.
 */
public final class FuelBin implements IItemHandler {
    /** A bath stove gets four times as much out of a piece of fuel as a furnace does. */
    public static final int EFFICIENCY = 4;
    /** What is left of the fuel when a stove is taken down: one charcoal for as long as a charcoal burns. */
    private static final int CHARCOAL_TICKS = 1600 * EFFICIENCY;

    private final int capacity;
    private final Runnable onChange;
    private int ticks;

    public FuelBin(int capacity, Runnable onChange) {
        this.capacity = capacity;
        this.onChange = onChange;
    }

    public static int burnTicks(ItemStack stack) {
        return stack.isEmpty() ? 0 : stack.getBurnTime(RecipeType.SMELTING) * EFFICIENCY;
    }

    public int ticks() {
        return ticks;
    }

    public boolean isEmpty() {
        return ticks <= 0;
    }

    public void set(int ticks) {
        this.ticks = Math.max(0, ticks);
    }

    /** Burns up to this many ticks' worth of fuel and returns how much there was. */
    public int burn(int wanted) {
        int burnt = Math.min(ticks, wanted);
        ticks -= burnt;
        return burnt;
    }

    /**
     * How many pieces of this fuel still fit. An empty bin takes one piece of any size: a coal block or a bucket of
     * lava burns longer than a full load of logs.
     */
    public int fits(ItemStack stack) {
        int burn = burnTicks(stack);
        if (burn <= 0) {
            return 0;
        }
        return isEmpty() ? Math.max(1, capacity / burn) : Math.max(0, (capacity - ticks) / burn);
    }

    /** Loads one piece from the player's hand, or all that fit when sneaking; returns how many went in. */
    public int load(ItemStack stack, Player player, InteractionHand hand) {
        int fits = fits(stack);
        if (fits <= 0) {
            return 0;
        }
        ItemStack remainder = stack.getCraftingRemainingItem();
        int count = player.isShiftKeyDown() && remainder.isEmpty() ? Math.min(fits, stack.getCount()) : 1;
        ticks += burnTicks(stack) * count;
        if (!player.getAbilities().instabuild) {
            stack.shrink(count);
            if (!remainder.isEmpty()) {
                if (stack.isEmpty()) {
                    player.setItemInHand(hand, remainder);
                } else if (!player.addItem(remainder)) {
                    player.drop(remainder, false);
                }
            }
        }
        onChange.run();
        return count;
    }

    /** Taking a loaded stove down leaves charcoal. */
    public void drop(Level level, BlockPos pos) {
        int charcoal = ticks / CHARCOAL_TICKS;
        ticks = 0;
        if (charcoal > 0) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(Items.CHARCOAL, charcoal));
        }
    }

    // ------------------------------------------------------------------------------------------- IItemHandler

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.hasCraftingRemainingItem()) {
            return stack; // there is nowhere to put the empty bucket
        }
        int count = Math.min(stack.getCount(), fits(stack));
        if (count <= 0) {
            return stack;
        }
        if (!simulate) {
            ticks += burnTicks(stack) * count;
            onChange.run();
        }
        return stack.copyWithCount(stack.getCount() - count);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return burnTicks(stack) > 0;
    }
}
