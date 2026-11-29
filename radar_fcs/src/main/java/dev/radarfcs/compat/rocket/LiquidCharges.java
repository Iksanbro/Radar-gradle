package dev.radarfcs.compat.rocket;

import com.example.cbcenhancedshells.rocket.RocketEntity;
import dev.radarfcs.FcsMod;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Тяга ракеты с жидкостными зарядами. Площадка CBC Enchanced Shells считает наши заряды пороховыми (30 тиков тяги
 * каждый) и снимает их перед появлением ракеты; заряд, снятый в этот тик, запоминает своё топливо
 * ({@link #noteRemoved}), и появившаяся ракета получает тягу = 30 x пороховые + сумма тяги жидкостных зарядов её стека
 * (заряды - на оси площадки, в 1-3 блоках от неё). Пустой заряд тяги не даёт.
 */
public final class LiquidCharges {
    private record Pending(ResourceKey<Level> dim, BlockPos pos, long tick, int ticks) {}

    /** Тяга одного порохового заряда ES (тиков). */
    static final int POWDER_TICKS = 30;
    private static final List<Pending> PENDING = new ArrayList<>();
    @Nullable private static Field total;
    @Nullable private static EntityDataAccessor<Integer> remaining;
    private static boolean reflectFailed;

    private LiquidCharges() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, LiquidCharges::onJoin);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> PENDING.clear());
    }

    /** Предмет заряда с этим топливом. */
    public static net.minecraft.world.item.ItemStack itemWith(net.neoforged.neoforge.fluids.FluidStack fuel) {
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(RocketNoses.LIQUID_ITEM.get());
        if (!fuel.isEmpty()) stack.set(dev.radarfcs.registry.FcsRegistry.ROCKET_FUEL.get(), net.neoforged.neoforge.fluids.SimpleFluidContent.copyOf(fuel));
        return stack;
    }

    static void noteRemoved(Level level, BlockPos pos, int ticks) {
        long now = level.getGameTime();
        PENDING.removeIf(p -> now - p.tick() > 1);
        PENDING.add(new Pending(level.dimension(), pos.immutable(), now, ticks));
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || e.loadedFromDisk() || !(e.getEntity() instanceof RocketEntity rocket)
                || !(e.getLevel() instanceof ServerLevel level) || PENDING.isEmpty()) return;
        long now = level.getGameTime();
        BlockPos base = BlockPos.containing(rocket.getX(), rocket.getY() + 1e-3, rocket.getZ());
        Direction dir = rocket.getLaunchDirection();
        int liquid = 0, liquidTicks = 0;
        for (int i = 1; i <= 3; i++) {
            BlockPos at = base.relative(dir, i);
            for (var it = PENDING.iterator(); it.hasNext(); ) {
                Pending p = it.next();
                if (p.dim() != level.dimension() || now - p.tick() > 1 || !p.pos().equals(at)) continue;
                liquid++;
                liquidTicks += p.ticks();
                it.remove();
                break;
            }
        }
        if (liquid == 0) return;
        int powder = Math.max(0, rocket.getThrustTotal() / POWDER_TICKS - liquid);
        int thrust = powder * POWDER_TICKS + liquidTicks;
        if (!setThrust(rocket, thrust)) return;
        FcsMod.LOG.info("[radar_fcs] rocket {}: {} liquid charge(s) {} ticks + {} powder -> thrust {} ticks",
                rocket.getId(), liquid, liquidTicks, powder, thrust);
    }

    /** Тяга ракеты ES (всего и осталось) - полями мода (своего API нет). */
    @SuppressWarnings("unchecked")
    static boolean setThrust(RocketEntity rocket, int ticks) {
        if (reflectFailed) return false;
        try {
            if (total == null) {
                Field t = RocketEntity.class.getDeclaredField("thrustTicksTotal");
                t.setAccessible(true);
                Field r = RocketEntity.class.getDeclaredField("THRUST_REMAINING");
                r.setAccessible(true);
                remaining = (EntityDataAccessor<Integer>) r.get(null);
                total = t;
            }
            total.setInt(rocket, ticks);
            rocket.getEntityData().set(remaining, ticks);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            reflectFailed = true;
            FcsMod.LOG.warn("[radar_fcs] liquid rocket charges: cannot set rocket thrust ({}), charges count as powder", ex.toString());
            return false;
        }
    }
}
