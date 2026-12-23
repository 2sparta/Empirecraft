package net.minecraft.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;

/** Compile-time signature only. */
public interface MultiBufferSource {
    VertexConsumer getBuffer(RenderType type);

    class BufferSource implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) { throw new AssertionError(); }
    }
}
