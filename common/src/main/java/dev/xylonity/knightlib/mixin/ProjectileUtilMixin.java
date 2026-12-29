package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.entity.hitbox.BoneHitResult;
import dev.xylonity.knightlib.api.entity.hitbox.BoneHitboxHolder;
import dev.xylonity.knightlib.api.entity.hitbox.BoneHitboxManager;
import dev.xylonity.knightlib.api.entity.hitbox.internal.BoneHitboxLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/**
 * Lets projectiles collide with animated attackable bone hitboxes, as vanilla only raytraces aabbs
 */
@Mixin(ProjectileUtil.class)
public abstract class ProjectileUtilMixin {

    @ModifyArg(
            method = {
                    "getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)Lnet/minecraft/world/phys/EntityHitResult;",
                    "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"
            ),
            index = 2
    )
    private static Predicate<Entity> knightlib$skipBonesOnlyEntities(Predicate<Entity> filter) {
        return filter.and(entity -> {
            final BoneHitboxManager manager = entity instanceof BoneHitboxHolder holder ? holder.getBoneHitboxManager() : null;
            return manager == null || !manager.isBonesOnly();
        });

    }

    @Inject(
            method = "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;",
            at = @At("RETURN"),
            cancellable = true
    )
    private static void knightlib$clipBoneHitboxes(Level level, Entity projectile, Vec3 start, Vec3 end, AABB boundingBox, Predicate<Entity> filter, float inflation, CallbackInfoReturnable<EntityHitResult> cir) {
        final EntityHitResult vanillaHit = cir.getReturnValue();
        final Entity body = vanillaHit == null ? null : vanillaHit.getEntity();
        // The location of the vanilla hit is the feet of the entity not where the ray touches it
        final double bodyDistanceSqr = body == null ? Double.POSITIVE_INFINITY : body.getBoundingBox().inflate(inflation).clip(start, end).map(start::distanceToSqr).orElse(0d);

        double bestDistanceSqr = bodyDistanceSqr;
        BoneHitResult bestHit = null;
        for (final Entity entity : ((BoneHitboxLevel) level).knightlib$getBoneHitboxHolders()) {
            if (entity == projectile || !filter.test(entity)) {
                continue;
            }

            final BoneHitboxManager manager = ((BoneHitboxHolder) entity).getBoneHitboxManager();
            if (manager == null || manager.getOwner() != entity) {
                continue;
            }

            // Projectiles stop at the aabb so the ray goes on through it to find the bones inside
            Vec3 target = end;
            if (entity == body) {
                final AABB box = entity.getBoundingBox();
                target = end.add(end.subtract(start).normalize().scale(new Vec3(box.getXsize(), box.getYsize(), box.getZsize()).length()));
            }

            final BoneHitboxManager.RayHit hit = level.isClientSide ? manager.rayTraceClient(start, target, 1f) : manager.rayTraceAttackable(start, target);
            if (hit == null) {
                continue;
            }

            final double distanceSqr = hit.location().distanceToSqr(start);
            final double contactSqr = entity == body ? Math.min(bodyDistanceSqr, distanceSqr) : distanceSqr;
            if (contactSqr <= bestDistanceSqr) {
                bestDistanceSqr = contactSqr;
                bestHit = new BoneHitResult(entity, hit.location(), hit.hitbox());
            }

        }

        if (bestHit != null) {
            cir.setReturnValue(bestHit);
        }

    }

}