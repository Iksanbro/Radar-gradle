package com.radar.bathhouse.item;

import com.radar.bathhouse.climate.Thermometer;
import com.radar.bathhouse.network.ReadingPayload;
import com.radar.bathhouse.registry.ModComponents;
import com.radar.bathhouse.stove.StoveBlockEntity;
import com.radar.bathhouse.stove.StovePartBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/** Shows how warm the block is that one clicks on: stones, a stove, water, a wall. */
public class HandThermometerItem extends Item {
    private static final int COOLDOWN = 8;

    public HandThermometerItem(Properties properties) {
        super(properties);
    }

    /** What it showed last, °C, or null. */
    @Nullable
    public static Integer reading(ItemStack stack) {
        return stack.get(ModComponents.THERMOMETER_READING);
    }

    /** Height of the column in the glass, 0..4. */
    public static int column(ItemStack stack) {
        Integer reading = reading(stack);
        return reading == null ? 1 : reading < 10 ? 0 : reading < 35 ? 1 : reading < 60 ? 2 : reading < 110 ? 3 : 4;
    }

    /** Comes before the block: a thermometer opens no doors and takes out no stones. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockHitResult seen = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        double distance = context.getClickLocation().distanceToSqr(player.getEyePosition());
        boolean water = seen.getType() == HitResult.Type.BLOCK && !level.getFluidState(seen.getBlockPos()).isEmpty()
                && seen.getLocation().distanceToSqr(player.getEyePosition()) < distance;
        measure(level, player, stack, water ? seen.getBlockPos() : context.getClickedPos(), water ? seen.getDirection() : context.getClickedFace());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Water and lava do not take clicks. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult seen = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (seen.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(stack);
        }
        measure(level, player, stack, seen.getBlockPos(), seen.getDirection());
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void measure(Level level, Player player, ItemStack stack, BlockPos pos, Direction side) {
        if (!(player instanceof ServerPlayer serverPlayer) || player.getCooldowns().isOnCooldown(this)) {
            return;
        }
        double exact = Thermometer.measure(level, pos, side);
        int temperature = (int) Math.round(exact);
        stack.set(ModComponents.THERMOMETER_READING, temperature);
        player.getCooldowns().addCooldown(this, COOLDOWN);

        BlockState state = level.getBlockState(pos);
        Thermometer.Feel feel = Thermometer.Feel.of(exact);
        MutableComponent line = Component.translatable("bathhouse.thermometer.reading", state.getBlock().getName().withStyle(ChatFormatting.GRAY),
                Component.translatable("bathhouse.thermometer.degrees", temperature).withColor(feel.color()),
                Component.translatable(feel.translationKey()).withColor(feel.color()));
        if (level.getBlockEntity(pos) instanceof StovePartBlockEntity heater && heater.stoneCount() > 0) {
            double steaming = StoveBlockEntity.steaming(exact, false);
            line.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(steaming >= 0.95 ? Component.translatable("bathhouse.thermometer.stones_ready").withStyle(ChatFormatting.GREEN)
                            : steaming < 0.05 ? Component.translatable("bathhouse.thermometer.stones_cold").withStyle(ChatFormatting.AQUA)
                            : Component.translatable("bathhouse.thermometer.stones_poor").withStyle(ChatFormatting.YELLOW));
        }
        player.displayClientMessage(line, true);
        new ReadingPayload(pos.immutable(), side, temperature).sendTo(serverPlayer);
        level.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.PLAYERS, 0.5F, 1.6F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Integer reading = reading(stack);
        if (reading != null) {
            tooltip.add(Component.translatable("bathhouse.thermometer.last",
                    Component.translatable("bathhouse.thermometer.degrees", reading).withColor(Thermometer.Feel.of(reading).color())).withStyle(ChatFormatting.GRAY));
        }
        Tooltips.add(tooltip, ChatFormatting.GRAY, getDescriptionId() + ".tooltip");
    }
}
