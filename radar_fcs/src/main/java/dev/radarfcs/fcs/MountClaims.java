package dev.radarfcs.fcs;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Один станок - один вычислитель. Если станок видят несколько вычислителей (одна радарная сеть), им управляет главный -
 * с меньшим номером приоритета в сети (при равных - с меньшей позицией): он перехватывает станок и у вычислителя,
 * взявшего его раньше. Захват держится, пока вычислитель подтверждает его (не дольше EXPIRE тиков без подтверждения).
 */
final class MountClaims {
    private record Key(ResourceKey<Level> dim, BlockPos mount) {}

    private record Claim(BlockPos fcs, long tick, int rank) {}

    private static final Map<Key, Claim> CLAIMS = new ConcurrentHashMap<>();
    private static final long EXPIRE = 60;

    private MountClaims() {}

    static boolean claim(Level level, BlockPos mount, BlockPos fcs, int rank, long now) {
        Key k = new Key(level.dimension(), mount);
        Claim c = CLAIMS.get(k);
        if (c == null || c.fcs().equals(fcs) || now - c.tick() > EXPIRE || now < c.tick() || rank < c.rank()
                || (rank == c.rank() && fcs.asLong() < c.fcs().asLong())) {
            CLAIMS.put(k, new Claim(fcs.immutable(), now, rank));
            return true;
        }
        return false;
    }

    /** Станок сейчас за этим вычислителем. */
    static boolean heldBy(Level level, BlockPos mount, BlockPos fcs) {
        Claim c = CLAIMS.get(new Key(level.dimension(), mount));
        return c != null && c.fcs().equals(fcs);
    }

    static void release(Level level, BlockPos mount, BlockPos fcs) {
        Key k = new Key(level.dimension(), mount);
        Claim c = CLAIMS.get(k);
        if (c != null && c.fcs().equals(fcs)) CLAIMS.remove(k);
    }

    static void clear() {
        CLAIMS.clear();
    }
}
