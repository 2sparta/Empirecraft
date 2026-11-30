package xox.labvorty.weaversparadise.gui.menu;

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
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import ua.empirecraft.weavers.MedievalDyes;
import ua.empirecraft.weavers.MedievalDyes.PaletteEntry;
import xox.labvorty.weaversparadise.blocks.entities.DyemakingBlockEntity;
import xox.labvorty.weaversparadise.init.WeaversParadiseMenus;

public class DyemakingMenu extends AbstractContainerMenu implements java.util.function.Supplier<Map<Integer, Slot>> {
    public static final int FIRST_PIGMENT = 1, LAST_PIGMENT = 9, BOTTLE = 11, TEMPLATE = 12;
    public static final int OUTPUT_X = 146, OUTPUT_Y = 34, BOTTLE_X = 21, BOTTLE_Y = 78,
            TEMPLATE_X = 138, TEMPLATE_Y = 72;
    private static final int STATION_SLOTS = LAST_PIGMENT + 3, PLAYER_MAIN_END = STATION_SLOTS + 27;

    public final Player entity;
    public final Level world;
    public final int x, y, z;
    private final BlockPos pos;
    private final Container inputs;
    private final Container preview = new SimpleContainer(1);
    private final Map<Integer, Slot> slots = new LinkedHashMap<>();

    public DyemakingMenu(int id, Inventory inventory, FriendlyByteBuf extraData) {
        super(WeaversParadiseMenus.DYEMAKING_MENU.get(), id);
        entity = inventory.f_35978_;
        world = entity.m_9236_();
        pos = extraData == null ? BlockPos.f_121853_ : extraData.m_130135_();
        x = pos.m_123341_();
        y = pos.m_123342_();
        z = pos.m_123343_();
        inputs = !world.f_46443_ && world.m_7702_(pos) instanceof DyemakingBlockEntity station
                ? station : new SimpleContainer(13);

        addInput(TEMPLATE, TEMPLATE_X, TEMPLATE_Y);
        for (int i = FIRST_PIGMENT; i <= LAST_PIGMENT; i++) addInput(i, pigmentX(i), pigmentY(i));
        addInput(BOTTLE, BOTTLE_X, BOTTLE_Y);
        slots.put(0, m_38897_(new Slot(preview, 0, OUTPUT_X, OUTPUT_Y) {
            @Override
            public boolean m_5857_(ItemStack stack) { return false; }

            @Override
            public boolean m_8010_(Player player) {
                return world.f_46443_ || (DyemakingMenu.this.m_6875_(player) && ready() != null
                        && !m_7993_().m_41619_());
            }

            @Override
            public void m_142406_(Player player, ItemStack taken) {
                if (world.f_46443_) return;
                PaletteEntry entry = ready();
                if (entry == null) return;
                for (int i = FIRST_PIGMENT; i <= LAST_PIGMENT; i++) inputs.m_7407_(i, 1);
                inputs.m_7407_(BOTTLE, 1);
                inputs.m_6596_();
                refresh();
            }
        }));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                m_38897_(new Slot(inventory, col + (row + 1) * 9, 8 + col * 18, 119 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            m_38897_(new Slot(inventory, col, 8 + col * 18, 177));
        }
        refresh();
    }

    public static int pigmentX(int slot) { return 59 + (slot - FIRST_PIGMENT) % 3 * 18; }

    public static int pigmentY(int slot) { return 13 + (slot - FIRST_PIGMENT) / 3 * 18; }

    private void addInput(int index, int x, int y) {
        slots.put(index, m_38897_(new Slot(inputs, index, x, y) {
            @Override
            public boolean m_5857_(ItemStack stack) {
                return MedievalDyes.mayInsert(index, stack, inputs.m_8020_(TEMPLATE));
            }
        }));
    }

    private PaletteEntry ready() {
        PaletteEntry entry = MedievalDyes.findTemplate(inputs.m_8020_(TEMPLATE));
        if (entry == null || !MedievalDyes.isBottle(inputs.m_8020_(BOTTLE))) return null;
        for (int i = FIRST_PIGMENT; i <= LAST_PIGMENT; i++) {
            if (!inputs.m_8020_(i).m_150930_(entry.pigmentForSlot(i))) return null;
        }
        return entry;
    }

    private void refresh() {
        if (world.f_46443_) return;
        PaletteEntry entry = ready();
        ItemStack result = entry == null ? ItemStack.f_41583_ : MedievalDyes.bottled(entry);
        if (!ItemStack.m_41728_(result, preview.m_8020_(0))) preview.m_6836_(0, result);
    }

    @Override
    public void m_38946_() {
        refresh();
        super.m_38946_();
    }

    @Override
    public void m_150399_(int index, int button, ClickType action, Player player) {
        if (world.f_46443_ || m_6875_(player)) {
            refresh();
            super.m_150399_(index, button, action, player);
            refresh();
        }
    }

    @Override
    public boolean m_6875_(Player player) {
        return world.f_46443_ || (inputs instanceof DyemakingBlockEntity && world.m_7702_(pos) == inputs
                && inputs.m_6542_(player));
    }

    @Override
    public boolean m_5882_(ItemStack stack, Slot slot) {
        return slot != slots.get(0) && super.m_5882_(stack, slot);
    }

    @Override
    public ItemStack m_7648_(Player player, int index) {
        if (index < 0 || index >= f_38839_.size() || !m_6875_(player)) return ItemStack.f_41583_;
        refresh();
        Slot slot = f_38839_.get(index);
        if (!slot.m_6657_() || !slot.m_8010_(player)) return ItemStack.f_41583_;
        ItemStack stack = slot.m_7993_();
        ItemStack original = stack.m_41777_();
        if (index < STATION_SLOTS) {
            if (!m_38903_(stack, STATION_SLOTS, f_38839_.size(), true)) return ItemStack.f_41583_;
        } else if (!moveToStation(stack)) {
            boolean moved = index < PLAYER_MAIN_END
                    ? m_38903_(stack, PLAYER_MAIN_END, f_38839_.size(), false)
                    : m_38903_(stack, STATION_SLOTS, PLAYER_MAIN_END, false);
            if (!moved) return ItemStack.f_41583_;
        }
        if (stack.m_41619_()) slot.m_5852_(ItemStack.f_41583_);
        else slot.m_6654_();
        if (stack.m_41613_() == original.m_41613_()) return ItemStack.f_41583_;
        slot.m_142406_(player, original);
        return original;
    }

    private boolean moveToStation(ItemStack stack) {
        if (MedievalDyes.findTemplate(stack) != null || MedievalDyes.isBottle(stack)) {
            return m_38903_(stack, 0, STATION_SLOTS - 1, false);
        }
        if (MedievalDyes.findTemplate(inputs.m_8020_(TEMPLATE)) == null) return false;

        // Seed each eligible slot before merging excess into stacks for subsequent batches.
        boolean moved = false;
        for (int i = FIRST_PIGMENT; i <= LAST_PIGMENT && !stack.m_41619_(); i++) {
            Slot slot = slots.get(i);
            if (!slot.m_6657_() && slot.m_5857_(stack)) {
                slot.m_5852_(stack.m_41620_(1));
                moved = true;
            }
        }
        return (!stack.m_41619_() && m_38903_(stack, FIRST_PIGMENT, LAST_PIGMENT + 1, false)) || moved;
    }

    @Override
    public Map<Integer, Slot> get() { return slots; }
}
