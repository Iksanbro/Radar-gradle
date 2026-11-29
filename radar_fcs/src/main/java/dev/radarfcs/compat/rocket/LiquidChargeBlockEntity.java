package dev.radarfcs.compat.rocket;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import dev.radarfcs.registry.FcsRegistry;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Бак жидкостного ракетного заряда: 1 ведро топлива из {@link RocketFuels}; уровень - в окошке блока. */
public class LiquidChargeBlockEntity extends BlockEntity implements IHaveGoggleInformation,
        com.simibubi.create.api.schematic.nbt.PartialSafeNBT {
    private final FluidTank tank = new FluidTank(RocketFuels.CAPACITY, RocketFuels::accepts) {
        @Override
        protected void onContentsChanged() {
            changed();
        }
    };

    public LiquidChargeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public FluidTank tank() {
        return tank;
    }

    public FluidStack fuel() {
        return tank.getFluid();
    }

    private void changed() {
        setChanged();
        if (level == null || level.isClientSide) return;
        BlockState st = getBlockState();
        int lvl = LiquidChargeBlock.levelOf(tank.getFluidAmount());
        if (st.hasProperty(LiquidChargeBlock.LEVEL) && st.getValue(LiquidChargeBlock.LEVEL) != lvl) {
            level.setBlock(worldPosition, st.setValue(LiquidChargeBlock.LEVEL, lvl), 3);
        } else {
            level.sendBlockUpdated(worldPosition, st, st, 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Fuel", tank.writeToNBT(registries, new CompoundTag()));
    }

    /**
     * Схематика Create: топливо ставится вместе с зарядом. Пушка схематик требует заряд с тем же топливом не меньше
     * этого количества ({@link LiquidChargeBlock#getRequiredItems}) - заливку не размножить.
     */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tank.isEmpty()) tag.put("Fuel", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("Fuel"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // топливо - в предмете: сломали (или сняли ключом) и поставили - заряд с тем же топливом
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!tank.isEmpty()) components.set(FcsRegistry.ROCKET_FUEL.get(), SimpleFluidContent.copyOf(tank.getFluid()));
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        SimpleFluidContent c = input.get(FcsRegistry.ROCKET_FUEL.get());
        if (c != null) tank.setFluid(c.copy());
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Fuel");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.radar_fcs.liquid_rocket_charge")).withStyle(ChatFormatting.GOLD));
        for (Component line : LiquidChargeItem.describe(tank.getFluid())) tooltip.add(Component.literal("    ").append(line));
        return true;
    }
}
