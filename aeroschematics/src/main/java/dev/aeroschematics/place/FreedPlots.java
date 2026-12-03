package dev.aeroschematics.place;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * Plots of physics structures that were removed a moment ago. Sable frees the plot slot at once, but tearing the old
 * structure down goes on for a while (chunk tickets and light updates for the plot's chunks, block entities unlinking
 * from their partners by position). A copy printed into that very plot right away gets hit by all of it: its chunks are
 * unloaded under it, thrusters lose their computer link... So freshly freed plots are left alone for a while.
 */
public final class FreedPlots {
    /** How long (game ticks) a freed plot is not reused while other plots are free. */
    static final long QUARANTINE_TICKS = 200;

    private static final Map<SubLevelContainer, Tracker> TRACKERS = Collections.synchronizedMap(new WeakHashMap<>());

    private FreedPlots() {
    }

    /** Starts watching {@code level} (cheap, call every tick). */
    public static void watch(ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null && !TRACKERS.containsKey(container)) {
            Tracker tracker = new Tracker(level);
            container.addObserver(tracker);
            TRACKERS.put(container, tracker);
        }
    }

    /** Whether the plot at global plot coordinates ({@code plotX}, {@code plotZ}) was freed within the quarantine. */
    public static boolean isRecentlyFreed(SubLevelContainer container, int plotX, int plotZ) {
        Tracker tracker = TRACKERS.get(container);
        return tracker != null && tracker.isRecentlyFreed(ChunkPos.asLong(plotX, plotZ));
    }

    private static final class Tracker implements SubLevelObserver {
        /** Weak: the container (a weak key above) is owned by the level, so a strong reference would keep both alive. */
        private final WeakReference<ServerLevel> level;
        private final Map<Long, Long> freedAt = new HashMap<>();

        Tracker(ServerLevel level) {
            this.level = new WeakReference<>(level);
        }

        private long now() {
            ServerLevel level = this.level.get();
            return level == null ? Long.MAX_VALUE : level.getGameTime();
        }

        @Override
        public void onSubLevelRemoved(SubLevel subLevel, SubLevelRemovalReason reason) {
            if (reason == SubLevelRemovalReason.REMOVED) {
                this.freedAt.put(subLevel.getPlot().plotPos.toLong(), this.now());
            }
        }

        @Override
        public void onSubLevelAdded(SubLevel subLevel) {
            // Taken again (by Sable itself or anyone else): no longer ours to protect.
            this.freedAt.remove(subLevel.getPlot().plotPos.toLong());
        }

        @Override
        public void tick(SubLevelContainer container) {
            long now = this.now();
            this.freedAt.values().removeIf(time -> now - time >= QUARANTINE_TICKS || now < time);
        }

        boolean isRecentlyFreed(long plot) {
            Long time = this.freedAt.get(plot);
            long now = this.now();
            return time != null && now >= time && now - time < QUARANTINE_TICKS;
        }
    }
}
