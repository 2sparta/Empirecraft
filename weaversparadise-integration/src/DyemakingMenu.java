package xox.labvorty.weaversparadise.gui.menu;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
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
    public static final int TEMPLATE = 12, PIGMENT = 1, ACCENT = 2, BOTTLE = 11;
    public static final int OUTPUT_X = 141, TEMPLATE_X = 17, PIGMENT_X = 44, ACCENT_X = 71, BOTTLE_X = 98, SLOT_Y = 40;
    private static final int STATION_SLOTS = 5, PLAYER_MAIN_END = STATION_SLOTS + 27;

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

        addInput(TEMPLATE, TEMPLATE_X, stack -> MedievalDyes.findTemplate(stack) != null);
        addInput(PIGMENT, PIGMENT_X, stack -> MedievalDyes.isPigment(stack, false));
        addInput(ACCENT, ACCENT_X, stack -> MedievalDyes.isPigment(stack, true));
        addInput(BOTTLE, BOTTLE_X, MedievalDyes::isBottle);
        slots.put(0, m_38897_(new Slot(preview, 0, OUTPUT_X, SLOT_Y) {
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
                inputs.m_7407_(PIGMENT, 1);
                if (entry.pattern()) inputs.m_7407_(ACCENT, 1);
                inputs.m_7407_(BOTTLE, 1);
                inputs.m_6596_();
                refresh();
            }
        }));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                m_38897_(new Slot(inventory, col + (row + 1) * 9, 8 + col * 18, 92 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            m_38897_(new Slot(inventory, col, 8 + col * 18, 150));
        }
        refresh();
    }

    private void addInput(int index, int x, Predicate<ItemStack> filter) {
        slots.put(index, m_38897_(new Slot(inputs, index, x, SLOT_Y) {
            @Override
            public boolean m_5857_(ItemStack stack) { return filter.test(stack); }
        }));
    }

    private PaletteEntry ready() {
        PaletteEntry entry = MedievalDyes.findTemplate(inputs.m_8020_(TEMPLATE));
        if (entry == null || !MedievalDyes.isBottle(inputs.m_8020_(BOTTLE))
                || !inputs.m_8020_(PIGMENT).m_150930_(entry.pigmentItem())) return null;
        if (entry.pattern() && !inputs.m_8020_(ACCENT).m_150930_(entry.accentItem())) return null;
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
        if (index < 0 || index >= f_38839_.size()) return ItemStack.f_41583_;
        refresh();
        Slot slot = f_38839_.get(index);
        if (!slot.m_6657_() || !slot.m_8010_(player)) return ItemStack.f_41583_;
        ItemStack stack = slot.m_7993_();
        ItemStack original = stack.m_41777_();
        if (index < STATION_SLOTS) {
            if (!m_38903_(stack, STATION_SLOTS, f_38839_.size(), true)) return ItemStack.f_41583_;
        } else if (!m_38903_(stack, 0, STATION_SLOTS - 1, false)) {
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

    @Override
    public Map<Integer, Slot> get() { return slots; }
}
