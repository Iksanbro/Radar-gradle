package com.radar.bathhouse.block;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * A block that is loaded by right-clicking it with certain items: stones, fuel, water. The item may be in either hand,
 * and sneaking loads the whole stack instead of placing it as a block.
 */
public interface TakesItems {
    /** Whether a right click with this item does something to the block. */
    boolean takes(ItemStack stack);

    /** Whether it also does while the player sneaks (when vanilla would use the item and ignore the block). */
    boolean takesWhileSneaking(ItemStack stack);

    /**
     * The hand whose item the click is about: the off hand if only that one holds something for this block — a broom in
     * one hand and a ladle in the other is how people steam.
     */
    default InteractionHand usefulHand(Player player, InteractionHand clicked) {
        return clicked == InteractionHand.MAIN_HAND && !takes(player.getMainHandItem()) && takes(player.getOffhandItem())
                ? InteractionHand.OFF_HAND : clicked;
    }
}
