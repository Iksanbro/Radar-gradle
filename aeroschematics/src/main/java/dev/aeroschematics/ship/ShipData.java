package dev.aeroschematics.ship;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a filled ship schematic item knows about the ship it holds. The ship itself (block data, links, wires) is kept
 * in a file on the server ({@link ShipStorage}); the item only refers to it.
 *
 * @param id         file id
 * @param name       name shown in the tooltip (the ship's Sable name, if it has one)
 * @param blocks     number of blocks of all structures
 * @param structures number of physics structures (a ship with a swivel bearing has two)
 * @param sizeX      size of the ship's bounding box along X when it was saved (whole blocks)
 * @param sizeY      height of the bounding box
 * @param sizeZ      size of the bounding box along Z
 * @param facing     horizontal direction the saving player was looking at (2D data value), the ship is placed turned
 *                   the same way relative to the placing player
 */
public record ShipData(UUID id, String name, int blocks, int structures, int sizeX, int sizeY, int sizeZ, int facing) {
    public static final Codec<ShipData> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(ShipData::id),
            Codec.STRING.optionalFieldOf("name", "").forGetter(ShipData::name),
            Codec.INT.fieldOf("blocks").forGetter(ShipData::blocks),
            Codec.INT.fieldOf("structures").forGetter(ShipData::structures),
            Codec.INT.fieldOf("size_x").forGetter(ShipData::sizeX),
            Codec.INT.fieldOf("size_y").forGetter(ShipData::sizeY),
            Codec.INT.fieldOf("size_z").forGetter(ShipData::sizeZ),
            Codec.INT.fieldOf("facing").forGetter(ShipData::facing)
    ).apply(i, ShipData::new));
    public static final StreamCodec<ByteBuf, ShipData> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public Direction savedFacing() {
        return Direction.from2DDataValue(this.facing);
    }
}
