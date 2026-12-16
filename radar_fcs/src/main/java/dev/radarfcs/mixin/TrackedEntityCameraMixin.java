package dev.radarfcs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.radarfcs.link.CameraViews;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Просмотр через дальнюю камеру ({@link CameraViews}): какие сущности отправлять игроку - по расстоянию от глаза
 * камеры, а не от тела (иначе мобы и снаряды у камеры не были бы видны).
 */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public abstract class TrackedEntityCameraMixin {
    @WrapOperation(method = "updatePlayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;position()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 radarFcs$cameraEye(ServerPlayer player, Operation<Vec3> original) {
        Vec3 eye = CameraViews.eye(player);
        return eye != null ? eye : original.call(player);
    }
}
