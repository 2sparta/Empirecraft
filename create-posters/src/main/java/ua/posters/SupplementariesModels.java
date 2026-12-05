package ua.posters;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.Direction;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class SupplementariesModels {
   private final ModelAssets assets;
   private JavaModelReader.Node cannon;
   private boolean loaded;

   public SupplementariesModels(ModelAssets var1) {
      this.assets = var1;
   }

   public List<Mesh.Triangle> cannon(String var1, double var2, double var4) {
      try {
         if (!this.loaded) {
            this.loaded = true;
            this.cannon = JavaModelReader.read(
               this.assets.resource("supplementaries", "net/mehvahdjukaar/supplementaries/client/renderers/tiles/CannonBlockTileRenderer.class"), "createMesh"
            );
         }

         if (this.cannon == null) {
            return List.of();
         } else if (Double.isFinite(var2) && Double.isFinite(var4)) {
            Quaterniond var6 = new Quaterniond(Direction.valueOf(var1.toUpperCase(Locale.ROOT)).getOpposite().getRotation());
            Vector3d var7 = new Vector3d(0.0, 0.0, 1.0)
               .rotateX(Math.PI - Math.toRadians(var4))
               .rotateY(Math.PI - Math.toRadians(var2))
               .rotate(new Quaterniond(var6).invert());
            double var8 = Math.atan2(var7.x, var7.z);
            double var10 = Math.atan2(-var7.y, Math.hypot(var7.x, var7.z));
            JavaModelReader.Node var12 = this.cannon.find("head_pivot");
            if (var12 == null) {
               return List.of();
            } else {
               JavaModelReader.Pose var13 = var12.pose;
               Map var14 = Map.of(
                  "legs",
                  new JavaModelReader.Pose(0.0, 0.0, 0.0, 0.0, var8, 0.0),
                  "head_pivot",
                  new JavaModelReader.Pose(var13.x(), var13.y(), var13.z(), var10, 0.0, 0.0)
               );
               ModelAssets.Texture var15 = this.assets.texture("supplementaries:block/cannon");
               int var16 = var15 == null ? 4474958 : var15.rgb();
               return this.cannon.geometry(new Matrix4d().translate(0.5, 0.5, 0.5).rotate(var6), var14, var16, var15);
            }
         } else {
            return List.of();
         }
      } catch (RuntimeException var17) {
         return List.of();
      }
   }
}
