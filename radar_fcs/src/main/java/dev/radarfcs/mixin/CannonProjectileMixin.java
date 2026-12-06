package dev.radarfcs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.radarfcs.compat.Ricochet;
import dev.radarfcs.compat.RicochetProjectile;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.ProjectileContext;
import rbasamoyai.createbigcannons.munitions.config.components.BallisticPropertiesComponent;

/**
 * Любой снаряд CBC (и аддонов): отскок при рикошете - от грани клетки, в которую он вошёл, в мировых осях
 * ({@link Ricochet#normal}); рикошет, который решил сам снаряд (у аддонов - свой расчёт), проверяется по правилу угла
 * ({@link Ricochet#keepBounce}): нельзя - снаряд останавливается, как при обычном ударе.
 */
@Mixin(AbstractCannonProjectile.class)
public abstract class CannonProjectileMixin implements RicochetProjectile {
    @Shadow
    protected abstract BallisticPropertiesComponent getBallisticProperties();

    @Shadow
    protected abstract boolean onImpact(HitResult hitResult, AbstractCannonProjectile.ImpactResult impactResult, ProjectileContext projectileContext);

    @Override
    public double radarfcsDeflection() {
        BallisticPropertiesComponent b = getBallisticProperties();
        return b == null ? 1 : b.deflection();
    }

    @WrapOperation(method = "clipAndDamage", require = 0, at = @At(value = "INVOKE",
            target = "Lrbasamoyai/createbigcannons/utils/CBCUtils;getSurfaceNormalVector(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 radarFcs$bounceNormal(Level level, BlockHitResult hit, Operation<Vec3> original) {
        return Ricochet.normal((Entity) (Object) this, hit, original.call(level, hit));
    }

    @WrapOperation(method = "clipAndDamage", require = 0, at = @At(value = "INVOKE",
            target = "Lrbasamoyai/createbigcannons/munitions/AbstractCannonProjectile;calculateBlockPenetration(Lrbasamoyai/createbigcannons/munitions/ProjectileContext;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/BlockHitResult;)Lrbasamoyai/createbigcannons/munitions/AbstractCannonProjectile$ImpactResult;"))
    private AbstractCannonProjectile.ImpactResult radarFcs$impactOutcome(AbstractCannonProjectile self, ProjectileContext ctx, BlockState state,
                                                                         BlockHitResult hit, Operation<AbstractCannonProjectile.ImpactResult> original) {
        AbstractCannonProjectile.ImpactResult r = original.call(self, ctx, state, hit);
        if (r == null || r.kinematics() != AbstractCannonProjectile.ImpactResult.KinematicOutcome.BOUNCE || Ricochet.keepBounce(self, hit)) return r;
        // рикошет не по правилу: удар без отскока (снаряд остаётся у поверхности, взрыватель срабатывает как при ударе)
        boolean remove = r.shouldRemove() || onImpact(hit, new AbstractCannonProjectile.ImpactResult(AbstractCannonProjectile.ImpactResult.KinematicOutcome.STOP, false), ctx);
        return new AbstractCannonProjectile.ImpactResult(AbstractCannonProjectile.ImpactResult.KinematicOutcome.STOP, remove);
    }
}
