/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.gui.GuiGraphics
 *  net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
 *  net.minecraft.network.chat.Component
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.entity.player.Inventory
 *  net.minecraft.world.inventory.AbstractContainerMenu
 */
package ua.empirecraft.weavers.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import ua.empirecraft.weavers.DyemakingMenu;

public final class DyemakingScreen
extends AbstractContainerScreen<DyemakingMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath((String)"weaversparadise", (String)"textures/gui/weaversparadise.png");

    public DyemakingScreen(DyemakingMenu dyemakingMenu, Inventory inventory, Component component) {
        super(dyemakingMenu, inventory, component);
        this.imageWidth = 176;
        this.imageHeight = 222;
        this.titleLabelY = 4;
        this.inventoryLabelY = 106;
    }

    protected void renderBg(GuiGraphics guiGraphics, float f, int n, int n2) {
        guiGraphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
    }
}

