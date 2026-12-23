package com.radar.bathhouse.plunge;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Working plunges by the chunks they lie in. Every player is matched against them every tick, so for everybody who is
 * nowhere near a plunge this has to be a single failed lookup.
 */
public final class PlungeRegistry {
    private static final Map<ResourceKey<Level>, Long2ObjectMap<List<PlungeControllerBlockEntity>>> CHUNKS = new HashMap<>();

    private PlungeRegistry() {
    }

    static void register(PlungeControllerBlockEntity plunge, Level level, AABB basin) {
        Long2ObjectMap<List<PlungeControllerBlockEntity>> chunks = CHUNKS.computeIfAbsent(level.dimension(), k -> new Long2ObjectOpenHashMap<>());
        forEachChunk(basin, chunk -> {
            List<PlungeControllerBlockEntity> plunges = chunks.computeIfAbsent(chunk, k -> new ArrayList<>(1));
            if (!plunges.contains(plunge)) {
                plunges.add(plunge);
            }
        });
    }

    static void unregister(PlungeControllerBlockEntity plunge, Level level, AABB basin) {
        Long2ObjectMap<List<PlungeControllerBlockEntity>> chunks = CHUNKS.get(level.dimension());
        if (chunks == null) {
            return;
        }
        forEachChunk(basin, chunk -> {
            List<PlungeControllerBlockEntity> plunges = chunks.get(chunk);
            if (plunges != null && plunges.remove(plunge) && plunges.isEmpty()) {
                chunks.remove(chunk);
            }
        });
    }

    private static void forEachChunk(AABB basin, java.util.function.LongConsumer action) {
        int maxX = SectionPos.blockToSectionCoord((int) basin.maxX - 1);
        int maxZ = SectionPos.blockToSectionCoord((int) basin.maxZ - 1);
        for (int x = SectionPos.blockToSectionCoord((int) basin.minX); x <= maxX; x++) {
            for (int z = SectionPos.blockToSectionCoord((int) basin.minZ); z <= maxZ; z++) {
                action.accept(ChunkPos.asLong(x, z));
            }
        }
    }

    /** The plunge whose water or shavings the player is in, or null. */
    @Nullable
    public static PlungeControllerBlockEntity find(ServerPlayer player) {
        Long2ObjectMap<List<PlungeControllerBlockEntity>> chunks = CHUNKS.get(player.level().dimension());
        List<PlungeControllerBlockEntity> plunges = chunks == null ? null : chunks.get(player.chunkPosition().toLong());
        if (plunges != null) {
            for (int i = 0; i < plunges.size(); i++) {
                if (plunges.get(i).isInMedium(player)) {
                    return plunges.get(i);
                }
            }
        }
        return null;
    }

    /** The plunge that has this block in its basin or walls, or null. */
    @Nullable
    public static PlungeControllerBlockEntity at(Level level, BlockPos pos) {
        Long2ObjectMap<List<PlungeControllerBlockEntity>> chunks = CHUNKS.get(level.dimension());
        if (chunks == null) {
            return null;
        }
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            for (PlungeControllerBlockEntity plunge : chunks.getOrDefault(ChunkPos.asLong(beside), List.of())) {
                if (plunge.scan() != null && (plunge.scan().contains(beside) || plunge.scan().contains(pos))) {
                    return plunge;
                }
            }
        }
        return null;
    }

    public static void clear() {
        CHUNKS.clear();
    }
}
