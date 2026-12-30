package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.event.KnightLibEvents;
import dev.xylonity.knightlib.api.event.impl.server.LivingHurtEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Player overrides actuallyHurt without calling super
@Mixin({LivingEntity.class, Player.class})
public class LivingEntityHurtMixin {

    @ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
    private float knightlib$onHurt(float amount, DamageSource source) {
        final LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide) {
            return amount;
        }

        final LivingHurtEvent event = new LivingHurtEvent(self, source, amount);
        KnightLibEvents.SERVER.dispatch(event);

        if (event.isCancelled()) {
            return 0f;
        }

        return event.getAmount();
    }

}