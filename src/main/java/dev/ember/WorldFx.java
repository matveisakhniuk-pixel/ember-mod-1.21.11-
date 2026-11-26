package dev.ember;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Client-side cosmetic effects drawn in the world: China hat, trail, jump circles.
 * Nothing is sent to the server, other players do not see these effects.
 *
 * Everything is written into one QUADS buffer per frame and drawn with one custom pipeline.
 * The drawing code follows the "Rendering in the World" page of the Fabric docs for 1.21.11.
 */
public final class WorldFx {
    private record Ring(Vec3 pos, long start) {}

    // Same as the vanilla debug filled box pipeline, but two-sided (no culling).
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("ember", "pipeline/fx_quads"))
                    .withCull(false)
                    .build());

    private static final ByteBufferBuilder ALLOCATOR = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static MappableRingBuffer vertexBuffer;

    private static BufferBuilder buffer;
    private static int verts;

    private static final ArrayDeque<Vec3> TRAIL = new ArrayDeque<>();
    private static final List<Ring> RINGS = new ArrayList<>();
    private static boolean wasOnGround = true;

    private WorldFx() {}

    // ---- Tick: record trail points and detect jumps ----

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        Config cfg = Config.get();
        if (p == null) {
            TRAIL.clear();
            RINGS.clear();
            return;
        }

        Vec3 cur = p.position().add(0, 0.25, 0);
        if (cfg.trail) {
            Vec3 last = TRAIL.peekFirst();
            if (last == null || last.distanceToSqr(cur) > 0.0009) {
                TRAIL.addFirst(cur);
            } else if (!TRAIL.isEmpty()) {
                TRAIL.pollLast(); // standing still: trail shrinks
            }
            while (TRAIL.size() > cfg.trailLength) TRAIL.pollLast();
        } else {
            TRAIL.clear();
        }

        boolean ground = p.onGround();
        long now = System.currentTimeMillis();
        if (cfg.jump && wasOnGround && !ground && p.getDeltaMovement().y > 0.1) {
            RINGS.add(new Ring(p.position(), now));
        }
        wasOnGround = ground;
        RINGS.removeIf(r -> now - r.start() > cfg.jumpDur);
    }

    // ---- Render ----

    public static void render(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;

        Config cfg = Config.get();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        boolean drawHat = cfg.hat && !firstPerson;
        boolean drawTrail = cfg.trail && !TRAIL.isEmpty();
        boolean drawRings = cfg.jump && !RINGS.isEmpty();
        if (!drawHat && !drawTrail && !drawRings) return;

        PoseStack matrices = ctx.matrices();
        Vec3 camera = ctx.worldState().cameraRenderState.pos;
        float td = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 pp = p.getPosition(td);

        matrices.pushPose();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        Matrix4fc m = matrices.last().pose();

        buffer = new BufferBuilder(ALLOCATOR, PIPELINE.getVertexFormatMode(), PIPELINE.getVertexFormat());
        verts = 0;
        if (drawHat) hat(m, pp, p.getBbHeight(), cfg);
        if (drawTrail) trail(m, camera, pp, cfg);
        if (drawRings) rings(m, cfg);
        matrices.popPose();

        if (verts > 0) {
            drawBuffer(mc, PIPELINE);
        }
        buffer = null;
    }

    // ---- Geometry (extraction phase) ----

    private static int color(int mode, int paletteIdx, float hue, int alpha) {
        return Theme.alpha(mode == 0 ? Theme.rainbow(hue) : Config.pal(paletteIdx), alpha);
    }

    private static void v(Matrix4fc m, double x, double y, double z, int argb) {
        buffer.addVertex(m, (float) x, (float) y, (float) z)
                .setColor((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255);
        verts++;
    }

    private static void hat(Matrix4fc m, Vec3 pp, float height, Config cfg) {
        float s = cfg.hatSize / 100f;
        double base = pp.y + height - 0.12;
        double apex = base + 0.32 * s;
        double r = 0.62 * s;
        int n = 48;
        float t = (System.currentTimeMillis() % 3000L) / 3000f;

        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n;
            double a1 = Math.PI * 2 * (i + 1) / n;
            int c0 = color(cfg.hatMode, cfg.hatColor, i / (float) n + t, 0xC8);
            int c1 = color(cfg.hatMode, cfg.hatColor, (i + 1) / (float) n + t, 0xC8);
            int ca = color(cfg.hatMode, cfg.hatColor, (i + 0.5f) / n + t, 0xE6);
            double x1 = pp.x + Math.cos(a0) * r, z1 = pp.z + Math.sin(a0) * r;
            double x2 = pp.x + Math.cos(a1) * r, z2 = pp.z + Math.sin(a1) * r;
            // A triangle written as a quad (the last vertex is repeated).
            v(m, pp.x, apex, pp.z, ca);
            v(m, x1, base, z1, c0);
            v(m, x2, base, z2, c1);
            v(m, x2, base, z2, c1);
        }
    }

    private static void trail(Matrix4fc m, Vec3 camera, Vec3 pp, Config cfg) {
        List<Vec3> pts = new ArrayList<>(TRAIL); // newest first
        pts.add(0, pp.add(0, 0.25, 0));          // live head so the trail touches the player
        int n = pts.size();
        if (n < 2) return;

        double hw = cfg.trailWidth * 0.02;
        float t = (System.currentTimeMillis() % 2000L) / 2000f;

        Vec3 pl = null, pr = null;
        int pc = 0;
        for (int i = 0; i < n; i++) {
            Vec3 p = pts.get(i);
            Vec3 dir = i < n - 1 ? pts.get(i + 1).subtract(p) : p.subtract(pts.get(i - 1));
            Vec3 toCam = camera.subtract(p);
            Vec3 side = dir.cross(toCam);
            side = side.lengthSqr() < 1.0E-8 ? new Vec3(0, 1, 0) : side.normalize();
            side = side.scale(hw);

            Vec3 l = p.add(side), r = p.subtract(side);
            float fade = 1f - i / (float) n;
            int col = color(cfg.trailMode, cfg.trailColor, i * 0.035f + t, (int) (230 * fade));
            if (pl != null) {
                v(m, pl.x, pl.y, pl.z, pc);
                v(m, pr.x, pr.y, pr.z, pc);
                v(m, r.x, r.y, r.z, col);
                v(m, l.x, l.y, l.z, col);
            }
            pl = l;
            pr = r;
            pc = col;
        }
    }

    private static void rings(Matrix4fc m, Config cfg) {
        long now = System.currentTimeMillis();
        int n = 48;
        float t = (now % 2000L) / 2000f;

        for (Ring ring : RINGS) {
            float k = Math.min(1f, (now - ring.start()) / (float) cfg.jumpDur);
            double rad = 0.3 + cfg.jumpRadius * k;
            double thick = 0.12;
            int alpha = (int) (230 * (1f - k));
            double y = ring.pos().y + 0.02;
            double x = ring.pos().x, z = ring.pos().z;
            for (int i = 0; i < n; i++) {
                double a0 = Math.PI * 2 * i / n;
                double a1 = Math.PI * 2 * (i + 1) / n;
                int c0 = color(cfg.jumpMode, cfg.jumpColor, i / (float) n + t, alpha);
                int c1 = color(cfg.jumpMode, cfg.jumpColor, (i + 1) / (float) n + t, alpha);
                v(m, x + Math.cos(a0) * rad, y, z + Math.sin(a0) * rad, c0);
                v(m, x + Math.cos(a0) * (rad + thick), y, z + Math.sin(a0) * (rad + thick), c0);
                v(m, x + Math.cos(a1) * (rad + thick), y, z + Math.sin(a1) * (rad + thick), c1);
                v(m, x + Math.cos(a1) * rad, y, z + Math.sin(a1) * rad, c1);
            }
        }
    }

    // ---- Drawing phase (from the Fabric docs example) ----

    private static void drawBuffer(Minecraft client, RenderPipeline pipeline) {
        MeshData builtBuffer = buffer.buildOrThrow();
        MeshData.DrawState drawParameters = builtBuffer.drawState();
        VertexFormat format = drawParameters.format();

        GpuBuffer vertices = upload(drawParameters, format, builtBuffer);
        draw(client, pipeline, builtBuffer, drawParameters, vertices, format);

        // Rotate the vertex buffer so we are less likely to use buffers that the GPU is using
        vertexBuffer.rotate();
    }

    private static GpuBuffer upload(MeshData.DrawState drawParameters, VertexFormat format, MeshData builtBuffer) {
        int vertexBufferSize = drawParameters.vertexCount() * format.getVertexSize();

        if (vertexBuffer == null || vertexBuffer.size() < vertexBufferSize) {
            if (vertexBuffer != null) {
                vertexBuffer.close();
            }
            vertexBuffer = new MappableRingBuffer(() -> "ember fx vertex buffer",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, vertexBufferSize);
        }

        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        try (GpuBuffer.MappedView mappedView = commandEncoder.mapBuffer(
                vertexBuffer.currentBuffer().slice(0, builtBuffer.vertexBuffer().remaining()), false, true)) {
            MemoryUtil.memCopy(builtBuffer.vertexBuffer(), mappedView.data());
        }

        return vertexBuffer.currentBuffer();
    }

    private static void draw(Minecraft client, RenderPipeline pipeline, MeshData builtBuffer,
                             MeshData.DrawState drawParameters, GpuBuffer vertices, VertexFormat format) {
        GpuBuffer indices;
        VertexFormat.IndexType indexType;

        if (pipeline.getVertexFormatMode() == VertexFormat.Mode.QUADS) {
            builtBuffer.sortQuads(ALLOCATOR, RenderSystem.getProjectionType().vertexSorting());
            indices = pipeline.getVertexFormat().uploadImmediateIndexBuffer(builtBuffer.indexBuffer());
            indexType = builtBuffer.drawState().indexType();
        } else {
            RenderSystem.AutoStorageIndexBuffer shapeIndexBuffer = RenderSystem.getSequentialBuffer(pipeline.getVertexFormatMode());
            indices = shapeIndexBuffer.getBuffer(drawParameters.indexCount());
            indexType = shapeIndexBuffer.type();
        }

        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        try (RenderPass renderPass = RenderSystem.getDevice()
                .createCommandEncoder()
                .createRenderPass(() -> "ember fx render pass",
                        client.getMainRenderTarget().getColorTextureView(), OptionalInt.empty(),
                        client.getMainRenderTarget().getDepthTextureView(), OptionalDouble.empty())) {
            renderPass.setPipeline(pipeline);

            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);

            renderPass.setVertexBuffer(0, vertices);
            renderPass.setIndexBuffer(indices, indexType);

            renderPass.drawIndexed(0 / format.getVertexSize(), 0, drawParameters.indexCount(), 1);
        }

        builtBuffer.close();
    }
}
