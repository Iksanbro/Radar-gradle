package dev.aeroschematics.nbt;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Parts that live inside a block's data, are kept when printing because the copy would not work without them, and whose
 * item a player gets back when breaking the block. Create's schematicannon only charges for the block itself, so each of
 * these is charged on top (otherwise "print, break, repeat" would create the part out of nothing):
 * <ul>
 *     <li>Create: Flight Control full-size (ion) thrusters: the installed nozzle ({@code hasNozzle}), dropped again when
 *     the thruster is broken or wrenched. Small and creative thrusters have a built-in nozzle and drop none.</li>
 *     <li>Flight Control navigation terminal / profile builder: the navigation profile (the autopilot route) sits in the
 *     block as an item. The route is kept, one profile item is charged (any profile: the route is configuration).</li>
 *     <li>Simulated rope connectors and winches: a rope strand owned by the block, returned as a rope coupling when
 *     the rope is cut or the block broken.</li>
 * </ul>
 */
public final class ContentCharges {
    public record Charge(String itemId, int count) {
    }

    public static final String NOZZLE = "create_flight_control:smart_vector_thruster_nozzle";
    public static final String ROPE_COUPLING = "simulated:rope_coupling";

    private ContentCharges() {
    }

    public static List<Charge> charges(String blockEntityType, CompoundTag data) {
        List<Charge> charges = new ArrayList<>();
        switch (blockEntityType) {
            case "create_flight_control:smart_vector_thruster", "create_flight_control:smart_vector_ion_thruster" -> {
                if (data.getBoolean("hasNozzle")) {
                    charges.add(new Charge(NOZZLE, 1));
                }
            }
            case "create_flight_control:navigation_terminal", "create_flight_control:navigation_profile_builder" -> {
                CompoundTag item = data.getCompound("HeldItem").getCompound("Item");
                if (item.contains("id", Tag.TAG_STRING) && !item.getString("id").equals("minecraft:air")) {
                    int count = item.contains("count", Tag.TAG_ANY_NUMERIC) ? Math.max(1, item.getInt("count")) : 1;
                    charges.add(new Charge(item.getString("id"), count));
                }
            }
            default -> {
            }
        }
        if (blockEntityType.startsWith("simulated:") && data.getBoolean("OwnStrand") && data.contains("Strand", Tag.TAG_COMPOUND)) {
            charges.add(new Charge(ROPE_COUPLING, 1));
        }
        return charges;
    }
}
