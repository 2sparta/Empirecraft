package ua.empirecraft.townymap.contact.mixin;

import java.util.UUID;
import ua.empirecraft.townymap.contact.ContactMail;
import ua.empirecraft.townymap.contact.FairMailboxData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="com.flechazo.contact.common.storage.PlayerMailboxData")
public abstract class ContactMailboxDataMixin implements FairMailboxData {
    @Unique private CompoundTag empirecraft$fairMail=new CompoundTag();
    @Override public CompoundTag empirecraft$fairMail(){return empirecraft$fairMail;}
    @Override public void empirecraft$fairMail(CompoundTag tag){empirecraft$fairMail=tag;}

    @Inject(method="serializeForAttachment",at=@At("RETURN"))
    private void empirecraft$save(HolderLookup.Provider registries,CallbackInfoReturnable<CompoundTag> callback){callback.getReturnValue().put(ContactMail.KEY,empirecraft$fairMail.copy());}

    @Inject(method="deserializeForAttachment",at=@At("RETURN"))
    private static void empirecraft$load(CompoundTag tag,HolderLookup.Provider registries,CallbackInfoReturnable<Object> callback){((FairMailboxData)callback.getReturnValue()).empirecraft$fairMail(tag.getCompound(ContactMail.KEY).copy());}

    @Inject(method="setMailboxData",at=@At("RETURN"))
    private void empirecraft$binding(UUID owner,ResourceKey<Level> level,BlockPos pos,CallbackInfo callback){ContactMail.bindingChanged(this,owner);}
}
