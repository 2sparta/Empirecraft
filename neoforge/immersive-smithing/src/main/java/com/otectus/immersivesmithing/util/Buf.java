package com.otectus.immersivesmithing.util;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.item.ItemStack;

/**
 * The stack and text helpers that left {@link FriendlyByteBuf} in 1.21.1, kept under their old
 * call-site shape so packet code stays readable.
 */
public final class Buf {
    public static ItemStack readItem(RegistryFriendlyByteBuf buf) {
        return ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
    }

    public static void writeItem(RegistryFriendlyByteBuf buf, ItemStack stack) {
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
    }

    public static void writeStack(RegistryFriendlyByteBuf buf, ItemStack stack) {
        ItemStack.STREAM_CODEC.encode(buf, stack);
    }

    public static Component readComponent(RegistryFriendlyByteBuf buf) {
        return ComponentSerialization.STREAM_CODEC.decode(buf);
    }

    public static void writeComponent(RegistryFriendlyByteBuf buf, Component component) {
        ComponentSerialization.STREAM_CODEC.encode(buf, component);
    }

    public static void writeComponentOrNull(RegistryFriendlyByteBuf buf, Component component) {
        buf.writeBoolean(component != null);
        if (component != null) writeComponent(buf, component);
    }

    public static Component readComponentOrNull(RegistryFriendlyByteBuf buf) {
        return buf.readBoolean() ? readComponent(buf) : null;
    }

    public static ItemStack readItem(net.minecraft.network.FriendlyByteBuf buf) {
        return readItem(asRegistry(buf));
    }

    public static void writeItem(net.minecraft.network.FriendlyByteBuf buf, ItemStack stack) {
        writeItem(asRegistry(buf), stack);
    }

    public static void writeStack(net.minecraft.network.FriendlyByteBuf buf, ItemStack stack) {
        writeStack(asRegistry(buf), stack);
    }

    public static Component readComponent(net.minecraft.network.FriendlyByteBuf buf) {
        return readComponent(asRegistry(buf));
    }

    public static void writeComponent(net.minecraft.network.FriendlyByteBuf buf, Component component) {
        writeComponent(asRegistry(buf), component);
    }

    public static void writeComponentOrNull(net.minecraft.network.FriendlyByteBuf buf, Component component) {
        writeComponentOrNull(asRegistry(buf), component);
    }

    public static Component readComponentOrNull(net.minecraft.network.FriendlyByteBuf buf) {
        return readComponentOrNull(asRegistry(buf));
    }

    private static RegistryFriendlyByteBuf asRegistry(net.minecraft.network.FriendlyByteBuf buf) {
        if (buf instanceof RegistryFriendlyByteBuf registry) return registry;
        throw new IllegalArgumentException("Item payloads need a registry-aware buffer");
    }

    private Buf() {}
}
