/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.BlockPos
 *  net.minecraft.network.chat.Component
 *  net.minecraft.world.MenuProvider
 *  net.minecraft.world.entity.player.Inventory
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.inventory.AbstractContainerMenu
 */
package ua.empirecraft.weavers;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import ua.empirecraft.weavers.DyemakingMenu;

public final class StationMenu
implements MenuProvider {
    private final BlockPos pos;

    private StationMenu(BlockPos blockPos) {
        this.pos = blockPos;
    }

    public static MenuProvider at(BlockPos blockPos) {
        return new StationMenu(blockPos);
    }

    public Component getDisplayName() {
        return Component.translatable((String)"weaversparadise.medieval.station");
    }

    public AbstractContainerMenu createMenu(int n, Inventory inventory, Player player) {
        return new DyemakingMenu(n, inventory, this.pos);
    }
}

