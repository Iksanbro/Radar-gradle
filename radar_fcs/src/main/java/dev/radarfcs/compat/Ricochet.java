package dev.radarfcs.compat;

import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.radarfcs.FcsConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.CBCCompatTransformers;

/**
 * Рикошет снарядов CBC (миксины {@code dev.radarfcs.mixin}). CBC берёт нормаль из грани, в которую попал луч: у
 * неполного блока (полублок, ступенька) это грань его формы - снаряд, вошедший в клетку в лоб, «скользит» по верху
 * полублока и рикошетит; у блока корабля Sable грань - в координатах корабля (плота), а скорость - в мировых: у
 * повёрнутого корабля угол встречи неверный. Здесь нормаль - грань клетки блока, через которую в неё вошёл снаряд (по
 * его скорости относительно блока), в мировых осях (на корабле - с его поворотом).
 * <p>
 * Правило рикошета снарядов больших пушек: только под углом к поверхности меньше {@code ricochetMaxAngle} (80°, 90° -
 * удар в лоб), шанс растёт к касательному: 1 - угол / ricochetMaxAngle.
 */
public final class Ricochet {
    /** Без конфига сервера (клиент до входа в мир) - по умолчанию. */
    static final double DEFAULT_MAX_ANGLE = 80;

    private Ricochet() {}

    /** Нормаль поверхности для снаряда: грань клетки блока, в которую он вошёл, в мировых осях; original - если не вышло. */
    public static Vec3 normal(Entity projectile, BlockHitResult hit, Vec3 original) {
        try {
            Level level = projectile.level();
            SubLevelAccess ship = SableCompat.containing(level, hit.getBlockPos());
            Vec3 v = relativeVelocity(projectile, hit, ship);
            Direction face = entryFace(hit.getBlockPos(), hit.getLocation(), v);
            if (face == null) return original;
            Vec3 n = Vec3.atLowerCornerOf(face.getNormal());
            // блок корабля Sable - нормаль из осей корабля в мировые; прочие - как у CBC (преобразователи других модов)
            return ship != null ? SableCompat.dirToWorld(ship, n) : CBCCompatTransformers.transformHitNormal(level, hit, n);
        } catch (RuntimeException e) {
            return original;
        }
    }

    /**
     * Вместо броска CBC «рикошет, если случайное < шанса CBC»: -∞ - рикошет, +∞ - нет (по правилу угла), r - решение
     * CBC (угол не определить).
     */
    public static double roll(Entity projectile, BlockHitResult hit, double r) {
        double angle;
        try {
            angle = impactAngle(projectile, hit);
        } catch (RuntimeException e) {
            return r;
        }
        if (Double.isNaN(angle)) return r;
        return bounces(angle, r, maxAngle()) ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
    }

    /** Рикошет при угле к поверхности angle (градусы) и случайном r из [0, 1). */
    public static boolean bounces(double angle, double r, double maxAngle) {
        if (maxAngle <= 0 || angle >= maxAngle) return false;
        return r < 1.0 - angle / maxAngle;
    }

    /** Угол траектории к поверхности (градусы, 90 - в лоб) - к грани клетки блока, в которую вошёл снаряд; NaN - не определить. */
    public static double impactAngle(Entity projectile, BlockHitResult hit) {
        SubLevelAccess ship = SableCompat.containing(projectile.level(), hit.getBlockPos());
        Vec3 v = relativeVelocity(projectile, hit, ship);
        if (v.lengthSqr() < 1e-10) return Double.NaN;
        Direction face = entryFace(hit.getBlockPos(), hit.getLocation(), v);
        if (face == null) return Double.NaN;
        double sin = Math.abs(v.normalize().dot(Vec3.atLowerCornerOf(face.getNormal())));
        return Math.toDegrees(Math.asin(Math.min(1.0, sin)));
    }

    static double maxAngle() {
        try {
            return FcsConfig.RICOCHET_MAX_ANGLE.get();
        } catch (RuntimeException e) {
            return DEFAULT_MAX_ANGLE;
        }
    }

    /** Скорость снаряда относительно блока в осях блока (у корабля Sable - его плота: попадание CBC в нём). */
    private static Vec3 relativeVelocity(Entity projectile, BlockHitResult hit, @Nullable SubLevelAccess ship) {
        Vec3 v = projectile.getDeltaMovement();
        if (ship == null) return v;
        v = v.subtract(SableCompat.pointVelocity(projectile.level(), ship, hit.getLocation()));
        return SableCompat.dirToLocal(ship, v);
    }

    /** Грань клетки блока pos, через которую в неё входит луч вдоль v к точке loc; null - луч мимо клетки. */
    @Nullable
    static Direction entryFace(BlockPos pos, Vec3 loc, Vec3 v) {
        if (v.lengthSqr() < 1e-10) return null;
        Vec3 d = v.normalize();
        BlockHitResult r = AABB.clip(List.of(new AABB(0, 0, 0, 1, 1, 1)), loc.subtract(d.scale(3)), loc.add(d.scale(3)), pos);
        return r == null ? null : r.getDirection();
    }
}
