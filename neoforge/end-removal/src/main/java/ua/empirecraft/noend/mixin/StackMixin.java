package ua.empirecraft.noend.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.noend.RawStack;
import ua.empirecraft.noend.Stacks;

/** Lets a stack of a removed End item answer as the item that replaced it, before it is read. */
@Mixin(ItemStack.class)
public abstract class StackMixin implements RawStack {
    @Shadow @Final @Mutable private Item item;

    @Unique
    @Override
    public Item empirecraft$rawItem() {
        return item;
    }

    @Inject(method = "getItem", at = @At("HEAD"))
    private void empirecraft$convert(CallbackInfoReturnable<Item> callback) {
        Item next = Stacks.replacement(item);
        if (next == item) {
            return;
        }
        item = next;
        ItemStack self = (ItemStack) (Object) this;
        self.remove(DataComponents.ATTRIBUTE_MODIFIERS);
        self.remove(DataComponents.BLOCK_ENTITY_DATA);
    }
}
