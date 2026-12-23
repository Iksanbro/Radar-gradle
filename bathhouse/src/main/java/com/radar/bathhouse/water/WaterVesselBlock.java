package com.radar.bathhouse.water;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.radar.bathhouse.block.TakesItems;
import com.radar.bathhouse.item.BathBroomItem;
import com.radar.bathhouse.item.LadleItem;
import com.radar.bathhouse.item.Tooltips;
import com.radar.bathhouse.item.WaterPortions;
import com.radar.bathhouse.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/**
 * A barrel or basin of water. Buckets, bottles, ladles and pipes fill and empty it, rain fills it, the room warms it, and
 * a broom put into it soaks: faster in hot water.
 */
public class WaterVesselBlock extends BaseEntityBlock implements TakesItems {
    public static final int FULL = 8;
    /** Height of the water, 0 = empty. */
    public static final IntegerProperty WATER = IntegerProperty.create("water", 0, FULL);
    public static final BooleanProperty BROOM = BooleanProperty.create("broom");
    public static final BooleanProperty HOT = BooleanProperty.create("hot");
    /** The handles are at the ends of this axis. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final Codec<VesselType> TYPE_CODEC = StringRepresentable.fromEnum(VesselType::values);
    public static final MapCodec<WaterVesselBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            propertiesCodec(),
            TYPE_CODEC.fieldOf("vessel").forGetter(WaterVesselBlock::type)
    ).apply(instance, WaterVesselBlock::new));
    private static final VoxelShape BARREL = hollow(Block.box(1, 0, 1, 15, 16, 15), Block.box(3, 2, 3, 13, 16, 13));
    private static final VoxelShape WOODEN = hollow(Block.box(1, 0, 1, 15, 7, 15), Block.box(2.5, 1, 2.5, 13.5, 7, 13.5));
    /** With the long staves one carries it by; nobody stumbles over those. */
    private static final VoxelShape WOODEN_X = Shapes.or(WOODEN, Block.box(1, 7, 5, 2.5, 11.5, 11), Block.box(13.5, 7, 5, 15, 11.5, 11));
    private static final VoxelShape WOODEN_Z = Shapes.or(WOODEN, Block.box(5, 7, 1, 11, 11.5, 2.5), Block.box(5, 7, 13.5, 11, 11.5, 15));
    private static final VoxelShape COPPER = hollow(Shapes.or(Block.box(3, 0, 3, 13, 1, 13), Block.box(2, 1, 2, 14, 3, 14), Block.box(1, 3, 1, 15, 6, 15)),
            Shapes.or(Block.box(3, 1, 3, 13, 3, 13), Block.box(2, 3, 2, 14, 6, 14)));
    /** Water taken by a glass bottle, mB. */
    private static final int BOTTLE = 250;
    private static final float RAIN_CHANCE = 0.1F;

    private final VesselType type;

    public WaterVesselBlock(Properties properties, VesselType type) {
        super(properties);
        this.type = type;
        registerDefaultState(stateDefinition.any().setValue(WATER, 0).setValue(BROOM, false).setValue(HOT, false).setValue(AXIS, Direction.Axis.X));
    }

    private static VoxelShape hollow(VoxelShape outside, VoxelShape inside) {
        return Shapes.join(outside, inside, BooleanOp.ONLY_FIRST);
    }

    public VesselType type() {
        return type;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATER, BROOM, HOT, AXIS);
    }

    /** The handles are to the left and right of whoever puts it down. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getClockWise().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90
                ? state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (type) {
            case BARREL -> BARREL;
            case WOODEN_BASIN -> state.getValue(AXIS) == Direction.Axis.X ? WOODEN_X : WOODEN_Z;
            case COPPER_BASIN -> COPPER;
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return type == VesselType.WOODEN_BASIN ? WOODEN : super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType pathComputationType) {
        return false;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WaterVesselBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return level.isClientSide ? null : createTickerHelper(blockEntityType, ModBlockEntities.WATER_VESSEL.get(), WaterVesselBlockEntity::serverTick);
    }

    // ------------------------------------------------------------------------------------------------ hands

    @Override
    public boolean takes(ItemStack stack) {
        return stack.getItem() instanceof BathBroomItem || stack.getItem() instanceof LadleItem || stack.is(Items.GLASS_BOTTLE)
                || WaterPortions.isWaterBottle(stack) || FluidUtil.getFluidHandler(stack).isPresent();
    }

    @Override
    public boolean takesWhileSneaking(ItemStack stack) {
        return false;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack clicked, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand clickedHand, BlockHitResult hit) {
        if (state.getValue(BROOM) && player.getMainHandItem().isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; // an empty hand takes the broom, whatever the other one holds
        }
        InteractionHand hand = usefulHand(player, clickedHand);
        ItemStack stack = player.getItemInHand(hand);
        if (!takes(stack) || !(level.getBlockEntity(pos) instanceof WaterVesselBlockEntity vessel)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (stack.getItem() instanceof BathBroomItem) {
            if (vessel.broom().isEmpty()) {
                vessel.putBroom(stack.copyWithCount(1));
                stack.consume(1, player);
                sound(level, pos, SoundEvents.AZALEA_LEAVES_PLACE, 1.0F);
            }
        } else if (stack.getItem() instanceof LadleItem) {
            boolean hot = vessel.isHot();
            if (LadleItem.water(stack) > 0) {
                if (vessel.pourIn(LadleItem.MB_PER_PORTION, LadleItem.isHot(stack))) {
                    LadleItem.setWater(stack, 0);
                    sound(level, pos, SoundEvents.BUCKET_EMPTY, 1.3F);
                }
            } else if (vessel.drawOut(LadleItem.MB_PER_PORTION)) {
                LadleItem.setWater(stack, 1);
                LadleItem.setHot(stack, hot);
                sound(level, pos, SoundEvents.BUCKET_FILL, hot ? 0.8F : 1.3F);
            }
        } else if (stack.is(Items.GLASS_BOTTLE)) {
            if (vessel.drawOut(BOTTLE)) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, PotionContents.createItemStack(Items.POTION, Potions.WATER)));
                sound(level, pos, SoundEvents.BOTTLE_FILL, 1.0F);
                return ItemInteractionResult.CONSUME;
            }
        } else if (WaterPortions.isWaterBottle(stack)) {
            if (vessel.pourIn(BOTTLE, false)) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
                sound(level, pos, SoundEvents.BOTTLE_EMPTY, 1.0F);
            }
        } else if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return ItemInteractionResult.CONSUME;
        }
        player.displayClientMessage(vessel.statusLine(), true);
        return ItemInteractionResult.CONSUME;
    }

    private static void sound(Level level, BlockPos pos, SoundEvent sound, float pitch) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.8F, pitch);
        level.gameEvent(null, GameEvent.BLOCK_CHANGE, pos);
    }

    /** An empty hand takes the broom out; without a broom it asks how the water is. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (TakesItems.isBuilding(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof WaterVesselBlockEntity vessel) {
            if (!vessel.broom().isEmpty() && player.getMainHandItem().isEmpty()) {
                Component line = vessel.statusLine();
                player.setItemInHand(InteractionHand.MAIN_HAND, vessel.takeBroom());
                sound(level, pos, SoundEvents.AZALEA_LEAVES_BREAK, 1.1F);
                player.displayClientMessage(line, true);
            } else {
                player.displayClientMessage(vessel.statusLine(), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ------------------------------------------------------------------------------------------------ the world

    /** Rain fills it, a ladle at a time. */
    @Override
    public void handlePrecipitation(BlockState state, Level level, BlockPos pos, Biome.Precipitation precipitation) {
        if (precipitation == Biome.Precipitation.RAIN && level.getRandom().nextFloat() < RAIN_CHANCE
                && level.getBlockEntity(pos) instanceof WaterVesselBlockEntity vessel) {
            vessel.pourIn(LadleItem.MB_PER_PORTION, false);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof WaterVesselBlockEntity vessel && !vessel.broom().isEmpty()) {
            popResource(level, pos, vessel.removeBroom());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof WaterVesselBlockEntity vessel ? vessel.comparatorSignal() : 0;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(HOT) && random.nextInt(4) == 0) {
            double y = type.low() ? 0.1 + 0.3 * state.getValue(WATER) / FULL : 0.2 + 0.75 * state.getValue(WATER) / FULL;
            level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + y + 0.1,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.02, 0);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Tooltips.add(tooltip, ChatFormatting.GRAY, type.translationKey() + ".tooltip");
        Tooltips.add(tooltip, ChatFormatting.DARK_GRAY, "bathhouse.tooltip.vessel");
    }
}
