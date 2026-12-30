package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.event.KnightLibEvents;
import dev.xylonity.knightlib.api.event.impl.server.EntityPlaceBlockEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public class BlockItemPlaceMixin {

    @Unique
    private BlockPos knightlib$placedPos;

    @Unique
    private BlockState[] knightlib$replaced;

    // The ctx may not be the one passed to place
    @ModifyArg(method = "place", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BlockItem;placeBlock(Lnet/minecraft/world/item/context/BlockPlaceContext;Lnet/minecraft/world/level/block/state/BlockState;)Z"), index = 0, require = 0)
    private BlockPlaceContext knightlib$beforePlace(BlockPlaceContext context) {
        final Level level = context.getLevel();
        if (!level.isClientSide) {
            final BlockPos pos = context.getClickedPos();
            knightlib$placedPos = pos;
            // Replacing half of a tall plant breaks the other one
            knightlib$replaced = new BlockState[]{level.getBlockState(pos.below()), level.getBlockState(pos), level.getBlockState(pos.above())};
        }

        return context;
    }

    @Inject(method = "place", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/context/BlockPlaceContext;getClickedPos()Lnet/minecraft/core/BlockPos;"), cancellable = true, require = 0)
    private void knightlib$onPlace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        final Level level = context.getLevel();
        if (level.isClientSide || knightlib$placedPos == null) {
            return;
        }

        final BlockPos pos = knightlib$placedPos;
        final BlockState[] replaced = knightlib$replaced;

        // Only reached if the block was actually placed
        final EntityPlaceBlockEvent event = new EntityPlaceBlockEvent(level, pos, level.getBlockState(pos), context.getPlayer());
        KnightLibEvents.SERVER.dispatch(event);

        if (event.isCancelled()) {
            for (int i = 0; i < replaced.length; i++) {
                level.setBlockAndUpdate(pos.above(i - 1), replaced[i]);
            }

            // The client has already used the item on its side
            if (context.getPlayer() instanceof ServerPlayer player) {
                player.containerMenu.sendAllDataToRemote();
            }

            cir.setReturnValue(InteractionResult.FAIL);
        }

    }

}
