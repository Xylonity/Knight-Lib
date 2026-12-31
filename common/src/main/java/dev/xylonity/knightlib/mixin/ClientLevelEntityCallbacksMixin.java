package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.entity.hitbox.internal.BoneHitboxLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.multiplayer.ClientLevel$EntityCallbacks")
public abstract class ClientLevelEntityCallbacksMixin {

    @Inject(method = "onTrackingStart(Lnet/minecraft/world/entity/Entity;)V", at = @At("TAIL"))
    private void knightlib$addBoneHitboxHolder(Entity entity, CallbackInfo ci) {
        BoneHitboxLevel.add(entity);
    }

    @Inject(method = "onTrackingEnd(Lnet/minecraft/world/entity/Entity;)V", at = @At("TAIL"))
    private void knightlib$removeBoneHitboxHolder(Entity entity, CallbackInfo ci) {
        BoneHitboxLevel.remove(entity);
    }

}
