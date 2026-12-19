package dev.radarfcs.block;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import dev.radarfcs.link.LinkRegistry;
import dev.radarfcs.registry.FcsRegistry;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Мост сети: ничего не хранит - объединяемые сети берутся из передатчиков на его гранях ({@link LinkRegistry#joined}).
 * Раз в секунду считает для сводки (очки инженера, ПКМ): сколько сетей на нём и сколько всего объединено.
 */
public class NetworkBridgeBlockEntity extends BlockEntity implements IHaveGoggleInformation {
    /** Сетей передатчиков на самом мосту и всего сетей в объединении (с другими мостами). */
    private int direct, joined;

    public NetworkBridgeBlockEntity(BlockPos pos, BlockState state) {
        super(FcsRegistry.NETWORK_BRIDGE_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, NetworkBridgeBlockEntity be) {
        if (level.getGameTime() % 20 != Math.floorMod(pos.hashCode(), 20)) return;
        int d = LinkRegistry.directNetworksOf(level, pos).size(), j = LinkRegistry.networksOf(level, pos).size();
        if (d != be.direct || j != be.joined) {
            be.direct = d;
            be.joined = j;
            level.sendBlockUpdated(pos, state, state, 3);
        }
    }

    /** Мост работает - на нём передатчики хотя бы двух разных сетей. */
    public boolean working() {
        return direct >= 2;
    }

    public Component describe() {
        if (!working()) return Component.translatable("radar_fcs.bridge.idle", direct).withStyle(ChatFormatting.GOLD);
        return Component.translatable("radar_fcs.bridge.joins", direct, joined).withStyle(ChatFormatting.AQUA);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.radar_fcs.network_bridge").withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.literal("    ").append(describe()));
        return true;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("Direct", direct);
        tag.putInt("Joined", joined);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        direct = tag.getInt("Direct");
        joined = tag.getInt("Joined");
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        handleUpdateTag(pkt.getTag(), registries);
    }
}
