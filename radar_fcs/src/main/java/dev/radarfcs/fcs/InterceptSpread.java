package dev.radarfcs.fcs;

import dev.radarfcs.core.EngageSettings;
import dev.radarfcs.core.Track;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Перехват: разные пушки - по разным снарядам. Каждая пушка выбирает цель сама (по настройкам вычислителя), и по залпу
 * (например, держатель снарядов с 20 миномётными камнями) все брали один и тот же снаряд - самый опасный. Здесь
 * пушка, которой первым выпал снаряд-цель, «держит» его; остальные пушки (любых вычислителей) при выборе ставят вперёд
 * первый по их порядку снаряд того же уровня, который ещё никто не держит. Свободных нет - стреляют по лучшему
 * (несколько пушек по одному снаряду - лучше, чем простой). Назначенная с монитора цель не перераспределяется.
 */
public final class InterceptSpread {
    /** Удержание снаряда пушкой: с какого тика и когда подтверждено последний раз. */
    private record Claim(long since, long last) {}

    private record MountKey(ResourceKey<Level> dim, long pos) implements Comparable<MountKey> {
        @Override
        public int compareTo(MountKey o) {
            int c = dim.location().compareTo(o.dim.location());
            return c != 0 ? c : Long.compare(pos, o.pos);
        }
    }

    /** Снаряд-цель -> пушки, которые его держат. */
    private static final Map<String, Map<MountKey, Claim>> CLAIMS = new HashMap<>();
    /** Пушка -> снаряд, который она держит. */
    private static final Map<MountKey, String> HELD = new HashMap<>();
    /** Удержание живёт, пока пушка подтверждает его каждый тик (с запасом на порядок обхода пушек). */
    private static final long FRESH_TICKS = 2;
    private static long lastCleanup;

    private InterceptSpread() {}

    /**
     * Порядок целей пушки с учётом других пушек: если первая - снаряд, который держит другая пушка, вперёд ставится
     * первый свободный снаряд того же уровня приоритета.
     */
    public static List<Track> spread(Level level, BlockPos mount, List<Track> cands, EngageSettings s, String designated, long now) {
        if (cands.size() < 2) return cands;
        Track first = cands.get(0);
        if (first.kind != Track.Kind.PROJECTILE || first.id.equals(designated)) return cands;
        MountKey me = new MountKey(level.dimension(), mount.asLong());
        if (!takenByOther(first.id, me, now)) return cands;
        int lvl = s.level(first);
        for (int i = 1; i < cands.size(); i++) {
            Track t = cands.get(i);
            if (t.kind != Track.Kind.PROJECTILE || s.level(t) != lvl) continue;
            if (takenByOther(t.id, me, now)) continue;
            List<Track> out = new ArrayList<>(cands.size());
            out.add(t);
            for (Track c : cands) if (c != t) out.add(c);
            return out;
        }
        return cands;
    }

    /** Пушка взяла цель (каждый тик): снаряд - удержание; другая цель - снять прежнее удержание. */
    public static void claim(Level level, BlockPos mount, Track target, long now) {
        MountKey me = new MountKey(level.dimension(), mount.asLong());
        String prev = HELD.get(me);
        if (prev != null && (target == null || !prev.equals(target.id) || target.kind != Track.Kind.PROJECTILE)) release(me, prev);
        if (target != null && target.kind == Track.Kind.PROJECTILE) {
            Map<MountKey, Claim> m = CLAIMS.computeIfAbsent(target.id, k -> new HashMap<>());
            Claim c = m.get(me);
            m.put(me, new Claim(c != null && now - c.last <= FRESH_TICKS ? c.since : now, now));
            HELD.put(me, target.id);
        }
        if (now - lastCleanup > 100) cleanup(now);
    }

    /** Пушка без цели (простой, нет решения, вне работы). */
    public static void release(Level level, BlockPos mount) {
        MountKey me = new MountKey(level.dimension(), mount.asLong());
        String prev = HELD.get(me);
        if (prev != null) release(me, prev);
    }

    private static void release(MountKey me, String id) {
        HELD.remove(me);
        Map<MountKey, Claim> m = CLAIMS.get(id);
        if (m != null) {
            m.remove(me);
            if (m.isEmpty()) CLAIMS.remove(id);
        }
    }

    /**
     * Снаряд держит другая пушка: её удержание свежее и старше моего (одновременно взятые - у пушки с меньшей
     * позицией), так что из двух пушек на одном снаряде уходит ровно одна.
     */
    static boolean takenByOther(String id, MountKey me, long now) {
        Map<MountKey, Claim> m = CLAIMS.get(id);
        if (m == null) return false;
        Claim mine = m.get(me);
        if (mine != null && now - mine.last > FRESH_TICKS) mine = null;
        for (Map.Entry<MountKey, Claim> e : m.entrySet()) {
            if (e.getKey().equals(me)) continue;
            Claim c = e.getValue();
            if (now - c.last > FRESH_TICKS) continue;
            if (mine == null || c.since < mine.since || (c.since == mine.since && e.getKey().compareTo(me) < 0)) return true;
        }
        return false;
    }

    private static void cleanup(long now) {
        lastCleanup = now;
        for (Iterator<Map.Entry<String, Map<MountKey, Claim>>> it = CLAIMS.entrySet().iterator(); it.hasNext(); ) {
            Map<MountKey, Claim> m = it.next().getValue();
            m.values().removeIf(c -> now - c.last > 40 || c.last > now);
            if (m.isEmpty()) it.remove();
        }
        HELD.entrySet().removeIf(e -> !CLAIMS.containsKey(e.getValue()) || !CLAIMS.get(e.getValue()).containsKey(e.getKey()));
    }

    /** Сброс (остановка сервера). */
    public static void clear() {
        CLAIMS.clear();
        HELD.clear();
        lastCleanup = 0;
    }
}
