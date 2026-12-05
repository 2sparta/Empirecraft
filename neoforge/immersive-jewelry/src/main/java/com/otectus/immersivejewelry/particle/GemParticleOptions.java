package com.otectus.immersivejewelry.particle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** A particle tinted in a gem's colour (gem dust, sparkles). */
public record GemParticleOptions(ParticleType<GemParticleOptions> type, int color, float scale) implements ParticleOptions {

    /** The colour and size travel as the two fields the effect reads; 1.21 dropped the command deserializer and the
     *  hand-written network writer (the type's stream codec replaces them). */
    public static ParticleType<GemParticleOptions> type(boolean alwaysShow) {
        return new ParticleType<>(alwaysShow) {
            private final MapCodec<GemParticleOptions> mapCodec = makeCodec(this);

            @Override
            public MapCodec<GemParticleOptions> codec() {
                return mapCodec;
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, GemParticleOptions> streamCodec() {
                return StreamCodec.of((buf, value) -> {
                    buf.writeInt(value.color());
                    buf.writeFloat(value.scale());
                }, buf -> new GemParticleOptions(this, buf.readInt(), buf.readFloat()));
            }
        };
    }

    private static MapCodec<GemParticleOptions> makeCodec(ParticleType<GemParticleOptions> type) {
        return RecordCodecBuilder.mapCodec(inst -> inst.group(
                Codec.INT.fieldOf("color").forGetter(GemParticleOptions::color),
                Codec.FLOAT.fieldOf("scale").forGetter(GemParticleOptions::scale)
        ).apply(inst, (color, scale) -> new GemParticleOptions(type, color, scale)));
    }

    @Override
    public ParticleType<?> getType() {
        return type;
    }
}
