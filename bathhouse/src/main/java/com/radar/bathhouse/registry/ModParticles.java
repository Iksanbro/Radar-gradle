package com.radar.bathhouse.registry;

import com.radar.bathhouse.Bathhouse;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Bathhouse.MOD_ID);

    /** A big soft puff of smoke that hangs in a room. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SMOKE = PARTICLES.register("smoke", () -> new SimpleParticleType(true));
    /** The same of steam: it rises from hot stones and drifts through mist halls. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STEAM = PARTICLES.register("steam", () -> new SimpleParticleType(true));

    /** A thin wisp of steam over warm water and over the devices that make steam. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WISP = PARTICLES.register("wisp", () -> new SimpleParticleType(false));

    private ModParticles() {
    }
}
