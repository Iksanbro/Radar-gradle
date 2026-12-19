package dev.radarfcs.block;

import dev.radarfcs.registry.FcsRegistry;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Привод орудия с выходом валом (вторая вариация): вращение входит с одной стороны, управляемый выход - вал с другой
 * (FACING), как коробка передач Create. С Aeronautics основной привод выдаёт выход шестернёй (вал насквозь), этот -
 * прежний привод 1.4; варианты переделываются друг в друга крафтом (как коробка передач и вертикальная коробка Create).
 */
public class GunDriveInlineBlock extends GunDriveBlock {
    public GunDriveInlineBlock(Properties props) {
        super(props);
    }

    @Override
    public BlockEntityType<? extends GunDriveBlockEntity> getBlockEntityType() {
        return FcsRegistry.GUN_DRIVE_INLINE_BE.get();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("radar_fcs.tooltip.gun_drive_inline").withStyle(ChatFormatting.GRAY));
    }
}
