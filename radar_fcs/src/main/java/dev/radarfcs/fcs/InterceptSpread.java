package dev.radarfcs.fcs;

import dev.radarfcs.block.FireControlBlockEntity;
import dev.radarfcs.core.EngageSettings;
import dev.radarfcs.core.Track;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Перехват: разные пушки - по разным снарядам. Каждая пушка выбирает цель сама (по настройкам вычислителя), и по залпу
 * (например, держатель снарядов с 20 миномётными камнями) все брали один и тот же снаряд - самый опасный. Здесь
 * пушка, которой первым выпал снаряд-цель, «держит» его; остальные пушки той же системы при выборе ставят вперёд первый
 * по их порядку снаряд того же уровня, который ещё никто не держит. Свободных нет - стреляют по лучшему (несколько
 * пушек по одному снаряду - лучше, чем простой). Назначенная с монитора цель не перераспределяется.
 * <p>Система - радарные сети вычислителя (и сам вычислитель): удержания видны только пушкам вычислителей тех же сетей,
 * не связанные в одну сеть вычислители друг на друга никак не влияют.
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

    /** Что держит пушка и в каких системах. */
    private record Held(String id, Collection<UUID> scopes) {}

    /** Система -> снаряд-цель -> пушки, которые его держат. */
    private static final Map<UUID, Map<String, Map<MountKey, Claim>>> CLAIMS = new HashMap<>();
    /** Пушка -> снаряд, который она держит. */
    private static final Map<MountKey, Held> HELD = new HashMap<>();
    /** Удержание живёт, пока пушка подтверждает его каждый тик (с запасом на порядок обхода пушек). */
    private static final long FRESH_TICKS = 2;
    private static long lastCleanup;

    private InterceptSpread() {}

    /** Системы вычислителя: его радарные сети и он сам (пушки одного вычислителя - всегда одна система). */
    public static Collection<UUID> scopes(FireControlBlockEntity fcs) {
        Set<UUID> nets = fcs.networks();
        List<UUID> out = new ArrayList<>(nets.size() + 1);
        out.addAll(nets);
        Level l = fcs.getLevel();
        long dim = l == null ? 0 : l.dimension().location().hashCode();
        out.add(new UUID(0x5ca1e00000000000L ^ dim, fcs.getBlockPos().asLong()));
        return out;
    }

    /**
     * Порядок целей пушки с учётом других пушек системы: если первая - снаряд, который держит другая пушка, вперёд
     * ставится первый свободный снаряд того же уровня приоритета.
     */
    public static List<Track> spread(Level level, Collection<UUID> scopes, BlockPos mount, List<Track> cands, EngageSettings s,
                                     String designated, long now) {
        if (cands.size() < 2) return cands;
        Track first = cands.get(0);
        if (first.kind != Track.Kind.PROJECTILE || first.id.equals(designated)) return cands;
        MountKey me = new MountKey(level.dimension(), mount.asLong());
        if (!takenByOther(scopes, first.id, me, now)) return cands;
        int lvl = s.level(first);
        for (int i = 1; i < cands.size(); i++) {
            Track t = cands.get(i);
            if (t.kind != Track.Kind.PROJECTILE || s.level(t) != lvl) continue;
            if (takenByOther(scopes, t.id, me, now)) continue;
            List<Track> out = new ArrayList<>(cands.size());
            out.add(t);
            for (Track c : cands) if (c != t) out.add(c);
            return out;
        }
        return cands;
    }

    /** Пушка взяла цель (каждый тик): снаряд - удержание в системах вычислителя; другая цель - снять прежнее. */
    public static void claim(Level level, Collection<UUID> scopes, BlockPos mount, Track target, long now) {
        MountKey me = new MountKey(level.dimension(), mount.asLong());
        Held prev = HELD.get(me);
        boolean projectile = target != null && target.kind == Track.Kind.PROJECTILE;
        if (prev != null && (!projectile || !prev.id().equals(target.id) || !prev.scopes().equals(scopes))) release(me, prev);
        if (projectile) {
            for (UUID sc : scopes) {
                Map<MountKey, Claim> m = CLAIMS.computeIfAbsent(sc, k -> new HashMap<>()).computeIfAbsent(target.id, k -> new HashMap<>());
                Claim c = m.get(me);
                m.put(me, new Claim(c != null && now - c.last <= FRESH_TICKS ? c.since : now, now));
            }
            HELD.put(me, new Held(target.id, List.copyOf(scopes)));
        }
        if (now - lastCleanup > 100) cleanup(now);
    }

    private static void release(MountKey me, Held h) {
        HELD.remove(me);
        for (UUID sc : h.scopes()) {
            Map<String, Map<MountKey, Claim>> byTarget = CLAIMS.get(sc);
            if (byTarget == null) continue;
            Map<MountKey, Claim> m = byTarget.get(h.id());
            if (m != null) {
                m.remove(me);
                if (m.isEmpty()) byTarget.remove(h.id());
            }
            if (byTarget.isEmpty()) CLAIMS.remove(sc);
        }
    }

    /**
     * Снаряд держит другая пушка той же системы: её удержание свежее и старше моего (одновременно взятые - у пушки с
     * меньшей позицией), так что из двух пушек на одном снаряде уходит ровно одна.
     */
    static boolean takenByOther(Collection<UUID> scopes, String id, MountKey me, long now) {
        for (UUID sc : scopes) {
            Map<String, Map<MountKey, Claim>> byTarget = CLAIMS.get(sc);
            Map<MountKey, Claim> m = byTarget == null ? null : byTarget.get(id);
            if (m == null) continue;
            Claim mine = m.get(me);
            if (mine != null && now - mine.last > FRESH_TICKS) mine = null;
            for (Map.Entry<MountKey, Claim> e : m.entrySet()) {
                if (e.getKey().equals(me)) continue;
                Claim c = e.getValue();
                if (now - c.last > FRESH_TICKS) continue;
                if (mine == null || c.since < mine.since || (c.since == mine.since && e.getKey().compareTo(me) < 0)) return true;
            }
        }
        return false;
    }

    private static void cleanup(long now) {
        lastCleanup = now;
        for (Iterator<Map.Entry<UUID, Map<String, Map<MountKey, Claim>>>> it = CLAIMS.entrySet().iterator(); it.hasNext(); ) {
            Map<String, Map<MountKey, Claim>> byTarget = it.next().getValue();
            for (Iterator<Map.Entry<String, Map<MountKey, Claim>>> jt = byTarget.entrySet().iterator(); jt.hasNext(); ) {
                Map<MountKey, Claim> m = jt.next().getValue();
                m.values().removeIf(c -> now - c.last > 40 || c.last > now);
                if (m.isEmpty()) jt.remove();
            }
            if (byTarget.isEmpty()) it.remove();
        }
        HELD.entrySet().removeIf(e -> {
            for (UUID sc : e.getValue().scopes()) {
                Map<String, Map<MountKey, Claim>> byTarget = CLAIMS.get(sc);
                if (byTarget != null && byTarget.containsKey(e.getValue().id())
                        && byTarget.get(e.getValue().id()).containsKey(e.getKey())) return false;
            }
            return true;
        });
    }

    /** Сброс (остановка сервера). */
    public static void clear() {
        CLAIMS.clear();
        HELD.clear();
        lastCleanup = 0;
    }
}
