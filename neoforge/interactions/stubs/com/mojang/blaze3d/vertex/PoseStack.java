package com.mojang.blaze3d.vertex;

/** Compile-time signature only. */
public class PoseStack {
    public void pushPose() {}
    public void popPose() {}
    public void translate(double x, double y, double z) {}
    public void mulPose(org.joml.Quaternionf rotation) {}
    public void scale(float x, float y, float z) {}
    public Pose last() { throw new AssertionError(); }

    public static final class Pose {}
}
