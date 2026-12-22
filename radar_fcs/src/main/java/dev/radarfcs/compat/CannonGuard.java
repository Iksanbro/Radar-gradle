package dev.radarfcs.compat;

import dev.radarfcs.FcsMod;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Собранная пушка CBC - сущность-контрапшен рядом со станком, а сборки Sable и Simulated (подшипник орудия собирается
 * или разбирается, постройка раскалывается) переносят только блоки: станок уезжал, пушка оставалась на старом месте и
 * пропадала вместе со старой постройкой или «висела» без станка (станок навсегда «не собран»). Перед такой сборкой
 * пушки на переезжающих станках разбираются - их блоки едут вместе со станком, вычислитель соберёт их снова.
 */
public final class CannonGuard {
    private CannonGuard() {}

    /** Наибольший радиус поиска блоков разобранной пушки вокруг станка. */
    private static final int MAX_RADIUS = 24;

    /**
     * Разобрать пушки на станках в кубе r вокруг center, для которых accept(позиция станка) = true.
     * @return клетки, где после разборки появились блоки пушек
     */
    public static List<BlockPos> disassembleNear(ServerLevel level, BlockPos center, int r, Predicate<BlockPos> accept) {
        List<BlockPos> mounts = new ArrayList<>();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
            q.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
            if (!level.isLoaded(q) || !level.getBlockState(q).hasBlockEntity()) continue;
            CbcMount m = CbcMount.of(level.getBlockEntity(q));
            if (m != null && m.entity() != null && accept.test(q)) mounts.add(q.immutable());
        }
        return disassemble(level, mounts);
    }

    /**
     * Разобрать собранные пушки на станках из positions (остальные клетки пропускаются).
     * @return клетки, где после разборки появились блоки пушек (кроме самих positions)
     */
    public static List<BlockPos> disassemble(ServerLevel level, Iterable<BlockPos> positions) {
        List<BlockPos> extra = new ArrayList<>();
        Set<BlockPos> given = new HashSet<>();
        positions.forEach(p -> given.add(p.immutable()));
        for (BlockPos p : given) {
            try {
                if (!level.isLoaded(p) || !level.getBlockState(p).hasBlockEntity()) continue;
                CbcMount m = CbcMount.of(level.getBlockEntity(p));
                if (m == null || m.entity() == null || m.entity().getContraption() == null) continue;
                int r = 2;
                for (BlockPos b : m.entity().getContraption().getBlocks().keySet()) {
                    r = Math.max(r, Math.abs(b.getX()) + Math.abs(b.getY()) + Math.abs(b.getZ()) + 3);
                }
                r = Math.min(r, MAX_RADIUS);
                Set<BlockPos> before = solid(level, p, r);
                m.disassemble();
                int n = 0;
                for (BlockPos b : solid(level, p, r)) {
                    if (!before.contains(b) && !given.contains(b)) {
                        extra.add(b);
                        n++;
                    }
                }
                FcsMod.LOG.info("[radar_fcs] cannon on the mount at {} disassembled before its blocks move ({} blocks)", p, n);
            } catch (RuntimeException e) {
                FcsMod.LOG.warn("[radar_fcs] could not disassemble the cannon on the mount at {}: {}", p, e.toString());
            }
        }
        return extra;
    }

    /** Непустые клетки в кубе r вокруг c. */
    private static Set<BlockPos> solid(ServerLevel level, BlockPos c, int r) {
        Set<BlockPos> out = new HashSet<>();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
            q.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
            if (level.isLoaded(q) && !level.getBlockState(q).isAir()) out.add(q.immutable());
        }
        return out;
    }
}
