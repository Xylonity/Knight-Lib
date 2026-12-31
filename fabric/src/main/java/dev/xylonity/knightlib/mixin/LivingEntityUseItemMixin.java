package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.event.KnightLibEvents;
import dev.xylonity.knightlib.api.event.impl.server.LivingUseItemFinishEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityUseItemMixin {

    @Shadow
    protected ItemStack useItem;

    @Unique
    private ItemStack knightlib$finishedItem = ItemStack.EMPTY;

    @Inject(method = "completeUsingItem", at = @At("HEAD"))
    private void knightlib$rememberUsedItem(CallbackInfo ci) {
        //finishing it may stop using it
        knightlib$finishedItem = useItem;
    }

    @ModifyVariable(method = "completeUsingItem", at = @At("STORE"), ordinal = 0, require = 0)
    private ItemStack knightlib$onFinishUsingItem(ItemStack result) {
        final LivingEntity entity = (LivingEntity) (Object) this;
        if (entity.level().isClientSide) {
            return result;
        }

        final LivingUseItemFinishEvent event = new LivingUseItemFinishEvent(entity, knightlib$finishedItem, result);
        KnightLibEvents.SERVER.dispatch(event);
        return event.getResult();
    }

}