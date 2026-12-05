package ua.posters;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Matrix4d;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class JavaModelReader {
   public JavaModelReader() {
   }

   public static JavaModelReader.Node read(byte[] var0, String var1) {
      if (var0 != null && var0.length <= 2097152) {
         ClassNode var2 = new ClassNode();
         new ClassReader(var0).accept(var2, 6);
         MethodNode var3 = var2.methods
            .stream()
            .filter(var1x -> var1x.name.equals(var1) && (var1x.access & 8) != 0)
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("model factory"));
         if (var3.instructions.size() > 4096) {
            throw new IllegalArgumentException("model factory size");
         } else {
            ArrayList var4 = new ArrayList();
            Object[] var5 = new Object[64];

            for (AbstractInsnNode var7 : var3.instructions) {
               int var8 = var7.getOpcode();
               if (var8 >= 0 && var8 != 0) {
                  switch (var8) {
                     case 2:
                     case 3:
                     case 4:
                     case 5:
                     case 6:
                     case 7:
                     case 8:
                        var4.add(var8 - 3);
                        break;
                     case 11:
                     case 12:
                     case 13:
                        var4.add((float)(var8 - 11));
                        break;
                     case 16:
                     case 17:
                        var4.add(((IntInsnNode)var7).operand);
                        break;
                     case 18:
                        var4.add(((LdcInsnNode)var7).cst);
                        break;
                     case 21:
                     case 23:
                     case 25:
                        var4.add(var5[((VarInsnNode)var7).var]);
                        break;
                     case 54:
                     case 56:
                     case 58:
                        var5[((VarInsnNode)var7).var] = pop(var4);
                        break;
                     case 87:
                        pop(var4);
                        break;
                     case 89:
                        var4.add(var4.get(var4.size() - 1));
                        break;
                     case 98:
                     case 102:
                     case 106:
                     case 110:
                        double var17 = num(pop(var4));
                        double var19 = num(pop(var4));
                        var4.add(var8 == 98 ? var19 + var17 : (var8 == 102 ? var19 - var17 : (var8 == 106 ? var19 * var17 : var19 / var17)));
                        break;
                     case 118:
                        var4.add(-num(pop(var4)));
                        break;
                     case 134:
                        var4.add((float)num(pop(var4)));
                        break;
                     case 176:
                        if (pop(var4) instanceof JavaModelReader.Reference var18 && var18.kind.endsWith("/MeshDefinition")) {
                           return var18.root;
                        }

                        throw new IllegalArgumentException("model return");
                     case 178:
                        FieldInsnNode var15 = (FieldInsnNode)var7;
                        if (!var15.owner.endsWith("/PartPose") || !var15.name.equals("offsetAndRotation")) {
                           throw new IllegalArgumentException("model field");
                        }

                        var4.add(JavaModelReader.Pose.ZERO);
                        break;
                     case 182:
                     case 183:
                     case 184:
                        MethodInsnNode var14 = (MethodInsnNode)var7;
                        int var10 = Type.getArgumentTypes(var14.desc).length;
                        Object[] var11 = new Object[var10];

                        for (int var12 = var10 - 1; var12 >= 0; var12--) {
                           var11[var12] = pop(var4);
                        }

                        Object var20 = var8 == 184 ? null : pop(var4);
                        Object var13 = call(var14, var20, var11);
                        if (Type.getReturnType(var14.desc).getSort() != 0) {
                           var4.add(var13);
                        }
                        break;
                     case 187:
                        String var9 = ((TypeInsnNode)var7).desc;
                        if (!var9.endsWith("/MeshDefinition") && !var9.endsWith("/CubeDeformation")) {
                           throw new IllegalArgumentException("model object");
                        }

                        var4.add(new JavaModelReader.Reference(var9));
                        break;
                     default:
                        throw new IllegalArgumentException("unsupported model instruction " + var8);
                  }

                  if (var4.size() > 128) {
                     throw new IllegalArgumentException("model stack");
                  }
               }
            }

            throw new IllegalArgumentException("no model return");
         }
      } else {
         throw new IllegalArgumentException("missing model builder");
      }
   }

   private static Object call(MethodInsnNode var0, Object var1, Object[] var2) {
      if (var0.name.equals("<init>")) {
         if (var1 instanceof JavaModelReader.Reference var11) {
            if (var11.kind.endsWith("/CubeDeformation")) {
               if (var2.length != 1) {
                  throw new IllegalArgumentException("deformation");
               }

               var11.inflate = num(var2[0]);
            }

            return null;
         } else {
            throw new IllegalArgumentException("model constructor");
         }
      } else {
         if (var0.owner.endsWith("/MeshDefinition") && var1 instanceof JavaModelReader.Reference var3 && var2.length == 0) {
            return var3.root;
         }

         if (!var0.owner.endsWith("/CubeListBuilder")) {
            if (var0.owner.endsWith("/PartPose")) {
               if (var2.length == 6) {
                  return new JavaModelReader.Pose(num(var2[0]), num(var2[1]), num(var2[2]), num(var2[3]), num(var2[4]), num(var2[5]));
               } else {
                  throw new IllegalArgumentException("model pose");
               }
            } else {
               if (var0.owner.endsWith("/PartDefinition")
                  && var1 instanceof JavaModelReader.Node var9
                  && var2.length == 3
                  && var2[0] instanceof String var12
                  && var2[1] instanceof JavaModelReader.Builder var5
                  && var2[2] instanceof JavaModelReader.Pose var16) {
                  JavaModelReader.Node var20 = new JavaModelReader.Node(var12, var16, var5.cubes);
                  var9.children.put(var12, var20);
                  return var20;
               }

               if (var0.owner.endsWith("/LayerDefinition") && var2.length == 3 && var2[0] instanceof JavaModelReader.Reference var10) {
                  int var14 = (int)num(var2[1]);
                  int var15 = (int)num(var2[2]);
                  if (var14 >= 1 && var15 >= 1 && var14 <= 4096 && var15 <= 4096) {
                     var10.root.textureSize(var14, var15);
                     return var10;
                  } else {
                     throw new IllegalArgumentException("model texture size");
                  }
               } else {
                  throw new IllegalArgumentException("unsupported builder call " + var0.owner + "." + var0.name);
               }
            }
         } else if (var1 == null && var2.length == 0) {
            return new JavaModelReader.Builder();
         } else if (!(var1 instanceof JavaModelReader.Builder var8)) {
            throw new IllegalArgumentException("cube builder");
         } else {
            if (var2.length >= 6 && var2[0] instanceof Number) {
               double var4 = var2.length == 7 && var2[6] instanceof JavaModelReader.Reference var6 ? var6.inflate : 0.0;
               var8.cubes
                  .add(
                     new JavaModelReader.Cube(
                        num(var2[0]), num(var2[1]), num(var2[2]), num(var2[3]), num(var2[4]), num(var2[5]), var4, var8.u, var8.v, var8.mirror
                     )
                  );
            } else if (var0.name.equals("addBox") && var0.desc.startsWith("(II)")) {
               var8.u = (int)num(var2[0]);
               var8.v = (int)num(var2[1]);
            } else {
               if (!Set.of("mirror", "m_171554_", "addBox").contains(var0.name)) {
                  throw new IllegalArgumentException("cube builder arguments");
               }

               var8.mirror = var2.length == 0 || num(var2[0]) != 0.0;
            }

            return var8;
         }
      }
   }

   private static Object pop(List<Object> var0) {
      if (var0.isEmpty()) {
         throw new IllegalArgumentException("model stack");
      } else {
         return var0.remove(var0.size() - 1);
      }
   }

   private static double num(Object var0) {
      if (var0 instanceof Number var1 && Double.isFinite(var1.doubleValue())) {
         return var1.doubleValue();
      }

      throw new IllegalArgumentException("model number");
   }

   private static final class Builder {
      final List<JavaModelReader.Cube> cubes = new ArrayList<>();
      int u;
      int v;
      boolean mirror;

      private Builder() {
      }
   }

   private static record Cube(double x, double y, double z, double dx, double dy, double dz, double inflate, int u, int v, boolean mirror) {
   }

   public static final class Node {
      public final String name;
      public final JavaModelReader.Pose pose;
      private final List<JavaModelReader.Cube> cubes;
      public final Map<String, JavaModelReader.Node> children = new LinkedHashMap<>();
      private int textureWidth = 64;
      private int textureHeight = 32;

      private Node(String var1, JavaModelReader.Pose var2, List<JavaModelReader.Cube> var3) {
         this.name = var1;
         this.pose = var2;
         this.cubes = List.copyOf(var3);
      }

      public int textureWidth() {
         return this.textureWidth;
      }

      public int textureHeight() {
         return this.textureHeight;
      }

      private void textureSize(int var1, int var2) {
         this.textureWidth = var1;
         this.textureHeight = var2;

         for (JavaModelReader.Node var4 : this.children.values()) {
            var4.textureSize(var1, var2);
         }
      }

      public List<Mesh.Triangle> geometry(Matrix4d var1, Map<String, JavaModelReader.Pose> var2, int var3) {
         return this.geometry(var1, var2, var3, null);
      }

      public List<Mesh.Triangle> geometry(Matrix4d var1, Map<String, JavaModelReader.Pose> var2, int var3, ModelAssets.Texture var4) {
         return this.geometry(var1, var2, var3, var4, this.textureWidth, this.textureHeight);
      }

      private List<Mesh.Triangle> geometry(Matrix4d var1, Map<String, JavaModelReader.Pose> var2, int var3, ModelAssets.Texture var4, int var5, int var6) {
         JavaModelReader.Pose var7 = var2.getOrDefault(this.name, this.pose);
         Matrix4d var8 = new Matrix4d(var1).translate(var7.x / 16.0, var7.y / 16.0, var7.z / 16.0).rotateZ(var7.rz).rotateY(var7.ry).rotateX(var7.rx);
         ArrayList var9 = new ArrayList();

         for (JavaModelReader.Cube var11 : this.cubes) {
            if (var4 == null) {
               var9.addAll(
                  Mesh.transform(
                     Mesh.box(
                        (var11.x - var11.inflate) / 16.0,
                        (var11.y - var11.inflate) / 16.0,
                        (var11.z - var11.inflate) / 16.0,
                        (var11.x + var11.dx + var11.inflate) / 16.0,
                        (var11.y + var11.dy + var11.inflate) / 16.0,
                        (var11.z + var11.dz + var11.inflate) / 16.0,
                        0,
                        var3
                     ),
                     var8,
                     0,
                     Integer.MIN_VALUE
                  )
               );
            } else {
               Matrix4d var12 = new Matrix4d(var8);
               if (var11.mirror) {
                  var12.translate((2.0 * var11.x + var11.dx) / 16.0, 0.0, 0.0).scale(-1.0, 1.0, 1.0);
               }

               double var13 = (double)var11.u;
               double var15 = (double)var11.v;
               double var17 = var11.dx;
               double var19 = var11.dy;
               double var21 = var11.dz;

               for (String var24 : List.of("north", "east", "south", "west", "up", "down")) {
                  double[] var25 = switch (var24) {
                     case "west" -> new double[]{var13 + var21, var15 + var21 + var19, var13, var15 + var21};
                     case "north" -> new double[]{var13 + var21 + var17, var15 + var21 + var19, var13 + var21, var15 + var21};
                     case "east" -> new double[]{var13 + var21 + var17 + var21, var15 + var21 + var19, var13 + var21 + var17, var15 + var21};
                     case "south" -> new double[]{var13 + var21 + var17 + var21 + var17, var15 + var21 + var19, var13 + var21 + var17 + var21, var15 + var21};
                     case "up" -> new double[]{var13 + var21 + var17, var15 + var21, var13 + var21 + var17 + var17, var15};
                     default -> new double[]{var13 + var21, var15, var13 + var21 + var17, var15 + var21};
                  };
                  ModelAssets.Texture var26 = var4.region(var25[0] / (double)var5, var25[1] / (double)var6, var25[2] / (double)var5, var25[3] / (double)var6);
                  double[] var35 = new double[]{
                     var25[0] * 16.0 / (double)var5, var25[1] * 16.0 / (double)var6, var25[2] * 16.0 / (double)var5, var25[3] * 16.0 / (double)var6
                  };
                  int var28 = var26.rgb();
                  int var29 = var28 >> 16 & 0xFF;
                  int var30 = var28 >> 8 & 0xFF;
                  int var31 = var28 & 0xFF;
                  if (Math.max(var29, Math.max(var30, var31)) - Math.min(var29, Math.min(var30, var31)) < 18 && Mesh.Mask.luma(var28) < 96.0) {
                     var28 = 4474958;
                  }

                  List var32 = Mesh.face(
                     var24,
                     (var11.x - var11.inflate) / 16.0,
                     (var11.y - var11.inflate) / 16.0,
                     (var11.z - var11.inflate) / 16.0,
                     (var11.x + var11.dx + var11.inflate) / 16.0,
                     (var11.y + var11.dy + var11.inflate) / 16.0,
                     (var11.z + var11.dz + var11.inflate) / 16.0,
                     var35,
                     0,
                     0,
                     var28,
                     var26.mask()
                  );
                  var9.addAll(Mesh.transform(var32, var12, 0, Integer.MIN_VALUE));
               }
            }
         }

         for (JavaModelReader.Node var34 : this.children.values()) {
            var9.addAll(var34.geometry(var8, var2, var3, var4, var5, var6));
         }

         return var9;
      }

      public JavaModelReader.Node find(String var1) {
         if (this.name.equals(var1)) {
            return this;
         } else {
            for (JavaModelReader.Node var3 : this.children.values()) {
               JavaModelReader.Node var4 = var3.find(var1);
               if (var4 != null) {
                  return var4;
               }
            }

            return null;
         }
      }

      public int cubeCount() {
         int var1 = this.cubes.size();

         for (JavaModelReader.Node var3 : this.children.values()) {
            var1 += var3.cubeCount();
         }

         return var1;
      }
   }

   public static record Pose(double x, double y, double z, double rx, double ry, double rz) {
      public static final JavaModelReader.Pose ZERO = new JavaModelReader.Pose(0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
   }

   private static final class Reference {
      final String kind;
      double inflate;
      final JavaModelReader.Node root = new JavaModelReader.Node("root", JavaModelReader.Pose.ZERO, List.of());

      Reference(String var1) {
         this.kind = var1;
      }
   }
}
