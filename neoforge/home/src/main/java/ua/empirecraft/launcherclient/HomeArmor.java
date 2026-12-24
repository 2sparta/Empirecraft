package ua.empirecraft.launcherclient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.client.ClientHooks;
import java.util.*;
/** Armor-only mannequin and models; no ClientLevel, connection, chunks or retained player world. */
public final class HomeArmor {
 private static HumanoidModel<LivingEntity> inner,outer;
 private static ArmorStand mannequin;
 private static boolean mannequinFailed;
 private static final Set<String> failures=new HashSet<>();
 public static int renderedPieces;
 public static final Set<EquipmentSlot> renderedSlots=EnumSet.noneOf(EquipmentSlot.class);
 private static final class Mannequin extends ArmorStand {
  private EnumMap<EquipmentSlot,ItemStack> items=new EnumMap<>(EquipmentSlot.class);
  Mannequin(Level level){super(EntityType.ARMOR_STAND,level);}
  @Override public ItemStack getItemBySlot(EquipmentSlot slot){return items==null?ItemStack.EMPTY:items.getOrDefault(slot,ItemStack.EMPTY);}
  @Override public void setItemSlot(EquipmentSlot slot,ItemStack stack){if(items!=null)items.put(slot,stack);}
  @Override public Iterable<ItemStack> getArmorSlots(){return HomeEquipment.SLOTS.stream().map(this::getItemBySlot).toList();}
 }
 public static void invalidate(){inner=null;outer=null;}
 @SuppressWarnings({"rawtypes","unchecked"}) public static void render(PlayerModel<?> base,PoseStack pose){
  if(!HomePortrait.active()||!HomePreferences.armor()||!HomeEquipment.known())return;
  var mc=Minecraft.getInstance();
  if(inner==null){inner=new HumanoidModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));outer=new HumanoidModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));}
  if(mannequin==null&&mc.level!=null&&!mannequinFailed)try{mannequin=new Mannequin(mc.level);}catch(Exception e){mannequinFailed=true;if(failures.add("mannequin"))com.mojang.logging.LogUtils.getLogger().warn("Home armor mannequin unavailable; using item models without an entity",e);}
  for(var slot:HomeEquipment.SLOTS)if(mannequin!=null)mannequin.setItemSlot(slot,HomeEquipment.get(slot));
  renderedSlots.clear();
  for(var slot:HomeEquipment.SLOTS){var stack=mannequin==null?HomeEquipment.get(slot):mannequin.getItemBySlot(slot);if(!(stack.getItem() instanceof ArmorItem armor))continue;
   var standard=slot==EquipmentSlot.LEGS?inner:outer;((HumanoidModel)base).copyPropertiesTo(standard);standard.setAllVisible(false);
   switch(slot){case HEAD-> {standard.head.visible=true;standard.hat.visible=true;}case CHEST->{standard.body.visible=true;standard.leftArm.visible=true;standard.rightArm.visible=true;}case LEGS->{standard.body.visible=true;standard.leftLeg.visible=true;standard.rightLeg.visible=true;}case FEET->{standard.leftLeg.visible=true;standard.rightLeg.visible=true;}default->{}}
   try{
    var model=ClientHooks.getArmorModel(mannequin,stack,slot,standard);
    draw(model,pose,stack,slot,armor);
    renderedPieces++;renderedSlots.add(slot);
   }catch(Exception e){String id=Objects.toString(BuiltInRegistries.ITEM.getKey(stack.getItem()));if(failures.add(id))com.mojang.logging.LogUtils.getLogger().warn("Could not render home armor {}",id,e);}
  }
 }
 private static void draw(Model model,PoseStack pose,ItemStack stack,EquipmentSlot slot,ArmorItem armor){
  var layers=armor.getMaterial().value().layers();
  if(layers.isEmpty())return;
  var layer=layers.get(Math.min(slot==EquipmentSlot.LEGS?1:0,layers.size()-1));
  var texture=ClientHooks.getArmorTexture(mannequin,stack,layer,slot==EquipmentSlot.LEGS,slot);
  var consumer=Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(RenderType.armorCutoutNoCull(texture));
  int color=0xFFFFFFFF;
  Integer dye=stack.get(DataComponents.DYED_COLOR)==null?null:stack.get(DataComponents.DYED_COLOR).rgb();
  if(dye!=null)color=0xFF000000|dye;
  PoseStack isolated=new PoseStack();isolated.last().pose().set(pose.last().pose());isolated.last().normal().set(pose.last().normal());
  model.renderToBuffer(isolated,consumer,0xf000f0,OverlayTexture.NO_OVERLAY,color);
 }
}
