package com.radar.bathhouse.gametest;

import com.mojang.authlib.GameProfile;
import com.radar.bathhouse.clue.Clue;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A player that goes through the same doors as a real one: joined to the server over an in-memory channel, ticked by
 * its connection, moved by movement packets, clicking through the game mode, and hearing what the server tells it.
 */
final class Bot {
    final ServerPlayer player;
    /** What the mod told the player; the chatter of other tests and of the game itself is left out. */
    final List<String> chat = new ArrayList<>();
    String actionBar = "";
    /** Translation keys of the mod that the player has seen raw. */
    final Set<String> untranslated = new TreeSet<>();
    private final EmbeddedChannel channel;

    private Bot(ServerPlayer player, EmbeddedChannel channel) {
        this.player = player;
        this.channel = channel;
    }

    /** Joins in survival mode, standing in the middle of the given block (test-relative). */
    static Bot join(GameTestHelper helper, BlockPos relative) {
        BlockPos abs = helper.absolutePos(relative);
        return join(helper.getLevel(), new Vec3(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5));
    }

    static Bot join(ServerLevel level, Vec3 at) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "bot"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        Bot bot = new Bot(player, channel);
        player.setGameMode(GameType.SURVIVAL);
        bot.teleport(level, at);
        return bot;
    }

    void leave() {
        player.server.getPlayerList().remove(player);
        channel.close();
    }

    /** One tick of the player's connection — what the server does for every online player. */
    void tick() {
        player.connection.tick();
        drain();
    }

    /** Reads the packets the server sent and answers those a client must answer. */
    private void drain() {
        player.connection.resumeFlushing(); // during a tick the server holds packets back until its end
        Object message;
        while ((message = channel.readOutbound()) != null) {
            if (message instanceof ClientboundSystemChatPacket packet) {
                if (!fromMod(packet.content())) {
                    continue;
                }
                if (packet.overlay()) {
                    actionBar = packet.content().getString();
                } else {
                    chat.add(packet.content().getString());
                }
            } else if (message instanceof ClientboundPlayerPositionPacket packet) {
                player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(packet.getId()));
            } else if (message instanceof ClientboundKeepAlivePacket packet) {
                player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(packet.getId()));
            } else if (message instanceof net.minecraft.network.protocol.game.ClientboundBundlePacket bundle) {
                for (Packet<?> ignored : bundle.subPackets()) {
                    // nothing in bundles needs an answer
                }
            }
        }
    }

    /** Whether any part of the text is a translation of this mod; collects those that are missing on the way. */
    private boolean fromMod(Component text) {
        boolean mod = false;
        if (text.getContents() instanceof TranslatableContents contents) {
            if (contents.getKey().contains("bathhouse")) {
                mod = true;
                if (!Language.getInstance().has(contents.getKey())) {
                    untranslated.add(contents.getKey());
                }
            }
            for (Object arg : contents.getArgs()) {
                mod |= arg instanceof Component component && fromMod(component);
            }
        }
        for (Component sibling : text.getSiblings()) {
            mod |= fromMod(sibling);
        }
        return mod;
    }

    /** Reads what the mod shows in the world. */
    List<String> read(List<Clue> clues) {
        return clues.stream().map(clue -> {
            fromMod(clue.text());
            return clue.text().getString();
        }).toList();
    }

    String read(Component text) {
        fromMod(text);
        return text.getString();
    }

    boolean heard(String part) {
        return chat.stream().anyMatch(line -> line.contains(part));
    }

    // ------------------------------------------------------------------------------------------------ moving

    void teleport(ServerLevel level, Vec3 to) {
        player.teleportTo(level, to.x, to.y, to.z, 0.0F, 0.0F);
        player.resetFallDistance();
        drain();
    }

    void teleport(GameTestHelper helper, BlockPos relative, double dy) {
        BlockPos abs = helper.absolutePos(relative);
        teleport(helper.getLevel(), new Vec3(abs.getX() + 0.5, abs.getY() + dy, abs.getZ() + 0.5));
    }

    /** One movement packet. */
    void step(double dx, double dy, double dz, boolean onGround) {
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(
                player.getX() + dx, player.getY() + dy, player.getZ() + dz, onGround));
        drain();
    }

    void sneak(boolean sneaking) {
        player.setShiftKeyDown(sneaking);
    }

    // ------------------------------------------------------------------------------------------------ hands

    void hold(ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    ItemStack held() {
        return player.getMainHandItem();
    }

    int count(net.minecraft.world.item.Item item) {
        return player.getInventory().countItem(item);
    }

    /** A right click on a block, in the order the vanilla client does it: each hand on the block, then the item itself. */
    InteractionResult click(BlockPos pos, Direction face) {
        return click(pos, face, Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5)));
    }

    /** The same at a certain point of that face. */
    InteractionResult click(BlockPos pos, Direction face, Vec3 at) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, at);
        BlockHitResult hit = new BlockHitResult(at, face, pos, false);
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            InteractionResult result = player.gameMode.useItemOn(player, player.level(), stack, hand, hit);
            if (result.consumesAction() || result == InteractionResult.FAIL) {
                drain();
                return result;
            }
            stack = player.getItemInHand(hand);
            if (!stack.isEmpty()) {
                result = player.gameMode.useItem(player, player.level(), stack, hand);
                if (result.consumesAction()) {
                    drain();
                    return result;
                }
            }
        }
        drain();
        return InteractionResult.PASS;
    }

    InteractionResult click(GameTestHelper helper, BlockPos relative, Direction face) {
        return click(helper.absolutePos(relative), face);
    }

    /** A right click into the air. */
    InteractionResult use() {
        InteractionResult result = InteractionResult.PASS;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.isEmpty()) {
                result = player.gameMode.useItem(player, player.level(), stack, hand);
                if (result.consumesAction()) {
                    break;
                }
            }
        }
        drain();
        return result;
    }

    void lookAt(BlockPos pos) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos));
    }
}
