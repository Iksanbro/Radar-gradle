package dev.radarfcs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.radarfcs.link.CameraViews;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Просмотр через дальнюю камеру ({@link CameraViews}): тикет игрока (загрузка и симуляция на дальность прорисовки и
 * симуляции) и отслеживание чанков (что отправлять игроку, центр кэша чанков клиента) - от глаза камеры, а не от тела
 * игрока. Все места, где ChunkMap берёт секцию игрока, - одинаково, иначе тикет снимался бы не с той секции.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapCameraMixin {
    @WrapOperation(method = {"move", "updatePlayerPos", "updatePlayerStatus"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/SectionPos;of(Lnet/minecraft/world/level/entity/EntityAccess;)Lnet/minecraft/core/SectionPos;"))
    private SectionPos radarFcs$cameraSection(EntityAccess entity, Operation<SectionPos> original) {
        if (entity instanceof ServerPlayer p) {
            SectionPos s = CameraViews.section(p);
            if (s != null) return s;
        }
        return original.call(entity);
    }

    @WrapOperation(method = "updateChunkTracking",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;chunkPosition()Lnet/minecraft/world/level/ChunkPos;"))
    private ChunkPos radarFcs$cameraChunk(ServerPlayer player, Operation<ChunkPos> original) {
        ChunkPos c = CameraViews.chunk(player);
        return c != null ? c : original.call(player);
    }
}
