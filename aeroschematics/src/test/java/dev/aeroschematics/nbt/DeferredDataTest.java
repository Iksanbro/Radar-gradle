package dev.aeroschematics.nbt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

/**
 * The schematicannon prints block by block: links between blocks that are not all there yet are held back and handed
 * over once the whole structure stands (otherwise Flight Control and Simulated drop them on the next tick).
 */
class DeferredDataTest {
    private static CompoundTag computer() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", DeferredData.COMPUTER);
        ListTag thrusters = new ListTag();
        CompoundTag entry = new CompoundTag();
        entry.putInt("rx", -2);
        thrusters.add(entry);
        tag.put("linkedThrusters", thrusters);
        tag.put("linkedControllers", new ListTag());
        tag.putBoolean("working", true);
        tag.putInt("mode", 0);
        return tag;
    }

    private static CompoundTag thruster() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "create_flight_control:smart_vector_thruster");
        tag.putInt("ocx", 2);
        tag.putInt("ocy", 3);
        tag.putInt("ocz", 2);
        tag.putInt("flameColor", 65280);
        return tag;
    }

    private static CompoundTag ropeOwner() {
        CompoundTag strand = new CompoundTag();
        strand.putString("uuid", "4b9a5c4e-6f9d-4a8f-b5a3-0d0e9f6c1a11");
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "simulated:rope_connector");
        tag.putBoolean("OwnStrand", true);
        tag.put("Strand", strand);
        return tag;
    }

    @Test
    void computerIsPrintedWithoutLinksAndGetsThemBack() {
        CompoundTag prepared = computer();
        assertTrue(DeferredData.has(prepared));
        CompoundTag printed = DeferredData.without(prepared);
        assertFalse(printed.contains("linkedThrusters"));
        assertFalse(printed.contains("linkedControllers"));
        assertTrue(printed.getBoolean("working"), "settings are printed right away");
        CompoundTag completed = DeferredData.complete(printed, prepared);
        assertEquals(prepared.get("linkedThrusters"), completed.get("linkedThrusters"));
        assertNull(DeferredData.complete(completed, prepared), "nothing left to hand over");
    }

    @Test
    void flightControlBlocksWaitForTheirComputer() {
        CompoundTag prepared = thruster();
        assertTrue(DeferredData.has(prepared));
        CompoundTag printed = DeferredData.without(prepared);
        assertFalse(printed.contains("ocx"));
        assertEquals(65280, printed.getInt("flameColor"));
        // Fuel pumped in while printing is kept: only the held-back keys are merged.
        printed.putInt("fluidAmountMb", 500);
        CompoundTag completed = DeferredData.complete(printed, prepared);
        assertEquals(2, completed.getInt("ocx"));
        assertEquals(500, completed.getInt("fluidAmountMb"));
    }

    @Test
    void ropeOwnerGetsItsRopeOnceBothEndsStand() {
        CompoundTag prepared = ropeOwner();
        assertTrue(DeferredData.has(prepared));
        CompoundTag printed = DeferredData.without(prepared);
        assertFalse(printed.getBoolean("OwnStrand"));
        assertFalse(printed.contains("Strand"));
        CompoundTag completed = DeferredData.complete(printed, prepared);
        assertTrue(completed.getBoolean("OwnStrand"));
        assertEquals(prepared.getCompound("Strand"), completed.getCompound("Strand"));
        assertNull(DeferredData.complete(completed, prepared));
    }

    @Test
    void otherBlocksArePrintedAsTheyAre() {
        CompoundTag chest = new CompoundTag();
        chest.putString("id", "minecraft:chest");
        chest.putInt("ocx", 4); // not a Flight Control block: an unrelated key with the same name
        assertFalse(DeferredData.has(chest));
        assertFalse(DeferredData.has(null));
        CompoundTag end = new CompoundTag();
        end.putString("id", "simulated:rope_connector");
        end.putBoolean("OwnStrand", false);
        assertFalse(DeferredData.has(end), "the far end of a rope only points at it");
    }
}
