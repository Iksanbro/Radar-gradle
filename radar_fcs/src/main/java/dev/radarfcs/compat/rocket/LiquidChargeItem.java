package dev.radarfcs.compat.rocket;

import dev.radarfcs.registry.FcsRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

/**
 * Предмет жидкостного ракетного заряда: топливо - в компоненте {@code radar_fcs:rocket_fuel}. Ёмкость предмета для
 * дозатора Create: стопку дозатор проверяет целиком, а заливает по одному - проверка (SIMULATE) считает на один заряд,
 * заливка (EXECUTE) - только в одиночный предмет.
 */
public class LiquidChargeItem extends BlockItem {
    public LiquidChargeItem(Block block, Properties props) {
        super(block, props);
    }

    public static FluidStack fuel(ItemStack stack) {
        SimpleFluidContent c = stack.get(FcsRegistry.ROCKET_FUEL.get());
        return c == null ? FluidStack.EMPTY : c.copy();
    }

    /** Строки подсказки: топливо, количество, тяга. */
    public static List<Component> describe(FluidStack fuel) {
        List<Component> out = new ArrayList<>();
        if (fuel.isEmpty()) {
            out.add(Component.translatable("radar_fcs.liquid_charge.empty").withStyle(ChatFormatting.GRAY));
            return out;
        }
        out.add(Component.translatable("radar_fcs.liquid_charge.fuel", fuel.getHoverName(), fuel.getAmount(), RocketFuels.CAPACITY)
                .withStyle(ChatFormatting.AQUA));
        out.add(Component.translatable("radar_fcs.liquid_charge.thrust",
                String.format(Locale.ROOT, "%.2f", RocketFuels.ticks(fuel) / 20.0),
                String.format(Locale.ROOT, "%.2f", RocketFuels.ticksPerCharge(fuel.getFluid()) / 20.0)).withStyle(ChatFormatting.GREEN));
        return out;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tooltip, flag);
        tooltip.add(Component.translatable("radar_fcs.tooltip.liquid_rocket_charge").withStyle(ChatFormatting.GRAY));
        tooltip.addAll(describe(fuel(stack)));
    }

    /** Ёмкость предмета (капабилити {@code FluidHandler.ITEM}): только топливо из {@link RocketFuels}. */
    public static final class Handler extends FluidHandlerItemStack {
        public Handler(ItemStack stack) {
            super(FcsRegistry.ROCKET_FUEL, stack, RocketFuels.CAPACITY);
        }

        @Override
        public boolean canFillFluidType(FluidStack fluid) {
            return RocketFuels.accepts(fluid);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (container.getCount() <= 1) return super.fill(resource, action);
            if (action.execute()) return 0;                                  // в стопку не льём - дозатор отделяет один
            ItemStack one = container.copyWithCount(1);
            return new Handler(one).fill(resource, FluidAction.SIMULATE);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return container.getCount() <= 1 ? super.drain(maxDrain, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return container.getCount() <= 1 ? super.drain(resource, action) : FluidStack.EMPTY;
        }
    }
}
