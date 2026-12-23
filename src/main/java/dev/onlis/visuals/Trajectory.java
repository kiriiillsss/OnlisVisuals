package dev.onlis.visuals;

import java.util.function.Predicate;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;

import static dev.onlis.visuals.Feature.PREDICTION;
import static dev.onlis.visuals.WorldProjection.*;

/** Client-side estimate of the central shot. Random dispersion is only known on the server. */
final class Trajectory {
    private enum Shot {
        BOW(3, 0.05, 0.6), CROSSBOW(3.15, 0.05, 0.6), ROCKET(1.6, 0, 1),
        TRIDENT(2.5, 0.05, 0.99), THROWN(1.5, 0.03, 0.8), POTION(0.5, 0.05, 0.8), XP(0.7, 0.07, 0.8);

        final double speed, gravity, waterDrag;

        Shot(double speed, double gravity, double waterDrag) {
            this.speed = speed;
            this.gravity = gravity;
            this.waterDrag = waterDrag;
        }

        boolean thrown() { return this == THROWN || this == POTION || this == XP; }
    }

    private static final Vec3[] path = new Vec3[162];
    private static final Vector2f previous = new Vector2f(), next = new Vector2f();
    private static int points, lastTick = -1;
    private static float lastRange;
    private static Shot lastShot;
    private static Vec3 lastVelocity;
    private static boolean impact;

    private Trajectory() {}

    static void clear() {
        lastTick = -1;
        points = 0;
        lastVelocity = null;
    }

    private static Shot shot(LocalPlayer player, ItemStack stack) {
        if (stack.is(Items.BOW) && player.isUsingItem() && player.getTicksUsingItem() >= 3) return Shot.BOW;
        if (stack.is(Items.CROSSBOW)) {
            ChargedProjectiles load = stack.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
            if (!load.isEmpty()) return load.contains(Items.FIREWORK_ROCKET) ? Shot.ROCKET : Shot.CROSSBOW;
        }
        if (stack.is(Items.TRIDENT) && player.isUsingItem() && player.getTicksUsingItem() >= 10 &&
                EnchantmentHelper.getTridentSpinAttackStrength(stack, player) == 0) return Shot.TRIDENT;
        if (stack.is(Items.ENDER_PEARL) || stack.is(Items.SNOWBALL) || stack.is(Items.EGG) ||
                stack.is(Items.BLUE_EGG) || stack.is(Items.BROWN_EGG)) return Shot.THROWN;
        if (stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)) return Shot.POTION;
        if (stack.is(Items.EXPERIENCE_BOTTLE)) return Shot.XP;
        return null;
    }

    private static Vec3 launch(LocalPlayer player, Shot shot) {
        Vec3 direction = player.getViewVector(1);
        if (shot == Shot.POTION || shot == Shot.XP) {
            // Vanilla changes the vertical component only for bottles.
            double y = -Math.sin(Math.toRadians(player.getXRot() - 20));
            direction = new Vec3(direction.x, y, direction.z).normalize();
        }
        double power = shot == Shot.BOW ? BowItem.getPowerForTime(player.getTicksUsingItem()) : 1;
        Vec3 velocity = direction.scale(shot.speed * power);
        if (shot == Shot.CROSSBOW || shot == Shot.ROCKET) return velocity;
        Vec3 movement = player.getKnownMovement();
        return velocity.add(movement.x, player.onGround() ? 0 : movement.y, movement.z);
    }

    static void draw(ClientLevel level, LocalPlayer player) {
        if (player.isSpectator() || !player.isAlive()) return;
        Shot shot = player.isUsingItem() ? shot(player, player.getUseItem()) : shot(player, player.getMainHandItem());
        if (shot == null && !player.isUsingItem()) shot = shot(player, player.getOffhandItem());
        if (shot == null) return;
        Vec3 velocity = launch(player, shot);
        Vec3 origin = player.getEyePosition(partialTick).add(0, shot == Shot.ROCKET ? -0.15 : -0.1, 0);
        float range = PREDICTION.val("range");
        if (lastTick != player.tickCount || lastShot != shot || lastRange != range ||
                lastVelocity == null || lastVelocity.distanceToSqr(velocity) > 1e-10 ||
                path[0].distanceToSqr(origin) > 1e-6) {
            lastTick = player.tickCount;
            lastRange = range;
            lastShot = shot;
            lastVelocity = velocity;
            trace(level, player, shot, origin, velocity, range);
        }
        int color = PREDICTION.color("color");
        boolean valid = false;
        for (int i = 0; i < points; i++) {
            boolean projected = project(path[i], next);
            if (valid && projected) {
                line(previous, next, 3.8f, Draw.alpha(0xff000000, 0.33f));
                line(previous, next, 1.65f, Draw.alpha(color, 0.9f));
            }
            valid = projected;
            previous.set(next);
        }
        if (impact && valid && onScreen(next, 8)) {
            Draw.circle(next.x, next.y, 6, 0x66000000);
            Draw.circle(next.x, next.y, 4, color);
        }
    }

    private static void trace(ClientLevel level, LocalPlayer player, Shot shot, Vec3 pos, Vec3 velocity, double range) {
        path[0] = pos;
        points = 1;
        impact = false;
        Predicate<Entity> hittable = e -> e.canBeHitByProjectile() && !e.isInvisibleTo(player)
                && !e.isPassengerOfSameVehicle(player);
        BlockPos.MutableBlockPos block = new BlockPos.MutableBlockPos();
        while (points < path.length && range > 0.001) {
            block.set(pos.x, pos.y, pos.z);
            if (!level.hasChunk(block.getX() >> 4, block.getZ() >> 4)) return;
            boolean wet = level.getFluidState(block).is(FluidTags.WATER);
            // ThrowableProjectile applies gravity and drag before moving. Arrows do so after moving.
            if (shot.thrown()) velocity = velocity.add(0, -shot.gravity, 0).scale(wet ? shot.waterDrag : 0.99);
            else if (wet) velocity = velocity.scale(shot.waterDrag);
            double length = velocity.length();
            Vec3 end = pos.add(length > range ? velocity.scale(range / length) : velocity);
            BlockHitResult terrain = level.clip(new ClipContext(pos, end, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player));
            if (terrain.getType() != HitResult.Type.MISS) {
                impact = true;
                end = terrain.getLocation();
            }
            EntityHitResult entity = ProjectileUtil.getEntityHitResult(level, player, pos, end,
                    new AABB(pos, end).inflate(0.65), hittable, 0.3f);
            if (entity != null && visible(entity.getEntity().getBoundingBox().getCenter())) {
                impact = true;
                end = entity.getLocation();
            }
            path[points++] = end;
            if (impact) return;
            pos = end;
            range -= length;
            if (!shot.thrown() && shot != Shot.ROCKET) velocity = velocity.scale(0.99).add(0, -shot.gravity, 0);
        }
    }
}
