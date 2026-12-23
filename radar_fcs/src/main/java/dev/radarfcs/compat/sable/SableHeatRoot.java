package dev.radarfcs.compat.sable;

import com.simibubi.create.content.contraptions.Contraption;
import dev.radarfcs.FcsMod;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.SableConfig;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.HeatDataChunkSection;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlock;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;

/**
 * Корень карты связности Sable - на блоке, который не снимут.
 *
 * Sable раскалывает постройку, когда блоки теряют путь к «корню» своей карты (SubLevelHeatMapManager: «тепло» блока -
 * расстояние до корня; корень - первый поставленный блок, у собранной постройки - случайный). Сняли сам корень - Sable
 * обходит всё заново и сверяет число блоков со счётчиком: сошлось - постройка цела, не сошлось - «откололась» вся и
 * целиком переезжает в новый под-уровень, а суперклей остаётся в старом и пропадает.
 *
 * Счётчик врёт из-за CBC (5.11.7): пустую клетку между станком и пушкой он выдаёт Sable за твёрдую - прибавляет её и со
 * станком, и со стволом, а при сборке пушки снимает один раз. Корень оказался на блоке пушки - исправная поворотная часть
 * «откалывалась» при первой же сборке пушки, и после следующей разборки подшипника станок был уже ничем не приклеен.
 *
 * Поэтому корень - пластина подшипника орудия (пока он собран, её не снимают), а на обычном корабле - станок, если корень
 * был на собранной пушке. Только открытые методы Sable; раскол, в котором постройка правда развалилась, работает как был.
 */
public final class SableHeatRoot {
    private SableHeatRoot() {}

    /** Соседи, через которых Sable считает блоки связанными: 6 граней и 12 рёбер. */
    private static final int[][] NEAR = near();

    /** Эта версия Sable устроена иначе - корень не трогать (одна запись в журнал). */
    private static boolean off;

    /**
     * Сделать блок start корнем карты его под-уровня.
     * @return true - корень на месте или делать нечего (не под-уровень, раскол в настройках Sable выключен);
     *         false - Sable ещё заполняет карту, повторить позже
     */
    public static boolean root(ServerLevel level, BlockPos start) {
        if (off) return true;
        try {
            if (!SableConfig.SUB_LEVEL_SPLITTING.getAsBoolean()) return true;
            LevelPlot plot = plot(level, start);
            if (plot == null) return true;
            int heat = heat(plot, start);
            return heat == 1 || heat > 1 && spread(level, plot, start);
        } catch (LinkageError e) {
            off(e);
            return true;
        }
    }

    /**
     * Корень - в блоке start сразу после сборки постройки: карту Sable довести до конца сейчас, а не в следующих тиках -
     * вычислитель соберёт пушку уже в следующем.
     * @param steps наибольшее число шагов карты (шаг - 200 блоков, настройка Sable); не хватило - вернуть false
     */
    public static boolean settle(ServerLevel level, BlockPos start, int steps) {
        for (int i = 0; i < steps; i++) {
            if (root(level, start)) return true;
            if (!(Sable.HELPER.getContaining(level, start) instanceof ServerSubLevel sub) || sub.isRemoved()) return true;
            sub.getHeatMapManager().tick();
        }
        return root(level, start);
    }

    /** Следить за сборкой пушек CBC на постройках - любой: вычислителем, передатчиком, редстоуном. */
    public static void register() {
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, SableHeatRoot::onJoin);
    }

    /** Сущность собранной пушки появилась в мире: её блоки CBC уже снял, а Sable их снятие ещё не обработал. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (off || e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel level)
                || !(e.getEntity() instanceof PitchOrientedContraptionEntity cannon)
                || !(cannon.getController() instanceof BlockEntity mount)) return;
        cannonAssembled(level, mount.getBlockPos(), cannon.getContraption());
    }

    /** Пушка c на станке mount собрана: был корень на её блоке - он переходит на станок. */
    private static void cannonAssembled(ServerLevel level, BlockPos mount, Contraption c) {
        if (c == null || c.anchor == null) return;
        try {
            LevelPlot plot = plot(level, mount);
            if (plot == null) return;
            for (BlockPos b : c.getBlocks().keySet()) {
                if (heat(plot, b.offset(c.anchor)) != 1) continue;
                root(level, mount);
                return;
            }
        } catch (LinkageError e) {
            off(e);
        }
    }

    /**
     * Тепло всех блоков, связанных со start, - расстояние до него, тем же обходом, что у Sable. Сначала обход без записи:
     * встретился блок, до которого Sable ещё не дошёл, - карта не меняется (он в списке Sable «ещё не связанных», и
     * записанное за Sable тепло этого списка не правит).
     */
    private static boolean spread(ServerLevel level, LevelPlot plot, BlockPos start) {
        Long2IntOpenHashMap found = new Long2IntOpenHashMap();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        found.put(start.asLong(), 1);
        queue.enqueue(start.asLong());
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty()) {
            long at = queue.dequeueLong();
            int next = found.get(at) + 1;
            if (next > Short.MAX_VALUE) return true;                                // тепло у Sable - short
            for (int[] o : NEAR) {
                q.set(BlockPos.getX(at) + o[0], BlockPos.getY(at) + o[1], BlockPos.getZ(at) + o[2]);
                long key = q.asLong();
                if (found.containsKey(key)) continue;
                int heat = heat(plot, q);
                if (level.getBlockState(q).isAir()) {
                    if (heat == 0 || !cannonGap(level, q)) continue;
                } else if (heat == 0) {
                    return false;
                }
                found.put(key, next);
                queue.enqueue(key);
            }
        }
        for (Long2IntMap.Entry e : found.long2IntEntrySet()) {
            q.set(e.getLongKey());
            section(plot, q).set(q.getX() & 15, q.getY() & 15, q.getZ() & 15, (short) e.getIntValue());
        }
        return true;
    }

    /** Пустая клетка у станка CBC: между станком и пушкой CBC выдаёт её Sable за твёрдую. */
    private static boolean cannonGap(ServerLevel level, BlockPos p) {
        return mount(level.getBlockState(p.below())) || mount(level.getBlockState(p.above()));
    }

    private static boolean mount(BlockState s) {
        return s.getBlock() instanceof CannonMountBlock;
    }

    /** Плот под-уровня, в котором стоит блок (или null - блок в мире, под-уровень удалён). */
    private static LevelPlot plot(ServerLevel level, BlockPos p) {
        return Sable.HELPER.getContaining(level, p) instanceof ServerSubLevel sub && !sub.isRemoved() ? sub.getPlot() : null;
    }

    private static int heat(LevelPlot plot, BlockPos p) {
        HeatDataChunkSection s = section(plot, p);
        return s == null ? 0 : s.get(p.getX() & 15, p.getY() & 15, p.getZ() & 15);
    }

    private static HeatDataChunkSection section(LevelPlot plot, BlockPos p) {
        PlotChunkHolder holder = plot.getChunkHolder(plot.toLocal(new ChunkPos(p)));
        return holder == null ? null : holder.getHeatSection(SectionPos.blockToSectionCoord(p.getY()));
    }

    private static void off(LinkageError e) {
        off = true;
        FcsMod.LOG.warn("[radar_fcs] Sable's split map is not available ({}): a turret part may move to a new sub-level "
                + "and lose its super glue when its cannon is assembled", e.toString());
    }

    private static int[][] near() {
        int[][] out = new int[18][];
        int n = 0;
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            int far = Math.abs(x) + Math.abs(y) + Math.abs(z);
            if (far == 1 || far == 2) out[n++] = new int[]{x, y, z};
        }
        return out;
    }
}
