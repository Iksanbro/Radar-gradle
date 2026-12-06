package dev.radarfcs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.radarfcs.compat.Ricochet;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile;

/**
 * Удар снаряда большой пушки CBC о блок: нормаль - грань клетки, в которую вошёл снаряд, в мировых осях (угол встречи
 * для пробития и рикошета), рикошет - по правилу угла ({@link Ricochet}). Нет нужного места в CBC - не применяется.
 */
@Mixin(AbstractBigCannonProjectile.class)
public abstract class BigCannonProjectileMixin {
    @WrapOperation(method = "calculateBlockPenetration", require = 0, at = @At(value = "INVOKE",
            target = "Lrbasamoyai/createbigcannons/utils/CBCUtils;getSurfaceNormalVector(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 radarFcs$impactNormal(Level level, BlockHitResult hit, Operation<Vec3> original) {
        return Ricochet.normal((Entity) (Object) this, hit, original.call(level, hit));
    }

    @WrapOperation(method = "calculateBlockPenetration", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextDouble()D"))
    private double radarFcs$ricochetRoll(RandomSource random, Operation<Double> original, @Local(argsOnly = true) BlockHitResult hit) {
        return Ricochet.roll((Entity) (Object) this, hit, original.call(random));
    }
}
