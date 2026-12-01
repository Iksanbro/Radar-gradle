package dev.radarfcs.compat.rocket;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import dev.radarfcs.core.EngageSettings.Category;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Тепловая головка самонаведения (нос ракеты CBC Enchanced Shells): какие типы целей она ищет после пуска - из списка
 * типов целей вычислителя. Ищет и захватывает цель сама (без сети); захваченную цель не меняет.
 */
public class HeatNoseBlockEntity extends BlockEntity implements IHaveGoggleInformation,
        com.simibubi.create.api.schematic.nbt.PartialSafeNBT {
    /** По умолчанию - корабли и мобы. */
    public static final int DEFAULT = bit(Category.SHIPS) | bit(Category.MOBS);
    /** Все типы, которые может искать головка: без снарядов и ракет (ракеты их не перехватывают). */
    public static final int ALL = java.util.Arrays.stream(Category.values()).filter(Category::rocketTarget).mapToInt(HeatNoseBlockEntity::bit).sum();
    /** Тепловизор включается через столько тиков после старта: 0.1-10 с, по умолчанию 2 с. */
    public static final int SEEK_MIN = 2, SEEK_MAX = 200, SEEK_DEFAULT = 40;
    private int categories = DEFAULT;
    private int seekDelay = SEEK_DEFAULT;

    public HeatNoseBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static int bit(Category c) {
        return 1 << c.ordinal();
    }

    public int categories() {
        return categories;
    }

    public int seekDelay() {
        return seekDelay;
    }

    public static int clampDelay(int ticks) {
        return Math.max(SEEK_MIN, Math.min(SEEK_MAX, ticks));
    }

    /** Типы целей и задержка включения тепловизора (тиков). */
    public void setSettings(int mask, int delay) {
        seekDelay = clampDelay(delay);
        setCategories(mask);
    }

    public void setCategories(int mask) {
        categories = mask & ALL;
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /** Тики -> «2.0». */
    public static String seconds(int ticks) {
        return String.format(Locale.ROOT, "%.1f", ticks / 20.0);
    }

    /** Список типов целей для подсказок. */
    public static MutableComponent describe(int mask) {
        MutableComponent out = Component.empty();
        boolean first = true;
        for (Category c : Category.values()) {
            if ((mask & bit(c)) == 0) continue;
            if (!first) out.append(", ");
            out.append(Component.translatable("radar_fcs.gui.type_short." + c.name().toLowerCase(Locale.ROOT)));
            first = false;
        }
        return first ? Component.translatable("radar_fcs.rocket_nose.no_types") : out;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Targets", categories);
        tag.putInt("SeekDelay", seekDelay);
    }

    /** Схематика Create: типы целей и задержка тепловизора ставятся пушкой схематик вместе с блоком. */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Targets", categories);
        tag.putInt("SeekDelay", seekDelay);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        categories = tag.contains("Targets") ? tag.getInt("Targets") & ALL : DEFAULT;
        seekDelay = tag.contains("SeekDelay") ? clampDelay(tag.getInt("SeekDelay")) : SEEK_DEFAULT;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag t = super.getUpdateTag(registries);
        t.putInt("Targets", categories);
        t.putInt("SeekDelay", seekDelay);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // настройка сохраняется в предмете: сломали и поставили - те же типы целей
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        CompoundTag t = new CompoundTag();
        t.putInt("Targets", categories);
        t.putInt("SeekDelay", seekDelay);
        components.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        var data = input.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag t = data.copyTag();
            if (t.contains("Targets")) categories = t.getInt("Targets") & ALL;
            if (t.contains("SeekDelay")) seekDelay = clampDelay(t.getInt("SeekDelay"));
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.radar_fcs.heat_seeker_nose")).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("    ").append(Component.translatable("radar_fcs.rocket_nose.targets", describe(categories)))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("    ").append(Component.translatable("radar_fcs.rocket_nose.seek_delay", seconds(seekDelay)))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("    ").append(Component.translatable("radar_fcs.rocket_nose.heat_goggles")).withStyle(ChatFormatting.GRAY));
        return true;
    }
}
