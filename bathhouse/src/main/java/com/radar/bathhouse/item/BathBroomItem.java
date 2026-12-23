package com.radar.bathhouse.item;

import com.radar.bathhouse.climate.BathType;
import com.radar.bathhouse.registry.ModComponents;
import com.radar.bathhouse.water.WaterVesselBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;

/**
 * Leafy broom for the steam lodge. It has to be soaked in a basin or barrel first: a dry one drops its leaves and does
 * next to nothing. In the dry heat of an ember room it is useless, and painful.
 */
public class BathBroomItem extends BathToolItem {
    /** Strokes a well soaked broom is good for. */
    public static final int SOAKED_USES = 12;

    public BathBroomItem(Properties properties) {
        super(properties, BathType.STEAM, BathType.EMBER, SoundEvents.AZALEA_LEAVES_HIT,
                new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BIRCH_LEAVES.defaultBlockState()));
    }

    /** Strokes left before it is dry again. */
    public static int soaked(ItemStack stack) {
        return Mth.clamp(stack.getOrDefault(ModComponents.BROOM_SOAKED.get(), 0), 0, SOAKED_USES);
    }

    public static void setSoaked(ItemStack stack, int uses) {
        if (uses <= 0) {
            stack.remove(ModComponents.BROOM_SOAKED.get());
        } else {
            stack.set(ModComponents.BROOM_SOAKED.get(), Math.min(uses, SOAKED_USES));
        }
    }

    /** A broom fresh out of the water. */
    public static ItemStack soaked(Item broom) {
        ItemStack stack = new ItemStack(broom);
        setSoaked(stack, SOAKED_USES);
        return stack;
    }

    @Override
    protected boolean isFit(ItemStack stack) {
        return soaked(stack) > 0;
    }

    @Override
    protected void used(ItemStack stack) {
        setSoaked(stack, soaked(stack) - 1);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int soaked = soaked(stack);
        if (soaked > 0) {
            tooltip.add(Component.translatable("item.bathhouse.bath_broom.soaked", soaked).withStyle(ChatFormatting.GREEN));
        } else {
            Tooltips.add(tooltip, ChatFormatting.YELLOW, "item.bathhouse.bath_broom.dry", WaterVesselBlockEntity.SOAK_SECONDS_HOT,
                    WaterVesselBlockEntity.SOAK_SECONDS);
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
