package com.radar.bathhouse.registry;

import com.radar.bathhouse.Bathhouse;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sounds of the instruments. What they are made of stands in assets/bathhouse/sounds.json. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Bathhouse.MOD_ID);

    /** A finger on the glass. */
    public static final DeferredHolder<SoundEvent, SoundEvent> GAUGE_TAP = sound("block.bath_gauge.tap");
    /** The bath is ready. */
    public static final DeferredHolder<SoundEvent, SoundEvent> GAUGE_READY = sound("block.bath_gauge.ready");
    /** Somebody is breathing fumes. */
    public static final DeferredHolder<SoundEvent, SoundEvent> GAUGE_ALARM = sound("block.bath_gauge.alarm");
    /** The next page of the bath board is being written. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CHALK = sound("block.bath_board.write");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Bathhouse.id(name)));
    }

    private ModSounds() {
    }
}
