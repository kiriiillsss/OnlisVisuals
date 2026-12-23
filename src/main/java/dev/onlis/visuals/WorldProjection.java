package dev.onlis.visuals;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector4f;

/** Reuses the actual level pass, including FOV, view bobbing and camera effects. */
final class WorldProjection {
    private static final int CIRCLE_STEPS = 48;
    private static final double[] SIN = new double[CIRCLE_STEPS];
    private static final double[] COS = new double[CIRCLE_STEPS];
    private static final Matrix4f clip = new Matrix4f();
    private static final Vector4f point = new Vector4f();
    private static final Vector2f ringA = new Vector2f(), ringB = new Vector2f();
    private static boolean captured;
    private static float halfWidth, halfHeight;
    private static Vec3 eye = Vec3.ZERO;
    static float partialTick;

    static {
        for (int i = 0; i < CIRCLE_STEPS; i++) {
            double a = i * (2 * Math.PI / CIRCLE_STEPS);
            SIN[i] = Math.sin(a);
            COS[i] = Math.cos(a);
        }
    }

    private WorldProjection() {}

    static void capture(Matrix4f view, Matrix4f projection) {
        clip.set(projection).mul(view);
        captured = true;
    }

    static void clear() {
        captured = false;
        eye = Vec3.ZERO;
    }

    static boolean begin(Camera camera) {
        if (!captured || !camera.isInitialized()) return false;
        eye = camera.position();
        partialTick = camera.getPartialTickTime();
        halfWidth = Draw.width() * 0.5f;
        halfHeight = Draw.height() * 0.5f;
        return true;
    }

    /** Subtract before converting to float so world-border coordinates retain precision. */
    static boolean project(double x, double y, double z, Vector2f dst) {
        clip.transform(point.set((float) (x - eye.x), (float) (y - eye.y), (float) (z - eye.z), 1f));
        if (!(point.w > 0.05f)) return false;
        dst.set(halfWidth * (1f + point.x / point.w), halfHeight * (1f - point.y / point.w));
        return dst.isFinite();
    }

    static boolean project(Vec3 p, Vector2f dst) {
        return project(p.x, p.y, p.z, dst);
    }

    static boolean onScreen(Vector2f p, float margin) {
        return p.x > -margin && p.y > -margin && p.x < halfWidth * 2 + margin && p.y < halfHeight * 2 + margin;
    }

    /** The recovery waypoint may be behind the player. Keep its icon inside the window. */
    static void waypoint(Vec3 pos, Vector2f dst) {
        Vec3 delta = pos.subtract(eye);
        clip.transform(point.set((float) delta.x, (float) delta.y, (float) delta.z, 1));
        float x = point.x * halfWidth, y = -point.y * halfHeight;
        if (point.w <= 0f && Math.abs(x) + Math.abs(y) < 0.01f) y = halfHeight;
        float divisor = Math.max(Math.max(0.01f, point.w), Math.max(
                Math.abs(x) / Math.max(1f, halfWidth - 54), Math.abs(y) / Math.max(1f, halfHeight - 42)));
        dst.set(halfWidth + x / divisor, halfHeight + y / divisor);
    }

    static AABB bounds(Entity entity) {
        return entity.getBoundingBox().move(entity.getPosition(partialTick).subtract(entity.position()));
    }

    /** Only draw overlays for entities with an unobstructed ray to the active camera. */
    static boolean visible(Vec3 from, Vec3 to) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return false;
        return mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.MISS;
    }

    static boolean visible(Vec3 pos) {
        return visible(eye, pos);
    }

    static void line(Vector2f a, Vector2f b, float thickness, int color) {
        if (Math.max(a.x, b.x) < -thickness || Math.min(a.x, b.x) > 2 * halfWidth + thickness ||
                Math.max(a.y, b.y) < -thickness || Math.min(a.y, b.y) > 2 * halfHeight + thickness ||
                a.distanceSquared(b) < 0.015f) return;
        Draw.line(a.x, a.y, b.x, b.y, thickness, color);
    }

    static void ring(Vec3 center, double radius, float width, int color) {
        boolean previous = project(center.x + radius, center.y, center.z, ringA);
        for (int i = 1; i <= CIRCLE_STEPS; i++) {
            int j = i % CIRCLE_STEPS;
            boolean next = project(center.x + COS[j] * radius, center.y, center.z + SIN[j] * radius, ringB);
            if (previous && next) line(ringA, ringB, width, color);
            ringA.set(ringB);
            previous = next;
        }
    }
}
