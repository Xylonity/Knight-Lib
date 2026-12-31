package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.entity.hitbox.BoneHitboxHolder;
import dev.xylonity.knightlib.api.entity.hitbox.BoneHitboxManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityBoneHitboxMixin {

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void knightlib$blockBoneDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (knightlib$boneDamageMultiplier() == 0f) {
            cir.setReturnValue(false);
        }

    }

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float knightlib$scaleBoneDamage(float amount) {
        return amount * knightlib$boneDamageMultiplier();
    }

    @Unique
    private float knightlib$boneDamageMultiplier() {
        final BoneHitboxManager manager = this instanceof BoneHitboxHolder holder ? holder.getBoneHitboxManager() : null;
        return manager == null || manager.getHurtHitbox() == null ? 1f : manager.getHurtHitbox().getDamageMultiplier();
    }

}