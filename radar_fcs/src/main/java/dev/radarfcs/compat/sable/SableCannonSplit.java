package dev.radarfcs.compat.sable;

import dev.radarfcs.compat.CannonGuard;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.plot.heat.SubLevelHeatMapManager;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Раскол постройки Sable (часть корабля или поворотной части орудия отвалилась - блоки переносятся в новый под-уровень)
 * и собранные пушки CBC. Собранная пушка - сущность-контрапшен, а Sable переносит только блоки: станок уезжал на новую
 * постройку, а пушка оставалась в старой и пропадала вместе с ней (стресс-тест: 5 блоков пушки исчезли). Simulated при
 * расколе разбирает и добавляет к переносу только контрапшены Create (подшипники, поршни); пушки CBC - здесь: перед
 * переносом пушка на переезжающем станке разбирается, её блоки едут вместе со станком (вычислитель соберёт её снова).
 */
public final class SableCannonSplit {
    private SableCannonSplit() {}

    public static void register() {
        SubLevelHeatMapManager.addSplitListener(SableCannonSplit::addBlocks);
    }

    private static void addBlocks(Level level, BoundingBox3ic bounds, Collection<BlockPos> blocks) {
        if (level instanceof ServerLevel sl) blocks.addAll(CannonGuard.disassemble(sl, List.copyOf(blocks)));
    }
}
