package dev.radarfcs.link;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Камеры измерения, которые монитор камер должен видеть и в выгруженных чанках: позиция, сеть, имя, целеуказатель ли,
 * орудия. Радарная сеть ({@link LinkRegistry}) знает только загруженных участников - выгруженная камера пропадала из
 * списка монитора и не работала. Запись обновляет сама камера (загрузка, раз в секунду, смена имени, сети, орудий) и
 * удаляет при снятии блока; выгрузка чанка запись не трогает. Камеры на кораблях Sable не записываются: выгруженный
 * корабль чанком не загрузить.
 */
public final class CameraIndex extends SavedData {
    private static final String NAME = "radar_fcs_cameras";

    /** Запись камеры. */
    public record Entry(UUID network, String name, boolean designator, long[] guns) {
        boolean same(Entry o) {
            return o != null && network.equals(o.network) && name.equals(o.name) && designator == o.designator
                    && java.util.Arrays.equals(guns, o.guns);
        }
    }

    private final Map<BlockPos, Entry> cameras = new HashMap<>();

    public static CameraIndex get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(CameraIndex::new, CameraIndex::load, null), NAME);
    }

    @Nullable
    public Entry get(BlockPos pos) {
        return cameras.get(pos);
    }

    public Map<BlockPos, Entry> all() {
        return java.util.Collections.unmodifiableMap(cameras);
    }

    public void put(BlockPos pos, Entry e) {
        if (e.same(cameras.get(pos))) return;
        cameras.put(pos.immutable(), e);
        setDirty();
    }

    public void remove(BlockPos pos) {
        if (cameras.remove(pos) != null) setDirty();
    }

    private static CameraIndex load(CompoundTag tag, HolderLookup.Provider registries) {
        CameraIndex idx = new CameraIndex();
        for (Tag t : tag.getList("Cameras", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (!c.hasUUID("Net")) continue;
            idx.cameras.put(BlockPos.of(c.getLong("Pos")), new Entry(c.getUUID("Net"), c.getString("Name"), c.getBoolean("Des"),
                    c.getLongArray("Guns")));
        }
        return idx;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        cameras.forEach((pos, e) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("Pos", pos.asLong());
            c.putUUID("Net", e.network());
            c.putString("Name", e.name());
            c.putBoolean("Des", e.designator());
            c.putLongArray("Guns", e.guns());
            list.add(c);
        });
        tag.put("Cameras", list);
        return tag;
    }
}
