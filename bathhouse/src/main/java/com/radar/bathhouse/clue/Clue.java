package com.radar.bathhouse.clue;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

/**
 * A remark on a bath or a plunge that belongs to a place: what is wrong there, what one has to wait for, or what would make
 * it better.
 *
 * @param blocks the blocks it is about, the one that carries the text first
 */
public record Clue(Tone tone, Pictogram sign, Component text, List<BlockPos> blocks) {
    /** More blocks than this are not marked: one sees what is meant. */
    public static final int MOST_BLOCKS = 24;

    public static final StreamCodec<RegistryFriendlyByteBuf, Clue> CODEC = StreamCodec.composite(
            NeoForgeStreamCodecs.enumCodec(Tone.class), Clue::tone,
            NeoForgeStreamCodecs.enumCodec(Pictogram.class), Clue::sign,
            ComponentSerialization.STREAM_CODEC, Clue::text,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_BLOCKS)), Clue::blocks,
            Clue::new);

    /** How it is meant, and its colour. */
    public enum Tone {
        /** All is well. */
        GOOD(0x8FE07A),
        /** It would raise the level. */
        TIP(0x8CCBF2),
        /** It only takes some time. */
        SOON(0xF5C74E),
        /** The bath does not work like this. */
        BAD(0xFF7A5C);

        private final int color;

        Tone(int color) {
            this.color = color;
        }

        public int color() {
            return color;
        }
    }

    /** The block that carries the text. */
    public BlockPos pos() {
        return blocks.getFirst();
    }
}
