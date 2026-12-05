package ua.posters;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import org.joml.Matrix4d;

public final class JsonModels {
   private final ModelAssets assets;
   private final Map<String, JsonModels.Model> models = new LinkedHashMap<String, JsonModels.Model>(256, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, JsonModels.Model> var1) {
         return this.size() > 512;
      }
   };

   public JsonModels(ModelAssets var1) {
      this.assets = var1;
   }

   public List<Mesh.Triangle> block(String var1, Map<String, String> var2, int var3) {
      try {
         JsonObject var4 = this.assets.json(var1, "blockstates");
         if (var4 == null) {
            return List.of();
         } else {
            ArrayList var5 = new ArrayList();
            if (var4.has("variants")) {
               for (Entry var7 : var4.getAsJsonObject("variants").entrySet()) {
                  if (variant((String)var7.getKey(), var2)) {
                     this.apply(var5, (JsonElement)var7.getValue(), var3);
                     break;
                  }
               }
            }

            if (var4.has("multipart")) {
               for (JsonElement var11 : var4.getAsJsonArray("multipart")) {
                  JsonObject var8 = var11.getAsJsonObject();
                  if (!var8.has("when") || matches(var8.get("when"), var2)) {
                     this.apply(var5, var8.get("apply"), var3);
                  }
               }
            }

            if (var5.size() > 4096) {
               throw new IllegalArgumentException("model complexity");
            } else {
               return List.copyOf(var5);
            }
         }
      } catch (RuntimeException var9) {
         return List.of();
      }
   }

   public List<Mesh.Triangle> model(String var1, int var2) {
      try {
         return this.elements(this.resolve(ModelAssets.id(var1), new HashSet<>()), var2);
      } catch (RuntimeException var4) {
         return List.of();
      }
   }

   private void apply(List<Mesh.Triangle> var1, JsonElement var2, int var3) {
      if (var2 != null) {
         if (var2.isJsonArray()) {
            if (var2.getAsJsonArray().isEmpty()) {
               return;
            }

            var2 = var2.getAsJsonArray().get(0);
         }

         JsonObject var4 = var2.getAsJsonObject();
         if (var4.has("model")) {
            List var5 = this.model(var4.get("model").getAsString(), var3);
            Matrix4d var6 = new Matrix4d()
               .translate(0.5, 0.5, 0.5)
               .rotateY(Math.toRadians(-number(var4, "y", 0.0)))
               .rotateX(Math.toRadians(-number(var4, "x", 0.0)))
               .translate(-0.5, -0.5, -0.5);
            var1.addAll(Mesh.transform(var5, var6, 0, Integer.MIN_VALUE));
         }
      }
   }

   private JsonModels.Model resolve(String var1, Set<String> var2) {
      JsonModels.Model var3 = this.models.get(var1);
      if (var3 != null) {
         return var3;
      } else if (var2.size() <= 24 && var2.add(var1)) {
         JsonObject var4 = this.assets.json(var1, "models");
         if (var4 == null) {
            JsonModels.Model var8 = builtin(var1);
            if (var8 != null) {
               this.models.put(var1, var8);
               return var8;
            } else {
               return new JsonModels.Model(new JsonArray(), Map.of());
            }
         } else {
            JsonModels.Model var5 = var4.has("parent")
               ? this.resolve(ModelAssets.id(var4.get("parent").getAsString()), var2)
               : new JsonModels.Model(new JsonArray(), Map.of());
            HashMap var6 = new HashMap<>(var5.textures);
            if (var4.has("textures")) {
               var4.getAsJsonObject("textures").entrySet().forEach(var1x -> var6.put((String)var1x.getKey(), ((JsonElement)var1x.getValue()).getAsString()));
            }

            JsonModels.Model var7 = new JsonModels.Model(var4.has("elements") ? var4.getAsJsonArray("elements") : var5.elements, Map.copyOf(var6));
            this.models.put(var1, var7);
            return var7;
         }
      } else {
         throw new IllegalArgumentException("cyclic model");
      }
   }

   private List<Mesh.Triangle> elements(JsonModels.Model var1, int var2) {
      ArrayList var3 = new ArrayList();
      if (var1.elements.size() > 512) {
         return var3;
      } else {
         for (JsonElement var5 : var1.elements) {
            JsonObject var6 = var5.getAsJsonObject();
            double[] var7 = vec(var6.get("from"));
            double[] var8 = vec(var6.get("to"));
            if (var6.has("faces")) {
               Matrix4d var9 = new Matrix4d();
               if (var6.has("rotation")) {
                  JsonObject var10 = var6.getAsJsonObject("rotation");
                  double[] var11 = vec(var10.get("origin"));
                  double var12 = Math.toRadians(number(var10, "angle", 0.0));
                  String var14 = var10.get("axis").getAsString();
                  if (Math.abs(var12) > 0.7854081633974482) {
                     throw new IllegalArgumentException("element angle");
                  }

                  var9.translate(var11[0] / 16.0, var11[1] / 16.0, var11[2] / 16.0);
                  switch (var14) {
                     case "x":
                        var9.rotateX(var12);
                        break;
                     case "y":
                        var9.rotateY(var12);
                        break;
                     case "z":
                        var9.rotateZ(var12);
                        break;
                     default:
                        throw new IllegalArgumentException("axis");
                  }

                  if (var10.has("rescale") && var10.get("rescale").getAsBoolean()) {
                     double var15 = 1.0 / Math.cos(var12);
                     var9.scale(var14.equals("x") ? 1.0 : var15, var14.equals("y") ? 1.0 : var15, var14.equals("z") ? 1.0 : var15);
                  }

                  var9.translate(-var11[0] / 16.0, -var11[1] / 16.0, -var11[2] / 16.0);
               }

               for (Entry var19 : var6.getAsJsonObject("faces").entrySet()) {
                  JsonObject var20 = ((JsonElement)var19.getValue()).getAsJsonObject();
                  String var13 = texture(var20.has("texture") ? var20.get("texture").getAsString() : null, var1.textures);
                  ModelAssets.Texture var21 = var13 == null ? null : this.assets.texture(var13);
                  int var22 = var21 != null && (!var20.has("tintindex") || var20.get("tintindex").getAsInt() < 0) ? var21.rgb() : var2;
                  double[] var23 = var20.has("uv") ? array(var20.getAsJsonArray("uv"), 4) : uv((String)var19.getKey(), var7, var8);
                  List var17 = Mesh.face(
                     (String)var19.getKey(),
                     var7[0] / 16.0,
                     var7[1] / 16.0,
                     var7[2] / 16.0,
                     var8[0] / 16.0,
                     var8[1] / 16.0,
                     var8[2] / 16.0,
                     var23,
                     (int)number(var20, "rotation", 0.0),
                     0,
                     var22,
                     var21 == null ? null : var21.mask()
                  );
                  var3.addAll(Mesh.transform(var17, var9, 0, Integer.MIN_VALUE));
               }
            }
         }

         return var3;
      }
   }

   private static JsonModels.Model builtin(String var0) {
      if (!var0.startsWith("minecraft:block/")) {
         return null;
      } else {
         String var1 = var0.substring("minecraft:block/".length());
         if (!Set.of("cube", "cube_all", "cube_column", "cube_column_horizontal", "cube_bottom_top", "cube_top", "orientable", "orientable_with_bottom")
            .contains(var1)) {
            return null;
         } else {
            JsonObject var2 = new JsonObject();
            JsonArray var3 = new JsonArray();
            JsonArray var4 = new JsonArray();

            for (int var5 = 0; var5 < 3; var5++) {
               var3.add(0);
               var4.add(16);
            }

            var2.add("from", var3);
            var2.add("to", var4);
            JsonObject var11 = new JsonObject();

            for (String var7 : List.of("north", "east", "south", "west", "up", "down")) {
               String var8 = switch (var1) {
                  case "cube_all" -> "all";
                  case "cube_column", "cube_column_horizontal" -> !var7.equals("up") && !var7.equals("down") ? "side" : "end";
                  case "cube_bottom_top" -> var7.equals("up") ? "top" : (var7.equals("down") ? "bottom" : "side");
                  case "cube_top" -> var7.equals("up") ? "top" : "side";
                  case "orientable", "orientable_with_bottom" -> var7.equals("north")
                  ? "front"
                  : (var7.equals("up") ? "top" : (var7.equals("down") && var1.equals("orientable_with_bottom") ? "bottom" : "side"));
                  default -> var7;
               };
               JsonObject var9 = new JsonObject();
               var9.addProperty("texture", "#" + var8);
               var11.add(var7, var9);
            }

            var2.add("faces", var11);
            JsonArray var12 = new JsonArray();
            var12.add(var2);
            return new JsonModels.Model(var12, Map.of());
         }
      }
   }

   private static String texture(String var0, Map<String, String> var1) {
      HashSet var2 = new HashSet();

      while (true) {
         if (var0 != null && var0.startsWith("#")) {
            if (var2.add(var0) && var2.size() <= 24) {
               var0 = (String)var1.get(var0.substring(1));
               continue;
            }

            return null;
         }

         try {
            return var0 == null ? null : ModelAssets.id(var0);
         } catch (IllegalArgumentException var4) {
            return null;
         }
      }
   }

   private static double[] uv(String var0, double[] var1, double[] var2) {
      return switch (var0) {
         case "up" -> new double[]{var1[0], var1[2], var2[0], var2[2]};
         case "down" -> new double[]{var1[0], 16.0 - var2[2], var2[0], 16.0 - var1[2]};
         case "north" -> new double[]{16.0 - var2[0], 16.0 - var2[1], 16.0 - var1[0], 16.0 - var1[1]};
         case "south" -> new double[]{var1[0], 16.0 - var2[1], var2[0], 16.0 - var1[1]};
         case "west" -> new double[]{var1[2], 16.0 - var2[1], var2[2], 16.0 - var1[1]};
         case "east" -> new double[]{16.0 - var2[2], 16.0 - var2[1], 16.0 - var1[2], 16.0 - var1[1]};
         default -> throw new IllegalArgumentException("face");
      };
   }

   private static double number(JsonObject var0, String var1, double var2) {
      return var0.has(var1) ? var0.get(var1).getAsDouble() : var2;
   }

   private static double[] vec(JsonElement var0) {
      return array(var0.getAsJsonArray(), 3);
   }

   private static double[] array(JsonArray var0, int var1) {
      if (var0.size() != var1) {
         throw new IllegalArgumentException("vector");
      } else {
         double[] var2 = new double[var1];

         for (int var3 = 0; var3 < var1; var3++) {
            var2[var3] = var0.get(var3).getAsDouble();
            if (!Double.isFinite(var2[var3]) || Math.abs(var2[var3]) > 512.0) {
               throw new IllegalArgumentException("coordinate");
            }
         }

         return var2;
      }
   }

   public static boolean variant(String var0, Map<String, String> var1) {
      if (var0.isEmpty()) {
         return true;
      } else {
         for (String var5 : var0.split(",")) {
            String[] var6 = var5.split("=", 2);
            if (var6.length != 2 || !value(var6[1], (String)var1.get(var6[0]))) {
               return false;
            }
         }

         return true;
      }
   }

   public static boolean matches(JsonElement var0, Map<String, String> var1) {
      if (!var0.isJsonObject()) {
         return false;
      } else {
         JsonObject var2 = var0.getAsJsonObject();

         for (Entry var4 : var2.entrySet()) {
            if (((String)var4.getKey()).equals("OR")) {
               boolean var8 = false;

               for (JsonElement var7 : ((JsonElement)var4.getValue()).getAsJsonArray()) {
                  var8 |= matches(var7, var1);
               }

               if (!var8) {
                  return false;
               }
            } else if (((String)var4.getKey()).equals("AND")) {
               for (JsonElement var6 : ((JsonElement)var4.getValue()).getAsJsonArray()) {
                  if (!matches(var6, var1)) {
                     return false;
                  }
               }
            } else if (!value(((JsonElement)var4.getValue()).getAsString(), (String)var1.get(var4.getKey()))) {
               return false;
            }
         }

         return true;
      }
   }

   private static boolean value(String var0, String var1) {
      if (var1 == null) {
         return false;
      } else {
         for (String var5 : var0.split("\\|")) {
            if (var5.equals(var1) || var5.startsWith("!") && !var5.substring(1).equals(var1)) {
               return true;
            }
         }

         return false;
      }
   }

   private static record Model(JsonArray elements, Map<String, String> textures) {
   }
}
