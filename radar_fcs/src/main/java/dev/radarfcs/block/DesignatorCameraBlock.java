package dev.radarfcs.block;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.BaseEntityBlock;

/**
 * Камера-целеуказатель (крафт: камера + лазерный целеуказатель): та же камера (сеть, монитор камер, поворот головы),
 * но через неё не стреляют и пушки не наводят - ЛКМ назначает цель под перекрестием на радарных мониторах своей сети,
 * нажатие колеса исключает её из огня, как ручным лазерным целеуказателем ({@link CameraBlockEntity#designator()}).
 */
public class DesignatorCameraBlock extends CameraBlock {
    public static final MapCodec<DesignatorCameraBlock> CODEC = simpleCodec(DesignatorCameraBlock::new);

    public DesignatorCameraBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("radar_fcs.tooltip.designator_camera").withStyle(ChatFormatting.GRAY));
    }
}
