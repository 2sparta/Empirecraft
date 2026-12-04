package com.otectus.immersivesmithing.util;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.item.ItemStack;

/**
 * The stack and text helpers that left {@link FriendlyByteBuf} in 1.21.1, kept under their old
 * call-site shape so packet code stays readable.
 */
public final class Buf {
    public static ItemStack readItem(FriendlyByteBuf buf) {
        return ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
    }

    public static void writeItem(FriendlyByteBuf buf, ItemStack stack) {
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
    }

    public static void writeStack(FriendlyByteBuf buf, ItemStack stack) {
        ItemStack.STREAM_CODEC.encode(buf, stack);
    }

    public static Component readComponent(FriendlyByteBuf buf) {
        return ComponentSerialization.STREAM_CODEC.decode(buf);
    }

    public static void writeComponent(FriendlyByteBuf buf, Component component) {
        ComponentSerialization.STREAM_CODEC.encode(buf, component);
    }

    public static void writeComponentOrNull(FriendlyByteBuf buf, Component component) {
        buf.writeBoolean(component != null);
        if (component != null) writeComponent(buf, component);
    }

    public static Component readComponentOrNull(FriendlyByteBuf buf) {
        return buf.readBoolean() ? readComponent(buf) : null;
    }

    private Buf() {}
}
