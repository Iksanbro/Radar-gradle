package com.radar.bathhouse.network;

import com.radar.bathhouse.Bathhouse;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * What a player has just read off a hand thermometer; the client shows it on the block for a while.
 *
 * @param temperature °C
 */
public record ReadingPayload(BlockPos pos, Direction side, int temperature) implements CustomPacketPayload {
    public static final Type<ReadingPayload> TYPE = new Type<>(Bathhouse.id("reading"));
    public static final StreamCodec<ByteBuf, ReadingPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ReadingPayload::pos,
            Direction.STREAM_CODEC, ReadingPayload::side,
            ByteBufCodecs.VAR_INT, ReadingPayload::temperature,
            ReadingPayload::new);
    private static final String VERSION = "1";

    /** Set by the client part of the mod: a server never gets to see any of its classes. */
    private static Consumer<ReadingPayload> receiver = reading -> {
    };

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(VERSION).playToClient(TYPE, CODEC, (reading, context) -> receiver.accept(reading));
    }

    public static void receiveWith(Consumer<ReadingPayload> client) {
        receiver = client;
    }

    public void sendTo(ServerPlayer player) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, this);
        }
    }

    @Override
    public Type<ReadingPayload> type() {
        return TYPE;
    }
}
