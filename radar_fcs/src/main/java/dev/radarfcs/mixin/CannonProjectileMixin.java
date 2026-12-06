package dev.radarfcs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.radarfcs.compat.Ricochet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

/** Отскок снаряда CBC при рикошете - от грани клетки, в которую он вошёл, в мировых осях ({@link Ricochet#normal}). */
@Mixin(AbstractCannonProjectile.class)
public abstract class CannonProjectileMixin {
    @WrapOperation(method = "clipAndDamage", require = 0, at = @At(value = "INVOKE",
            target = "Lrbasamoyai/createbigcannons/utils/CBCUtils;getSurfaceNormalVector(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 radarFcs$bounceNormal(Level level, BlockHitResult hit, Operation<Vec3> original) {
        return Ricochet.normal((Entity) (Object) this, hit, original.call(level, hit));
    }
}
