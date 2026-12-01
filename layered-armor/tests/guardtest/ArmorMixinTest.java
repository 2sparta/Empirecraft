package guardtest;

import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.service.MixinService;

public final class ArmorMixinTest {
  public static void main(String[] args)throws Exception {
    MixinBootstrap.init();var env=MixinEnvironment.getDefaultEnvironment();env.setSide(MixinEnvironment.Side.CLIENT);
    try(var archive=new java.util.jar.JarFile(args[0])){
      for(String config:archive.getManifest().getMainAttributes().getValue("MixinConfigs").split(",")){
        Mixins.addConfiguration(config.trim());
      }
    }
    var service=(OfflineMixinService)MixinService.getService();var transformer=service.transformer();
    com.llamalad7.mixinextras.MixinExtrasBootstrap.init();
    for(String name:new String[]{"net.minecraft.world.inventory.AbstractContainerMenu","net.minecraft.world.inventory.InventoryMenu","net.minecraft.client.gui.screens.inventory.InventoryScreen","net.minecraft.world.entity.player.Inventory","net.minecraft.world.entity.LivingEntity","net.minecraft.world.entity.player.Player","net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer","top.theillusivec4.curios.common.inventory.container.CuriosContainer","top.theillusivec4.curios.client.gui.GuiEventHandler"}){
      var node=service.getClassNode(name);boolean changed=transformer.transformClass(env,name,node);
      if(name.endsWith("HumanoidArmorLayer")) {
        if(changed)throw new AssertionError("Inner armor rendering must not replace the native outer-piece renderer");
        System.out.println("OUTER_ARMOR_RENDER_PASS native HumanoidArmorLayer remains unchanged");
      }else if(!changed)throw new AssertionError("Missing compatibility hook: "+name);
      var writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);node.accept(writer);node=new ClassNode();new ClassReader(writer.toByteArray()).accept(node,ClassReader.EXPAND_FRAMES);
      boolean helper=false;
      for(var method:node.methods){
        if((method.access&0x0500)==0)new Analyzer<>(new BasicVerifier()).analyze(node.name,method);
        for(var instruction:method.instructions)if(instruction instanceof MethodInsnNode call&&call.owner.startsWith("ua/empirecraft/armor/"))helper=true;
      }
      if(!helper && !name.endsWith("HumanoidArmorLayer") && !name.endsWith("GuiEventHandler"))throw new AssertionError("Compatibility helper missing: "+name);
      System.out.println("ARMOR_MIXIN_PASS exact installed bytecode "+name);
    }
  }
}
