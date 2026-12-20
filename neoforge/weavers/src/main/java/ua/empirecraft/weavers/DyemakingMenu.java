/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.BlockPos
 *  net.minecraft.network.FriendlyByteBuf
 *  net.minecraft.world.Container
 *  net.minecraft.world.SimpleContainer
 *  net.minecraft.world.entity.player.Inventory
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.inventory.AbstractContainerMenu
 *  net.minecraft.world.inventory.ClickType
 *  net.minecraft.world.inventory.MenuType
 *  net.minecraft.world.inventory.Slot
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.level.Level
 *  net.minecraft.world.level.block.entity.BlockEntity
 */
package ua.empirecraft.weavers;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import ua.empirecraft.weavers.Dyes;
import ua.empirecraft.weavers.Palette;
import ua.empirecraft.weavers.WeaversTemplates;

public final class DyemakingMenu
extends AbstractContainerMenu {
    public static final int OUTPUT_X = 146;
    public static final int OUTPUT_Y = 34;
    public static final int BOTTLE_X = 21;
    public static final int BOTTLE_Y = 78;
    public static final int TEMPLATE_X = 138;
    public static final int TEMPLATE_Y = 72;
    private static final int STATION_SLOTS = 13;
    private static final int PLAYER_MAIN_END = 40;
    public final Player entity;
    public final Level world;
    private final BlockPos pos;
    private final Container inputs;
    private final Container preview = new SimpleContainer(1);
    private final Map<Integer, Slot> stationSlots = new LinkedHashMap<Integer, Slot>();

    public DyemakingMenu(int n, Inventory inventory, BlockPos blockPos) {
        super((MenuType)WeaversTemplates.DYEMAKING.get(), n);
        int n2;
        SimpleContainer simpleContainer;
        BlockEntity blockEntity;
        this.entity = inventory.player;
        this.world = this.entity.level();
        this.pos = blockPos;
        if (!this.world.isClientSide && (blockEntity = this.world.getBlockEntity(blockPos)) instanceof Container container && container instanceof SimpleContainer sc) {
            simpleContainer = sc;
        } else {
            simpleContainer = null;
        }
        SimpleContainer simpleContainer2 = simpleContainer;
        this.inputs = simpleContainer2 != null ? simpleContainer2 : new SimpleContainer(13);
        this.addInput(12, 138, 72);
        for (n2 = 1; n2 <= 9; ++n2) {
            this.addInput(n2, DyemakingMenu.pigmentX(n2), DyemakingMenu.pigmentY(n2));
        }
        this.addInput(11, 21, 78);
        this.stationSlots.put(0, this.addSlot(new Slot(this.preview, 0, 146, 34){

            public boolean mayPlace(ItemStack itemStack) {
                return false;
            }

            public boolean mayPickup(Player player) {
                return DyemakingMenu.this.world.isClientSide || DyemakingMenu.this.stillValid(player) && DyemakingMenu.this.ready() != null && !this.getItem().isEmpty();
            }

            public void onTake(Player player, ItemStack itemStack) {
                if (DyemakingMenu.this.world.isClientSide) {
                    return;
                }
                Palette palette = DyemakingMenu.this.ready();
                if (palette == null) {
                    return;
                }
                for (int i = 1; i <= 9; ++i) {
                    DyemakingMenu.this.inputs.removeItem(i, 1);
                }
                DyemakingMenu.this.inputs.removeItem(11, 1);
                DyemakingMenu.this.inputs.setChanged();
                DyemakingMenu.this.refresh();
            }
        }));
        for (n2 = 0; n2 < 3; ++n2) {
            for (int i = 0; i < 9; ++i) {
                this.addSlot(new Slot((Container)inventory, i + (n2 + 1) * 9, 8 + i * 18, 119 + n2 * 18));
            }
        }
        for (n2 = 0; n2 < 9; ++n2) {
            this.addSlot(new Slot((Container)inventory, n2, 8 + n2 * 18, 177));
        }
        this.refresh();
    }

    public static DyemakingMenu fromNetwork(int n, Inventory inventory, FriendlyByteBuf friendlyByteBuf) {
        return new DyemakingMenu(n, inventory, friendlyByteBuf.readBlockPos());
    }

    public static int pigmentX(int n) {
        return 59 + (n - 1) % 3 * 18;
    }

    public static int pigmentY(int n) {
        return 13 + (n - 1) / 3 * 18;
    }

    private void addInput(int n, int n2, int n3) {
        this.stationSlots.put(n, this.addSlot(new Slot(this.inputs, n, n2, n3){

            public boolean mayPlace(ItemStack itemStack) {
                return Dyes.mayInsert(this.index, itemStack, DyemakingMenu.this.inputs.getItem(12));
            }
        }));
    }

    private Palette ready() {
        Palette palette = Dyes.findTemplate(this.inputs.getItem(12));
        if (palette == null || !Dyes.isBottle(this.inputs.getItem(11))) {
            return null;
        }
        for (int i = 1; i <= 9; ++i) {
            if (this.inputs.getItem(i).is(Dyes.pigmentForSlot(palette, i))) continue;
            return null;
        }
        return palette;
    }

    private void refresh() {
        ItemStack itemStack;
        if (this.world.isClientSide) {
            return;
        }
        Palette palette = this.ready();
        ItemStack itemStack2 = itemStack = palette == null ? ItemStack.EMPTY : Dyes.bottled(palette);
        if (!ItemStack.isSameItemSameComponents((ItemStack)itemStack, (ItemStack)this.preview.getItem(0))) {
            this.preview.setItem(0, itemStack);
        }
    }

    public void slotsChanged(Container container) {
        this.refresh();
        super.slotsChanged(container);
    }

    public void clicked(int n, int n2, ClickType clickType, Player player) {
        if (this.world.isClientSide || this.stillValid(player)) {
            this.refresh();
            super.clicked(n, n2, clickType, player);
            this.refresh();
        }
    }

    public boolean stillValid(Player player) {
        return this.world.isClientSide || this.world.getBlockEntity(this.pos) == this.inputs && this.inputs.stillValid(player);
    }

    public boolean canTakeItemForPickAll(ItemStack itemStack, Slot slot) {
        return slot != this.stationSlots.get(0) && super.canTakeItemForPickAll(itemStack, slot);
    }

    public ItemStack quickMoveStack(Player player, int n) {
        if (n < 0 || n >= this.slots.size() || !this.stillValid(player)) {
            return ItemStack.EMPTY;
        }
        this.refresh();
        Slot slot = (Slot)this.slots.get(n);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack itemStack = slot.getItem();
        ItemStack itemStack2 = itemStack.copy();
        if (n < 13) {
            if (!this.moveItemStackTo(itemStack, 13, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveToStation(itemStack)) {
            boolean bl;
            boolean bl2 = bl = n < 40 ? this.moveItemStackTo(itemStack, 40, this.slots.size(), false) : this.moveItemStackTo(itemStack, 13, 40, false);
            if (!bl) {
                return ItemStack.EMPTY;
            }
        }
        if (itemStack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (itemStack.getCount() == itemStack2.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, itemStack2);
        return itemStack2;
    }

    private boolean moveToStation(ItemStack itemStack) {
        if (Dyes.findTemplate(itemStack) != null || Dyes.isBottle(itemStack)) {
            return this.moveItemStackTo(itemStack, 12, 13, false) || this.moveItemStackTo(itemStack, 0, 12, false);
        }
        if (Dyes.findTemplate(this.inputs.getItem(12)) == null) {
            return false;
        }
        boolean bl = false;
        for (int i = 1; i <= 9 && !itemStack.isEmpty(); ++i) {
            Slot slot = this.stationSlots.get(i);
            if (slot.hasItem() || !slot.mayPlace(itemStack)) continue;
            slot.setByPlayer(itemStack.split(1));
            bl = true;
        }
        return !itemStack.isEmpty() && this.moveItemStackTo(itemStack, 1, 10, false) || bl;
    }
}

