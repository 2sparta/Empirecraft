package net.perelom.body;

import net.minecraft.resources.ResourceLocation;

public enum InjuryType {
   NONE(null),
   SCRATCH(ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/scratch.png")),
   BITE(ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/bite.png")),
   FRACTURE(ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/fracture.png")),
   OPEN_WOUND(ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/scratch.png")),
   BRUISE(ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/bruise.png")),
   BURN(ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/burn.png")),
   DISLOCATION(ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/dislocation.png")),
   OPEN_FRACTURE(ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/fracture.png")),
   GUNSHOT(ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/gunshot.png")),
   ARROW_WOUND(ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/arrow_wound.png"));

   private final ResourceLocation textureLocation;

   InjuryType(ResourceLocation nullxx) {
      this.textureLocation = nullxx;
   }

   public ResourceLocation getTextureLocation() {
      return this.textureLocation;
   }

   public boolean isInjured() {
      return this != NONE;
   }

   public static InjuryType fromString(String var0) {
      if (var0 == null) {
         return NONE;
      }

      try {
         return valueOf(var0.toUpperCase());
      } catch (IllegalArgumentException var2) {
         return NONE;
      }
   }
}
