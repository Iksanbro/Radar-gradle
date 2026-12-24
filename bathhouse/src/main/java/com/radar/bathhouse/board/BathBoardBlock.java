package com.radar.bathhouse.board;

import com.mojang.serialization.MapCodec;
import com.radar.bathhouse.item.Tooltips;
import com.radar.bathhouse.registry.ModBlockEntities;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A slate in a wooden frame, two blocks wide, on the wall of a bath or beside it. What the gauge knows is written on it in
 * chalk, a page at a time; a click on the right half turns to the next page, one on the left half back.
 */
public class BathBoardBlock extends BaseEntityBlock {
    public static final MapCodec<BathBoardBlock> CODEC = simpleCodec(BathBoardBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Half> HALF = EnumProperty.create("half", Half.class);

    private static final Map<Direction, VoxelShape> SHAPES = Map.of(
            Direction.NORTH, Block.box(0, 0, 14, 16, 16, 16),
            Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 2),
            Direction.EAST, Block.box(0, 0, 0, 2, 16, 16),
            Direction.WEST, Block.box(14, 0, 0, 16, 16, 16));

    /** As seen by whoever reads the board. The left half has the block entity and the loot. */
    public enum Half implements StringRepresentable {
        LEFT, RIGHT;

        public Half other() {
            return this == LEFT ? RIGHT : LEFT;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public BathBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, Half.LEFT));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    /** The way from a half to the other one. */
    private static Direction across(BlockState state) {
        Direction right = state.getValue(FACING).getCounterClockWise();
        return state.getValue(HALF) == Half.LEFT ? right : right.getOpposite();
    }

    /** The left half of the board that this half belongs to. */
    public static BlockPos left(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == Half.LEFT ? pos : pos.relative(across(state));
    }

    // ------------------------------------------------------------------------------------------------ hanging it up

    /** The board goes to the right of the clicked place, or to the left of it if there is no room. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        for (Direction direction : context.getNearestLookingDirections()) {
            if (direction.getAxis().isVertical()) {
                continue;
            }
            for (Half half : Half.values()) {
                BlockState state = defaultBlockState().setValue(FACING, direction.getOpposite()).setValue(HALF, half);
                BlockPos other = pos.relative(across(state));
                if (state.canSurvive(level, pos) && state.canSurvive(level, other) && level.getWorldBorder().isWithinBounds(other)
                        && level.getBlockState(other).canBeReplaced(context)) {
                    return state;
                }
            }
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            level.setBlock(pos.relative(across(state)), state.setValue(HALF, state.getValue(HALF).other()), Block.UPDATE_ALL);
            level.blockUpdated(pos, Blocks.AIR);
            state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        }
    }

    /** Each half hangs on the wall behind it. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        boolean stays = direction == across(state) ? neighbor.equals(state.setValue(HALF, state.getValue(HALF).other()))
                : direction != state.getValue(FACING).getOpposite() || state.canSurvive(level, pos);
        return stays ? super.updateShape(state, direction, neighbor, level, pos, neighborPos) : Blocks.AIR.defaultBlockState();
    }

    /** In creative mode the left half must not drop anything when the right one is broken. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(HALF) == Half.RIGHT) {
            BlockPos other = pos.relative(across(state));
            BlockState left = level.getBlockState(other);
            if (left.is(this) && left.getValue(HALF) == Half.LEFT) {
                level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, other, Block.getId(left));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : rotate(state, mirror.getRotation(state.getValue(FACING))).cycle(HALF);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // ------------------------------------------------------------------------------------------------ reading it

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == Half.LEFT ? new BathBoardBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return level.isClientSide ? null : createTickerHelper(blockEntityType, ModBlockEntities.BATH_BOARD.get(), BathBoardBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(left(pos, state)) instanceof BathBoardBlockEntity board) {
            board.turn(state.getValue(HALF) == Half.RIGHT ? 1 : -1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Tooltips.add(tooltip, ChatFormatting.GRAY, "block.bathhouse.bath_board.tooltip", BathBoardBlockEntity.REACH);
        Tooltips.add(tooltip, ChatFormatting.DARK_GRAY, "block.bathhouse.bath_board.tooltip2");
    }
}
