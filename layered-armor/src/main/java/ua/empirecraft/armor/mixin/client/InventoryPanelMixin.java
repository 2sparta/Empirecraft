package ua.empirecraft.armor.mixin.client;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import ua.empirecraft.armor.*;
import ua.empirecraft.armor.client.*;
/** Opens the armor layer grid as a side panel of the normal inventory instead of a separate menu. */
@Mixin(value=InventoryScreen.class,remap=false)
public abstract class InventoryPanelMixin extends AbstractContainerScreen<InventoryMenu> {
    @Unique private static final float[][] EMPIRECRAFT$TINT={{1f,.78f,.58f},{.78f,.82f,.88f},{.66f,.8f,1f}};
    /** Layer hints as real Epic Knights outfits: gambeson, chainmail, plate. */
    @Unique private static final String[][] EMPIRECRAFT$GHOST_IDS={{"coif","gambeson_chestplate","pantyhose","gambeson_boots"},
        {"chainmail_helmet","chainmail_chestplate","chainmail_leggings","chainmail_boots"},
        {"norman_helmet","platemail_chestplate","platemail_leggings","platemail_boots"}};
    @Unique private static ItemStack[][] EMPIRECRAFT$GHOSTS;
    protected InventoryPanelMixin(InventoryMenu menu,Inventory inventory,Component title){super(menu,inventory,title);}
    @Unique private LayerInventory empirecraft$state(){return ((LayerInventoryAccess)menu).empirecraft$layers();}
    @Unique private boolean empirecraft$open(){LayerInventory state=empirecraft$state();return state!=null&&state.expanded();}
    @Unique private static ItemStack[][] empirecraft$ghosts(){
        if(EMPIRECRAFT$GHOSTS==null) {
            EMPIRECRAFT$GHOSTS=new ItemStack[3][4];
            ItemStack[] vanilla={new ItemStack(Items.IRON_HELMET),new ItemStack(Items.IRON_CHESTPLATE),new ItemStack(Items.IRON_LEGGINGS),new ItemStack(Items.IRON_BOOTS)};
            for(int rank=0;rank<3;rank++)for(int body=0;body<4;body++) {
                var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("magistuarmory",EMPIRECRAFT$GHOST_IDS[rank][body]));
                EMPIRECRAFT$GHOSTS[rank][body]=item==null||net.minecraft.world.item.ItemStack.EMPTY.getItem()==item?vanilla[body]:new ItemStack(item);
            }
        }
        return EMPIRECRAFT$GHOSTS;
    }
    @Unique private net.minecraft.world.entity.player.Player empirecraft$player(){return this.minecraft!=null?this.minecraft.player:null;}
    @Unique private int empirecraft$curiosRows(){
        int count=CuriosPanel.of(empirecraft$player()).length;
        return count==0?0:(count+3)/4;
    }
    @Unique private int empirecraft$panelBottom(){
        int rows=empirecraft$curiosRows();
        if(rows==0)return LayerInventory.PANEL_BOTTOM;
        return CuriosPanel.panelBottom(rows);
    }
    @Inject(remap=false,method="m_7856_()V",at=@At("TAIL"))
    private void layout(CallbackInfo ci) {
        if(!empirecraft$open())return;
        int before=leftPos;
        int centered=(width-imageWidth+LayerInventory.WIDTH)/2;
        int minimum=LayerInventory.WIDTH+2;
        leftPos=centered<minimum?minimum:centered;
        PanelShift.shift(children(),leftPos-before);
    }
    @Inject(remap=false,method="m_7286_(Lnet/minecraft/client/gui/GuiGraphics;FII)V",at=@At("TAIL"))
    private void panel(GuiGraphics gui,float partial,int x,int y,CallbackInfo ci) {
        if(!empirecraft$open())return;
        int left=leftPos-LayerInventory.WIDTH,right=leftPos-2,top=topPos+LayerInventory.PANEL_TOP,bottom=topPos+empirecraft$panelBottom();
        gui.fill(left-1,top-1,right+1,bottom+1,0xff000000);
        gui.fill(left,top,right,bottom,0xffc6c6c6);
        gui.fill(left,top,left+1,bottom,0xffffffff);
        gui.fill(left,top,right,top+1,0xffffffff);
        gui.fill(left,bottom-1,right,bottom,0xff555555);
        gui.fill(right-1,top,right,bottom,0xff555555);
        for(int rank=0;rank<3;rank++)for(int body=0;body<4;body++) {
            int sx=leftPos+LayerInventory.ORIGIN_X+body*LayerInventory.STEP,sy=topPos+LayerInventory.ORIGIN_Y+rank*LayerInventory.STEP;
            gui.fill(sx-1,sy-1,sx+17,sy+17,0xff8b8b8b);
            gui.fill(sx,sy,sx+16,sy+16,0xff373737);
            gui.fill(sx,sy,sx+16,sy+1,0xff2b2b2b);
            gui.fill(sx,sy,sx+1,sy+16,0xff2b2b2b);
        }
        int curiosTop=topPos+LayerInventory.ORIGIN_Y+3*LayerInventory.STEP+6;
        for(int i=0;i<empirecraft$curiosRows()*4;i++) {
            int sx=leftPos+LayerInventory.ORIGIN_X+(i%4)*LayerInventory.STEP,sy=curiosTop+(i/4)*LayerInventory.STEP;
            gui.fill(sx-1,sy-1,sx+17,sy+17,0xff8b8b8b);
            gui.fill(sx,sy,sx+16,sy+16,0xff373737);
            gui.fill(sx,sy,sx+16,sy+1,0xff2b2b2b);
            gui.fill(sx,sy,sx+1,sy+16,0xff2b2b2b);
        }
        for(int rank=0;rank<3;rank++) {
            int band=topPos+LayerInventory.ORIGIN_Y+rank*LayerInventory.STEP;
            gui.fill(left+2,band-3,left+5,band+LayerInventory.STEP-3,empirecraft$colour(rank));
        }
        int band=curiosTop-4;
        gui.fill(left+2,band,left+5,band+empirecraft$curiosRows()*LayerInventory.STEP,empirecraft$colour(2));
    }
    @Inject(remap=false,method="m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",at=@At("TAIL"))
    private void ghosts(GuiGraphics gui,int x,int y,float partial,CallbackInfo ci) {
        if(!empirecraft$open())return;
        for(int rank=0;rank<3;rank++)for(int body=0;body<4;body++) {
            Slot slot=menu.getSlot(LayerInventory.FIRST+rank*4+body);
            if(slot==null||!slot.isActive()||slot.hasItem())continue;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1f,1f,1f,.35f);
            gui.renderFakeItem(empirecraft$ghosts()[rank][body],leftPos+LayerInventory.ORIGIN_X+body*LayerInventory.STEP,topPos+LayerInventory.ORIGIN_Y+rank*LayerInventory.STEP);
            RenderSystem.setShaderColor(1f,1f,1f,1f);
            RenderSystem.disableBlend();
        }
        int curiosTop=topPos+LayerInventory.ORIGIN_Y+3*LayerInventory.STEP+6;
        CuriosPanel.Entry[] entries=CuriosPanel.of(empirecraft$player());
        for(int i=0;i<entries.length;i++) {
            CuriosPanel.Entry entry=entries[i];
            int sx=leftPos+LayerInventory.ORIGIN_X+(i%4)*LayerInventory.STEP,sy=curiosTop+(i/4)*LayerInventory.STEP;
            if(!entry.stack.isEmpty())gui.renderFakeItem(entry.stack,sx,sy);
        }
        if(hoveredSlot!=null) {
            int hoverIndex=-1;
            for(int i=0;i<entries.length;i++) {
                int sx=leftPos+LayerInventory.ORIGIN_X+(i%4)*LayerInventory.STEP,sy=curiosTop+(i/4)*LayerInventory.STEP;
                if(x>=sx&&x<sx+16&&y>=sy&&y<sy+16)hoverIndex=i;
            }
            if(hoverIndex>=0) {
                CuriosPanel.Entry entry=entries[hoverIndex];
                gui.renderTooltip(font,CuriosPanel.label(entry.id),x,y);
            }
        }
        Slot hovered=hoveredSlot;
        if(hovered!=null&&hovered.index>=LayerInventory.FIRST&&hovered.index<LayerInventory.FIRST+LayerInventory.COUNT) {
            int index=hovered.index-LayerInventory.FIRST;
            gui.renderTooltip(font,ArmorLabels.slot(index/4,index%4),x,y);
        }
    }
    @Unique private static int empirecraft$colour(int rank) {
        float[] tint=EMPIRECRAFT$TINT[rank];
        return 0xff000000|((int)(tint[0]*255)<<16)|((int)(tint[1]*255)<<8)|(int)(tint[2]*255);
    }
    @Inject(remap=false,method="m_6774_(IIIIDD)Z",at=@At("HEAD"),cancellable=true)
    private void inside(int left,int top,int mouseX,int mouseY,double x,double y,CallbackInfoReturnable<Boolean> cir) {
        if(empirecraft$open()&&x>=leftPos-LayerInventory.WIDTH&&x<leftPos&&y>=topPos+LayerInventory.PANEL_TOP&&y<topPos+empirecraft$panelBottom())cir.setReturnValue(PanelShift.FALSE);
    }
}
