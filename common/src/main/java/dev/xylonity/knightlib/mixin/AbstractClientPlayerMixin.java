package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.camera.path.impl.CameraPathManager;
import dev.xylonity.knightlib.client.camera.editor.CameraPathEditor;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    @Inject(method = "getFieldOfViewModifier", at = @At("HEAD"), cancellable = true)
    private void knightlib$ignoreFovModifierOnCameraPath(CallbackInfoReturnable<Float> cir) {
        // fov mutation wont longer affect campath
        if (CameraPathManager.isPlaying() || CameraPathEditor.isActive()) {
            cir.setReturnValue(1f);
        }

    }

}
