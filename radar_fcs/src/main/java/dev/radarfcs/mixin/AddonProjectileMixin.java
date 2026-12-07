package dev.radarfcs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.radarfcs.compat.Ricochet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Снаряды со своим расчётом удара (автопушки CBC, ракеты и тяжёлая автопушка CBC Advanced Technologies, средние снаряды
 * CBC Neo Warfare): та же поверхность, что у снарядов больших пушек ({@link Ricochet#normal}); шанс рикошета - их
 * собственный. Мода нет или в его версии нет этого места - не применяется.
 */
@Pseudo
@Mixin(targets = {
        "rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile",
        "com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractRocket",
        "com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumRocket",
        "com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractHeavyAutocannonProjectile",
        "riftyboi.cbcmodernwarfare.munitions.medium_cannon.AbstractMediumcannonProjectile",
        "riftyboi.cbcmodernwarfare.munitions.smoke_discharger.SmokeDischargerProjectile"})
public abstract class AddonProjectileMixin {
    @WrapOperation(method = "calculateBlockPenetration", require = 0, at = @At(value = "INVOKE",
            target = "Lrbasamoyai/createbigcannons/utils/CBCUtils;getSurfaceNormalVector(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 radarFcs$impactNormal(Level level, BlockHitResult hit, Operation<Vec3> original) {
        return Ricochet.normal((Entity) (Object) this, hit, original.call(level, hit));
    }
}
