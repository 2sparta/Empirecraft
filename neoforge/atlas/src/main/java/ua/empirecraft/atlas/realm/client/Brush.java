package ua.empirecraft.atlas.realm.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;
import ua.empirecraft.atlas.AtlasMod;

/** Drawing with fractions of a pixel: smooth pictures and lines, which GuiGraphics cannot do. */
public final class Brush {
    private Brush() {}

    /** A picture smoothed when it is made smaller or larger. Uploads once and keeps nothing in memory. */
    public static final class Smooth extends AbstractTexture {
        private final ResourceLocation file;

        /** From a file of the mod. */
        public Smooth(ResourceLocation file) {
            this.file = file;
        }

        @Override
        public void load(ResourceManager manager) throws IOException {
            if (file == null) return;
            try (InputStream in = manager.open(file)) {
                upload(NativeImage.read(in), true, true);
            }
        }

        /** Takes the image and closes it. */
        public void upload(NativeImage image, boolean smooth, boolean repeat) {
            RenderSystem.assertOnRenderThreadOrInit();
            int levels = 0;
            if (smooth) for (int side = Math.min(image.getWidth(), image.getHeight()); side > 4 && levels < 4; side >>= 1) levels++;
            TextureUtil.prepareImage(getId(), levels, image.getWidth(), image.getHeight());
            NativeImage level = image;
            for (int i = 0; i <= levels; i++) {
                try (NativeImage current = level) {
                    current.upload(i, 0, 0, 0, 0, current.getWidth(), current.getHeight(), true, false);
                    if (i < levels) level = half(current);
                }
            }
            bind();
            RenderSystem.texParameter(TEXTURE_2D, MIN_FILTER, levels > 0 ? LINEAR_MIPMAP_LINEAR : LINEAR);
            RenderSystem.texParameter(TEXTURE_2D, MAG_FILTER, LINEAR);
            RenderSystem.texParameter(TEXTURE_2D, WRAP_S, repeat ? REPEAT : CLAMP_TO_EDGE);
            RenderSystem.texParameter(TEXTURE_2D, WRAP_T, repeat ? REPEAT : CLAMP_TO_EDGE);
        }

        /** Half the size; clear pixels do not spoil the colour of their neighbours. */
        private static NativeImage half(NativeImage from) {
            NativeImage out = new NativeImage(Math.max(1, from.getWidth() / 2), Math.max(1, from.getHeight() / 2), false);
            for (int y = 0; y < out.getHeight(); y++) for (int x = 0; x < out.getWidth(); x++) {
                int a = 0, r = 0, g = 0, b = 0;
                for (int i = 0; i < 4; i++) {
                    int c = from.getPixelRGBA(Math.min(from.getWidth() - 1, x * 2 + (i & 1)), Math.min(from.getHeight() - 1, y * 2 + (i >> 1))), alpha = c >>> 24;
                    a += alpha;
                    r += (c & 255) * alpha;
                    g += (c >> 8 & 255) * alpha;
                    b += (c >> 16 & 255) * alpha;
                }
                out.setPixelRGBA(x, y, a == 0 ? 0xFFFFFF : a / 4 << 24 | b / a << 16 | g / a << 8 | r / a);
            }
            return out;
        }
    }

    /** OpenGL's own numbers: its classes are not on the server's class path the mod is built with. */
    private static final int TEXTURE_2D = 0x0DE1, MIN_FILTER = 0x2801, MAG_FILTER = 0x2800, WRAP_S = 0x2802, WRAP_T = 0x2803,
            LINEAR = 0x2601, LINEAR_MIPMAP_LINEAR = 0x2703, REPEAT = 0x2901, CLAMP_TO_EDGE = 0x812F;

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AtlasMod.MOD_ID, path);
    }

    private static final java.util.Map<String, ResourceLocation> PICTURES = new java.util.HashMap<>();

    /** A picture of {@code textures/map}. */
    public static ResourceLocation picture(String name) {
        return PICTURES.computeIfAbsent(name, k -> {
            ResourceLocation id = id("map/" + k);
            Minecraft.getInstance().getTextureManager().register(id, new Smooth(id("textures/map/" + k + ".png")));
            return id;
        });
    }

    /** Several textured quads of one picture, drawn together by {@link #end}. */
    public static final class Quads {
        private final BufferBuilder buffer;
        private final Matrix4f pose;
        private final ResourceLocation texture;

        Quads(GuiGraphics graphics, ResourceLocation texture) {
            graphics.flush();
            this.texture = texture;
            this.pose = new Matrix4f(graphics.pose().last().pose());
            this.buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, texture == null ? DefaultVertexFormat.POSITION_COLOR : DefaultVertexFormat.POSITION_TEX_COLOR);
        }

        public Quads corner(double x, double y, double u, double v, int color) {
            var vertex = buffer.addVertex(pose, (float) x, (float) y, 0);
            if (texture != null) vertex.setUv((float) u, (float) v);
            vertex.setColor(color);
            return this;
        }

        public Quads rect(double left, double top, double right, double bottom, double u0, double v0, double u1, double v1, int color) {
            return corner(left, top, u0, v0, color).corner(left, bottom, u0, v1, color).corner(right, bottom, u1, v1, color).corner(right, top, u1, v0, color);
        }

        public void end() {
            MeshData mesh = buffer.build();
            if (mesh == null) return;
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            if (texture == null) RenderSystem.setShader(GameRenderer::getPositionColorShader);
            else {
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, texture);
            }
            BufferUploader.drawWithShader(mesh);
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
        }
    }

    public static void image(GuiGraphics graphics, ResourceLocation texture, double left, double top, double right, double bottom, int color) {
        new Quads(graphics, texture).rect(left, top, right, bottom, 0, 0, 1, 1, color).end();
    }

    /** Fills the rectangle with a repeating picture; {@code u}, {@code v}: where its corner is, {@code tile}: the size of one repeat. */
    public static void tiled(GuiGraphics graphics, ResourceLocation texture, double left, double top, double right, double bottom, double u, double v, double tile, int color) {
        new Quads(graphics, texture).rect(left, top, right, bottom, u, v, u + (right - left) / tile, v + (bottom - top) / tile, color).end();
    }

    /** Darkens the left and the right edge of a rectangle. */
    public static void sides(GuiGraphics graphics, double left, double top, double right, double bottom, double deep, int dark) {
        int clear = dark & 0xFFFFFF;
        new Quads(graphics, null)
                .corner(left, top, 0, 0, dark).corner(left, bottom, 0, 0, dark).corner(left + deep, bottom, 0, 0, clear).corner(left + deep, top, 0, 0, clear)
                .corner(right - deep, top, 0, 0, clear).corner(right - deep, bottom, 0, 0, clear).corner(right, bottom, 0, 0, dark).corner(right, top, 0, 0, dark)
                .end();
    }

    public static int alpha(int color, double alpha) {
        return (int) Math.round((color >>> 24) * Math.max(0, Math.min(1, alpha))) << 24 | color & 0xFFFFFF;
    }

    public static int mix(int a, int b, double t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int from = a >>> shift & 255, to = b >>> shift & 255;
            out |= (int) Math.round(from + (to - from) * t) << shift;
        }
        return out;
    }
}
