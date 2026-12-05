package ua.posters;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4d;
import org.joml.Quaterniond;

public final class CBCModels {
   private final JsonModels models;

   public CBCModels(JsonModels var1) {
      this.models = var1;
   }

   public List<Mesh.Triangle> mount(Map<String, String> var1, double var2, double var4, int var6) {
      if (Double.isFinite(var2) && Double.isFinite(var4)) {
         boolean var7 = var1.getOrDefault("vertical_direction", "down").equals("up");
         Quaterniond var8 = var7 ? new Quaterniond().rotationZ(Math.PI).rotateY(Math.toRadians(var2)) : new Quaterniond().rotationY(Math.toRadians(-var2));
         ArrayList var9 = new ArrayList<>(this.models.block("createbigcannons:cannon_mount", var1, var6));
         Matrix4d var10 = new Matrix4d().translate(0.0, var7 ? -1.0 : 1.0, 0.0).translate(0.5, 0.5, 0.5).rotate(var8).translate(-0.5, -0.5, -0.5);
         var9.addAll(Mesh.transform(this.models.model("createbigcannons:block/cannon_mount/rotating_mount", var6), var10, 0, Integer.MIN_VALUE));
         Quaterniond var11 = new Quaterniond(var8).rotateX(Math.toRadians(var7 ? var4 : -var4));
         Matrix4d var12 = new Matrix4d()
            .translate(0.0, var7 ? -2.0 : 2.0, 0.0)
            .translate(0.5, 0.5, 0.5)
            .rotate(var11)
            .rotateY(Math.PI)
            .translate(-0.5, -0.5, -0.5);
         var9.addAll(Mesh.transform(this.models.model("createbigcannons:block/cannon_carriage/carriage_axle", var6), var12, 0, Integer.MIN_VALUE));
         String var13 = var1.getOrDefault("facing", "north");
         String var14 = !var13.equals("east") && !var13.equals("west") ? "x" : "z";
         var9.addAll(this.models.block("create:shaft", Map.of("axis", var14), var6));
         double var15 = var7 ? -Math.PI / 2 : Math.PI / 2;
         Matrix4d var17 = new Matrix4d().translate(0.5, 0.5, 0.5).rotateX(var15).translate(-0.5, -0.5, -0.5);
         var9.addAll(Mesh.transform(this.models.model("create:block/shaft_half", var6), var17, 0, Integer.MIN_VALUE));
         return List.copyOf(var9);
      } else {
         throw new IllegalArgumentException("mount angles");
      }
   }

   public static double defaultYaw(String var0) {
      return switch (var0) {
         case "south" -> 0.0;
         case "west" -> 90.0;
         case "north" -> 180.0;
         case "east" -> 270.0;
         default -> 0.0;
      };
   }
}
