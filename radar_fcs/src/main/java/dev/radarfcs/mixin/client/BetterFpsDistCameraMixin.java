package dev.radarfcs.mixin.client;

import dev.radarfcs.client.CameraClient;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Совместимость с Better FPS - Render Distance (betterfpsdist): при Sodium он прячет секции дальше своей дальности от
 * ТЕЛА игрока ({@code Minecraft.player}), и у дальней камеры видны были только несколько чанков. Пока смотрим через
 * камеру, расстояние считается от её глаза. Без мода миксин не применяется (@Pseudo).
 */
@Pseudo
@Mixin(targets = "com.betterfpsdist.event.ClientEventHandler")
public abstract class BetterFpsDistCameraMixin {
    @ModifyVariable(method = "adjustedDistance(IIIDDD)D", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private static double radarFcs$cameraX(double x) {
        Vec3 c = CameraClient.renderCenter();
        return c != null ? c.x : x;
    }

    @ModifyVariable(method = "adjustedDistance(IIIDDD)D", at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false)
    private static double radarFcs$cameraY(double y) {
        Vec3 c = CameraClient.renderCenter();
        return c != null ? c.y : y;
    }

    @ModifyVariable(method = "adjustedDistance(IIIDDD)D", at = @At("HEAD"), argsOnly = true, ordinal = 2, remap = false)
    private static double radarFcs$cameraZ(double z) {
        Vec3 c = CameraClient.renderCenter();
        return c != null ? c.z : z;
    }
}
