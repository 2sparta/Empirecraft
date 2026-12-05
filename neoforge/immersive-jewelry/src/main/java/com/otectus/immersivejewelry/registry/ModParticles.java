package com.otectus.immersivejewelry.registry;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.particle.GemParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(BuiltInRegistries.PARTICLE_TYPE, ImmersiveJewelry.MOD_ID);

    /** Fine coloured dust thrown off the wheel. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<GemParticleOptions>> GEM_DUST = PARTICLES.register("gem_dust",
            () -> GemParticleOptions.type(false));
    /** A four-pointed twinkle in the gem's colour. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<GemParticleOptions>> GEM_SPARKLE = PARTICLES.register("gem_sparkle",
            () -> GemParticleOptions.type(false));
    /** A tiny warm spark from a prong or a polishing wheel. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> METAL_SPARK = PARTICLES.register("metal_spark",
            () -> new SimpleParticleType(false));

    private ModParticles() {}
}
