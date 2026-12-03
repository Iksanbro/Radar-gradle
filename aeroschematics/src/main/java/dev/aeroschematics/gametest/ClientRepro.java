package dev.aeroschematics.gametest;

import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;

/**
 * Real-client reproduction (development only, {@code -Daeroschematics.clientRepro=true}): a game test running in the
 * client's integrated server asks the client to save a selection exactly like Create's Schematic and Quill does (on the
 * client, from the client's copy of the world), then places that file on the server.
 */
public final class ClientRepro {
    /** Selection the client should save (two corners), set by the test. */
    public static final AtomicReference<BlockPos[]> SAVE_REQUEST = new AtomicReference<>();
    /** Path of the file the client saved ("FAILED" if Create could not save). */
    public static final AtomicReference<String> SAVED_FILE = new AtomicReference<>();
    /** Final verdict of the test, read by the client to quit. */
    public static final AtomicReference<String> RESULT = new AtomicReference<>();

    private ClientRepro() {
    }

    public static boolean enabled() {
        return Boolean.getBoolean("aeroschematics.clientRepro");
    }

    /** Logs every value that differs between the schematic the server saved and the one the client saved. */
    static void logDifferences(net.minecraft.nbt.CompoundTag server, net.minecraft.nbt.CompoundTag client) {
        java.util.Map<String, String> a = new java.util.TreeMap<>();
        java.util.Map<String, String> b = new java.util.TreeMap<>();
        flatten("", server, a);
        flatten("", client, b);
        java.util.Set<String> keys = new java.util.TreeSet<>(a.keySet());
        keys.addAll(b.keySet());
        int shown = 0;
        for (String key : keys) {
            if (!java.util.Objects.equals(a.get(key), b.get(key))) {
                if (shown++ < 300) {
                    dev.aeroschematics.AeroSchematics.LOGGER.info("[client repro] diff {}: server={} client={}", key, a.get(key), b.get(key));
                }
            }
        }
        dev.aeroschematics.AeroSchematics.LOGGER.info("[client repro] {} differing values of {}", shown, keys.size());
    }

    private static void flatten(String path, net.minecraft.nbt.Tag tag, java.util.Map<String, String> out) {
        if (tag instanceof net.minecraft.nbt.CompoundTag compound) {
            for (String key : compound.getAllKeys()) {
                flatten(path + "/" + key, compound.get(key), out);
            }
        } else if (tag instanceof net.minecraft.nbt.ListTag list) {
            for (int i = 0; i < list.size(); i++) {
                flatten(path + "[" + i + "]", list.get(i), out);
            }
            if (list.isEmpty()) {
                out.put(path, "[]");
            }
        } else {
            out.put(path, String.valueOf(tag));
        }
    }
}
