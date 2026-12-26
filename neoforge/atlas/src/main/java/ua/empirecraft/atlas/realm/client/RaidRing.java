package ua.empirecraft.atlas.realm.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import ua.empirecraft.atlas.AtlasMod;
import ua.empirecraft.atlas.realm.AtlasNet;

/** A curtain of light on the ground around the place of a raid: inside it one has to stand. */
@EventBusSubscriber(modid = AtlasMod.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class RaidRing {
    private static final long KEPT = 2600, FADE = 600;
    private static final double HIGH = 11, FAR = 190;

    private static final class Shown {
        AtlasNet.Ring ring;
        ResourceKey<Level> dimension;
        long born, seen;
        /** The colour now; it slides to the colour of who leads. */
        float r = 1, g = 0.86f, b = 0.45f;
        double[] foot = {}, top = {};
        long measured;
        boolean below;
    }

    private static final List<Shown> RINGS = new ArrayList<>();
    private static long frame;

    private RaidRing() {}

    static void put(AtlasNet.Ring ring) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || ring.radius() < 1 || ring.radius() > 512) return;
        long now = System.currentTimeMillis();
        Shown shown = null;
        for (Shown one : RINGS) if (one.ring.x() == ring.x() && one.ring.z() == ring.z() && one.dimension == level.dimension()) shown = one;
        if (shown == null) {
            RINGS.add(shown = new Shown());
            shown.born = now;
            shown.dimension = level.dimension();
        }
        shown.ring = ring;
        shown.seen = now;
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || RINGS.isEmpty()) return;
        Minecraft client = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        float passed = Math.min(1, (now - frame) / 400f);
        frame = now;
        RINGS.removeIf(s -> client.level == null || s.dimension != client.level.dimension() || now - s.seen > KEPT);
        if (RINGS.isEmpty() || client.player == null) return;
        Vec3 eye = event.getCamera().getPosition();
        Matrix4f pose = event.getPoseStack().last().pose();
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        double far = Math.min(FAR, client.options.getEffectiveRenderDistance() * 16);
        for (Shown s : RINGS) {
            int lead = s.ring.lead();
            s.r += ((lead > 0 ? 1f : lead < 0 ? 0.25f : 1f) - s.r) * passed;
            s.g += ((lead > 0 ? 0.32f : lead < 0 ? 0.62f : 0.86f) - s.g) * passed;
            s.b += ((lead > 0 ? 0.12f : lead < 0 ? 1f : 0.45f) - s.b) * passed;
            boolean below = eye.y < land(client.level, eye.x, eye.z) - 6;
            if (now - s.measured > 1000 || below != s.below) measure(s, client.level, eye.y, below, now);
            double shine = Math.min(1, (now - s.born) / (double) FADE) * Math.min(1, (KEPT - (now - s.seen)) / (double) FADE);
            curtain(out, pose, s, eye, far, shine, now);
        }
        MeshData mesh = out.build();
        if (mesh == null) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void curtain(BufferBuilder out, Matrix4f pose, Shown s, Vec3 eye, double far, double shine, long now) {
        int n = s.foot.length;
        double pulse = 0.85 + 0.15 * Math.sin(now / 500.0);
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double a = Math.PI * 2 * i / n, b = Math.PI * 2 * j / n, radius = s.ring.radius();
            double x1 = s.ring.x() + Math.cos(a) * radius - eye.x, z1 = s.ring.z() + Math.sin(a) * radius - eye.z;
            double x2 = s.ring.x() + Math.cos(b) * radius - eye.x, z2 = s.ring.z() + Math.sin(b) * radius - eye.z;
            double one = shine * near(x1, z1, far), two = shine * near(x2, z2, far);
            if (one <= 0 && two <= 0) continue;
            double f1 = s.foot[i] - eye.y, f2 = s.foot[j] - eye.y, t1 = s.top[i] - eye.y, t2 = s.top[j] - eye.y;
            // slow waves of light run along the curtain
            double w1 = wave(i, n, now), w2 = wave(j, n, now);
            quad(out, pose, s, x1, z1, x2, z2, f1 - 3, f2 - 3, t1, t2, 0.60 * w1 * one, 0.60 * w2 * two, 0, 0);
            // and a bright line lies on the ground
            quad(out, pose, s, x1, z1, x2, z2, f1 - 0.4, f2 - 0.4, f1 + 0.35, f2 + 0.35, 0.9 * pulse * one, 0.9 * pulse * two, 0.9 * pulse * one, 0.9 * pulse * two);
            quad(out, pose, s, x1, z1, x2, z2, f1 + 0.35, f2 + 0.35, f1 + 1.5, f2 + 1.5, 0.5 * pulse * one, 0.5 * pulse * two, 0, 0);
        }
    }

    private static double wave(int i, int n, long now) {
        double turn = Math.PI * 2 * (i % n) / n;
        return 0.72 + 0.18 * Math.sin(turn * Math.max(4, n / 24) - now / 700.0) + 0.10 * Math.sin(turn * Math.max(3, n / 9) + now / 450.0);
    }

    private static double near(double x, double z, double far) {
        return Math.max(0, Math.min(1, (far - Math.hypot(x, z)) / 40));
    }

    private static void quad(BufferBuilder out, Matrix4f pose, Shown s, double x1, double z1, double x2, double z2, double low1, double low2, double high1, double high2,
                             double lowAlpha1, double lowAlpha2, double highAlpha1, double highAlpha2) {
        out.addVertex(pose, (float) x1, (float) low1, (float) z1).setColor(s.r, s.g, s.b, (float) lowAlpha1);
        out.addVertex(pose, (float) x2, (float) low2, (float) z2).setColor(s.r, s.g, s.b, (float) lowAlpha2);
        out.addVertex(pose, (float) x2, (float) high2, (float) z2).setColor(s.r, s.g, s.b, (float) highAlpha2);
        out.addVertex(pose, (float) x1, (float) high1, (float) z1).setColor(s.r, s.g, s.b, (float) highAlpha1);
    }

    /** Where the curtain stands, once a second: on the ground, or in a cave at the height of the player. */
    private static void measure(Shown s, ClientLevel level, double eye, boolean below, long now) {
        int n = Math.max(24, (int) (Math.PI * 2 * s.ring.radius()));
        double[] foot = new double[n], top = new double[n];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            foot[i] = below ? eye - 3 : land(level, s.ring.x() + Math.cos(a) * s.ring.radius(), s.ring.z() + Math.sin(a) * s.ring.radius());
        }
        int round = Math.min(6, n / 4);
        for (int i = 0; i < n; i++) {
            double sum = 0;
            for (int k = -round; k <= round; k++) sum += foot[Math.floorMod(i + k, n)];
            top[i] = Math.max(foot[i] + HIGH / 2, sum / (2 * round + 1) + HIGH); // the upper edge does not jump with every block
        }
        s.foot = foot;
        s.top = top;
        s.measured = now;
        s.below = below;
    }

    /** The ground under trees; clients only know the height of the leaves. */
    private static double land(ClientLevel level, double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(bx, y - 1, bz);
        for (int i = 0; i < 48 && at.getY() > level.getMinBuildHeight(); i++) {
            BlockState state = level.getBlockState(at);
            if (!state.isAir() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS) && (state.blocksMotion() || !state.getFluidState().isEmpty())) return at.getY() + 1;
            at.move(0, -1, 0);
        }
        return y;
    }
}
