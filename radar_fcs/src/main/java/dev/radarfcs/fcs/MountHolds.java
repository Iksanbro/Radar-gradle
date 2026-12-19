package dev.radarfcs.fcs;

import dev.radarfcs.compat.CbcMount;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Сборка и разборка станка CBC через передатчик на нём (ПКМ пустой рукой по радарному или орудийному передатчику,
 * стоящему на станке). Разобранный так станок вычислитель (и встроенный вычислитель камеры) сам не собирает, пока его
 * не соберут снова - передатчиком или кнопкой «Собрать» вычислителя: станки «держатся разобранными» (SavedData измерения).
 */
public final class MountHolds extends SavedData {
    private static final String NAME = "radar_fcs_mount_holds";
    private final Set<Long> held = new HashSet<>();

    private static MountHolds get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(MountHolds::new, MountHolds::load, null), NAME);
    }

    /** Станок разобран игроком через передатчик - вычислитель его не собирает. */
    public static boolean held(ServerLevel level, BlockPos mount) {
        MountHolds h = get(level);
        if (h.held.isEmpty() || !h.held.contains(mount.asLong())) return false;
        if (!level.isLoaded(mount) || CbcMount.of(level.getBlockEntity(mount)) != null) return true;
        h.held.remove(mount.asLong());                                  // станка больше нет
        h.setDirty();
        return false;
    }

    /** Снять удержание (станок собирают снова). */
    public static void release(ServerLevel level, BlockPos mount) {
        MountHolds h = get(level);
        if (h.held.remove(mount.asLong())) h.setDirty();
    }

    private static void hold(ServerLevel level, BlockPos mount) {
        MountHolds h = get(level);
        if (h.held.add(mount.asLong())) h.setDirty();
    }

    /**
     * ПКМ по передатчику на станке: собранный - разобрать (и держать разобранным), разобранный - собрать.
     * false - под передатчиком не станок CBC.
     */
    public static boolean toggle(ServerLevel level, BlockPos mount, Player player) {
        if (!level.isLoaded(mount)) return false;
        CbcMount d = CbcMount.of(level.getBlockEntity(mount));
        if (d == null || !d.isValid()) return false;
        if (d.isAssembled()) {
            if (d.firePowered()) d.setFire(false, 0);
            d.disassemble();
            hold(level, mount);
            player.displayClientMessage(Component.translatable("radar_fcs.link.mount_disassembled").withStyle(ChatFormatting.GRAY), true);
        } else {
            release(level, mount);
            boolean ok = d.assemble() && d.isAssembled();
            String err = d.assemblyError();
            player.displayClientMessage(ok ? Component.translatable("radar_fcs.link.mount_assembled").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("radar_fcs.link.mount_assemble_failed", err == null ? "?" : err).withStyle(ChatFormatting.GOLD), true);
        }
        return true;
    }

    private static MountHolds load(CompoundTag tag, HolderLookup.Provider registries) {
        MountHolds h = new MountHolds();
        for (long p : tag.getLongArray("Held")) h.held.add(p);
        return h;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("Held", held.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }
}
