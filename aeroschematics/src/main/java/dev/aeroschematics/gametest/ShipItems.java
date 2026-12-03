package dev.aeroschematics.gametest;

import com.mojang.authlib.GameProfile;
import dev.aeroschematics.AeroRegistries;
import dev.aeroschematics.ship.ShipCapture;
import dev.aeroschematics.ship.ShipData;
import dev.aeroschematics.ship.ShipPlacement;
import dev.aeroschematics.ship.ShipSchematicItem;
import dev.aeroschematics.ship.ShipStorage;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** Uses the Ship Schematic in game tests exactly like a player: right-clicks with the item in the main hand. */
final class ShipItems {
    private static final UUID PLAYER = UUID.fromString("0a0e0500-0000-4000-8000-00000000ae51");

    private ShipItems() {
    }

    /** A player looking south (as long as the test does not turn it) with an empty inventory. */
    static FakePlayer player(ServerLevel level, GameType type) {
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(PLAYER, "aerotest_shipwright"));
        player.setGameMode(type);
        player.setYRot(0);
        player.setYHeadRot(0);
        player.getInventory().clearContent();
        return player;
    }

    /** Where the saved box of the ship starts (as the item computes it when saving). */
    static BlockPos savedOrigin(ServerLevel level, SubLevel ship) {
        return ShipCapture.origin(ShipCapture.bounds(ShipCapture.connected(level, ship)));
    }

    /**
     * Right-clicks a block of the ship with an empty ship schematic and returns the filled item. Checks that saving did
     * not change anything in the original (every block entity of every saved structure, and their poses).
     */
    static ItemStack save(ServerLevel level, FakePlayer player, SubLevel ship, BlockPos plotPos, int expectedStructures) {
        List<SubLevel> structures = ShipCapture.connected(level, ship);
        Map<String, String> before = snapshot(level, structures);
        ItemStack stack = new ItemStack(AeroRegistries.SHIP_SCHEMATIC.get());
        use(player, stack, plotPos, Direction.UP, Vec3.atCenterOf(plotPos));
        Map<String, String> after = snapshot(level, structures);
        ShipData data = ShipSchematicItem.data(stack);
        if (data == null) {
            throw new GameTestAssertException("the ship schematic did not save the ship");
        }
        if (data.structures() != expectedStructures) {
            throw new GameTestAssertException("the ship schematic saved " + data.structures() + " structures, expected " + expectedStructures);
        }
        for (Map.Entry<String, String> entry : before.entrySet()) {
            if (!Objects.equals(entry.getValue(), after.get(entry.getKey()))) {
                throw new GameTestAssertException("saving the ship changed the original's " + entry.getKey() + ": " + entry.getValue() + " -> " + after.get(entry.getKey()));
            }
        }
        if (!before.keySet().equals(after.keySet())) {
            throw new GameTestAssertException("saving the ship added or removed block entities of the original");
        }
        return stack;
    }

    static CompoundTag file(ServerLevel level, ItemStack stack) {
        CompoundTag file = ShipStorage.load(level.getServer(), ShipSchematicItem.data(stack).id());
        if (file == null) {
            throw new GameTestAssertException("the saved ship file is missing");
        }
        return file;
    }

    /** Clicked block that rebuilds the ship where it stood when saved, moved by {@code offset} (same player facing). */
    static BlockPos targetAt(ServerLevel level, ItemStack stack, BlockPos savedOrigin, Vec3i offset) {
        CompoundTag extent = file(level, stack).getCompound(ShipPlacement.EXTENT);
        return savedOrigin.offset(ShipPlacement.pivot(extent.getDouble("x"), extent.getDouble("z"))).offset(offset);
    }

    /**
     * Clears the space the ship will take at {@code target} (looking south): copies are built beside the platform, where
     * structures and blocks left by earlier tests may lie. Never touches {@code keep}.
     */
    static void makeRoom(ServerLevel level, ItemStack stack, BlockPos target, net.minecraft.world.level.block.Rotation rotation, SubLevel... keep) {
        net.minecraft.world.phys.AABB box = ShipPlacement.plan(level, file(level, stack), target, rotation).bounds().inflate(1);
        List<SubLevel> kept = List.of(keep);
        for (SubLevel other : dev.ryanhcode.sable.Sable.HELPER.getAllIntersecting(level, new dev.ryanhcode.sable.companion.math.BoundingBox3d(box))) {
            if (!kept.contains(other) && !other.isRemoved() && other instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel serverSubLevel) {
                dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).removeSubLevel(serverSubLevel,
                        dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /** Right-clicks the top face of the block under {@code target} with the filled ship schematic. */
    static void build(FakePlayer player, ItemStack stack, BlockPos target) {
        BlockPos clicked = target.below();
        use(player, stack, clicked, Direction.UP, new Vec3(clicked.getX() + 0.5, clicked.getY() + 1, clicked.getZ() + 0.5));
    }

    static void use(FakePlayer player, ItemStack stack, BlockPos pos, Direction face, Vec3 location) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        // A fake player never ticks: its item cooldowns would never run out.
        player.getCooldowns().removeCooldown(stack.getItem());
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(location, face, pos, false)));
    }

    /** Every block entity and the pose of the given structures, as text. */
    static Map<String, String> snapshot(ServerLevel level, List<SubLevel> structures) {
        Map<String, String> snapshot = new LinkedHashMap<>();
        for (SubLevel structure : structures) {
            snapshot.put(structure.getUniqueId() + " pose", structure.logicalPose().position() + " " + structure.logicalPose().orientation());
            for (PlotChunkHolder holder : structure.getPlot().getLoadedChunks()) {
                LevelChunk chunk = holder.getChunk();
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    snapshot.put(blockEntity.getBlockPos() + " " + blockEntity.getType().builtInRegistryHolder().key().location(),
                            blockEntity.saveWithoutMetadata(level.registryAccess()).toString());
                }
            }
        }
        return snapshot;
    }
}
