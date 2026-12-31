package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.event.KnightLibEvents;
import dev.xylonity.knightlib.api.event.impl.server.PlayerInteractEntityEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerInteractEntityMixin {

    @Inject(method = "interactOn", at = @At("HEAD"), cancellable = true)
    private void knightlib$onInteractEntity(Entity target, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        final Player player = (Player) (Object) this;
        if (player.isSpectator()) {
            return;
        }

        final PlayerInteractEntityEvent event = new PlayerInteractEntityEvent(player, target, hand);
        KnightLibEvents.SERVER.dispatch(event);

        if (event.isCancelled()) {
            cir.setReturnValue(event.getResult());
        }

    }

}
