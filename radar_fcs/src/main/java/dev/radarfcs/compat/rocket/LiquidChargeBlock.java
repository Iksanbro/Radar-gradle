package dev.radarfcs.compat.rocket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.PowderChargeBlock;

/**
 * Жидкостный ракетный заряд (только с CBC Enchanced Shells): бак на 1 ведро топлива в форме порохового заряда CBC.
 * Площадка ES считает зарядом только пороховые заряды CBC - поэтому блок наследует их класс (не больше 3 зарядов в
 * стеке, как у пороха), а тягу ракете при пуске задаёт {@link LiquidCharges} по топливу ({@link RocketFuels}).
 * Свойства пороха CBC выключены: в пушку не заряжается, от огня, огнива, горящего снаряда и взрыва не воспламеняется.
 * Заправка: дозатор Create (предмет на депо или конвейере), помпа и трубы (блок в мире), ведро (ПКМ).
 */
public class LiquidChargeBlock extends PowderChargeBlock implements EntityBlock,
        com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement {
    /** Уровень топлива в окошке: 0 - пусто, 4 - полон. */
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 4);

    public LiquidChargeBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(LEVEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LEVEL);
    }

    public static int levelOf(int amount) {
        return amount <= 0 ? 0 : Math.max(1, Math.min(4, (int) Math.ceil(amount * 4.0 / RocketFuels.CAPACITY)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState st = super.getStateForPlacement(context);
        if (st == null) return null;
        return st.setValue(LEVEL, levelOf(LiquidChargeItem.fuel(context.getItemInHand()).getAmount()));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LiquidChargeBlockEntity(RocketNoses.LIQUID_BE.get(), pos, state);
    }

    // ---------------------------------------------------------------- схематика

    /**
     * Пушка схематик Create: заряд с топливом схематики - того же типа и не меньше количества (поставится с топливом
     * схематики); пустой - только пустой заряд.
     */
    @Override
    public com.simibubi.create.content.schematics.requirement.ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity be) {
        net.neoforged.neoforge.fluids.FluidStack fuel = be instanceof LiquidChargeBlockEntity c ? c.fuel().copy()
                : net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        ItemStack stack = LiquidCharges.itemWith(fuel);
        return new com.simibubi.create.content.schematics.requirement.ItemRequirement(new FuelRequirement(stack, fuel));
    }

    /** Предмет заряда с нужным топливом: тот же тип жидкости, количество не меньше; пустой - только пустой. */
    public static final class FuelRequirement extends com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement {
        private final net.neoforged.neoforge.fluids.FluidStack fuel;

        FuelRequirement(ItemStack stack, net.neoforged.neoforge.fluids.FluidStack fuel) {
            super(stack, com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType.CONSUME);
            this.fuel = fuel;
        }

        @Override
        public boolean matches(ItemStack other) {
            if (!ItemStack.isSameItem(stack, other)) return false;
            net.neoforged.neoforge.fluids.FluidStack has = LiquidChargeItem.fuel(other);
            if (fuel.isEmpty()) return has.isEmpty();
            return net.neoforged.neoforge.fluids.FluidStack.isSameFluidSameComponents(fuel, has) && has.getAmount() >= fuel.getAmount();
        }
    }

    // ---------------------------------------------------------------- не порох

    /** В большую пушку не заряжается - это ракетный заряд. */
    @Override
    public boolean canBeLoaded(BlockState state, Direction.Axis axis) {
        return false;
    }

    /** ПКМ ведром (или другой ёмкостью) - залить или слить топливо; огнивом не поджигается. */
    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                           InteractionHand hand, BlockHitResult hit) {
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {}

    @Override
    public void onCaughtFire(BlockState state, Level level, BlockPos pos, @Nullable Direction direction, @Nullable LivingEntity igniter) {}

    @Override
    public void createbigcannons$onBlockExplode(Level level, BlockPos pos, BlockState state, Explosion explosion) {}

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 0;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 0;
    }

    // ---------------------------------------------------------------- пуск

    /** Заряд снят площадкой в ракету (или сломан): его топливо - на этот тик, ракета заберёт его при появлении. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof LiquidChargeBlockEntity be) {
            LiquidCharges.noteRemoved(level, pos, RocketFuels.ticks(be.fuel()));
        }
        super.onRemove(state, level, pos, newState, moved);
    }

}
