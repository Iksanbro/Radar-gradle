package com.radar.bathhouse.network;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.clue.Clue;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * What a player sees around after a tap on an instrument.
 *
 * @param origin the instrument
 */
public record CluesPayload(BlockPos origin, List<Clue> clues) implements CustomPacketPayload {
    public static final Type<CluesPayload> TYPE = new Type<>(Bathhouse.id("clues"));
    private static final int MOST = 16;
    public static final StreamCodec<RegistryFriendlyByteBuf, CluesPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CluesPayload::origin,
            Clue.CODEC.apply(ByteBufCodecs.list(MOST)), CluesPayload::clues,
            CluesPayload::new);
    private static final String VERSION = "1";

    /** Set by the client part of the mod: a server never gets to see any of its classes. */
    private static Consumer<CluesPayload> receiver = clues -> {
    };

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(VERSION).playToClient(TYPE, CODEC, (clues, context) -> receiver.accept(clues));
    }

    public static void receiveWith(Consumer<CluesPayload> client) {
        receiver = client;
    }

    public void sendTo(ServerPlayer player) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, this);
        }
    }

    @Override
    public Type<CluesPayload> type() {
        return TYPE;
    }
}
