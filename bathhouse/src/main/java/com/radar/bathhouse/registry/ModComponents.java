package com.radar.bathhouse.registry;

import com.mojang.serialization.Codec;
import com.radar.bathhouse.Bathhouse;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModComponents {
    /** A plain register: the factory made for components does not exist in the first builds of NeoForge 21.1. */
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Bathhouse.MOD_ID);

    /** Number of water portions held by a ladle. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> LADLE_WATER =
            COMPONENTS.register("ladle_water",
                    () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 64)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** The ladle holds hot water from the stove's tank. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> LADLE_HOT =
            COMPONENTS.register("ladle_hot",
                    () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    /** Strokes a soaked broom is still good for. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BROOM_SOAKED =
            COMPONENTS.register("broom_soaked",
                    () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 64)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** What a hand thermometer has shown last, °C. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> THERMOMETER_READING =
            COMPONENTS.register("thermometer_reading",
                    () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    private ModComponents() {
    }
}
