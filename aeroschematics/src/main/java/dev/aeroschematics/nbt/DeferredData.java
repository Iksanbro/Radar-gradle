package dev.aeroschematics.nbt;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/**
 * Block data that must not reach a block before the whole structure stands. The schematicannon prints block by block,
 * and some blocks drop links to blocks that are not there yet:
 * <ul>
 *     <li>a Create: Flight Control computer that is switched on forgets every linked thruster (and mount, flap
 *     bearing) whose block is missing, and a thruster forgets its computer (or swivel mount) when that block is
 *     missing: both sides of Flight Control links wait;</li>
 *     <li>a Simulated rope owner (connector, winch) whose far end is missing cuts its rope and drops the coupling.</li>
 * </ul>
 * Such blocks are printed without these parts; once every block has landed the parts are handed over
 * ({@link #complete}). Creative placement puts all blocks down in one go and needs none of this.
 */
public final class DeferredData {
    public static final String COMPUTER = "create_flight_control:flight_control_computer";
    private static final String FLIGHT_CONTROL = "create_flight_control:";
    private static final Map<String, List<String>> KEYS_BY_TYPE = Map.of(
            COMPUTER, List.of("linkedThrusters", "linkedMounts", "linkedFlapBearings", "linkedControllers"));
    /** Offsets of every Flight Control block to its computer / swivel mount. */
    private static final List<String> FLIGHT_CONTROL_LINK_KEYS = List.of("ocx", "ocy", "ocz", "osmx", "osmy", "osmz");
    private static final String OWN_STRAND = "OwnStrand";
    private static final String STRAND = "Strand";

    private DeferredData() {
    }

    private static boolean ownsRope(CompoundTag data) {
        return data.getBoolean(OWN_STRAND) && data.contains(STRAND, Tag.TAG_COMPOUND);
    }

    private static List<String> keys(String type) {
        List<String> keys = KEYS_BY_TYPE.getOrDefault(type, List.of());
        if (!type.startsWith(FLIGHT_CONTROL)) {
            return keys;
        }
        List<String> all = new java.util.ArrayList<>(keys);
        all.addAll(FLIGHT_CONTROL_LINK_KEYS);
        return all;
    }

    /** Whether printing {@code data} block by block needs a part held back. */
    public static boolean has(@Nullable CompoundTag data) {
        if (data == null) {
            return false;
        }
        if (ownsRope(data)) {
            return true;
        }
        for (String key : keys(data.getString("id"))) {
            if (data.contains(key)) {
                return true;
            }
        }
        return false;
    }

    /** A copy of {@code data} without the held-back parts. */
    public static CompoundTag without(CompoundTag data) {
        CompoundTag copy = data.copy();
        if (ownsRope(copy)) {
            copy.remove(STRAND);
            copy.putBoolean(OWN_STRAND, false);
        }
        for (String key : keys(copy.getString("id"))) {
            copy.remove(key);
        }
        return copy;
    }

    /**
     * The data the printed block should load to get its held-back parts: its {@code current} data (whatever happened
     * to it since it landed) plus the parts from the {@code prepared} print data. {@code null} if there is nothing to
     * hand over (already done, e.g. when resuming after a restart).
     */
    @Nullable
    public static CompoundTag complete(CompoundTag current, CompoundTag prepared) {
        CompoundTag merged = current.copy();
        boolean changed = false;
        if (ownsRope(prepared) && !current.getBoolean(OWN_STRAND) && !current.contains(STRAND)) {
            merged.putBoolean(OWN_STRAND, true);
            merged.put(STRAND, prepared.getCompound(STRAND).copy());
            changed = true;
        }
        for (String key : keys(prepared.getString("id"))) {
            Tag wanted = prepared.get(key);
            if (wanted != null && !Objects.equals(wanted, current.get(key))) {
                merged.put(key, wanted.copy());
                changed = true;
            }
        }
        return changed ? merged : null;
    }
}
