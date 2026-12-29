package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.entity.hitbox.BoneHitResult;
import dev.xylonity.knightlib.api.entity.hitbox.BoneHitbox;
import dev.xylonity.knightlib.api.entity.hitbox.BoneHitboxHolder;
import dev.xylonity.knightlib.api.entity.hitbox.BoneHitboxManager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Projectile.class)
public abstract class ProjectileBoneHitboxMixin {

    @Inject(method = "onHit", at = @At("HEAD"))
    private void knightlib$beginBoneHit(HitResult result, CallbackInfo ci) {
        if (result instanceof BoneHitResult hit) {
            knightlib$setHurtHitbox(hit, hit.getHitbox());
        }

    }

    @Inject(method = "onHit", at = @At("RETURN"))
    private void knightlib$endBoneHit(HitResult result, CallbackInfo ci) {
        if (result instanceof BoneHitResult hit) {
            knightlib$setHurtHitbox(hit, null);
        }

    }

    @Unique
    private static void knightlib$setHurtHitbox(BoneHitResult hit, @Nullable BoneHitbox hitbox) {
        final BoneHitboxManager manager = hit.getEntity() instanceof BoneHitboxHolder holder ? holder.getBoneHitboxManager() : null;
        if (manager != null) {
            // specifies the bone that was hit
            manager.setHurtHitbox(hitbox);
        }

    }

}
