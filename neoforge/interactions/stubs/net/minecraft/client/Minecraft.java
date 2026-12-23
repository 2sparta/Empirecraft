package net.minecraft.client;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;

/** Compile-time signature only. */
public class Minecraft {
    public final LevelRenderer levelRenderer = null;

    public static Minecraft getInstance() { throw new AssertionError(); }
    public RenderBuffers renderBuffers() { throw new AssertionError(); }
}
