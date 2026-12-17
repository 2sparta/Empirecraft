package ua.townyrecruits.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import journeymap.api.v2.client.model.MapImage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerPattern;
import ua.townyrecruits.map.ArmyMapData;

public final class ArmyMapTextures implements JourneyMapArmyLayer.Icons {
   private final LinkedHashMap<Object, NativeImage> textures = new LinkedHashMap<>(16, 0.75F, true);
   private final Map<String, Optional<BufferedImage>> masks = new HashMap<>();
   private final int[] colors = new int[16];

   public ArmyMapTextures() {
      for (int var1 = 0; var1 < 16; var1++) {
         this.colors[var1] = DyeColor.byId(var1).getTextureDiffuseColor();
      }
   }

   private BufferedImage mask(String var1) {
      ResourceLocation var2 = ResourceLocation.tryParse(var1);
      if (var2 == null) {
         return null;
      }

      return this.masks.computeIfAbsent(var1, var1x -> {
         ResourceLocation var3 = var2;
         ResourceLocation var4 = ResourceLocation.fromNamespaceAndPath(var3.getNamespace(), "textures/entity/banner/" + var3.getPath() + ".png");
         Optional<Resource> var5 = Minecraft.getInstance().getResourceManager().getResource(var4);
         if (var5.isEmpty()) {
            return Optional.empty();
         }

         Optional<BufferedImage> var7;
         try (InputStream var6 = var5.get().open()) {
            var7 = Optional.ofNullable(ImageIO.read(var6));
         } catch (Exception var11) {
            return Optional.empty();
         }

         return var7;
      }).orElse(null);
   }

   private NativeImage texture(Object var1, Supplier<BufferedImage> var2) {
      NativeImage var3 = this.textures.get(var1);
      if (var3 != null) {
         return var3;
      } else {
         BufferedImage var4 = (BufferedImage)var2.get();
         NativeImage var5 = new NativeImage(var4.getWidth(), var4.getHeight(), true);

         for (int var6 = 0; var6 < var4.getHeight(); var6++) {
            for (int var7 = 0; var7 < var4.getWidth(); var7++) {
               int var8 = var4.getRGB(var7, var6);
               var5.setPixelRGBA(var7, var6, var8 & -16711936 | var8 >>> 16 & 0xFF | (var8 & 0xFF) << 16);
            }
         }

         this.textures.put(var1, var5);

         while (this.textures.size() > 192) {
            Iterator var9 = this.textures.entrySet().iterator();
            Entry var10 = (Entry)var9.next();
            ((NativeImage)var10.getValue()).close();
            var9.remove();
         }

         return var5;
      }
   }

   @Override
   public MapImage unit(ArmyMapData.Unit var1) {
      NativeImage var2 = this.texture(
         List.of(var1.kind(), var1.relation(), var1.routing()), () -> ArmyMapRaster.unit(var1.kind(), var1.relation(), var1.routing())
      );
      return new MapImage(var2).setDisplayWidth(9.0).setDisplayHeight(9.0).centerAnchors().setRotation(Math.floorMod(Math.round(var1.yaw()) + 180, 360));
   }

   @Override
   public MapImage flag(ArmyMapData.Style var1, ArmyMapData.Relation var2) {
      NativeImage var3 = this.texture(new ArmyMapTextures.FlagKey(var1, var2), () -> ArmyMapRaster.flag(var1.banner(), var2, this.colors, this::mask));
      return new MapImage(var3).setDisplayWidth(22.0).setDisplayHeight(26.0).setAnchorX(5.0).setAnchorY(24.0);
   }

   @Override
   public void clear() {
      for (NativeImage var2 : this.textures.values()) {
         var2.close();
      }

      this.textures.clear();
      this.masks.clear();
   }

   private static record FlagKey(ArmyMapData.Style style, ArmyMapData.Relation relation) {
   }
}
