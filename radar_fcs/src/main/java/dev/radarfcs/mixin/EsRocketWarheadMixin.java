package dev.radarfcs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.radarfcs.compat.Ricochet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Ракета CBC Enchanced Shells выпускает боевую часть (снаряд): попала в корабль Sable - точка выпуска из координат
 * плота корабля в мировые ({@link Ricochet#warheadToWorld}), иначе Sable поворачивает её скорость на поворот корабля.
 * Без мода или в версии без этого места - не применяется.
 */
@Pseudo
@Mixin(targets = "com.example.cbcenhancedshells.rocket.RocketEntity")
public abstract class EsRocketWarheadMixin {
    @WrapOperation(method = "releaseProjectile", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean radarFcs$warhead(ServerLevel level, Entity warhead, Operation<Boolean> original,
                                     @Local(argsOnly = true, ordinal = 1) Vec3 motion,
                                     @Local(argsOnly = true, ordinal = 0) boolean atImpact,
                                     @Local(argsOnly = true, ordinal = 1) boolean immediate) {
        // ES отступает от точки удара назад по скорости: на 1 блок, при подрыве сразу - на 0.5; в воздухе - нет
        Ricochet.warheadToWorld(level, warhead, motion, atImpact ? (immediate ? 0.5 : 1.0) : 0.0);
        return original.call(level, warhead);
    }
}
