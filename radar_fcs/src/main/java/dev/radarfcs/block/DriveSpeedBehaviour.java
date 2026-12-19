package dev.radarfcs.block;

import com.google.common.collect.ImmutableList;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import java.util.function.BooleanSupplier;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Скорость выхода привода орудия - свой значок на боковой грани (как скорость творческого мотора Create): удерживать
 * ПКМ - доска с рядами «прямо» и «реверс», 1..100 % (наибольшая доля входа, которую выдаёт привод). Значение со знаком:
 * минус - реверс (выход крутится в обратную сторону).
 */
public class DriveSpeedBehaviour extends ScrollValueBehaviour {
    public static final BehaviourType<DriveSpeedBehaviour> TYPE = new BehaviourType<>("radar_fcs_drive_speed");
    public static final int MAX = 100;

    public DriveSpeedBehaviour(SmartBlockEntity be, BooleanSupplier pitch) {
        super(Component.translatable("radar_fcs.drive.speed.title"), be, new SpeedBox(pitch));
        between(-MAX, MAX);
        value = MAX;
    }

    /** Наибольшая доля входа на выходе, 0.01..1. */
    public float fraction() {
        return Math.max(1, Math.min(MAX, Math.abs(value))) / (float) MAX;
    }

    public boolean reversed() {
        return value < 0;
    }

    /** Задать (игровые тесты): проценты 1..100, reverse - реверс. */
    public void set(int percent, boolean reverse) {
        int v = Math.max(1, Math.min(MAX, percent));
        setValue(reverse ? -v : v);
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
        return new ValueSettingsBoard(label, MAX, 10,
                ImmutableList.of(Component.translatable("radar_fcs.drive.speed.forward").withStyle(ChatFormatting.BOLD),
                        Component.translatable("radar_fcs.drive.speed.reverse").withStyle(ChatFormatting.BOLD)),
                new ValueSettingsFormatter(this::formatSettings));
    }

    public MutableComponent formatSettings(ValueSettings s) {
        return Component.literal((s.row() == 1 ? "⟲ " : "") + Math.max(1, s.value()) + "%");
    }

    @Override
    public void setValueSettings(Player player, ValueSettings s, boolean ctrlDown) {
        int v = Math.max(1, Math.min(MAX, s.value()));
        int signed = s.row() == 1 ? -v : v;
        if (signed == value) return;
        setValue(signed);
        playFeedbackSound(this);
    }

    @Override
    public ValueSettings getValueSettings() {
        return new ValueSettings(value < 0 ? 1 : 0, Math.abs(value));
    }

    @Override
    public String formatValue() {
        return (value < 0 ? "⟲" : "") + Math.max(1, Math.abs(value)) + "%";
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    /** Свой номер в пакете Create (рядом с пределами поворота 7300, 7301). */
    @Override
    public int netId() {
        return 7302;
    }

    @Override
    public String getClipboardKey() {
        return "DriveSpeed";
    }

    @Override
    public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        nbt.putInt("DriveSpeed", value);
    }

    @Override
    public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        int v = nbt.contains("DriveSpeed") ? nbt.getInt("DriveSpeed") : MAX;
        value = v == 0 ? MAX : Math.max(-MAX, Math.min(MAX, v));
    }

    /** Значок на боковой грани под пределами поворота (курс) или правее них (наклон). */
    static class SpeedBox extends ValueBoxTransform.Sided {
        private final BooleanSupplier pitch;

        SpeedBox(BooleanSupplier pitch) {
            this.pitch = pitch;
        }

        @Override
        protected Vec3 getSouthLocation() {
            return pitch.getAsBoolean() ? VecHelper.voxelSpace(12, 8, 15.5) : VecHelper.voxelSpace(8, 3.7, 15.5);
        }

        @Override
        public float getScale() {
            return 0.4F;
        }

        @Override
        protected boolean isSideActive(BlockState state, Direction direction) {
            return !state.hasProperty(DirectionalKineticBlock.FACING)
                    || direction.getAxis() != state.getValue(DirectionalKineticBlock.FACING).getAxis();
        }
    }
}
