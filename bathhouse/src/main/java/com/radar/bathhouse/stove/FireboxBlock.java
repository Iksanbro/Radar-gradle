package com.radar.bathhouse.stove;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.radar.bathhouse.block.ChimneyBlock;
import com.radar.bathhouse.block.TakesItems;
import com.radar.bathhouse.item.Tooltips;
import com.radar.bathhouse.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** The core of a multiblock stove. Feed it fuel (or redstone, for the heating element). */
public class FireboxBlock extends BaseEntityBlock implements TakesItems {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final Codec<FireboxType> TYPE_CODEC = StringRepresentable.fromEnum(FireboxType::values);
    public static final MapCodec<FireboxBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            propertiesCodec(),
            TYPE_CODEC.fieldOf("firebox").forGetter(FireboxBlock::type)
    ).apply(instance, FireboxBlock::new));

    private final FireboxType type;

    public FireboxBlock(Properties properties, FireboxType type) {
        super(properties);
        this.type = type;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    public FireboxType type() {
        return type;
    }

    /** Whether wood is burning in this firebox. */
    public static boolean smokes(BlockState state) {
        return state.getBlock() instanceof FireboxBlock block && block.type.burnsFuel() && state.getValue(LIT);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StoveBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return level.isClientSide ? null : createTickerHelper(blockEntityType, ModBlockEntities.STOVE.get(), StoveBlockEntity::serverTick);
    }

    @Override
    public boolean takes(ItemStack stack) {
        return type.burnsFuel() && FuelBin.burnTicks(stack) > 0;
    }

    @Override
    public boolean takesWhileSneaking(ItemStack stack) {
        return takes(stack);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack clicked, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand clickedHand, BlockHitResult hit) {
        InteractionHand hand = usefulHand(player, clickedHand);
        ItemStack stack = player.getItemInHand(hand);
        if (takes(stack) && level.getBlockEntity(pos) instanceof StoveBlockEntity stove) {
            if (!level.isClientSide) {
                stove.addFuel(stack, player, hand, false);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (TakesItems.isBuilding(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof StoveBlockEntity stove) {
            player.displayClientMessage(stove.statusLine(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof StoveBlockEntity stove) {
            stove.refresh(); // parts that are already there join the stove
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof StoveBlockEntity stove) {
            stove.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        if (!type.burnsFuel()) {
            if (random.nextInt(8) == 0) {
                level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.5,
                        pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.01, 0);
            }
            return;
        }
        Direction front = state.getValue(FACING);
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        if (random.nextDouble() < 0.12) {
            level.playLocalSound(x, pos.getY(), z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F, false);
        }
        if (random.nextInt(3) == 0) { // a spark behind the door
            double side = random.nextDouble() * 0.3 - 0.15;
            level.addParticle(ParticleTypes.SMALL_FLAME, x + front.getStepX() * 0.42 + front.getStepZ() * side,
                    pos.getY() + 0.35 + random.nextDouble() * 0.15, z + front.getStepZ() * 0.42 + front.getStepX() * side, 0, 0.005, 0);
        }

        if (random.nextInt(2) == 0) {
            StoveStructure.Assembly asm = StoveStructure.assemble(level, pos);
            // Nowhere to go: the smoke pours out of the top of the stove, and out of the door if a flue is in the way.
            BlockPos top = asm.chamberPos() == null || asm.apart() ? pos : asm.second() != null && asm.flue().isEmpty() ? asm.second() : asm.chamberPos();
            boolean door = !asm.flue().isEmpty() && random.nextInt(3) != 0;
            for (Flue.Opening opening : asm.flue().openings()) {
                if (opening.clear() && opening.open() && !asm.flue().isEmpty()) {
                    BlockPos end = opening.cell().relative(opening.side().getOpposite());
                    if (level.getBlockState(end).getBlock() instanceof ChimneyBlock) {
                        return; // it comes out there
                    }
                    top = end; // a heater or a tank that no pipe goes on from
                    door = false;
                }
            }
            level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    door ? x + front.getStepX() * 0.56 : top.getX() + 0.2 + random.nextDouble() * 0.6,
                    door ? pos.getY() + 0.7 : top.getY() + 1.05,
                    door ? z + front.getStepZ() * 0.56 : top.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.04, 0);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Tooltips.add(tooltip, ChatFormatting.GRAY, type.translationKey() + ".tooltip");
        Tooltips.add(tooltip, ChatFormatting.DARK_GRAY, "bathhouse.tooltip.power", Math.round(type.power()));
        Tooltips.add(tooltip, ChatFormatting.DARK_GRAY, "bathhouse.tooltip.stove_core");
    }
}
