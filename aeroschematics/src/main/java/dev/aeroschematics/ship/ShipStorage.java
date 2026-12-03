package dev.aeroschematics.ship;

import dev.aeroschematics.AeroSchematics;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

/**
 * Saved ships live on the server, in the world folder ({@code aeroschematics/ships/<id>.nbt}): the client never holds
 * (or edits) them, and an item only carries the id. The files use the layout of a Create schematic with Sable's
 * {@code sub_levels}, so a file can also be copied into Create's {@code schematics} folder and used there.
 */
public final class ShipStorage {
    private static final LevelResource FOLDER = new LevelResource(AeroSchematics.MOD_ID);

    private ShipStorage() {
    }

    private static Path file(MinecraftServer server, UUID id) {
        return server.getWorldPath(FOLDER).resolve("ships").resolve(id + ".nbt");
    }

    public static void save(MinecraftServer server, UUID id, CompoundTag ship) throws IOException {
        Path path = file(server, id);
        Files.createDirectories(path.getParent());
        Path temporary = path.resolveSibling(id + ".nbt.tmp");
        NbtIo.writeCompressed(ship, temporary);
        Files.move(temporary, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    @Nullable
    public static CompoundTag load(MinecraftServer server, UUID id) {
        Path path = file(server, id);
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try {
            return NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
        } catch (IOException e) {
            AeroSchematics.LOGGER.error("Cannot read saved ship {}", path, e);
            return null;
        }
    }
}
