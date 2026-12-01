package dev.radarfcs.compat.rocket;

import com.example.cbcenhancedshells.rocket.GuidedNoseConeBlock;
import com.example.cbcenhancedshells.rocket.RocketEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Прямой полёт под тягой: ракета CBC Enchanced Shells с носом наведения - управляемым носом мода, тепловой головкой
 * или программируемым носом - пока есть топливо, летит без гравитации: прямо по направлению носа, а наведение
 * доворачивает её как обычно. Топливо кончилось - гравитация возвращается, ракета падает по баллистике. Ракеты с
 * обычным носом летят как в моде (дугой).
 * <p>
 * Гравитация снарядов CBC - {@code getDefaultGravity()}, при {@code isNoGravity()} - 0; флаг уходит клиенту и
 * сохраняется с ракетой (после загрузки чанка ракета снова под присмотром или, без тяги, снова с гравитацией).
 */
public final class RocketThrustFlight {
    private static final Map<ResourceKey<Level>, List<RocketEntity>> FLYING = new HashMap<>();

    private RocketThrustFlight() {}

    static void register() {
        // после LiquidCharges: тяга жидкостных зарядов задаётся при появлении ракеты
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, EntityJoinLevelEvent.class, RocketThrustFlight::onJoin);
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Pre.class, RocketThrustFlight::onTick);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> FLYING.clear());
    }

    /** В стеке ракеты - нос наведения (управляемый нос мода, тепловая головка, программируемый нос). */
    public static boolean steered(RocketEntity rocket) {
        for (var st : rocket.getStackedBlocks()) {
            Block b = st.getBlock();
            if (b instanceof HeatNoseBlock || b instanceof NetNoseBlock || b instanceof GuidedNoseConeBlock) return true;
        }
        return false;
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof RocketEntity rocket)
                || !(e.getLevel() instanceof ServerLevel level) || !steered(rocket)) return;
        if (rocket.getThrustRemaining() > 0) {
            rocket.setNoGravity(true);
            List<RocketEntity> list = FLYING.computeIfAbsent(level.dimension(), k -> new ArrayList<>());
            if (!list.contains(rocket)) list.add(rocket);
        } else if (rocket.isNoGravity()) {
            rocket.setNoGravity(false);                                     // выгорела, пока чанк был выгружен
        }
    }

    private static void onTick(LevelTickEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        List<RocketEntity> list = FLYING.get(level.dimension());
        if (list == null || list.isEmpty()) return;
        for (Iterator<RocketEntity> it = list.iterator(); it.hasNext(); ) {
            RocketEntity r = it.next();
            if (r.isRemoved()) {
                it.remove();                                                // флаг сохранён с ракетой (выгрузка чанка)
                continue;
            }
            if (r.getThrustRemaining() <= 0) {
                r.setNoGravity(false);                                      // топливо кончилось - падает
                it.remove();
            } else if (!r.isNoGravity()) {
                r.setNoGravity(true);
            }
        }
    }
}
