package ua.empirecraft.armor.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import ua.empirecraft.armor.Wardrobe;

/**
 * Only the outermost layer is drawn: clothing slots hide under worn armor, and rings
 * and amulets sit below gloves. Inner armor layers live in item data, so the outer
 * stack is the only piece that renders on its own.
 */
@Mixin(targets="top.theillusivec4.curios.client.render.CuriosLayer",remap=false)
public abstract class CurioLayerFilterMixin {
    @Shadow @Final private RenderLayerParent<?,?> renderLayerParent;

    @Inject(method="render",at=@At("HEAD"),cancellable=true,remap=false)
    private void empirecraft$outerLayersOnly(PoseStack pose,MultiBufferSource buffer,int light,LivingEntity entity,
            float limbSwing,float limbSwingAmount,float partialTicks,float ageInTicks,float netHeadYaw,float headPitch,CallbackInfo callback) {
        callback.cancel();
        final Player player=entity instanceof Player p?p:null;
        final RenderLayerParent<?,?> parent=renderLayerParent;
        pose.pushPose();
        List<Map.Entry<String, top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler>> sections=new ArrayList<>();
        CuriosApi.getCuriosInventory(entity).ifPresent(handler->handler.getCurios().forEach((id,stacks)->sections.add(Map.entry(id,stacks))));
        // Mittens go on first so gloves, drawn later, cover them.
        sections.sort(Comparator.comparingInt(entry->layerRank(entry.getKey())));
        for(Map.Entry<String, top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler> section:sections) {
            String id=section.getKey();
            if(Wardrobe.covered(player,id))continue;
            top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler stacks=section.getValue();
            IDynamicStackHandler equipped=stacks.getStacks();
            IDynamicStackHandler cosmetic=stacks.getCosmeticStacks();
            NonNullList<Boolean> renderStates=stacks.getRenders();
            for(int i=0;i<equipped.getSlots();i++) {
                boolean renderable=renderStates.size()>i&&renderStates.get(i)!=Boolean.FALSE;
                ItemStack stack=cosmetic.getStackInSlot(i);
                boolean isCosmetic=true;
                if(stack.isEmpty()&&renderable) {
                    stack=equipped.getStackInSlot(i);
                    isCosmetic=false;
                }
                if(stack.isEmpty())continue;
                SlotContext context=new SlotContext(id,entity,i,isCosmetic,renderable);
                ItemStack shown=stack;
                CuriosRendererRegistry.getRenderer(stack.getItem()).ifPresent(renderer->
                    empirecraft$render(renderer,shown,context,pose,parent,buffer,light,limbSwing,limbSwingAmount,partialTicks,ageInTicks,netHeadYaw,headPitch));
            }
        }
        pose.popPose();
    }

    /** Lower ranks are drawn first; a later layer hides the one underneath it. */
    private static int layerRank(String id) {
        return switch(id) {
            case "mittens" -> 0;
            case "gloves" -> 100;
            default -> 50;
        };
    }

    @SuppressWarnings({"rawtypes","unchecked"})
    private static void empirecraft$render(ICurioRenderer renderer,ItemStack stack,SlotContext context,PoseStack pose,
            RenderLayerParent<?,?> parent,MultiBufferSource buffer,int light,float limbSwing,float limbSwingAmount,
            float partialTicks,float ageInTicks,float netHeadYaw,float headPitch) {
        renderer.render(stack,context,pose,(RenderLayerParent)parent,buffer,light,limbSwing,limbSwingAmount,partialTicks,ageInTicks,netHeadYaw,headPitch);
    }
}
