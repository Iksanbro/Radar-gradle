package dev.aeroschematics.nbt;

import static dev.aeroschematics.nbt.TestNbt.stackWithComponent;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/**
 * Parts kept inside a printed block must be paid for: otherwise "print, break the block, repeat" creates them for free.
 */
class ContentChargesTest {
    private final NbtSanitizer sanitizer = TestNbt.sanitizer();

    private static CompoundTag navigationTerminal() {
        // DepotBehaviour#write: "HeldItem" is a TransportedItemStack whose "Item" is the navigation profile.
        CompoundTag route = new CompoundTag();
        route.putString("target", "minecraft:overworld 10 80 -4");
        CompoundTag held = new CompoundTag();
        held.put("Item", stackWithComponent("create_flight_control:navigation_profile", 1, "minecraft:custom_data", route));
        held.putFloat("BeltPosition", 0.5f);
        CompoundTag tag = new CompoundTag();
        tag.put("HeldItem", held);
        tag.putBoolean("navigationTerminalDefaultEnabled", true);
        tag.putInt("ocx", -2);
        return tag;
    }

    @Test
    void fullThrusterNozzleIsCharged() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("hasNozzle", true);
        assertEquals(List.of(new ContentCharges.Charge(ContentCharges.NOZZLE, 1)),
                ContentCharges.charges("create_flight_control:smart_vector_thruster", tag));
        assertEquals(List.of(new ContentCharges.Charge(ContentCharges.NOZZLE, 1)),
                ContentCharges.charges("create_flight_control:smart_vector_ion_thruster", tag));
    }

    @Test
    void thrusterWithoutNozzleAndBuiltInNozzlesAreFree() {
        assertTrue(ContentCharges.charges("create_flight_control:smart_vector_thruster", new CompoundTag()).isEmpty());
        CompoundTag small = new CompoundTag();
        small.putBoolean("hasNozzle", true);
        // Small and creative thrusters have their nozzle built in and drop none.
        assertTrue(ContentCharges.charges("create_flight_control:smart_vector_thruster_small", small).isEmpty());
    }

    @Test
    void autopilotRouteIsKeptAndItsProfileCharged() {
        CompoundTag tag = navigationTerminal();
        sanitizer.sanitizeBlockEntity("create_flight_control:navigation_terminal", tag, false);
        CompoundTag item = tag.getCompound("HeldItem").getCompound("Item");
        assertEquals("create_flight_control:navigation_profile", item.getString("id"), "the route must survive the copy");
        assertEquals("minecraft:overworld 10 80 -4", item.getCompound("components").getCompound("minecraft:custom_data").getString("target"));
        assertTrue(tag.getBoolean("navigationTerminalDefaultEnabled"));
        assertEquals(List.of(new ContentCharges.Charge("create_flight_control:navigation_profile", 1)),
                ContentCharges.charges("create_flight_control:navigation_terminal", tag));
    }

    @Test
    void emptyTerminalIsFree() {
        CompoundTag tag = new CompoundTag();
        tag.put("HeldItem", new CompoundTag());
        assertTrue(ContentCharges.charges("create_flight_control:navigation_terminal", tag).isEmpty());
        assertTrue(ContentCharges.charges("create_flight_control:navigation_profile_builder", new CompoundTag()).isEmpty());
    }

    @Test
    void ownedRopeIsChargedAsACoupling() {
        // RopeStrandHolderBehavior: the block that created the rope owns it ("OwnStrand") and drops the coupling.
        CompoundTag strand = new CompoundTag();
        strand.putString("uuid", "4b9a5c4e-6f9d-4a8f-b5a3-0d0e9f6c1a11");
        CompoundTag owner = new CompoundTag();
        owner.putBoolean("OwnStrand", true);
        owner.put("Strand", strand);
        assertEquals(List.of(new ContentCharges.Charge(ContentCharges.ROPE_COUPLING, 1)),
                ContentCharges.charges("simulated:rope_connector", owner));
        // The other end only points at it.
        CompoundTag other = new CompoundTag();
        other.putBoolean("OwnStrand", false);
        assertTrue(ContentCharges.charges("simulated:rope_connector", other).isEmpty());
        assertEquals(Tag.TAG_COMPOUND, owner.get("Strand").getId());
    }
}
