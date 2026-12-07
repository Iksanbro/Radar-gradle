package dev.radarfcs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.radarfcs.compat.ImpactMemory;
import dev.radarfcs.compat.Ricochet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.ProjectileContext;

/**
 * Любой снаряд CBC (и аддонов): отскок при рикошете - от той же поверхности, что и угол встречи (запомненной при
 * расчёте удара: CBC мог уже сломать блок, {@link Ricochet#bounceNormal}); итог удара о блок - в журнал
 * ({@link Ricochet#noteImpact}), решение не меняется.
 */
@Mixin(AbstractCannonProjectile.class)
public abstract class CannonProjectileMixin implements ImpactMemory {
    @Unique
    private Ricochet.Impact radarFcs$lastImpact;

    @Override
    public void radarfcsRemember(Ricochet.Impact impact) {
        radarFcs$lastImpact = impact;
    }

    @Override
    public Ricochet.Impact radarfcsImpact() {
        return radarFcs$lastImpact;
    }
    @WrapOperation(method = "clipAndDamage", require = 0, at = @At(value = "INVOKE",
            target = "Lrbasamoyai/createbigcannons/utils/CBCUtils;getSurfaceNormalVector(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 radarFcs$bounceNormal(Level level, BlockHitResult hit, Operation<Vec3> original) {
        return Ricochet.bounceNormal((Entity) (Object) this, hit, original.call(level, hit));
    }

    @WrapOperation(method = "clipAndDamage", require = 0, at = @At(value = "INVOKE",
            target = "Lrbasamoyai/createbigcannons/munitions/AbstractCannonProjectile;calculateBlockPenetration(Lrbasamoyai/createbigcannons/munitions/ProjectileContext;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/BlockHitResult;)Lrbasamoyai/createbigcannons/munitions/AbstractCannonProjectile$ImpactResult;"))
    private AbstractCannonProjectile.ImpactResult radarFcs$impactOutcome(AbstractCannonProjectile self, ProjectileContext ctx, BlockState state,
                                                                         BlockHitResult hit, Operation<AbstractCannonProjectile.ImpactResult> original) {
        AbstractCannonProjectile.ImpactResult r = original.call(self, ctx, state, hit);
        if (r != null) {
            Ricochet.noteImpact(self, hit, r.kinematics().name(), r.kinematics() == AbstractCannonProjectile.ImpactResult.KinematicOutcome.BOUNCE);
        }
        return r;
    }
}
