package dev.onlis.visuals;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.SubmitNodeStorage.ItemSubmit;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.OptionalInt;

import static dev.onlis.visuals.Feature.CUSTOM_HAND;
import static dev.onlis.visuals.Feature.SWORD_TRAIL;

/** Draws immediately before vanilla flushes the first-person hand submissions. */
final class HandPass implements AutoCloseable {
    private static final RenderPipeline MASK = pipeline("hand_mask", "hand_mask", DefaultVertexFormat.POSITION_TEX)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0").build();
    private static final RenderPipeline HORIZONTAL = pipeline("hand_screen", "hand_horizontal", DefaultVertexFormat.EMPTY)
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0").build();
    private static final RenderPipeline EXTERIOR = pipeline("hand_screen", "hand_outline", DefaultVertexFormat.EMPTY)
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0").withBlend(BlendFunction.TRANSLUCENT).build();
    private static final RenderPipeline TRAIL = pipeline("hand_trail", "hand_trail", DefaultVertexFormat.POSITION_COLOR)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT).build();
    private static final Matrix4f IDENTITY = new Matrix4f();

    private final Bounds bounds = new Bounds();
    private final Vector3f vertex = new Vector3f();
    private final Ribbon primary = new Ribbon(), secondary = new Ribbon();
    private GpuTextureView mask, horizontal;
    private int width, height;

    private static RenderPipeline.Builder pipeline(String vertex, String fragment, VertexFormat format) {
        return RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("onlisvisuals", "pipeline/" + fragment))
                .withVertexShader(Identifier.fromNamespaceAndPath("onlisvisuals", vertex))
                .withFragmentShader(Identifier.fromNamespaceAndPath("onlisvisuals", fragment))
                .withVertexFormat(format, format == DefaultVertexFormat.EMPTY
                        ? VertexFormat.Mode.TRIANGLES : VertexFormat.Mode.QUADS)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false);
    }

    private Ribbon ribbon(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? primary : secondary;
    }

    void clearTrail(InteractionHand hand) {
        ribbon(hand).clear();
    }

    void render(List<ItemSubmit> submissions, InteractionHand hand, boolean left, float fov,
                int playerId, double time, float swing) {
        Minecraft client = Minecraft.getInstance();
        GpuTextureView destination = client.getMainRenderTarget().getColorTextureView();
        if (destination == null) return;
        boolean first = true;
        GpuBufferSlice uniforms = null;
        for (int i = 0; i < submissions.size(); i++) {
            ItemSubmit item = submissions.get(i);
            if (!item.displayContext().firstPerson() || item.displayContext().leftHand() != left
                    || item.quads().isEmpty()) continue;
            if (first) {
                Ribbon trail = ribbon(hand);
                if (SWORD_TRAIL.enabled) trail.render(item, destination, playerId, time, swing);
                else trail.clear();
                if (!CUSTOM_HAND.enabled) return;
                resize(destination.getWidth(0), destination.getHeight(0));
                float radius = Math.clamp(CUSTOM_HAND.val("width") * height / 753f, .5f, 24f);
                bounds.begin(width, height, radius, fov);
                uniforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrix(),
                        ARGB.vector4fFromARGB32(CUSTOM_HAND.color("color")), new Vector3f(radius, 0, 0), IDENTITY);
            }
            // Keep every layer in one mask. Atlas changes are rare but allowed for custom item models.
            Identifier atlas = item.quads().getFirst().sprite().atlasLocation();
            BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            for (int q = 0; q < item.quads().size(); q++) {
                BakedQuad quad = item.quads().get(q);
                if (!atlas.equals(quad.sprite().atlasLocation())) {
                    writeMask(builder, uniforms, atlas, first);
                    first = false;
                    atlas = quad.sprite().atlasLocation();
                    builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
                }
                for (int n = 0; n < BakedQuad.VERTEX_COUNT; n++) {
                    item.pose().pose().transformPosition(quad.position(n), vertex);
                    long uv = quad.packedUV(n);
                    builder.addVertex(vertex).setUv(UVPair.unpackU(uv), UVPair.unpackV(uv));
                    bounds.include(vertex);
                }
            }
            writeMask(builder, uniforms, atlas, first);
            first = false;
        }
        if (first || !bounds.finish()) return;
        filter(HORIZONTAL, mask, horizontal, uniforms, true);
        filter(EXTERIOR, horizontal, destination, uniforms, false);
    }

    private void writeMask(BufferBuilder builder, GpuBufferSlice uniforms, Identifier atlas, boolean clear) {
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(atlas);
        try (MeshData mesh = builder.buildOrThrow()) {
            draw(mesh, MASK, mask, clear, uniforms, texture);
        }
    }

    private static void draw(MeshData mesh, RenderPipeline pipeline, GpuTextureView output, boolean clear,
                             GpuBufferSlice uniforms, AbstractTexture texture) {
        var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        int count = mesh.drawState().indexCount();
        GpuBuffer indexBuffer = indices.getBuffer(count);
        GpuBuffer vertices = pipeline.getVertexFormat().uploadImmediateVertexBuffer(mesh.vertexBuffer());
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Onlis hand geometry", output, clear ? OptionalInt.of(0) : OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
            if (uniforms != null) pass.setUniform("DynamicTransforms", uniforms);
            if (texture != null) pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(0, 0, count, 1);
        }
    }

    private void filter(RenderPipeline pipeline, GpuTextureView input, GpuTextureView output,
                        GpuBufferSlice uniforms, boolean clear) {
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Onlis hand silhouette", output, clear ? OptionalInt.of(0) : OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.enableScissor(bounds.x, bounds.y, bounds.w, bounds.h);
            pass.setUniform("DynamicTransforms", uniforms);
            pass.bindTexture("Sampler0", input, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.draw(0, 3);
        }
    }

    private void resize(int w, int h) {
        if (width == w && height == h && mask != null && horizontal != null) return;
        close();
        width = w;
        height = h;
        mask = target("Onlis sword alpha");
        horizontal = target("Onlis sword distances");
    }

    private GpuTextureView target(String label) {
        var device = RenderSystem.getDevice();
        return device.createTextureView(device.createTexture(label,
                GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                TextureFormat.RED8, width, height, 1, 1));
    }

    private static void free(GpuTextureView view) {
        if (view == null) return;
        GpuTexture texture = view.texture();
        view.close();
        texture.close();
    }

    @Override public void close() {
        free(mask);
        free(horizontal);
        mask = horizontal = null;
    }

    /** Conservative screen extent of the submitted quads. Never crop near-plane intersections. */
    private static final class Bounds {
        private final Vector3f eye = new Vector3f();
        private int x, y, w, h, width, height;
        private float minX, minY, maxX, maxY, fx, fy, pad;
        private boolean full;

        void begin(int width, int height, float radius, float fov) {
            this.width = width;
            this.height = height;
            minX = width;
            minY = height;
            maxX = maxY = 0;
            pad = radius + 3;
            full = !(fov > 0 && fov < 180);
            if (!full) {
                var window = Minecraft.getInstance().getWindow();
                fy = (float)(.5 / Math.tan(Math.toRadians(fov * .5)));
                fx = fy * window.getHeight() / window.getWidth();
            }
        }

        void include(Vector3f point) {
            if (full) return;
            RenderSystem.getModelViewMatrix().transformPosition(point, eye);
            if (eye.z >= -.05f) {
                full = true;
                return;
            }
            float px = width * (.5f - eye.x * fx / eye.z);
            float py = height * (.5f - eye.y * fy / eye.z);
            minX = Math.min(minX, px);
            minY = Math.min(minY, py);
            maxX = Math.max(maxX, px);
            maxY = Math.max(maxY, py);
        }

        boolean finish() {
            x = full ? 0 : Math.max(0, (int)Math.floor(minX - pad));
            y = full ? 0 : Math.max(0, (int)Math.floor(minY - pad));
            w = full ? width : Math.min(width, (int)Math.ceil(maxX + pad)) - x;
            h = full ? height : Math.min(height, (int)Math.ceil(maxY + pad)) - y;
            return w > 0 && h > 0;
        }
    }

    /** A half-second circular history in eye space keeps the trail attached during turns. */
    private static final class Ribbon {
        private static final int CAPACITY = 128;
        private final double[] timestamp = new double[CAPACITY];
        private final Vector3f[] grip = new Vector3f[CAPACITY], tip = new Vector3f[CAPACITY];
        private final Matrix4f transform = new Matrix4f();
        private int start, count, playerId;

        Ribbon() {
            for (int i = 0; i < CAPACITY; i++) {
                grip[i] = new Vector3f();
                tip[i] = new Vector3f();
            }
        }

        void clear() {
            count = start = 0;
        }

        void render(ItemSubmit item, GpuTextureView destination, int player, double now, float swing) {
            if (count == 0 && swing <= 0) return;
            double lifetime = SWORD_TRAIL.val("life") * .001;
            int newest = (start + count - 1 + CAPACITY) % CAPACITY;
            if (playerId != player || now < timestamp[newest]) clear();
            playerId = player;
            while (count > 0 && now - timestamp[start] >= lifetime) {
                start = (start + 1) % CAPACITY;
                count--;
            }
            if (swing > 0 && (count == 0 || now - timestamp[newest] >= 1.0 / 240)) {
                if (count == CAPACITY) {
                    start = (start + 1) % CAPACITY;
                    count--;
                }
                int slot = (start + count++) % CAPACITY;
                timestamp[slot] = now;
                transform.set(RenderSystem.getModelViewMatrix()).mul(item.pose().pose());
                transform.transformPosition(.43f, .43f, .5f, grip[slot]);
                transform.transformPosition(.96f, .96f, .5f, tip[slot]);
            }
            if (count < 2) return;
            int color = SWORD_TRAIL.color("color");
            float opacity = SWORD_TRAIL.val("opacity") * .01f;
            BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            int a = start;
            int ca = shade(a, color, opacity, now, lifetime);
            for (int k = 1; k < count; k++) {
                int b = (start + k) % CAPACITY;
                int cb = shade(b, color, opacity, now, lifetime);
                builder.addVertex(grip[a]).setColor(ARGB.transparent(color));
                builder.addVertex(tip[a]).setColor(ca);
                builder.addVertex(tip[b]).setColor(cb);
                builder.addVertex(grip[b]).setColor(ARGB.transparent(color));
                a = b;
                ca = cb;
            }
            try (MeshData mesh = builder.buildOrThrow()) {
                draw(mesh, TRAIL, destination, false, null, null);
            }
        }

        private int shade(int index, int color, float opacity, double now, double lifetime) {
            float remaining = (float)(1 - (now - timestamp[index]) / lifetime);
            return ARGB.color(opacity * remaining * remaining, color);
        }
    }
}
