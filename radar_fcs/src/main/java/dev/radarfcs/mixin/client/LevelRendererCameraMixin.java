package dev.radarfcs.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.radarfcs.client.CameraClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Вид через камеру: область отрисовки (какие секции строить и рисовать) - вокруг глаза камеры. Minecraft ставит её
 * вокруг тела игрока, и дальняя камера (дальше дальности прорисовки от игрока) показывала только небо.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererCameraMixin {
    @WrapOperation(method = "setupRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getX()D"))
    private double radarFcs$cameraX(LocalPlayer player, Operation<Double> original) {
        Vec3 c = CameraClient.renderCenter();
        return c != null ? c.x : original.call(player);
    }

    @WrapOperation(method = "setupRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getY()D"))
    private double radarFcs$cameraY(LocalPlayer player, Operation<Double> original) {
        Vec3 c = CameraClient.renderCenter();
        return c != null ? c.y : original.call(player);
    }

    @WrapOperation(method = "setupRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getZ()D"))
    private double radarFcs$cameraZ(LocalPlayer player, Operation<Double> original) {
        Vec3 c = CameraClient.renderCenter();
        return c != null ? c.z : original.call(player);
    }
}
