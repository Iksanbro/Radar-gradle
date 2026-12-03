package dev.aeroschematics.ship;

import dev.aeroschematics.AeroRegistries;
import dev.aeroschematics.AeroSchematics;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.io.IOException;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Ship Schematic: right-click a physics structure to save it (with every structure connected to it), right-click a
 * block to build the saved ship there at once, sneak + right-click in the air to clear. The ship is saved on the server
 * and the original is only read, never changed.
 */
public class ShipSchematicItem extends Item {
    public ShipSchematicItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static ShipData data(ItemStack stack) {
        return stack.get(AeroRegistries.SHIP.get());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return data(stack) != null;
    }

    // ------------------------------------------------------------------------------------------------------------------
    // Use
    // ------------------------------------------------------------------------------------------------------------------

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && data(stack) != null) {
            if (!level.isClientSide) {
                stack.remove(AeroRegistries.SHIP.get());
                player.displayClientMessage(Component.translatable("aeroschematics.ship.cleared"), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        Level level = context.getLevel();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResult.FAIL;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        player.getCooldowns().addCooldown(this, 10);
        ShipData data = data(stack);
        if (data == null) {
            this.save(serverLevel, player, stack, context.getClickedPos());
        } else {
            this.build(serverLevel, player, data, target(level, context.getClickedPos(), context.getClickedFace(), context.getClickLocation()));
        }
        return InteractionResult.CONSUME;
    }

    private void save(ServerLevel level, Player player, ItemStack stack, BlockPos clicked) {
        SubLevel ship = Sable.HELPER.getContaining(level, clicked);
        if (ship == null) {
            player.displayClientMessage(Component.translatable("aeroschematics.ship.not_a_ship").withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        try {
            ShipCapture.Result result = ShipCapture.capture(level, ship, player.getDirection());
            ShipStorage.save(level.getServer(), result.data().id(), result.file());
            stack.set(AeroRegistries.SHIP.get(), result.data());
            player.displayClientMessage(Component.translatable("aeroschematics.ship.saved", result.data().blocks(), result.data().structures())
                    .withStyle(ChatFormatting.GREEN), true);
        } catch (IOException | RuntimeException e) {
            AeroSchematics.LOGGER.error("Could not save the ship at {}", clicked, e);
            player.displayClientMessage(Component.translatable("aeroschematics.ship.error").withStyle(ChatFormatting.RED), true);
        }
    }

    private void build(ServerLevel level, Player player, ShipData data, BlockPos target) {
        CompoundTag file = ShipStorage.load(level.getServer(), data.id());
        if (file == null) {
            player.displayClientMessage(Component.translatable("aeroschematics.ship.lost").withStyle(ChatFormatting.RED), true);
            return;
        }
        try {
            ShipPlacement.Plan plan = ShipPlacement.plan(level, file, target, rotation(data, player.getDirection()));
            ShipPlacement.Outcome outcome = ShipPlacement.place(level, plan, player, player.getAbilities().instabuild);
            player.displayClientMessage(message(outcome, data), true);
        } catch (RuntimeException e) {
            AeroSchematics.LOGGER.error("Could not build the saved ship {} at {}", data.id(), target, e);
            player.displayClientMessage(Component.translatable("aeroschematics.ship.error").withStyle(ChatFormatting.RED), true);
        }
    }

    private static Component message(ShipPlacement.Outcome outcome, ShipData data) {
        return switch (outcome) {
            case ShipPlacement.Built built -> built.skipped() > 0
                    ? Component.translatable("aeroschematics.ship.built_skipped", built.skipped()).withStyle(ChatFormatting.GOLD)
                    : Component.translatable("aeroschematics.ship.built", data.blocks()).withStyle(ChatFormatting.GREEN);
            case ShipPlacement.Blocked blocked -> {
                Component what = switch (blocked.what()) {
                    case "you" -> Component.translatable("aeroschematics.ship.blocked_you");
                    case "build height" -> Component.translatable("aeroschematics.ship.blocked_height");
                    default -> blocked.what().contains(".") ? Component.translatable(blocked.what()) : Component.literal(blocked.what());
                };
                BlockPos where = blocked.where();
                yield Component.translatable("aeroschematics.ship.blocked", what, where.getX(), where.getY(), where.getZ()).withStyle(ChatFormatting.RED);
            }
            case ShipPlacement.Missing missing -> {
                MutableComponent list = Component.empty();
                int shown = 0;
                for (ItemStack stack : missing.missing()) {
                    if (shown == 4) {
                        list.append(", ...");
                        break;
                    }
                    if (shown++ > 0) {
                        list.append(", ");
                    }
                    list.append(stack.getCount() + " x ").append(stack.getHoverName());
                }
                yield Component.translatable("aeroschematics.ship.missing", list).withStyle(ChatFormatting.RED);
            }
        };
    }

    // ------------------------------------------------------------------------------------------------------------------
    // Where and how the ship is built (shared with the client preview)
    // ------------------------------------------------------------------------------------------------------------------

    /** The block next to the clicked face, in world coordinates (clicking a ship builds next to it, in the world). */
    public static BlockPos target(Level level, BlockPos clicked, Direction face, Vec3 location) {
        SubLevel containing = Sable.HELPER.getContaining(level, clicked);
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
        if (containing == null) {
            return clicked.relative(face);
        }
        Vec3 worldHit = containing.logicalPose().transformPosition(location);
        Vec3 worldNormal = containing.logicalPose().transformPosition(location.add(normal)).subtract(worldHit);
        return BlockPos.containing(worldHit.add(worldNormal.scale(0.5)));
    }

    public static BlockPos target(Level level, BlockHitResult hit) {
        return target(level, hit.getBlockPos(), hit.getDirection(), hit.getLocation());
    }

    /** Turns the ship as much as the player turned since saving it, so it stands the same way in front of them. */
    public static Rotation rotation(ShipData data, Direction facing) {
        return Rotation.values()[(facing.get2DDataValue() - data.facing()) & 3];
    }

    // ------------------------------------------------------------------------------------------------------------------
    // Tooltip
    // ------------------------------------------------------------------------------------------------------------------

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ShipData data = data(stack);
        if (data == null) {
            tooltip.add(Component.translatable("aeroschematics.ship.tooltip.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!data.name().isEmpty()) {
            tooltip.add(Component.literal(data.name()).withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("aeroschematics.ship.tooltip.blocks", data.blocks(), data.structures()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("aeroschematics.ship.tooltip.size", data.sizeX(), data.sizeY(), data.sizeZ()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("aeroschematics.ship.tooltip.place").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("aeroschematics.ship.tooltip.clear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
